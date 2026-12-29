package com.ariaplume.es.game.engine.review.trials;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.EngineFacts;
import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.action.EngineItemActions;
import com.ariaplume.es.game.engine.check.EngineChecks;
import com.ariaplume.es.game.engine.check.EngineServerDice;
import com.ariaplume.es.game.engine.review.ReviewModule;
import com.ariaplume.es.game.engine.review.expansion.QuestPackSupport;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import com.ariaplume.es.rule.check.vo.PendingCheckVO;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.*;

import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.pending.PendingParameters.positive;
import static com.ariaplume.es.game.engine.review.trials.TrialState.*;

// 未审核：新增任务只消费原服务端最终确认；达标、冻结、提交与发奖归公共任务链。
@Service
public class TrialQuests implements ReviewModule {
    private static final Set<String> CODES=Set.of("OFFICIAL_QUEST_001","OFFICIAL_QUEST_003",ROUTE,EXACT,
            "OFFICIAL_QUEST_019",SUM,"OFFICIAL_QUEST_027",FASHION,MARGIN,HOMES,RANDOM,
            "OFFICIAL_QUEST_043","OFFICIAL_QUEST_065");
    private final EngineStore store;
    private final EngineChecks checks;
    private final EngineServerDice dice;
    private final PendingGameCheckMapper pending;
    private final EngineFacts facts;
    private final QuestPackSupport support;
    private final EngineItemActions items;

    public TrialQuests(EngineStore store,@Lazy EngineChecks checks,@Lazy EngineServerDice dice,
                       PendingGameCheckMapper pending,@Lazy EngineFacts facts,
                       @Lazy QuestPackSupport support,@Lazy EngineItemActions items){
        this.store=store;
        this.checks=checks;
        this.dice=dice;
        this.pending=pending;
        this.facts=facts;
        this.support=support;
        this.items=items;
    }

    public static boolean supports(String questCode){return questCode!=null && CODES.contains(questCode);}
    @Override public String key(){return "trials";}
    @Override public Set<String> actions(){return Set.of(SELECT);}

    private TrialState find(long game,long player,long id){
        var row=store.optional(HELD+" AND p.id=?",game,player,id);
        return row!=null && supports(s(row,"quest_code"))?new TrialState(store,game,player,row):null;
    }

    private TrialState require(long game,long player,Map<String,Object> instance){
        var trial=find(game,player,n(instance,"id"));
        if(trial==null || trial.quest!=n(instance,"quest_id"))throw unavailable("判定任务不属于本人或已不在进行中");
        return trial;
    }

    public void validate(long game,long player,Map<String,Object> instance,String attribute){
        require(game,player,instance).validate(attribute);
    }

    public int cost(long game,long player,Map<String,Object> instance,String attribute){
        var trial=require(game,player,instance);
        trial.validate(attribute);
        return trial.cost();
    }

    public boolean continuing(long game,long player){
        for(var row:store.rows(HELD,game,player))
            if(SERIES.contains(s(row,"quest_code")) && new TrialState(store,game,player,row).continuing())return true;
        return false;
    }

    @Override public Map<String,Object> view(long game,long player){
        var rows=new ArrayList<Map<String,Object>>();
        for(var row:store.rows(HELD+" ORDER BY p.id",game,player))
            if(supports(s(row,"quest_code")))rows.add(new TrialState(store,game,player,row).view());
        return Map.of("reviewStatus",REVIEW,"quests",rows,"diceProtocol",EngineServerDice.PROTOCOL);
    }

    private TrialState selector(long game,long player){
        var row=store.optional(HELD+" AND c.logical_code=?",game,player,RANDOM);
        if(row==null)throw unavailable("尚未接取因材施教或已达标");
        var trial=new TrialState(store,game,player,row);
        trial.location();
        if(n(store.player(game,player),"current_social_points")<trial.cost())throw unavailable("因材施教需要2社交点");
        return trial;
    }

    @Override public String reason(long game,long player,String action){
        if(!SELECT.equals(action))return "未知任务判定行动";
        try{selector(game,player);return null;}
        catch(BusinessException invalid){return invalid.getMessage();}
    }

