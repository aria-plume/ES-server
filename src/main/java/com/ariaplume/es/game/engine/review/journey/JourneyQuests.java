package com.ariaplume.es.game.engine.review.journey;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.EngineFacts;
import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.action.EngineOpponentTargets;
import com.ariaplume.es.game.engine.action.PartnerRosterService;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.quest.EngineQuests;
import com.ariaplume.es.game.engine.resource.EngineItemState;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.review.ReviewModule;
import com.ariaplume.es.game.engine.review.expansion.QuestPackSupport;
import com.ariaplume.es.game.engine.review.partnerquests.PartnerQuestReviewService;
import com.ariaplume.es.history.service.GameOperationEventScope;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import java.util.*;

import static com.ariaplume.es.game.engine.EngineStore.*;

// 未审核：只消费原位移和回合事实，任务进度、达标冻结、弃牌仍归原任务引擎。
@Service
public class JourneyQuests implements ReviewModule {
    private static final String REVIEW="UNREVIEWED_LOCAL";
    private static final String STATE="QUEST_JOURNEY";
    private static final String MUSIC="OFFICIAL_QUEST_002", RACE="OFFICIAL_QUEST_030", PHOTO="OFFICIAL_QUEST_064";
    private record Site(String tag,int delta,boolean fullTurn){}
    private static final Map<String,Site> SITES=Map.of(
            "OFFICIAL_QUEST_053",new Site("TREE_OF_HARMONY",-3,true),
            "OFFICIAL_QUEST_054",new Site("ROYAL_CITY",-2,false),
            "OFFICIAL_QUEST_055",new Site("GRIFFONSTONE",-4,false),
            "OFFICIAL_QUEST_056",new Site("YAKYAKISTAN",-4,false),
            "OFFICIAL_QUEST_057",new Site("HIPPOGRIFF_KINGDOM",-4,false),
            "OFFICIAL_QUEST_058",new Site("DRAGON_LANDS",-4,false),
            "OFFICIAL_QUEST_060",new Site("EQUALITY_TOWN",-3,true));
    private static final String INSTANCES="""
            SELECT p.id,p.quest_id,p.status,p.progress,c.logical_code AS quest_code,r.accepted_personal_turn,
                   e.payload_json,e.status AS journey_status
              FROM player_quest p JOIN game_copy_quest c ON c.game_id=p.game_id AND c.source_id=p.quest_id AND c.admitted=1
              JOIN game_quest_runtime r ON r.game_id=p.game_id AND r.player_quest_id=p.id
              LEFT JOIN game_runtime_effect e ON e.game_id=p.game_id AND e.player_id=p.player_id
                   AND e.source_code='QUEST_JOURNEY' AND e.source_key=CONCAT('QUEST_JOURNEY:',p.id)
             WHERE p.game_id=? AND p.player_id=?
            """;
    private static final String HELD="""
             AND p.status IN ('IN_PROGRESS','READY_TO_SUBMIT','READY_TO_SETTLE')
             AND EXISTS (SELECT 1 FROM game_quest_deck d WHERE d.game_id=p.game_id AND d.quest_id=p.quest_id
                 AND d.player_quest_id=p.id AND d.owner_player_id=p.player_id AND d.status='HELD')
             ORDER BY p.id
            """;
    private final EngineStore store;
    private final EngineItemState items;
    private final EngineAttributes attributes;
    private final QuestPackSupport pack;
    private final EngineQuests quests;
    private final EngineFacts facts;
    private final PartnerQuestReviewService partnerQuests;
    private final PartnerRosterService roster;
    private final EngineOpponentTargets targets;

    public JourneyQuests(EngineStore store,@Lazy EngineItemState items,@Lazy EngineAttributes attributes,
                         @Lazy QuestPackSupport pack,@Lazy EngineQuests quests,@Lazy EngineFacts facts,
                         @Lazy PartnerRosterService roster,@Lazy EngineOpponentTargets targets,@Lazy PartnerQuestReviewService partnerQuests){
        this.partnerQuests=partnerQuests;
        this.store=store;this.items=items;this.attributes=attributes;this.pack=pack;
        this.quests=quests;this.facts=facts;this.roster=roster;this.targets=targets;
    }

    @Override public String key(){return "journey";}

