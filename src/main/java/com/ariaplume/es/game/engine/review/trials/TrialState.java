package com.ariaplume.es.game.engine.review.trials;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.check.EngineSocialCosts;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.review.expansion.QuestPackRules;

import java.util.*;

import static com.ariaplume.es.game.engine.EngineStore.*;

// 未审核：单次调用内的实例快照。记录属于本次持有，不能把同名实卡上一次的判定带回来。
final class TrialState {
    static final String REVIEW="UNREVIEWED_LOCAL";
    static final String ROUTE="OFFICIAL_QUEST_004";
    static final String EXACT="OFFICIAL_QUEST_012";
    static final String SUM="OFFICIAL_QUEST_020";
    static final String FASHION="OFFICIAL_QUEST_037";
    static final String MARGIN="OFFICIAL_QUEST_039";
    static final String HOMES="OFFICIAL_QUEST_040";
    static final String RANDOM="OFFICIAL_QUEST_041";
    static final String SELECT="QUEST_041_ROLL_ATTRIBUTE";
    static final String SELECT_BUSINESS="TRIAL_ATTRIBUTE";
    static final List<String> DICE=List.of("STRENGTH","SPEED","SOCIAL","MAGIC","CHARM","MIND");
    static final Set<String> SERIES=Set.of("OFFICIAL_QUEST_003","OFFICIAL_QUEST_027","OFFICIAL_QUEST_065");
    static final Set<String> PENALTIES=Set.of("OFFICIAL_QUEST_019","OFFICIAL_QUEST_043");
    private static final List<String> HOME_TAGS=List.of("TWILIGHT_CASTLE","SWEET_APPLE_ACRES",
            "SUGARCUBE_CORNER","FLUTTERSHY_COTTAGE","RAINBOW_DASH_HOUSE","FASHION_SHOP");
    static final String HELD="""
            SELECT p.*,c.logical_code AS quest_code,r.accepted_event_id FROM player_quest p
            JOIN game_copy_quest c ON c.game_id=p.game_id AND c.source_id=p.quest_id AND c.admitted=1
            JOIN game_quest_runtime r ON r.game_id=p.game_id AND r.player_quest_id=p.id
            WHERE p.game_id=? AND p.player_id=? AND p.status='IN_PROGRESS'
            """;

    final long game,player,instance,quest,cell;
    final String code,trigger;
    final int difficulty,target,progress;
    final Map<String,Object> config;
    final List<Map<String,Object>> attempts;
    final List<String> remaining;
    final Set<String> homes=new LinkedHashSet<>();
    final String home;
    final boolean atLocation;
    final int routeStage;
    final int successes;
    private final EngineStore store;

    TrialState(EngineStore store,long game,long player,Map<String,Object> row){
        this.store=store;
        this.game=game;
        this.player=player;
        instance=n(row,"id");
        quest=n(row,"quest_id");
        code=s(row,"quest_code");
        if(!TrialQuests.supports(code) || n(row,"game_id")!=game || n(row,"player_id")!=player)
            throw unavailable("判定任务归属不符");
        config=store.admitted(game,ResourceKind.QUEST,quest);
        if(!code.equals(s(config,"quest_code")))throw unavailable("判定任务副本不符");
        trigger=s(config,"trigger_type");
        difficulty=Math.toIntExact(n(config,"difficulty_level"));
        target=QuestPackRules.target(config);
        progress=Math.toIntExact(n(row,"progress"));
        cell=n(store.player(game,player),"current_cell_id");
        var current=store.config(game,ResourceKind.CELL,cell);
        home=HOMES.equals(code)?HOME_TAGS.stream().filter(t->tag(current,t)).findFirst().orElse(null):null;
        atLocation=HOMES.equals(code)?home!=null:tag(current,s(config,"required_cell_tag"));
        routeStage=ROUTE.equals(code)?route(n(row,"accepted_event_id")):0;
        attempts=store.rows("""
                SELECT result_json FROM game_phase_execution WHERE game_id=? AND player_id=?
                AND phase='EVENT' AND effect_code LIKE ? AND status='DONE' ORDER BY id
                """,game,player,prefix()+"%").stream().map(r->object(r.get("result_json"))).toList();
        var used=new HashSet<String>();
        int count=0;
        for(var attempt:attempts){
            if(instance!=n(attempt,"playerQuestId") || quest!=n(attempt,"questId") || !code.equals(s(attempt,"questCode")))
                throw unavailable("判定记录与本次持有实例不符");
            if(series() && !used.add(s(attempt,"attributeType")))throw unavailable("连续判定属性重复");
            if(Boolean.TRUE.equals(attempt.get("success"))){
                count++;
                if(HOMES.equals(code) && !homes.add(s(attempt,"homeTag")))throw unavailable("住所判定进度重复");
            }
        }
        successes=count;
        remaining=RANDOM.equals(code)?List.of():Arrays.stream(s(config,"check_attribute_types").split(","))
                .map(String::trim).filter(a->!used.contains(a)).toList();
    }