    @Override public Map<String,Object> execute(long game,long player,String action,Map<String,Object> payload){
        if(!SELECT.equals(action) || !Set.of("playerQuestId","diceProtocol").containsAll(payload.keySet())
                || !EngineServerDice.PROTOCOL.equals(payload.getOrDefault("diceProtocol",EngineServerDice.PROTOCOL)))
            throw new BusinessException(ErrorCode.PARAM_INVALID,"因材施教只接收任务实例，不能指定骰点或属性");
        var trial=selector(game,player);
        if(positive(payload,"playerQuestId")!=trial.instance)throw unavailable("因材施教实例已变化");
        var proof=Map.<String,Object>of("questCode",RANDOM,"questId",trial.quest,"playerQuestId",trial.instance,
                "reviewStatus",REVIEW,"attributeByDice",DICE);
        int charge=trial.cost();
        facts.resource(game,player,"SOCIAL",-charge,"QUEST_CHECK_COST",proof);
        var check=checks.prepare(game,player,SELECT_BUSINESS,trial.instance,null,null,
                SELECT,SELECT_BUSINESS,"DIRECTION",0,charge,proof);
        dice.begin(check);
        return Map.of("pendingCheck",new PendingCheckVO(check),"reviewStatus",REVIEW);
    }

    // 正常确认和离线回落共用。第一骰完成后立即准备第二骰，没有可换目标的行动间隙。
    public Map<String,Object> selected(PendingGameCheck check){
        var first=pending.selectById(check.getId());
        if(!completedHere(first,check.getGameId(),check.getPlayerId()) || !SELECT_BUSINESS.equals(first.getBusinessType())
                || !valid(first))throw conflict();
        var trial=find(first.getGameId(),first.getPlayerId(),first.getBusinessSourceId());
        String attribute=attribute(first);
        var proof=Map.<String,Object>of("questCode",RANDOM,"questId",trial.quest,"playerQuestId",trial.instance,
                "selectorCheckId",first.getId(),"selectorDice",first.getEffectiveDice(),"reviewStatus",REVIEW);
        if(!claim(trial,"TRIAL_SELECTOR:"+first.getId(),proof))throw conflict();
        var second=checks.prepare(trial.game,trial.player,"QUEST",trial.instance,trial.quest,trial.instance,
                "QUEST_SOCIAL_CHECK",trial.trigger,attribute,trial.difficulty,0,proof);
        dice.begin(second);
        return Map.of("reviewStatus",REVIEW,"selectorCheckId",first.getId(),"attributeType",attribute,
                "playerQuestId",trial.instance,"checkId",second.getId());
    }

    private static String attribute(PendingGameCheck first){
        Integer value=first.getEffectiveDice();
        if(value==null || value<1 || value>DICE.size())throw conflict();
        return DICE.get(value-1);
    }

    private static BusinessException conflict(){return new BusinessException(ErrorCode.CHECK_STATE_CONFLICT,"判定任务与权威快照不一致");}

    // 不再按扣费后的余额检查满社交；校验冻结费用、实例、业务、当前地点和此前合法记录。
    public boolean valid(PendingGameCheck check){
        if(check==null || check.getBusinessSourceId()==null || !EngineServerDice.enabled(check)
                || EngineServerDice.damage(check)!=null)return false;
        var trial=find(check.getGameId(),check.getPlayerId(),check.getBusinessSourceId());
        if(trial==null)return false;
        try{return bound(trial,check);}
        catch(BusinessException invalid){return false;}
    }

