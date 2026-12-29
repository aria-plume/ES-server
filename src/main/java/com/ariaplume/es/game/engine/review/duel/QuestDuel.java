package com.ariaplume.es.game.engine.review.duel;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.EngineFacts;
import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.action.EngineOpponentTargets;
import com.ariaplume.es.game.engine.check.EngineChecks;
import com.ariaplume.es.game.engine.check.EngineServerDice;
import com.ariaplume.es.game.engine.check.EngineSocialCosts;
import com.ariaplume.es.game.engine.pending.*;
import com.ariaplume.es.game.engine.quest.EngineQuests;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.review.ReviewModule;
import com.ariaplume.es.game.engine.review.expansion.QuestPackSupport;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.quest.event.QuestRewardItemEventService;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

import static com.ariaplume.es.game.engine.EngineStore.*;

// 未审核：对决双方各自持有原判定，任务实例只属于发起者。
@Service
public class QuestDuel implements ReviewModule, com.ariaplume.es.game.engine.check.CoordinatedCheck {
    private static final String STATUS="UNREVIEWED_LOCAL";
    private static final String ACTION="QUEST_DUEL", SOURCE="QUEST_DUEL_ATTRIBUTE", QUEST="OFFICIAL_QUEST_062";
    private static final String CHOICE="WAITING_ATTRIBUTE", ROLL="CHECKING";
    private static final List<String> ATTRIBUTES=List.of("STRENGTH","SPEED","SOCIAL","MAGIC","CHARM","MIND");
    private static final String DEFAULT_ATTRIBUTE="MAGIC";
    private final EngineStore store;
    private final EngineFacts facts;
    private final EngineQuests quests;
    private final QuestPackSupport pack;
    private final EngineOpponentTargets targets;
    private final PendingQueue queue;
    private final EngineChecks checks;
    private final EngineServerDice dice;
    private final PendingGameCheckMapper pending;
    private final QuestRewardItemEventService events;

    public QuestDuel(EngineStore store,@Lazy EngineFacts facts,@Lazy EngineQuests quests,@Lazy QuestPackSupport pack,
                     @Lazy EngineOpponentTargets targets,@Lazy PendingQueue queue,@Lazy EngineChecks checks,
                     @Lazy EngineServerDice dice,PendingGameCheckMapper pending,@Lazy QuestRewardItemEventService events) {
        this.store=store; this.facts=facts; this.quests=quests; this.pack=pack; this.targets=targets;
        this.queue=queue; this.checks=checks; this.dice=dice; this.pending=pending; this.events=events;
    }
    @Override public String key(){return "questDuel";}
    @Override public Set<String> actions(){return Set.of(ACTION);}