    private boolean supported(String code){
        return code!=null && (MUSIC.equals(code) || RACE.equals(code) || PHOTO.equals(code) || SITES.containsKey(code));
    }
    private List<Map<String,Object>> held(long game,long player){
        return store.rows(INSTANCES+HELD,game,player).stream().filter(q->supported(s(q,"quest_code"))).toList();
    }
    private Map<String,Object> state(Map<String,Object> quest){
        if(quest.get("payload_json")==null)throw broken();
        var data=object(quest.get("payload_json"));
        if(n(data,"playerQuestId")!=n(quest,"id") || !Objects.equals(s(quest,"quest_code"),s(data,"questCode")))throw broken();
        return data;
    }
    private BusinessException broken(){
        return new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"未审核行旅任务缺少本实例的有效依据");
    }
    private void save(long game,long player,Map<String,Object> state){
        items.save(game,player,STATE,Long.toString(n(state,"playerQuestId")),state,null);
    }
    private void archive(long game,long player,Map<String,Object> state){
        store.changed("UPDATE game_runtime_effect SET status='RESOLVED',payload_json=? WHERE game_id=? AND player_id=? "+
                "AND source_code=? AND source_key=? AND status='ACTIVE'",json(state),game,player,STATE,STATE+":"+n(state,"playerQuestId"));
    }

    @Override public void fact(long game,long player,String event,Map<String,Object> meta){
        if(!"SUCCESS".equals(s(meta,"resultType")))return;
        switch(event){
            case "QUEST_ACCEPTED" -> accepted(game,player,meta);
            case "QUEST_COMPLETED" -> completed(game,player,meta);
            case "QUEST_ABANDONED","QUEST_TERMINATED" -> release(game,player);
            case "QUEST_TRANSFERRED" -> release(game,n(meta,"fromPlayerId"));
            case "ARRIVE_CELL","TURN_ENTERED","TURN_COMPLETED" -> {
                var quests=held(game,player).stream().filter(q->"IN_PROGRESS".equals(s(q,"status"))).toList();
                if(quests.isEmpty())return;
                boolean move="ARRIVE_CELL".equals(event);
                long proof=n(meta,move?"positionExecutionId":"phaseExecutionId");
                if(proof<=0 || !validFact(game,player,event,proof,meta))return;
                for(var q:quests){
                    var data=state(q);
                    if(proof<=n(data,"lastExecutionId") || Boolean.TRUE.equals(data.get("achieved")))continue;
                    data.put("lastExecutionId",proof);
                    if(move)arrived(game,player,q,data,meta);
                    else boundary(game,player,q,data,meta,"TURN_ENTERED".equals(event));
                }
            }
        }
    }
    // 旧实例只停用追踪，不删除历史；实卡再次被领取时使用全新的 playerQuestId。
    private void release(long game,long player){
        store.jdbc().update("""
                UPDATE game_runtime_effect SET status='REMOVED'
                 WHERE game_id=? AND player_id=? AND source_code='QUEST_JOURNEY' AND status='ACTIVE'
                   AND source_key IN (SELECT CONCAT('QUEST_JOURNEY:',id) FROM player_quest
                                      WHERE game_id=? AND player_id=? AND status IN ('FAILED','TRANSFERRED'))
                """,game,player,game,player);
    }
    private void accepted(long game,long player,Map<String,Object> meta){
        String code=s(meta,"questCode");
        if(!supported(code))return;
        for(var q:held(game,player)){
            if(!code.equals(s(q,"quest_code")) || !"IN_PROGRESS".equals(s(q,"status")) || q.get("payload_json")!=null
                    || n(q,"accepted_personal_turn")!=n(meta,"personalTurnNo")
                    || meta.containsKey("playerQuestId") && n(meta,"playerQuestId")!=n(q,"id"))continue;
            var data=new LinkedHashMap<String,Object>();
            data.put("reviewStatus",REVIEW);
            data.put("playerQuestId",n(q,"id"));data.put("questCode",code);
            data.put("acceptedTurn",n(q,"accepted_personal_turn"));
            data.put("lastExecutionId",n(store.one("SELECT COALESCE(MAX(id),0) AS watermark FROM game_phase_execution WHERE game_id=? AND player_id=?",game,player),"watermark"));
            if(MUSIC.equals(code) && region(game,n(meta,"cellId"))=='A')data.put("originCellId",n(meta,"cellId"));
            if(RACE.equals(code))data.put("deadlineTurn",n(q,"accepted_personal_turn")+2);
            save(game,player,data);
        }
    }
    // fact 在原事务同步触发，事件表稍后才落库。只认本次操作下已落库的唯一位置/阶段执行号。
    private boolean validFact(long game,long player,String event,long id,Map<String,Object> meta){
        var scope=GameOperationEventScope.current();
        if(scope==null)return false;
        long turn=n(meta,"personalTurnNo");
        var execution=store.optional("SELECT phase,effect_code,result_json FROM game_phase_execution WHERE game_id=? AND player_id=? "+
                "AND personal_turn_no=? AND id=? AND status='DONE'",game,player,turn,id);
        if(execution==null || turn!=n(store.clock(game,player),"personal_turn_no"))return false;
        var proof=object(execution.get("result_json"));
        if(!scope.matches(game,s(proof,"operationId")) || n(meta,"cellId")!=n(store.player(game,player),"current_cell_id"))return false;
        if("ARRIVE_CELL".equals(event)){
            return "EVENT".equals(s(execution,"phase")) && s(execution,"effect_code").startsWith("POSITION:")
                    && n(meta,"fromCellId")!=n(meta,"targetCellId") && n(meta,"targetCellId")==n(meta,"cellId")
                    && n(meta,"fromCellId")==n(proof,"fromCellId") && n(meta,"targetCellId")==n(proof,"targetCellId")
                    && Objects.equals(s(meta,"source"),s(proof,"source"));
        }
        var engine=store.state(game);
        boolean entry="TURN_ENTERED".equals(event);
        String phase=entry?"BEFORE_START":"END";
        return n(engine,"current_player_id")==player && phase.equals(s(engine,"phase")) && phase.equals(s(execution,"phase"))
                && (entry?"TURN_ENTRY":"TURN_COMPLETION").equals(s(execution,"effect_code"))
                && n(proof,"cellId")==n(meta,"cellId") && "TURN_LIFECYCLE".equals(s(meta,"source"));
    }

    private void arrived(long game,long player,Map<String,Object> q,Map<String,Object> data,Map<String,Object> meta){
        String code=s(q,"quest_code");
        long cell=n(meta,"targetCellId"),from=n(meta,"fromCellId");
        switch(code){
            case MUSIC -> {
                char origin=region(game,from),destination=region(game,cell);
                if(destination=='A')data.put("originCellId",cell);
                else if(origin=='A')data.put("originCellId",from);
                if(n(data,"originCellId")>0 && destination=='B' && origin!='B'){
                    var instrument=instrument(game,player);
                    if(instrument!=null){
                        finish(game,player,data,Map.of("originCellId",n(data,"originCellId"),"targetCellId",cell,
                                "playerItemId",n(instrument,"id"),"itemCategory","乐器"));
                        return;
                    }
                    data.remove("originCellId");
                }
                save(game,player,data);
            }
            case RACE -> step(game,player,q,data,meta);
            case PHOTO -> {
                var subject=photoTarget(game,player,cell);
                if(subject!=null)finish(game,player,data,subject);
            }
            default -> {
                Site site=SITES.get(code);
                if(site.fullTurn()){
                    // 一旦有真实离格，同回合再回来也不能恢复这次完整停留。
                    if(Boolean.TRUE.equals(data.get("eligible"))){
                        data.put("eligible",false);
                        save(game,player,data);
                    }
                }else if(tag(store.config(game,ResourceKind.CELL,cell),site.tag())){
                    finish(game,player,data,Map.of("targetCellId",cell));
                }
            }
        }
    }
    private char region(long game,long cell){
        String code=s(store.config(game,ResourceKind.CELL,cell),"cell_code");
        return code!=null && code.length()>1 && code.substring(1).chars().allMatch(Character::isDigit)
                ?Character.toUpperCase(code.charAt(0)):'?';
    }
    private Map<String,Object> instrument(long game,long player){
        return store.rows("SELECT i.* FROM player_item i JOIN game_item_card c ON c.game_id=i.game_id AND c.id=i.item_card_id "+
                "AND c.item_id=i.item_id AND c.owner_player_id=i.player_id AND c.player_item_id=i.id AND c.card_status=i.location "+
                "WHERE i.game_id=? AND i.player_id=? "+
                "AND i.location IN ('HAND','EQUIPPED') ORDER BY i.id",game,player).stream()
                .filter(i->"乐器".equals(items.category(game,player,i))).findFirst().orElse(null);
    }
    private void step(long game,long player,Map<String,Object> q,Map<String,Object> data,Map<String,Object> meta){
        long turn=n(meta,"personalTurnNo");
        if(turn<=n(data,"acceptedTurn") || turn>n(data,"deadlineTurn")
                || !Set.of("MOVE","FOREST_MOVE").contains(s(meta,"source")))return;
        var engine=store.state(game);
        if(n(engine,"current_player_id")!=player || !"MIDDLE".equals(s(engine,"phase")))return;
        int mind=attributes.calculate(game,player).lowestMind(),target=mind<2?8:12;
        long steps=Math.max(n(data,"steps"),n(q,"progress"))+1;
        data.put("steps",steps);data.put("targetSteps",target);
        var details=new LinkedHashMap<String,Object>();
        details.put("positionExecutionId",n(meta,"positionExecutionId"));
        details.put("targetSteps",target);details.put("lowestMind",mind);
        if(steps>=target){
            if(target==8)details.put("forceComplete",true);
            data.put("achieved",true);
        }
        save(game,player,data);
        pack.advance(game,player,n(q,"id"),1,details);
    }
    private void boundary(long game,long player,Map<String,Object> q,Map<String,Object> data,Map<String,Object> meta,boolean entry){
        long turn=n(meta,"personalTurnNo"),cell=n(meta,"cellId");
        if(turn<=n(data,"acceptedTurn"))return;
        String code=s(q,"quest_code");
        if(RACE.equals(code) && !entry && turn>=n(data,"deadlineTurn")){
            data.put("outcome","TIME_LIMIT_EXPIRED");
            archive(game,player,data);
            quests.terminate(game,player,n(q,"quest_id"),false,"TIME_LIMIT_EXPIRED");
            return;
        }
        Site site=SITES.get(code);
        if(site==null || !site.fullTurn())return;
        if(entry){
            data.put("entryTurn",turn);data.put("entryCellId",cell);
            data.put("eligible",tag(store.config(game,ResourceKind.CELL,cell),site.tag()));
            save(game,player,data);
        }else if(n(data,"entryTurn")==turn && n(data,"entryCellId")==cell && Boolean.TRUE.equals(data.get("eligible"))){
            finish(game,player,data,Map.of("targetCellId",cell,"fullPersonalTurn",turn));
        }
    }
    private void finish(long game,long player,Map<String,Object> data,Map<String,Object> evidence){
        data.put("achieved",true);data.putAll(evidence);
        save(game,player,data);
        var details=new LinkedHashMap<>(evidence);
        details.put("journeyExecutionId",n(data,"lastExecutionId"));
        pack.advance(game,player,n(data,"playerQuestId"),1,details);
    }

    // 最高分包含本人；实际合照只能选同格的另一位。平局按回合顺序、局内玩家号稳定选择。
    private Map<String,Object> photoTarget(long game,long player,long cell){
        var players=store.rows("SELECT id,current_cell_id FROM game_player WHERE game_id=? ORDER BY turn_order,id",game);
        if(players.stream().noneMatch(p->n(p,"id")!=player && n(p,"current_cell_id")==cell))return null;
        int highest=Integer.MIN_VALUE;
        long target=0;
        for(var candidate:players){
            long id=n(candidate,"id");
            int score=roster.equivalentPrestige(game,id);
            if(score>highest){highest=score;target=0;}
            if(score==highest && target==0 && id!=player && n(candidate,"current_cell_id")==cell)target=id;
        }
        return target==0?null:Map.of("targetCellId",cell,"targetPlayerId",target,"equivalentPrestige",highest,"basePrestige",0);
    }

    private void completed(long game,long player,Map<String,Object> meta){
        String code=s(meta,"questCode");
        if(!supported(code))return;
        long instance=n(meta,"playerQuestId");
        var q=store.optional(INSTANCES+" AND p.id=? AND p.quest_id=? AND c.logical_code=? AND p.status='COMPLETED'",
                game,player,instance,n(meta,"questId"),code);
        if(q==null || !"ACTIVE".equals(s(q,"journey_status")))return;
        var data=state(q);
        if(!Boolean.TRUE.equals(data.get("achieved")))throw broken();
        var frozen=quests.submissionSnapshot(game,player,q);
        if(n(frozen,"playerQuestId")!=instance || !code.equals(s(frozen,"questCode")))throw broken();
        var evidence=object(frozen.get("packEvidence"));
        if(evidence==null || n(evidence,"playerQuestId")!=instance || !code.equals(s(evidence,"questCode"))
                || n(evidence,RACE.equals(code)?"positionExecutionId":"journeyExecutionId")!=n(data,"lastExecutionId")
                || n(evidence,"targetPlayerId")!=n(data,"targetPlayerId") || n(evidence,"targetCellId")!=n(data,"targetCellId"))throw broken();
        boolean suppressed=Boolean.TRUE.equals(meta.get("rewardSuppressed")) || Boolean.TRUE.equals(frozen.get("rewardSuppressed"));
        data.put("outcome",suppressed?"REWARD_SUPPRESSED":"COMPLETED");
        if(PHOTO.equals(code)){
            data.put("prestigeTransferred",0);
            if(!suppressed){
                transfer(game,player,data);
                return;
            }
        }
        if(!suppressed && SITES.containsKey(code)){
            var site=SITES.get(code);
            long target=n(data,"targetCellId");
            var cell=store.config(game,ResourceKind.CELL,target);
            if(!tag(cell,site.tag()))throw broken();
            int previous=investigationDelta(game,player,target);
            data.put("investigationDelta",site.delta());
            archive(game,player,data);
            facts.investigationDiscount(game,player,instance,code,cell,previous,site.delta());
            return;
        }
        archive(game,player,data);
    }

    private void transfer(long game,long player,Map<String,Object> data){
        long target=n(data,"targetPlayerId");
        if(target<=0 || target==player)throw broken();
        var owner=store.one("SELECT prestige FROM game_player WHERE game_id=? AND id=? FOR UPDATE",game,target);
        String reason=targets.reason(game,player,target);
        if(reason==null && n(owner,"prestige")<=0)reason="NO_PRESTIGE";
        if(reason!=null){
            data.put("outcome",reason);
            data.put("reasonText","NO_PRESTIGE".equals(reason)?"合照对象没有可转移的声望":"合照对象受保护，未转移声望");
            archive(game,player,data);
            return;
        }
        // 先标记本实例已处理，再发资源事实；任一步失败随原提交一起回滚。
        data.put("prestigeTransferred",1);
        archive(game,player,data);
        var proof=Map.<String,Object>of("playerQuestId",n(data,"playerQuestId"),"questCode",PHOTO,
                "fromPlayerId",target,"toPlayerId",player,"reviewStatus",REVIEW);
        facts.resource(game,target,"PRESTIGE",-1,"QUEST_JOURNEY_PHOTO",proof);
        facts.resource(game,player,"PRESTIGE",1,"QUEST_JOURNEY_PHOTO",proof);
    }

    private List<Map<String,Object>> archived(long game,long player){
        return store.rows(INSTANCES+" AND e.status='RESOLVED' AND p.status IN ('COMPLETED','FAILED') ORDER BY e.id",
                game,player).stream().map(this::state).toList();
    }
    public int investigationDelta(long game,long player,long cellId){
        int delta=0;
        for(var row:archived(game,player)){
            if(n(row,"targetCellId")!=cellId || !row.containsKey("investigationDelta"))continue;
            delta=Math.min(delta,Math.toIntExact(n(row,"investigationDelta")));
        }
        return delta;
    }

    @Override public Map<String,Object> view(long game,long player){
        var out=new LinkedHashMap<String,Object>();
        out.put("reviewStatus",REVIEW);
        var current=new ArrayList<Map<String,Object>>();
        for(var q:held(game,player)){
            var row=new LinkedHashMap<>(state(q));
            row.put("status",s(q,"status"));
            String code=s(q,"quest_code");
            if(MUSIC.equals(code))row.put("hasInstrument",instrument(game,player)!=null);
            if(RACE.equals(code)){
                long turn=n(store.clock(game,player),"personal_turn_no");
                row.put("steps",n(row,"steps"));
                if(!Boolean.TRUE.equals(row.get("achieved")))row.put("targetSteps",attributes.calculate(game,player).lowestMind()<2?8:12);
                row.put("currentTurn",turn);
                var engine=store.state(game);
                row.put("counting",turn>n(row,"acceptedTurn") && turn<=n(row,"deadlineTurn") && "IN_PROGRESS".equals(s(q,"status"))
                        && n(engine,"current_player_id")==player && "MIDDLE".equals(s(engine,"phase")));
            }
            if(SITES.containsKey(code)){
                var site=SITES.get(code);
                row.put("requiredCellTag",site.tag());row.put("fullTurnRequired",site.fullTurn());
            }
            current.add(row);
        }
        out.put("quests",current);
        var discounts=new LinkedHashMap<Long,Integer>();
        for(var row:archived(game,player)){
            if(row.containsKey("investigationDelta"))discounts.merge(n(row,"targetCellId"),Math.toIntExact(n(row,"investigationDelta")),Math::min);
            if(PHOTO.equals(s(row,"questCode")))out.put("lastPhoto",row);
            if(RACE.equals(s(row,"questCode")))out.put("lastRace",row);
        }
        // 仅合并展示，判定仍分别读取行旅和旧城堡，不在行旅计算中重复计入 059。
        partnerQuests.castleDiscounts(game,player).forEach((cell,value)->discounts.merge(cell,value,Math::min));
        out.put("investigationDeltas",discounts);
        return out;
    }
}