    private boolean bound(TrialState t,PendingGameCheck c){
        var proof=object(c.getPreparationJson());
        if(!Objects.equals(c.getBusinessSourceId(),t.instance) || !Objects.equals(c.getQuestPointCellId(),t.cell)
                || !Objects.equals(c.getPersonalTurnNo(),n(store.clock(t.game,t.player),"personal_turn_no"))
                || n(proof,"sourceId")!=t.instance || !t.code.equals(s(proof,"questCode")) || n(proof,"cellId")!=t.cell
                || !Objects.equals(c.getBusinessType(),s(proof,"businessType")) || c.getSocialCost()==null
                || n(proof,"socialCost")!=c.getSocialCost() || s(proof,"operationId")==null)return false;
        t.location();
        if(SELECT_BUSINESS.equals(c.getBusinessType())){
            return RANDOM.equals(t.code) && SELECT.equals(c.getActionType()) && SELECT_BUSINESS.equals(c.getTriggerType())
                    && "V2_TRIAL_ATTRIBUTE".equals(c.getSourceType()) && "DIRECTION".equals(c.getAttributeType())
                    && c.getQuestId()==null && c.getPlayerQuestId()==null && c.getAttributeValue()==null
                    && c.getDifficulty()==null && c.getModifier()==null && n(proof,"questId")==t.quest
                    && n(proof,"playerQuestId")==t.instance && DICE.equals(proof.get("attributeByDice"))
                    && c.getSocialCost()==n(t.config,"required_social_cost");
        }
        if(!"QUEST".equals(c.getBusinessType()) || !"V2_QUEST".equals(c.getSourceType())
                || !Objects.equals(c.getQuestId(),t.quest) || !Objects.equals(c.getPlayerQuestId(),t.instance)
                || !t.trigger.equals(c.getTriggerType()) || !("QUEST_"+t.trigger).equals(c.getActionType())
                || c.getAttributeType()==null || c.getAttributeValue()==null || c.getModifier()==null || c.getDifficulty()==null
                || n(proof,"baseDifficulty")!=t.difficulty || c.getDifficulty()!=t.difficulty-n(proof,"difficultyReduction")
                +n(proof,"cloudDifficultyModifier")+n(proof,"reviewDifficultyModifier"))return false;
        if(RANDOM.equals(t.code)){
            if(c.getSocialCost()!=0 || n(proof,"selectorCheckId")<=0 || n(proof,"playerQuestId")!=t.instance
                    || n(proof,"questId")!=t.quest)return false;
            var first=pending.selectById(n(proof,"selectorCheckId"));
            return completed(first,t.game,t.player) && SELECT_BUSINESS.equals(first.getBusinessType())
                    && Objects.equals(first.getTurnSeq(),c.getTurnSeq()) && bound(t,first)
                    && first.getSettlementOperationId().equals(s(proof,"operationId"))
                    && n(proof,"selectorDice")==first.getEffectiveDice() && attribute(first).equals(c.getAttributeType());
        }
        t.validate(c.getAttributeType());
        if("FULL_SOCIAL_CHECK".equals(t.trigger))return t.continuing()?c.getSocialCost()==0:c.getSocialCost()>0;
        return c.getSocialCost()==n(t.config,"required_social_cost");
    }

    private static boolean completed(PendingGameCheck c,long game,long player){
        return c!=null && Objects.equals(c.getGameId(),game) && Objects.equals(c.getPlayerId(),player)
                && "COMPLETED".equals(c.getStatus()) && c.getSettlementOperationId()!=null
                && EngineServerDice.enabled(c) && EngineServerDice.damage(c)==null
                && "COMPLETED".equals(s(EngineServerDice.state(c),"phase")) && c.getSubmittedDice()!=null
                && n(EngineServerDice.current(c),"rawDice")==c.getSubmittedDice()
                && Objects.equals(c.getEffectiveDice(),EngineServerDice.effective(c,c.getSubmittedDice()));
    }

    private static boolean completedHere(PendingGameCheck c,long game,long player){
        var scope=GameOperationEventScope.current();
        return scope!=null && completed(c,game,player) && scope.matches(game,c.getSettlementOperationId());
    }

    private boolean claim(TrialState trial,String key,Map<String,Object> proof){
        long turn=n(store.clock(trial.game,trial.player),"personal_turn_no");
        if(store.optional("SELECT id FROM game_phase_execution WHERE game_id=? AND player_id=? AND phase='EVENT' AND effect_code=?",
                trial.game,trial.player,key)!=null)return false;
        store.insert("""
                INSERT INTO game_phase_execution(game_id,player_id,personal_turn_no,phase,effect_code,priority,status,result_json)
                VALUES(?,?,?,'EVENT',?,0,'DONE',?)
                """,trial.game,trial.player,turn,key,json(proof));
        return true;
    }