    private static BusinessException denied(String text){return new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,text);}
    private static BusinessException invalid(){return new BusinessException(ErrorCode.PARAM_INVALID,"请仅提交本次对决允许的选择");}
    private static BusinessException conflict(){return new BusinessException(ErrorCode.CHECK_STATE_CONFLICT,"魔法对决绑定已失效");}

    private Map<String,Object> held(long game,long player) {
        return store.optional("SELECT p.id,p.quest_id,c.id AS card_id FROM player_quest p "
                +"JOIN game_copy_quest q ON q.game_id=p.game_id AND q.source_id=p.quest_id AND q.admitted=1 "
                +"JOIN game_quest_deck c ON c.game_id=p.game_id AND c.quest_id=p.quest_id AND c.player_quest_id=p.id "
                +"AND c.owner_player_id=p.player_id AND c.status='HELD' "
                +"WHERE p.game_id=? AND p.player_id=? AND p.status='IN_PROGRESS' AND q.logical_code=?",game,player,QUEST);
    }

    private Map<String,Object> active(long game) {
        var row=store.optional("SELECT payload_json FROM game_runtime_effect WHERE game_id=? AND source_code=? AND status='ACTIVE'",game,ACTION);
        return row==null?Map.of():object(row.get("payload_json"));
    }

    private void save(long game,Map<String,Object> d,boolean terminal) {
        store.changed("UPDATE game_runtime_effect SET payload_json=?,status=? WHERE game_id=? AND player_id=? "
                        +"AND source_code=? AND source_key=? AND status='ACTIVE'",json(d),terminal?"CONSUMED":"ACTIVE",
                game,n(d,"attackerId"),ACTION,ACTION+":"+n(d,"questInstanceId"));
    }

    private record Entry(Map<String,Object> quest,int cost,List<Map<String,Object>> options,String reason) {}
    private Entry availability(long game,long player) {
        var q=held(game,player);
        if(q==null)return new Entry(null,0,List.of(),"没有进行中的魔法对决实卡");
        var p=store.player(game,player);
        var state=store.state(game);
        var session=store.one("SELECT status,current_turn_user_id FROM game_session WHERE id=?",game);
        String block=null;
        if(!"RUNNING".equals(s(session,"status")) || !"MIDDLE".equals(s(state,"phase")) || s(state,"paused_reason")!=null
                || n(state,"current_player_id")!=player || n(session,"current_turn_user_id")!=n(p,"user_id"))block="当前不是本人可行动阶段";
        else if(queue.head(game)!=null || !active(game).isEmpty() || hasPending(game))block="请先完成当前待办或判定";
        int cost=0;
        if(block==null) {
            try {
                cost=EngineSocialCosts.fullCheckCost(store,game,player);
                if(cost<=0)block="需要可实际支付的满社交点";
            } catch(BusinessException e) {
                if(e.getErrorCode()!=ErrorCode.RESOURCE_NOT_ENOUGH)throw e;
                block=e.getMessage();
            }
        }
        var options=new ArrayList<Map<String,Object>>();
        for(var other:store.rows("SELECT id,current_cell_id FROM game_player WHERE game_id=? AND id<>? ORDER BY turn_order,id",game,player)) {
            long id=n(other,"id");
            String why=n(other,"current_cell_id")!=n(p,"current_cell_id")?"NOT_SAME_CELL":targets.reason(game,player,id);
            var option=new LinkedHashMap<String,Object>();
            option.put("targetPlayerId",id);
            option.put("canExecute",why==null && block==null);
            option.put("unavailableReason",why==null?block:why);
            options.add(option);
        }
        if(block==null && options.stream().noneMatch(o->Boolean.TRUE.equals(o.get("canExecute"))))block="没有可对决的同格对手";
        return new Entry(q,cost,options,block);
    }

    private boolean hasPending(long game) {
        return store.optional("SELECT id FROM pending_game_check WHERE game_id=? AND status='WAITING_ROLL' LIMIT 1",game)!=null;
    }

    @Override public String reason(long game,long player,String action) {
        return ACTION.equals(action)?availability(game,player).reason():"不是魔法对决行动";
    }

    public String actionBlock(long game,long player,String action) {
        return block(player,action,queue.head(game));
    }
    @Override public ActionPolicy actionPolicy(long game,long player,Map<String,Object> head){
        return new ActionPolicy(a->reason(game,player,a),a->block(player,a,head));
    }
    private String block(long player,String action,Map<String,Object> head){
        if(!choiceHead(head))return null;
        return n(head,"player_id")==player && "RESOLVE_TURN_START_EFFECT".equals(action)?null:"等待防方选择对决属性";
    }

    @Override public Map<String,Object> execute(long game,long player,String action,Map<String,Object> payload) {
        if(!ACTION.equals(action) || !payload.keySet().equals(Set.of("questInstanceId","targetPlayerId","attributeType")))throw invalid();
        long instance=PendingParameters.positive(payload,"questInstanceId"), target=PendingParameters.positive(payload,"targetPlayerId");
        if(!(payload.get("attributeType") instanceof String attribute) || !ATTRIBUTES.contains(attribute))throw invalid();
        var entry=availability(game,player);
        if(entry.reason()!=null)throw denied(entry.reason());
        if(n(entry.quest(),"id")!=instance || target==player || entry.options().stream().noneMatch(o->
                n(o,"targetPlayerId")==target && Boolean.TRUE.equals(o.get("canExecute"))))throw denied("对决任务或目标已失效");
        var q=quests.held(game,player,instance);
        var config=store.admitted(game,ResourceKind.QUEST,n(q,"quest_id"));
        if(!QUEST.equals(s(config,"quest_code")) || !"PUBLIC".equals(s(config,"quest_pool_type"))
                || !ACTION.equals(s(config,"trigger_type")) || n(config,"require_full_social")!=1
                || !"IN_PROGRESS".equals(s(q,"status")))throw conflict();
        quests.validateLocation(game,player,q);
        var d=new LinkedHashMap<String,Object>();
        d.put("reviewStatus",STATUS); d.put("stage",CHOICE); d.put("questInstanceId",instance);
        d.put("questId",n(q,"quest_id")); d.put("questCardId",n(entry.quest(),"card_id"));
        d.put("attackerId",player); d.put("defenderId",target); d.put("attackerAttribute",attribute);
        d.put("cellId",n(store.player(game,player),"current_cell_id")); d.put("socialPaid",entry.cost());
        d.put("turnSeq",n(store.one("SELECT current_turn_seq FROM game_session WHERE id=?",game),"current_turn_seq"));
        String deadline=LocalDateTime.now().plusSeconds(120).withNano(0).toString();
        d.put("expiresAt",deadline);
        facts.resource(game,player,"SOCIAL",-entry.cost(),ACTION,Map.of("reviewStatus",STATUS,"questInstanceId",instance,"targetPlayerId",target));
        var candidates=new ArrayList<Map<String,Object>>();
        for(int i=0;i<ATTRIBUTES.size();i++)candidates.add(Map.of("cardId",(long)i+1,"attributeType",ATTRIBUTES.get(i),
                "candidateSource",SOURCE,"expiresAt",deadline,"reviewStatus",STATUS));
        long reward=queue.enqueue(game,target,"OPTIONAL",SOURCE,instance,candidates);
        d.put("rewardId",reward);
        store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) "
                +"VALUES(?,?,?,?,'STATE',0,?,?,'ACTIVE')",game,player,ACTION,ACTION+":"+instance,json(d),n(store.clock(game,player),"personal_turn_no"));
        facts.event(game,player,"QUEST_DUEL_STARTED","PLAYER_QUEST",instance,"PLAYER",target,"SUCCESS",null,null,
                Map.of("reviewStatus",STATUS,"questInstanceId",instance,"rewardId",reward,"defenderId",target,"socialPaid",entry.cost()));
        return Map.of("reviewStatus",STATUS,"message","魔法对决已发起，等待对手选择属性。");
    }

    private static boolean choiceHead(Map<String,Object> head) {
        return head!=null && "OPTIONAL".equals(s(head,"kind")) && SOURCE.equals(s(head,"source_type"));
    }
    public boolean attributeDue(Map<String,Object> head) {
        if(!choiceHead(head))return false;
        var choices=objects(head.get("candidates_json"));
        return !choices.isEmpty() && !LocalDateTime.parse(s(choices.get(0),"expiresAt")).isAfter(LocalDateTime.now());
    }

    public PendingHandling resolve(PendingRequest r) {
        long game=r.game();
        var head=queue.head(game);
        var d=active(game);
        if(!choiceHead(head) || n(head,"id")!=r.id() || n(head,"player_id")!=r.player()
                || n(head,"source_id")!=n(d,"questInstanceId") || n(d,"rewardId")!=r.id()
                || n(d,"defenderId")!=r.player() || !CHOICE.equals(s(d,"stage")) || !current(game,d) || hasPending(game))
            throw denied("对决属性不属于当前队首");
        var payload=r.payload();
        if(!Set.of("rewardId","cardId","abandon").containsAll(payload.keySet())
                || PendingParameters.positive(payload,"rewardId")!=r.id()
                || payload.containsKey("abandon") && !(payload.get("abandon") instanceof Boolean)
                || r.abandon() && payload.containsKey("cardId"))throw invalid();
        boolean timeout=attributeDue(head);
        String attribute=DEFAULT_ATTRIBUTE;
        if(!r.abandon()) {
            long selected=PendingParameters.positive(payload,"cardId");
            if(selected>ATTRIBUTES.size() || r.card()==null || n(r.card(),"cardId")!=selected
                    || !ATTRIBUTES.get((int)selected-1).equals(s(r.card(),"attributeType")))throw invalid();
            if(!timeout)attribute=ATTRIBUTES.get((int)selected-1);
        }
        boolean fallback=r.abandon() || timeout;
        d.put("defenderAttribute",attribute);
        d.put("defaulted",fallback);
        PendingContext.finish(game,r.id(),fallback?"ABANDONED":"CLAIMED",true,fallback?"DUEL_DEFAULT_MAGIC":null);
        // 两种属性均已锁定，撤下队首后才同时生成各自的服务端骰。
        PendingContext.afterClose(()->begin(game,d));
        return PendingContext.outcome(null);
    }

    private void begin(long game,Map<String,Object> d) {
        var attack=prepare(game,d,"attacker",Math.toIntExact(n(d,"socialPaid")));
        var defense=prepare(game,d,"defender",0);
        d.put("attackerCheckId",attack.getId()); d.put("defenderCheckId",defense.getId()); d.put("stage",ROLL);
        save(game,d,false);
        dice.begin(attack); dice.begin(defense);
        facts.event(game,n(d,"defenderId"),"QUEST_DUEL_ATTRIBUTE_CHOSEN","PLAYER_QUEST",n(d,"questInstanceId"),
                "REWARD",n(d,"rewardId"),"SUCCESS",null,null,Map.of("reviewStatus",STATUS,"defenderAttribute",s(d,"defenderAttribute"),
                        "defaulted",d.get("defaulted"),"attackerCheckId",attack.getId(),"defenderCheckId",defense.getId()));
    }

    private PendingGameCheck prepare(long game,Map<String,Object> d,String side,int cost) {
        return checks.prepare(game,n(d,side+"Id"),ACTION,n(d,"questInstanceId"),null,null,ACTION,ACTION,
                s(d,side+"Attribute"),0,cost,Map.of("reviewStatus",STATUS,"duelSide",side,
                        "duelRewardId",n(d,"rewardId"),"questCardId",n(d,"questCardId")));
    }

    private boolean sameCard(long game,Map<String,Object> d) {
        var q=held(game,n(d,"attackerId"));
        return q!=null && n(q,"id")==n(d,"questInstanceId") && n(q,"quest_id")==n(d,"questId")
                && n(q,"card_id")==n(d,"questCardId");
    }

    private boolean current(long game,Map<String,Object> d) {
        var session=store.one("SELECT status,current_turn_user_id,current_turn_seq FROM game_session WHERE id=?",game);
        var state=store.state(game);
        if(!"RUNNING".equals(s(session,"status")) || !"MIDDLE".equals(s(state,"phase")) || s(state,"paused_reason")!=null
                || n(state,"current_player_id")!=n(d,"attackerId") || n(session,"current_turn_seq")!=n(d,"turnSeq")
                || n(d,"attackerId")==n(d,"defenderId") || !sameCard(game,d))return false;
        var attacker=store.player(game,n(d,"attackerId"));
        var defender=store.player(game,n(d,"defenderId"));
        return n(session,"current_turn_user_id")==n(attacker,"user_id")
                && n(attacker,"current_cell_id")==n(d,"cellId") && n(defender,"current_cell_id")==n(d,"cellId");
    }

    private static String side(Map<String,Object> d,long id) {
        if(id>0 && id==n(d,"attackerCheckId"))return "attacker";
        if(id>0 && id==n(d,"defenderCheckId"))return "defender";
        return null;
    }

    private boolean bound(PendingGameCheck c,Map<String,Object> d) {
        if(c==null || c.getId()==null || !ROLL.equals(s(d,"stage")) || !ACTION.equals(c.getBusinessType())
                || !"V2_QUEST_DUEL".equals(c.getSourceType()) || !ACTION.equals(c.getActionType()) || !ACTION.equals(c.getTriggerType())
                || c.getQuestId()!=null || c.getPlayerQuestId()!=null || !EngineServerDice.enabled(c))return false;
        String side=side(d,c.getId());
        if(side==null || !Objects.equals(c.getBusinessSourceId(),n(d,"questInstanceId"))
                || !Objects.equals(c.getPlayerId(),n(d,side+"Id")) || !Objects.equals(c.getAttributeType(),s(d,side+"Attribute"))
                || !Objects.equals(c.getTurnSeq(),n(d,"turnSeq")) || !Objects.equals(c.getQuestPointCellId(),n(d,"cellId"))
                || !Objects.equals(c.getSocialCost(),"attacker".equals(side)?Math.toIntExact(n(d,"socialPaid")):0))return false;
        var prep=object(c.getPreparationJson());
        return side.equals(s(prep,"duelSide")) && prep.get("duelRewardId") instanceof Number reward && reward.longValue()==n(d,"rewardId")
                && prep.get("questCardId") instanceof Number card && card.longValue()==n(d,"questCardId")
                && Objects.equals(c.getUserId(),n(store.player(c.getGameId(),c.getPlayerId()),"user_id"))
                && Objects.equals(c.getPersonalTurnNo(),n(store.clock(c.getGameId(),c.getPlayerId()),"personal_turn_no"));
    }

    public boolean ownsCheck(PendingGameCheck c) {
        // 维护取消可能正因判定快照损坏而进入。归属用持久化的局、实例、双方和真实判定 ID，
        // 确认权限仍由 validCheck 另验完整快照，不能仅凭业务来源数值碰撞命中。
        if(c==null || c.getGameId()==null || c.getId()==null || !ACTION.equals(c.getBusinessType()))return false;
        var d=active(c.getGameId());
        String role=side(d,c.getId());
        return role!=null && ROLL.equals(s(d,"stage")) && Objects.equals(c.getPlayerId(),n(d,role+"Id"))
                && Objects.equals(c.getBusinessSourceId(),n(d,"questInstanceId"));
    }
    public boolean validCheck(PendingGameCheck c) {
        if(c==null || !ACTION.equals(c.getBusinessType()) || !"WAITING_ROLL".equals(c.getStatus()))return false;
        var d=active(c.getGameId());
        return bound(c,d) && current(c.getGameId(),d);
    }

    // 回调只以已落库的两条最终记录为准。另一方先确认、重投、超时均走相同路径。
    public void checkResolved(PendingGameCheck c) {
        long game=c.getGameId();
        var d=active(game);
        if(d.isEmpty())return;
        if(!bound(c,d) || !current(game,d))throw conflict();
        var attack=pending.selectByIdForUpdate(n(d,"attackerCheckId"));
        var defense=pending.selectByIdForUpdate(n(d,"defenderCheckId"));
        if(!bound(attack,d) || !bound(defense,d) || !Objects.equals(attack.getGameId(),game)
                || !Objects.equals(defense.getGameId(),game))throw conflict();
        boolean attacking=Objects.equals(c.getId(),attack.getId());
        var mine=attacking?attack:defense;
        var other=attacking?defense:attack;
        if(!"COMPLETED".equals(mine.getStatus()) || mine.getFinalValue()==null)throw conflict();
        if("WAITING_ROLL".equals(other.getStatus()))return;
        if(!"COMPLETED".equals(other.getStatus()) || other.getFinalValue()==null)throw conflict();

        long challenger=n(d,"attackerId"), opponent=n(d,"defenderId"), instance=n(d,"questInstanceId");
        int comparison=Integer.compare(attack.getFinalValue(),defense.getFinalValue());
        long winner=comparison>0?challenger:opponent, loser=comparison>0?opponent:challenger;
        int moved=comparison==0?0:Math.toIntExact(Math.max(0,Math.min(2L,n(store.player(game,loser),"prestige"))));
        String outcome=comparison>0?"ATTACKER_WON":comparison<0?"DEFENDER_WON":"TIE";
        d.put("stage","SETTLED"); d.put("outcome",outcome); d.put("prestigeTransferred",moved);
        d.put("attackerFinal",attack.getFinalValue()); d.put("defenderFinal",defense.getFinalValue());
        if(comparison!=0)d.put("winnerId",winner);
        save(game,d,true);
        var proof=Map.<String,Object>of("reviewStatus",STATUS,"questInstanceId",instance,
                "attackerId",challenger,"defenderId",opponent,"attackerCheckId",attack.getId(),"defenderCheckId",defense.getId(),
                "attackerFinal",attack.getFinalValue(),"defenderFinal",defense.getFinalValue(),"outcome",outcome,"prestigeTransferred",moved);
        if(moved>0) {
            facts.resource(game,loser,"PRESTIGE",-moved,ACTION,proof);
            facts.resource(game,winner,"PRESTIGE",moved,ACTION,proof);
        }
        facts.event(game,challenger,"QUEST_DUEL_RESOLVED","PLAYER_QUEST",instance,"PLAYER",opponent,outcome,null,null,proof);
        if(comparison>0)pack.advance(game,challenger,instance,1,proof);
        else quests.terminate(game,challenger,n(d,"questId"),false,comparison==0?"QUEST_DUEL_TIE":"QUEST_DUEL_LOST");
    }

    // 取消路径允许损坏的快照，仍须匹配本局记录中的真实判定 ID，不能误伤其他判定。
    public void checkCancelled(PendingGameCheck c) {
        if(c==null || c.getGameId()==null || c.getId()==null)return;
        long game=c.getGameId();
        var d=active(game);
        String side=side(d,c.getId());
        if(side==null || !ROLL.equals(s(d,"stage")))return;
        var cancelled=pending.selectByIdForUpdate(c.getId());
        if(cancelled==null || !Objects.equals(cancelled.getGameId(),game) || !"CANCELLED".equals(cancelled.getStatus()))throw conflict();
        var other=pending.selectByIdForUpdate(n(d,"attacker".equals(side)?"defenderCheckId":"attackerCheckId"));
        d.put("stage","CANCELLED"); d.put("outcome","CHECK_CANCELLED"); d.put("prestigeTransferred",0);
        save(game,d,true);
        if(other!=null && Objects.equals(other.getGameId(),game) && "WAITING_ROLL".equals(other.getStatus())) {
            if(!ACTION.equals(other.getBusinessType()) || !Objects.equals(other.getBusinessSourceId(),n(d,"questInstanceId")))throw conflict();
            long version=n(store.one("SELECT state_version FROM game_session WHERE id=?",game),"state_version");
            if(pending.cancelWithReason(other.getId(),version,GameOperationEventScope.current().operationId(),"QUEST_DUEL_CANCELLED")!=1)throw conflict();
            facts.event(game,other.getPlayerId(),"CHECK_CANCELLED","PENDING_CHECK",other.getId(),"CHECK",other.getId(),
                    "CANCELLED",null,null,Map.of("reason","QUEST_DUEL_CANCELLED","reviewStatus",STATUS));
        }
        if(sameCard(game,d) && "RUNNING".equals(s(store.one("SELECT status FROM game_session WHERE id=?",game),"status")))
            quests.terminate(game,n(d,"attackerId"),n(d,"questId"),false,"QUEST_DUEL_CANCELLED");
        // 维护入口在本回调前已冲刷首条取消事件；另一方取消和任务终止仍在原事务内落库。
        events.flush(GameOperationEventScope.current());
    }

    @Override public Map<String,Object> view(long game,long player) {
        var result=new LinkedHashMap<String,Object>();
        result.put("reviewStatus",STATUS);
        var entry=availability(game,player);
        if(entry.quest()!=null) {
            result.put("questInstanceId",n(entry.quest(),"id"));
            result.put("targets",entry.options()); result.put("attributes",ATTRIBUTES); result.put("socialCost",entry.cost());
            result.put("canStart",entry.reason()==null); result.put("unavailableReason",entry.reason());
        }
        var row=store.optional("SELECT payload_json FROM game_runtime_effect WHERE game_id=? AND source_code=? ORDER BY id DESC LIMIT 1",game,ACTION);
        if(row==null)return result;
        var d=object(row.get("payload_json"));
        if(n(d,"attackerId")!=player && n(d,"defenderId")!=player)return result;
        if(entry.quest()!=null && n(entry.quest(),"id")!=n(d,"questInstanceId"))return result;
        var state=new LinkedHashMap<String,Object>();
        for(String key:List.of("stage","questInstanceId","attackerId","defenderId","socialPaid","defaulted","outcome",
                "winnerId","prestigeTransferred","attackerFinal","defenderFinal"))if(d.containsKey(key))state.put(key,d.get(key));
        boolean attacker=n(d,"attackerId")==player;
        if(CHOICE.equals(s(d,"stage"))) {
            state.put("expiresAt",s(d,"expiresAt")); state.put("defaultAttribute",DEFAULT_ATTRIBUTE);
            if(attacker)state.put("attackerAttribute",s(d,"attackerAttribute"));
            else state.put("rewardId",n(d,"rewardId"));
        } else {
            state.put("attackerAttribute",s(d,"attackerAttribute")); state.put("defenderAttribute",s(d,"defenderAttribute"));
            if(ROLL.equals(s(d,"stage"))) {
                state.put("ownCheckId",n(d,attacker?"attackerCheckId":"defenderCheckId"));
                for(String side:List.of("attacker","defender")) {
                    var check=pending.selectById(n(d,side+"CheckId"));
                    state.put(side+"Confirmed",check!=null && "COMPLETED".equals(check.getStatus()));
                }
            }
        }
        result.put("duel",state);
        return result;
    }
}