    static BusinessException unavailable(String message){return new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,message);}
    boolean series(){return SERIES.contains(code);}
    boolean continuing(){return series() && !attempts.isEmpty() && !remaining.isEmpty() && atLocation;}
    String prefix(){return "TRIAL:"+instance+":";}
    List<String> remainingHomes(){return HOME_TAGS.stream().filter(t->!homes.contains(t)).toList();}

    // 只读接取水位之后的真实到达事实，不以当前格或接取前历史补齐路线。
    private int route(long after){
        // 同一操作可能先移动再接取；水位本身不包含操作内尚未刷入的事件。
        var accepted=store.optional("""
                SELECT id FROM game_event_log WHERE game_id=? AND player_id=? AND event_type='QUEST_ACCEPTED'
                AND target_type='PLAYER_QUEST' AND target_id=? ORDER BY id DESC LIMIT 1
                """,game,player,instance);
        if(accepted!=null)after=Math.max(after,n(accepted,"id"));
        int stage=0;
        for(var event:store.rows("""
                SELECT id,target_id,metadata FROM game_event_log WHERE game_id=? AND player_id=?
                AND id>? AND event_type='ARRIVE_CELL' AND target_type='CELL' ORDER BY id
                """,game,player,after)){
            var data=object(event.get("metadata"));
            long to=n(data,"targetCellId");
            if(to<=0 || n(data,"fromCellId")<=0 || n(data,"fromCellId")==to
                    || n(data,"cellId")!=to || n(event,"target_id")!=to)continue;
            var tags=Arrays.stream(Objects.toString(data.get("cellTags"),"").split(",")).map(String::trim).toList();
            if(stage==0 && tags.contains("FLUTTERSHY_COTTAGE"))stage=1;
            else if(stage==1 && tags.contains("SWEET_APPLE_ACRES"))return 2;
        }
        return stage;
    }

    void location(){
        if(!atLocation)throw unavailable("当前位置不是本任务的判定地点");
        if(ROUTE.equals(code) && routeStage!=2)throw unavailable("接取后须先到小蝶家，再到甜苹果园");
        if(HOMES.equals(code) && homes.contains(home))throw unavailable("本次任务已在该住所成功判定");
    }

    void validate(String attribute){
        location();
        if(RANDOM.equals(code))throw unavailable("因材施教须先由服务端投骰决定属性");
        if(remaining.isEmpty() || attribute!=null && !remaining.contains(attribute))
            throw unavailable("请选择本任务尚未判定的合法属性");
    }

    int cost(){
        if(continuing())return 0;
        if(!"FULL_SOCIAL_CHECK".equals(trigger))return Math.toIntExact(n(config,"required_social_cost"));
        int full=EngineSocialCosts.fullCheckCost(store,game,player);
        if(full<=0)throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH,"本次满社交判定需要可用社交点");
        return full;
    }

    Map<String,Object> view(){
        var out=new LinkedHashMap<String,Object>();
        out.put("reviewStatus",REVIEW);
        out.put("playerQuestId",instance);
        out.put("questId",quest);
        out.put("questCode",code);
        out.put("actionType",RANDOM.equals(code)?SELECT:"QUEST_"+trigger);
        out.put("progress",progress);
        out.put("target",target);
        out.put("baseDifficulty",difficulty);
        out.put("requiredCellTag",HOMES.equals(code)?null:s(config,"required_cell_tag"));
        out.put("remainingAttributes",remaining);
        out.put("requiresFullSocial","FULL_SOCIAL_CHECK".equals(trigger) && !continuing());
        out.put("attemptCount",attempts.size());
        out.put("successCount",successes);
        out.put("continuing",continuing());
        if(!attempts.isEmpty())out.put("lastAttempt",attempts.get(attempts.size()-1));
        if(series())out.put("attemptedAttributes",attempts.stream().map(a->s(a,"attributeType")).toList());
        if(ROUTE.equals(code))out.put("routeStage",routeStage);
        if(EXACT.equals(code))out.put("requiredFinalValue",6);
        if(HOMES.equals(code)){
            out.put("completedHomes",List.copyOf(homes));
            out.put("remainingHomes",remainingHomes());
            out.put("currentHome",home);
        }
        if(RANDOM.equals(code))out.put("attributeByDice",DICE);
        try{
            int charge=cost();
            out.put("socialCost",charge);
            if(RANDOM.equals(code))location();else validate(null);
            if(n(store.player(game,player),"current_social_points")<charge)throw unavailable("社交点不足");
            out.put("stageEligible",true);
            out.put("attributeOptions",remaining);
        }catch(BusinessException e){
            out.put("stageEligible",false);
            out.put("attributeOptions",List.of());
            out.put("unavailableReason",e.getMessage());
        }
        return out;
    }

    // 只有最后一项才传基础奖励总额；伙伴修正、抑制、实际支付均由原任务链负责。
    void rewards(Map<String,Object> details,boolean success,int total){
        int wins=successes+(success?1:0);
        if(series() && attempts.size()+1==target){
            details.put("successCount",wins);
            details.put("baseCoins",Math.toIntExact(n(config,"reward_coins")+wins*n(config,"reward_coin_per_successful_check")));
            details.put("basePrestige",Math.toIntExact(n(config,"reward_prestige")+wins*n(config,"reward_prestige_per_successful_check")));
        }else if(MARGIN.equals(code)){
            details.put("basePrestige",Math.min(5,Math.max(0,total-6)));
        }
    }
}