    @Override public void fact(long game,long player,String event,Map<String,Object> metadata){
        if("CHECK_RESOLVED".equals(event) && "V2_QUEST".equals(s(metadata,"source")) && n(metadata,"playerQuestId")>0)
            resolve(game,player,metadata);
        if("QUEST_COMPLETED".equals(event) && FASHION.equals(s(metadata,"questCode")) && "SUCCESS".equals(s(metadata,"resultType"))
                && !Boolean.TRUE.equals(metadata.get("rewardSuppressed")))fashion(game,player,metadata);
    }

    private void resolve(long game,long player,Map<String,Object> data){
        var t=find(game,player,n(data,"playerQuestId"));
        if(t==null || n(data,"checkId")<=0)return;
        long id=n(data,"checkId");
        if(t.attempts.stream().anyMatch(a->n(a,"checkId")==id))return;
        var c=pending.selectById(id);
        if(!completedHere(c,game,player) || !Objects.equals(c.getPlayerQuestId(),t.instance))return;
        if(!bound(t,c) || c.getFinalValue()==null || c.getSuccess()==null
                || !Objects.equals(s(data,"attributeType"),c.getAttributeType())
                || n(data,"finalValue")!=c.getFinalValue() || n(data,"effectiveDice")!=c.getEffectiveDice()
                || n(data,"authorizationRound")!=c.getAuthorizationRound())throw conflict();
        int total=c.getFinalValue();
        boolean success=EXACT.equals(t.code)?total==6:c.getSuccess();
        var details=new LinkedHashMap<String,Object>();
        details.put("reviewStatus",REVIEW);
        details.put("playerQuestId",t.instance);
        details.put("questId",t.quest);
        details.put("questCode",t.code);
        details.put("checkId",id);
        details.put("attributeType",c.getAttributeType());
        details.put("cellId",t.cell);
        details.put("success",success);
        details.put("finalValue",total);
        if(t.home!=null)details.put("homeTag",t.home);
        if(RANDOM.equals(t.code))details.put("selectorCheckId",n(object(c.getPreparationJson()),"selectorCheckId"));
        t.rewards(details,success,total);
        if(!claim(t,t.prefix()+id,details))return;
        if(!success && PENALTIES.contains(t.code)){
            int skip=Math.toIntExact(n(t.config,"failure_skip_turns"));
            if(skip!=1)throw conflict();
            store.changed("UPDATE game_player_runtime SET skip_turns=skip_turns+? WHERE game_id=? AND player_id=?",skip,game,player);
            facts.event(game,player,"TRIAL_SKIP_SCHEDULED","PLAYER_QUEST",t.instance,"QUEST",t.quest,
                    "SUCCESS","SKIP_TURNS",skip,details);
        }
        int units=SUM.equals(t.code)?total:(success || t.series() || MARGIN.equals(t.code)?1:0);
        if(units>0)support.advance(game,player,t.instance,units,details);
    }

    private void fashion(long game,long player,Map<String,Object> data){
        var row=store.optional("""
                SELECT p.*,c.logical_code AS quest_code,r.settlement_json FROM player_quest p
                JOIN game_quest_runtime r ON r.game_id=p.game_id AND r.player_quest_id=p.id
                JOIN game_copy_quest c ON c.game_id=p.game_id AND c.source_id=p.quest_id AND c.admitted=1
                WHERE p.game_id=? AND p.player_id=? AND p.id=? AND p.quest_id=? AND p.status='COMPLETED'
                """,game,player,n(data,"playerQuestId"),n(data,"questId"));
        if(row==null || !FASHION.equals(s(row,"quest_code")))return;
        var frozen=object(row.get("settlement_json"));
        if(Boolean.TRUE.equals(frozen.get("rewardSuppressed")))return;
        var evidence=object(frozen.get("packEvidence"));
        var trial=new TrialState(store,game,player,row);
        if(evidence==null || n(evidence,"playerQuestId")!=trial.instance || n(evidence,"questId")!=trial.quest
                || !FASHION.equals(s(evidence,"questCode")))throw conflict();
        long checkId=n(evidence,"checkId");
        var last=trial.attempts.stream().filter(r->n(r,"checkId")==checkId && Boolean.TRUE.equals(r.get("success")))
                .findFirst().orElseThrow(TrialQuests::conflict);
        if(!claim(trial,"TRIAL_FASHION:"+trial.instance,last))return;
        items.placeQuestFashion(game,player,trial.instance,checkId);
    }
}
