package com.ariaplume.es.game.engine.quest;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.reward.EngineRewards;
import com.ariaplume.es.history.entity.GameEventLog;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.quest.vo.*;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EngineQuests {
    private final EngineStore store;private final EngineFacts facts;private final EngineDecks decks;
    private final EngineRewards rewards;private final EngineAttributes attributes;
    private final EngineStayProgress stays;
    public EngineQuests(EngineStore store,EngineFacts facts,EngineDecks decks,EngineRewards rewards,EngineAttributes attributes,EngineStayProgress stays){
        this.store=store;this.facts=facts;this.decks=decks;this.rewards=rewards;this.attributes=attributes;this.stays=stays;
    }
    public Map<String,Object> active(long gameId,long playerId,long questId) {
        store.admitted(gameId,ResourceKind.QUEST,questId);goals(gameId,questId);
        var q=store.optional("SELECT * FROM player_quest WHERE game_id=? AND player_id=? AND quest_id=? AND status='IN_PROGRESS'",gameId,playerId,questId);
        if(q==null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"任务不在进行中");return q;
    }
    public Map<String,Object> goal(long gameId,long questId){
        var config=store.admitted(gameId,ResourceKind.QUEST,questId);
        if(EngineAttributeQuestRules.supports(config))throw goalError(questId,"多目标任务不能退化为MAIN单目标");
        var row=store.optional("SELECT o.*,q.source_id AS parent_source_id FROM game_copy_quest_objective o LEFT JOIN game_copy_quest q ON q.game_id=o.game_id AND q.id=o.parent_copy_id WHERE o.game_id=? AND o.source_id=?",gameId,-questId);
        if(row==null || n(row,"admitted")!=1)throw goalError(questId,"缺少启用的本局目标副本");
        Map<String,Object> goal;
        try{goal=object(row.get("config_json"));}catch(RuntimeException invalid){throw goalError(questId,"目标副本JSON损坏");}
        if(EngineStayQuestRules.supports(config)) {
            if(n(row,"parent_source_id")!=questId || !Objects.equals(s(row,"logical_code"),EngineStayQuestRules.CODE+":MAIN") || store.rows("SELECT id FROM game_copy_quest_objective WHERE game_id=? AND parent_copy_id=?",gameId,n(row,"parent_copy_id")).size()!=1)throw goalError(questId,"014目标父副本、标识或数量错误");
            EngineStayQuestRules.verifyGoal(config,goal,EngineStayQuestRules.target(store.configs(gameId,ResourceKind.CELL,true)));
        }
        if(EngineOrdinaryQuestRules.supports(config)) {
            if(n(row,"parent_source_id")!=questId || !Objects.equals(s(row,"logical_code"),s(config,"quest_code")+":MAIN"))throw goalError(questId,"目标父任务或标识错误");
            EngineOrdinaryQuestRules.verifyGoal(config,goal);
        }
        if("OFFICIAL_QUEST_052".equals(s(config,"quest_code"))) {
            if(n(row,"parent_source_id")!=questId || !"OFFICIAL_QUEST_052:MAIN".equals(s(row,"logical_code")))throw goalError(questId,"目标关联了错误任务副本");
            for(var expected:Map.<String,Object>ofEntries(
                    Map.entry("objective_no",1),Map.entry("quest_id",questId),Map.entry("event_type","COINS_SPENT"),
                    Map.entry("object_type","RESOURCE"),Map.entry("resource","COINS"),Map.entry("source","SHOP_BUY"),
                    Map.entry("required_result_type","SUCCESS"),
                    Map.entry("action_type","SHOP_BUY_ITEM"),Map.entry("amount_sign","NEGATIVE"),
                    Map.entry("required_cell_tag","CRYSTAL_MARKET"),Map.entry("progress_mode","RESOURCE_AMOUNT_SUM"),
                    Map.entry("target_count",5),Map.entry("unit","金币"),Map.entry("objective_key","OFFICIAL_QUEST_052:MAIN"),
                    Map.entry("settlement_phase","IMMEDIATE"),Map.entry("required_cell_tags",List.of("SHOP","CRYSTAL_MARKET")),
                    Map.entry("required_identity_fields",List.of("shelfSlotId","itemId","gameItemCardId"))).entrySet()) {
                Object actual=goal.get(expected.getKey()),value=expected.getValue();
                if(value instanceof Number number ? !(actual instanceof Number a) || a.longValue()!=number.longValue() : !Objects.equals(actual,value))
                    throw goalError(questId,"目标字段错误："+expected.getKey());
            }
            if(!"SHOP_SPEND_COINS".equals(s(config,"trigger_type")) || !"RESOURCE_AMOUNT_SUM".equals(s(config,"progress_mode"))
                    || !(config.get("target_count") instanceof Number target) || target.longValue()!=5
                    || !"CRYSTAL_MARKET".equals(s(config,"required_cell_tag")))
                throw goalError(questId,"任务副本与累计目标不一致");
            if(store.configs(gameId,ResourceKind.CELL,true).stream().noneMatch(c->tag(c,"SHOP") && tag(c,"CRYSTAL_MARKET")))
                throw goalError(questId,"本局缺少水晶集市商店副本");
        }
        return goal;
    }
    private BusinessException goalError(long questId,String reason){return new BusinessException(ErrorCode.QUEST_EVENT_CONFIG_MISSING,"任务"+questId+"："+reason);}
    public List<Map<String,Object>> goals(long game,long quest) {
        var config=store.admitted(game,ResourceKind.QUEST,quest);
        if(!EngineAttributeQuestRules.supports(config)) {
            var single=new LinkedHashMap<>(goal(game,quest));single.put("_copyId",n(store.one("SELECT id FROM game_copy_quest_objective WHERE game_id=? AND source_id=?",game,-quest),"id"));return List.of(single);
        }
        var expected=EngineAttributeQuestRules.definitions(config);long parent=n(store.one("SELECT id FROM game_copy_quest WHERE game_id=? AND source_id=?",game,quest),"id");
        var rows=store.rows("SELECT * FROM game_copy_quest_objective WHERE game_id=? AND (parent_copy_id=? OR logical_code IN(?,?,?))",game,parent,s(expected.get(0),"objective_key"),s(expected.get(1),"objective_key"),s(expected.get(2),"objective_key"));
        if(rows.size()!=3)throw goalError(quest,"必须恰好具备三个属性目标");
        var result=new ArrayList<Map<String,Object>>();var attributes=new HashSet<String>();
        for(var row:rows) {
            if(row.get("source_id")!=null || n(row,"admitted")!=1 || n(row,"parent_copy_id")!=parent)throw goalError(quest,"多目标身份、启用状态或父副本错误");
            Map<String,Object> g;try{g=object(row.get("config_json"));}catch(RuntimeException bad){throw goalError(quest,"多目标JSON损坏");}
            EngineAttributeQuestRules.verifyGoal(config,g);
            if(!Objects.equals(s(row,"logical_code"),s(g,"objective_key")) || !attributes.add(s(g,"attribute_type")))throw goalError(quest,"重复属性或逻辑键错误");
            g.put("_copyId",n(row,"id"));result.add(g);
        }
        if(!attributes.equals(new HashSet<>(EngineAttributeQuestRules.ATTRIBUTES)))throw goalError(quest,"属性目标集合不完整");
        result.sort(Comparator.comparingLong(g->n(g,"objective_no")));return result;
    }
    private Map<Long,Boolean> targetStates(long instance,List<Map<String,Object>> goals,boolean lock) {
        var result=new LinkedHashMap<Long,Boolean>();goals.forEach(g->result.put(n(g,"_copyId"),false));
        for(var row:store.rows("SELECT * FROM player_quest_objective_progress WHERE player_quest_id=?"+(lock?" FOR UPDATE":""),instance)) {
            long id=n(row,"objective_id"),done=n(row,"completed_count");
            if(!result.containsKey(id) || (done!=0 && done!=1) || n(row,"internal_count")!=done)throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"属性目标进度损坏，不能按历史尝试或总数补算");
            result.put(id,done==1);
        }
        return result;
    }
    public Map<String,Object> checkTarget(long game,long player,Map<String,Object> instance,String attribute) {
        var config=store.admitted(game,ResourceKind.QUEST,n(instance,"quest_id"));if(!EngineAttributeQuestRules.supports(config))return null;
        var all=goals(game,n(instance,"quest_id"));var goal=all.stream().filter(g->Objects.equals(attribute,s(g,"attribute_type"))).findFirst().orElseThrow(()->new BusinessException(ErrorCode.PARAM_INVALID,"属性不属于该任务目标"));
        if(targetStates(n(instance,"id"),all,true).get(n(goal,"_copyId")))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"该属性目标已成功，请选择尚未成功的属性");
        return goal;
    }
    public boolean pendingTargetValid(com.ariaplume.es.rule.check.entity.PendingGameCheck c) {
        var config=store.admitted(c.getGameId(),ResourceKind.QUEST,c.getQuestId());if(!EngineAttributeQuestRules.supports(config))return true;
        var all=goals(c.getGameId(),c.getQuestId());var source=object(c.getPreparationJson());
        return all.stream().anyMatch(g->n(g,"_copyId")==n(source,"objectiveId") && Objects.equals(s(g,"objective_key"),s(source,"objectiveKey")) && Objects.equals(s(g,"attribute_type"),c.getAttributeType())
                && !targetStates(c.getPlayerQuestId(),all,true).get(n(g,"_copyId")));
    }
    public void accept(long gameId,long playerId,long questId) {
        var config=store.admitted(gameId,ResourceKind.QUEST,questId);var acceptingGoals=goals(gameId,questId);
        var player=store.player(gameId,playerId);var cell=store.config(gameId,ResourceKind.CELL,n(player,"current_cell_id"));
        if(!tag(cell,"CITY_HALL") && !tag(cell,"QUEST_BOARD") && !tag(cell,"START"))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"当前位置不可接任务");
        if(store.rows("SELECT id FROM player_quest WHERE game_id=? AND player_id=? AND status IN('IN_PROGRESS','READY_TO_SETTLE')",gameId,playerId).size()>=3)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"任务栏已满");
        var offer=store.optional("SELECT * FROM player_quest_offer WHERE game_id=? AND player_id=0 AND quest_id=?",gameId,questId);
        if(offer==null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"公共任务板没有该任务");
        facts.resource(gameId,playerId,"SOCIAL",-1,"QUEST_ACCEPT",Map.of("questId",questId));
        var session=store.one("SELECT * FROM game_session WHERE id=?",gameId);
        long instance=store.insert("INSERT INTO player_quest(game_id,player_id,quest_id,progress,status,accepted_round,accepted_turn_seq) VALUES(?,?,?,0,'IN_PROGRESS',?,?)",gameId,playerId,questId,n(session,"current_round"),n(session,"current_turn_seq"));
        long turn=n(store.clock(gameId,playerId),"personal_turn_no");
        long watermark=n(store.one("SELECT COALESCE(MAX(id),0) AS watermark FROM game_event_log WHERE game_id=?",gameId),"watermark");
        store.changed("INSERT INTO game_quest_runtime(player_quest_id,game_id,accepted_personal_turn,accepted_phase,accepted_event_id,remaining_turns) VALUES(?,?,?,?,?,?)",
                instance,gameId,turn,s(store.state(gameId),"phase"),watermark,n(config,"required_max_turns_after_accept")>0?n(config,"required_max_turns_after_accept"):null);
        if(EngineStayQuestRules.supports(config))stays.accepted(gameId,playerId,instance,n(acceptingGoals.get(0),"target_cell_id"));
        store.changed("UPDATE game_quest_deck SET status='HELD' WHERE game_id=? AND quest_id=? AND status='OFFER'",gameId,questId);
        store.changed("DELETE FROM player_quest_offer WHERE id=? AND game_id=?",n(offer,"id"),gameId);
        GameOperationEventScope.current().markQuestAccepted(instance);
        facts.event(gameId,playerId,"QUEST_ACCEPTED","PLAYER_QUEST",instance,"QUEST",questId,"SUCCESS","QUEST_STATUS",null,Map.of("questCode",s(config,"quest_code"),"source","MANUAL"));
        for(var candidate:decks.replenishQuests(gameId))facts.event(gameId,playerId,"QUEST_OFFER_REVEALED","QUEST_OFFER",n(candidate,"offerId"),"QUEST",n(candidate,"questId"),"SUCCESS","CARD_STATUS",null,candidate);
    }
    public void validateLocation(long gameId,long playerId,Map<String,Object> instance) {
        var config=store.admitted(gameId,ResourceKind.QUEST,n(instance,"quest_id"));goals(gameId,n(instance,"quest_id"));
        var cell=store.config(gameId,ResourceKind.CELL,n(store.player(gameId,playerId),"current_cell_id"));
        String tag=s(config,"required_cell_tag");
        if(tag!=null && !tag(cell,tag))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"未到达任务指定地点");
        var timer=store.one("SELECT * FROM game_quest_runtime WHERE player_quest_id=? AND game_id=?",n(instance,"id"),gameId);
        long elapsed=n(store.clock(gameId,playerId),"personal_turn_no")-n(timer,"accepted_personal_turn");
        if(elapsed<n(config,"required_min_turns_after_accept"))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"尚未达到任务等待回合");
    }
    public QuestTriggerResult consume(GameEventLog event) {
        long gameId=event.getGameId(),playerId=event.getPlayerId();store.state(gameId);
        var updates=new ArrayList<QuestUpdateVO>();var logs=new ArrayList<String>();
        if(!"RUNNING".equals(s(store.one("SELECT status FROM game_session WHERE id=?",gameId),"status")))return result(gameId,playerId,updates,logs);
        if(Set.of("QUEST_COMPLETED","QUEST_ACCEPTED","QUEST_ABANDONED","QUEST_TERMINATED").contains(event.getEventType()))return result(gameId,playerId,updates,logs);
        var metadata=object(event.getMetadata());
        for(var instance:store.rows("SELECT * FROM player_quest WHERE game_id=? AND player_id=? AND status='IN_PROGRESS' ORDER BY id",gameId,playerId)) {
            long instanceId=n(instance,"id"),questId=n(instance,"quest_id");
            var scope=GameOperationEventScope.current();if(scope!=null && scope.excludesQuest(instanceId))continue;
            var config=store.admitted(gameId,ResourceKind.QUEST,questId);var allGoals=goals(gameId,questId);
            for(var goal:allGoals) {
            boolean staying=EngineStayQuestRules.supports(config);
            if(staying) {
                var change=stays.consume(event,instance,goal);
                if(change==EngineStayProgress.Change.IGNORE)continue;
                if(change!=EngineStayProgress.Change.COUNT) {
                    if(change==EngineStayProgress.Change.RESET) {
                        store.changed("UPDATE player_quest SET progress=0 WHERE id=? AND game_id=? AND status='IN_PROGRESS'",instanceId,gameId);
                        store.jdbc().update("INSERT IGNORE INTO player_quest_objective_progress(player_quest_id,objective_id,completed_count,internal_count) VALUES(?,?,0,0)",instanceId,n(goal,"_copyId"));
                        store.changed("UPDATE player_quest_objective_progress SET completed_count=0,internal_count=0 WHERE player_quest_id=? AND objective_id=?",instanceId,n(goal,"_copyId"));
                        facts.event(gameId,playerId,"QUEST_PROGRESS_RESET","PLAYER_QUEST",instanceId,"QUEST",questId,"RESET","QUEST_PROGRESS",-(int)n(instance,"progress"),Map.of("source","CITY_HALL_DEPARTURE","causeEventId",event.getId(),"playerQuestId",instanceId,"fromCellId",n(metadata,"fromCellId"),"targetCellId",n(metadata,"targetCellId"),"beforeValue",n(instance,"progress"),"afterValue",0));
                        logs.add("实际离开市政厅，任务「萍琪成灾」停留进度清零，本回合不计。");
                    }
                    updates.add(snapshot(gameId,playerId,instanceId));continue;
                }
            }
            var timer=store.one("SELECT * FROM game_quest_runtime WHERE player_quest_id=? AND game_id=?",instanceId,gameId);
            if(event.getId()<=n(timer,"accepted_event_id"))continue;
            boolean distinct="DISTINCT_TARGET".equals(s(goal,"progress_mode"));
            if(!staying) {
            if(!event.getEventType().equals(s(goal,"event_type")) || !"SUCCESS".equals(event.getResultType()))continue;
            if("CHECK_RESOLVED".equals(event.getEventType()) && metadata.get("playerQuestId")==null)continue;
            if(metadata.get("playerQuestId")!=null && n(metadata,"playerQuestId")!=instanceId)continue;
            if(distinct && !matchesAttributeFact(event,instance,goal,metadata))continue;
            if(EngineOrdinaryQuestRules.supports(config) && !matchesOrdinaryFact(event,instance,goal,metadata))continue;
            String required=s(config,"required_cell_tag");
            if(required!=null && !eventTags(metadata).contains(required))continue;
            long ownTurn=n(metadata,"personalTurnNo");
            if(ownTurn-n(timer,"accepted_personal_turn")<n(config,"required_min_turns_after_accept"))continue;
            if(s(config,"required_attribute_type")!=null && n(object(metadata.get("effectiveAttributes")),s(config,"required_attribute_type").toLowerCase(Locale.ROOT))<n(config,"required_attribute_value"))continue;
            if("ANY".equals(s(config,"required_partner_mode")) && n(metadata,"ownedPartnerCount")==0)continue;
            if(s(config,"required_item_category")!=null && !Objects.equals(s(config,"required_item_category"),s(metadata,"itemCategory")))continue;
            }
            int increment=1;
            if("RESOURCE_AMOUNT_SUM".equals(s(goal,"progress_mode"))) {
                increment=spendIncrement(event,goal,metadata,questId);
                if(increment==0)continue;
            }
            long objectiveId=n(goal,"_copyId");
            if(distinct && targetStates(instanceId,allGoals,true).get(objectiveId))continue;
            if(!staying && store.jdbc().update("INSERT IGNORE INTO quest_event_consumption(event_id,player_quest_id,objective_id) VALUES(?,?,?)",event.getId(),instanceId,objectiveId)!=1)continue;
            int progress;boolean complete;
            if(distinct) {
                store.jdbc().update("INSERT IGNORE INTO player_quest_objective_progress(player_quest_id,objective_id,completed_count,internal_count) VALUES(?,?,0,0)",instanceId,objectiveId);
                if(store.jdbc().update("UPDATE player_quest_objective_progress SET completed_count=1,internal_count=1 WHERE player_quest_id=? AND objective_id=? AND completed_count=0 AND internal_count=0",instanceId,objectiveId)!=1)continue;
                progress=(int)targetStates(instanceId,allGoals,true).values().stream().filter(Boolean::booleanValue).count();complete=progress==allGoals.size();
            }else {progress=(int)Math.min(n(goal,"target_count"),n(instance,"progress")+(long)increment);complete=progress>=n(goal,"target_count");}
            store.changed("UPDATE player_quest SET progress=?,status=?,completed_at=? WHERE id=? AND status='IN_PROGRESS'",progress,complete?"COMPLETED":"IN_PROGRESS",complete?java.time.LocalDateTime.now():null,instanceId);
            if(!distinct) {
                store.jdbc().update("INSERT IGNORE INTO player_quest_objective_progress(player_quest_id,objective_id,completed_count,internal_count) VALUES(?,?,0,0)",instanceId,objectiveId);
                store.changed("UPDATE player_quest_objective_progress SET internal_count=?,completed_count=? WHERE player_quest_id=? AND objective_id=?",progress,complete?1:0,instanceId,objectiveId);
            }
            if(complete) {
                int margin=0;
                if(n(config,"reward_coin_per_margin")!=0 || n(config,"reward_prestige_per_margin")!=0) {
                    if(!"CHECK_RESOLVED".equals(event.getEventType()) || !(metadata.get("finalValue") instanceof Number))throw new BusinessException(ErrorCode.GAME_RULE_DEPENDENCY_MISSING,"边际奖励缺少权威判定最终值");
                    int base=(int)(config.get("reward_margin_base")==null?n(metadata,"difficulty"):n(config,"reward_margin_base"));
                    margin=Math.max(0,(int)n(metadata,"finalValue")-base);
                    if(config.get("reward_margin_cap")!=null)margin=Math.min(margin,Math.max(0,(int)n(config,"reward_margin_cap")));
                }
                var frozen=Map.<String,Object>of("playerQuestId",instanceId,"questId",questId,"questCode",s(config,"quest_code"),"coins",n(config,"reward_coins")+margin*n(config,"reward_coin_per_margin"),"prestige",n(config,"reward_prestige")+margin*n(config,"reward_prestige_per_margin"),"itemCount",n(config,"reward_item_count"),"partnerCoins",hasActivePartner(gameId,playerId,"BIG_MAC")?2:0);
                store.changed("UPDATE game_quest_runtime SET settlement_json=? WHERE player_quest_id=? AND game_id=?",json(frozen),instanceId,gameId);
                if("END".equals(s(goal,"settlement_phase"))) {
                    store.changed("UPDATE player_quest SET status='READY_TO_SETTLE',completed_at=NULL WHERE id=? AND status='COMPLETED'",instanceId);
                    long turn=n(store.clock(gameId,playerId),"personal_turn_no");
                    store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,expires_personal_turn,status) VALUES(?,?,'QUEST_FIXED_REWARD',?,'END',100,?,?,?,'ACTIVE')",gameId,playerId,"QUEST_REWARD:"+instanceId,json(Map.of("frozenQuestReward",frozen)),turn,turn);
                } else {settleFrozen(gameId,playerId,frozen);logs.add("完成任务「"+s(config,"quest_name")+"」");}
            }
            updates.add(snapshot(gameId,playerId,instanceId));
            }
        }
        return result(gameId,playerId,updates,logs);
    }
    private boolean matchesAttributeFact(GameEventLog e,Map<String,Object> instance,Map<String,Object> goal,Map<String,Object> data) {
        if(!Objects.equals(e.getActionType(),s(goal,"action_type")) || !Objects.equals(e.getObjectType(),s(goal,"object_type")) || !"V2_QUEST".equals(s(data,"source")) || !Objects.equals(s(goal,"attribute_type"),s(data,"attributeType")))return false;
        for(String key:List.of("playerQuestId","checkId","checkLogId","cellId"))if(!(data.get(key) instanceof Number number) || number.longValue()<=0)return false;
        if(n(data,"playerQuestId")!=n(instance,"id") || !Objects.equals(e.getObjectId(),n(data,"checkLogId")))return false;
        // 两张历史表可能使用不同排序规则；分别匹配同一权威属性，避免跨列字符比较。
        var row=store.optional("SELECT c.preparation_json FROM pending_game_check c JOIN game_check_log l ON l.id=? AND l.game_id=c.game_id AND l.player_id=c.player_id AND l.attribute_type=? AND l.final_value=c.final_value AND l.result_type='CHECK_SUCCESS' WHERE c.id=? AND c.game_id=? AND c.player_id=? AND c.player_quest_id=? AND c.quest_id=? AND c.status='COMPLETED' AND c.success=1 AND c.source_type='V2_QUEST' AND c.attribute_type=? AND c.quest_point_cell_id=?",n(data,"checkLogId"),s(goal,"attribute_type"),n(data,"checkId"),e.getGameId(),e.getPlayerId(),n(instance,"id"),n(instance,"quest_id"),s(goal,"attribute_type"),n(data,"cellId"));
        if(row==null)return false;var preparation=object(row.get("preparation_json"));
        return preparation.get("objectiveId") instanceof Number id && id.longValue()==n(goal,"_copyId") && Objects.equals(s(preparation,"objectiveKey"),s(goal,"objective_key")) && Objects.equals(s(preparation,"objectiveAttribute"),s(goal,"attribute_type"));
    }
    private int spendIncrement(GameEventLog event,Map<String,Object> goal,Map<String,Object> metadata,long questId) {
        if(!"COINS_SPENT".equals(s(goal,"event_type")) || !"COINS".equals(s(goal,"resource"))
                || !"NEGATIVE".equals(s(goal,"amount_sign")) || !(goal.get("required_identity_fields") instanceof List<?>))
            throw goalError(questId,"累计消费目标缺少明确资源、符号或身份约束");
        // 金额目标只消费签名明确的购买支出；退款、其他费用和旧框架对象均不能倒算。
        if(!Objects.equals(s(goal,"object_type"),event.getObjectType()) || !Objects.equals(s(goal,"resource"),event.getChangeType())
                || !Objects.equals(s(goal,"source"),s(metadata,"source")) || !Objects.equals(s(goal,"action_type"),event.getActionType()))return 0;
        var tags=eventTags(metadata);
        if(!(goal.get("required_cell_tags") instanceof List<?> required) || !tags.containsAll(required))return 0;
        if(event.getChangeAmount()==null)throw goalError(questId,"购买消费事件缺少实际金额");
        int amount=event.getChangeAmount();if(amount>=0)return 0;
        for(Object key:(List<?>)goal.get("required_identity_fields"))
            if(!(metadata.get(key) instanceof Number id) || id.longValue()<=0)throw goalError(questId,"购买消费事件缺少真实身份："+key);
        if(!(metadata.get("beforeValue") instanceof Number before) || !(metadata.get("afterValue") instanceof Number after)
                || before.longValue()<0 || after.longValue()<0 || after.longValue()-before.longValue()!=amount || amount==Integer.MIN_VALUE)
            throw goalError(questId,"购买消费事件金额与权威前后值不一致");
        return -amount;
    }
    private boolean matchesOrdinaryFact(GameEventLog event,Map<String,Object> instance,Map<String,Object> goal,Map<String,Object> data) {
        if(!Objects.equals(s(goal,"action_type"),event.getActionType()) || !Objects.equals(s(goal,"object_type"),event.getObjectType())
                || !Objects.equals(s(goal,"source"),s(data,"source")))return false;
        for(Object field:(List<?>)goal.get("required_identity_fields"))if(!(data.get(field) instanceof Number id) || id.longValue()<=0)return false;
        if(n(data,"playerQuestId")!=n(instance,"id"))return false;
        if("CHECK_RESOLVED".equals(event.getEventType()))return !store.rows("SELECT id FROM pending_game_check WHERE id=? AND game_id=? AND player_id=? AND player_quest_id=? AND quest_id=? AND status='COMPLETED' AND success=1",n(data,"checkId"),event.getGameId(),event.getPlayerId(),n(instance,"id"),n(instance,"quest_id")).isEmpty();
        return Objects.equals(s(goal,"item_category"),s(data,"itemCategory")) && !store.rows("SELECT p.id FROM player_item p JOIN game_item_card c ON c.id=p.item_card_id AND c.game_id=p.game_id AND c.player_item_id=p.id AND c.owner_player_id=p.player_id AND c.item_id=p.item_id WHERE p.id=? AND p.item_card_id=? AND p.game_id=? AND p.player_id=? AND p.item_id=? AND p.location='DISCARD' AND c.card_status='DISCARD'",n(data,"playerItemId"),n(data,"gameItemCardId"),event.getGameId(),event.getPlayerId(),event.getObjectId()).isEmpty();
    }
    private List<String> eventTags(Map<String,Object> metadata){return Arrays.stream(Objects.toString(metadata.get("cellTags"),"").split(",")).map(String::trim).toList();}
    public void settleFrozen(long gameId,long playerId,Map<String,Object> frozen) {
        long instance=n(frozen,"playerQuestId"),questId=n(frozen,"questId");
        var state=store.one("SELECT * FROM player_quest WHERE id=? AND game_id=? AND player_id=?",instance,gameId,playerId);
        boolean delayed="READY_TO_SETTLE".equals(s(state,"status"));
        if(delayed)store.changed("UPDATE player_quest SET status='COMPLETED',completed_at=CURRENT_TIMESTAMP WHERE id=? AND status='READY_TO_SETTLE'",instance);
        else if(!"COMPLETED".equals(s(state,"status")))throw new IllegalStateException("任务达成快照状态不符");
        // 同局任务牌只可从 HELD 进入一次弃牌；重复结算在资源写入之前失败。
        discard(gameId,questId,"COMPLETED");
        var source=Map.<String,Object>of("playerQuestId",instance,"questId",questId,"questCode",s(frozen,"questCode"));
        facts.resource(gameId,playerId,"COINS",(int)n(frozen,"coins"),"QUEST_REWARD",source);
        facts.resource(gameId,playerId,"PRESTIGE",(int)n(frozen,"prestige"),"QUEST_REWARD",source);
        facts.resource(gameId,playerId,"COINS",(int)n(frozen,"partnerCoins"),"BIG_MAC_QUEST_COMPLETE",source);
        int pendingRewards=0;
        for(int i=0;i<n(frozen,"itemCount");i++)if(rewards.itemChoice(gameId,playerId,1,"QUEST_REWARD",instance)>0)pendingRewards++;
        var actual=new LinkedHashMap<String,Object>(frozen);actual.put("pendingItemRewardCount",pendingRewards);
        store.changed("UPDATE game_quest_runtime SET settlement_json=? WHERE player_quest_id=? AND game_id=?",json(actual),instance,gameId);
        facts.event(gameId,playerId,"QUEST_COMPLETED","PLAYER_QUEST",instance,"QUEST",questId,"SUCCESS","QUEST_STATUS",null,source);
        var affected=new com.ariaplume.es.game.entity.GamePlayer();affected.setId(playerId);affected.setUserId(n(store.player(gameId,playerId),"user_id"));
        if(delayed)GameOperationEventScope.current().collect(affected,result(gameId,playerId,List.of(snapshot(gameId,playerId,instance)),List.of("任务奖励已结算。")));
    }
    public boolean hasActivePartner(long gameId,long playerId,String code) {
        return store.rows("SELECT partner_id FROM player_partner WHERE game_id=? AND player_id=? AND status='ACTIVE'",gameId,playerId).stream()
                .anyMatch(p->code.equals(s(store.admitted(gameId,ResourceKind.PARTNER,n(p,"partner_id")),"partner_code")));
    }
    public void terminate(long gameId,long playerId,long questId,boolean voluntary,String reason) {
        var instance=active(gameId,playerId,questId);
        if(voluntary)facts.resource(gameId,playerId,"PRESTIGE",-1,"QUEST_ABANDON",Map.of("playerQuestId",n(instance,"id")));
        store.changed("UPDATE player_quest SET status='FAILED',completed_at=CURRENT_TIMESTAMP WHERE id=? AND status='IN_PROGRESS'",n(instance,"id"));
        store.changed("UPDATE game_quest_runtime SET terminal_reason=? WHERE player_quest_id=?",reason,n(instance,"id"));
        discard(gameId,questId,voluntary?"ABANDONED":"TERMINATED");
        facts.event(gameId,playerId,voluntary?"QUEST_ABANDONED":"QUEST_TERMINATED","PLAYER_QUEST",n(instance,"id"),"QUEST",questId,"SUCCESS","QUEST_STATUS",null,Map.of("reason",reason));
    }
    public void onPersonalTurnStart(long gameId,long playerId) {
        long current=n(store.clock(gameId,playerId),"personal_turn_no");
        for(var runtime:store.rows("SELECT r.*,p.quest_id FROM game_quest_runtime r JOIN player_quest p ON p.id=r.player_quest_id WHERE r.game_id=? AND p.player_id=? AND p.status='IN_PROGRESS' AND r.remaining_turns IS NOT NULL",gameId,playerId)) {
            if(current<=n(runtime,"accepted_personal_turn") || n(runtime,"last_counted_turn")==current)continue;
            int remaining=Math.max(0,(int)n(runtime,"remaining_turns")-1);
            store.changed("UPDATE game_quest_runtime SET remaining_turns=?,last_counted_turn=? WHERE player_quest_id=? AND (last_counted_turn IS NULL OR last_counted_turn<?)",remaining,current,n(runtime,"player_quest_id"),current);
            if(remaining==0)terminate(gameId,playerId,n(runtime,"quest_id"),false,"TIME_LIMIT_EXPIRED");
        }
    }
    private void discard(long gameId,long questId,String reason) {
        store.changed("UPDATE game_quest_deck SET status='DISCARD' WHERE game_id=? AND quest_id=? AND status IN('HELD','OFFER')",gameId,questId);
        store.jdbc().update("INSERT IGNORE INTO game_quest_discard(game_id,quest_id,reason) VALUES(?,?,?)",gameId,questId,reason);
    }
    public QuestUpdateVO snapshot(long gameId,long playerId,long instanceId) {
        var instance=store.one("SELECT * FROM player_quest WHERE id=? AND game_id=? AND player_id=?",instanceId,gameId,playerId);
        var config=store.admitted(gameId,ResourceKind.QUEST,n(instance,"quest_id"));var allGoals=goals(gameId,n(config,"id"));var goal=allGoals.get(0);
        boolean distinct="DISTINCT_TARGET".equals(s(goal,"progress_mode"));
        var states=distinct?targetStates(instanceId,allGoals,false):Map.<Long,Boolean>of();
        int actualProgress=distinct?(int)states.values().stream().filter(Boolean::booleanValue).count():(int)n(instance,"progress");
        var runtime=store.one("SELECT settlement_json FROM game_quest_runtime WHERE player_quest_id=? AND game_id=?",instanceId,gameId);
        boolean complete="COMPLETED".equals(s(instance,"status"));
        if(complete && distinct && actualProgress!=allGoals.size())throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"完成任务缺少三项真实成功目标");
        var settled=runtime.get("settlement_json")==null?Map.<String,Object>of():object(runtime.get("settlement_json"));
        if(complete && settled.isEmpty())throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"任务缺少最终奖励事实快照");
        var update=new QuestUpdateVO(instanceId,n(config,"id"),s(config,"quest_name"),actualProgress,(int)n(config,"target_count"),s(instance,"status"),
                complete?(int)(n(settled,"coins")+n(settled,"partnerCoins")):0,complete?(int)n(settled,"prestige"):0,complete?(int)n(settled,"pendingItemRewardCount"):0,List.of());
        var cell=store.config(gameId,ResourceKind.CELL,n(store.player(gameId,playerId),"current_cell_id"));
        var conditions=new ArrayList<QuestConditionVO>();
        boolean spending="RESOURCE_AMOUNT_SUM".equals(s(goal,"progress_mode"));
        boolean staying=EngineStayQuestRules.supports(config);
        if(s(config,"required_cell_tag")!=null)conditions.add(new QuestConditionVO("CURRENT_LOCATION",spending?"当前位于水晶集市商店（购买时必须在此）":Objects.toString(goal.get("location_text"),"当前位于任务指定地点"),staying?n(cell,"id")==n(goal,"target_cell_id"):tag(cell,s(config,"required_cell_tag")) && (!spending || tag(cell,"SHOP"))));
        var timer=store.one("SELECT * FROM game_quest_runtime WHERE player_quest_id=? AND game_id=?",instanceId,gameId);
        if(n(config,"required_min_turns_after_accept")>0)conditions.add(new QuestConditionVO("WAIT_OWN_TURN","接取后达到规定的个人回合间隔",n(store.clock(gameId,playerId),"personal_turn_no")-n(timer,"accepted_personal_turn")>=n(config,"required_min_turns_after_accept")));
        if(config.get("required_attribute_type")!=null)conditions.add(new QuestConditionVO("CURRENT_ATTRIBUTE","当前指定属性达到任务要求",attributes.resolveBestAttribute(gameId,playerId,n(store.player(gameId,playerId),"initial_character_id"),s(config,"required_attribute_type"))>=n(config,"required_attribute_value")));
        if("ANY".equals(s(config,"required_partner_mode")))conditions.add(new QuestConditionVO("CURRENT_PARTNER","当前至少拥有一名伙伴",rewards.partnerCount(gameId,playerId)>0));
        var objectiveViews=new ArrayList<QuestObjectiveVO>();
        for(var g:allGoals){int current=distinct?(states.get(n(g,"_copyId"))?1:0):actualProgress;objectiveViews.add(new QuestObjectiveVO(s(g,"objective_key"),s(g,"text"),current>=n(g,"target_count"),current,(int)n(g,"target_count"),Objects.toString(g.get("unit"),"次"),null,true));}
        if(staying) {
            var stay=stays.view(gameId,playerId,instance,goal);update.setStayState(stay);
            var progressRow=store.optional("SELECT * FROM player_quest_objective_progress WHERE player_quest_id=? AND objective_id=?",instanceId,n(goal,"_copyId"));
            if(actualProgress<0 || actualProgress>2 || (progressRow==null?actualProgress!=0:n(progressRow,"internal_count")!=actualProgress || n(progressRow,"completed_count")!=(actualProgress==2?1:0)))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"014展示进度缺少一致的目标事实");
            conditions.add(new QuestConditionVO("EXCLUDE_ACCEPTING_TURN","接取任务的个人回合不计",stay.currentPersonalTurn()>stay.acceptedPersonalTurn()));
            conditions.add(new QuestConditionVO("COMPLETE_STAY_ELIGIBLE","本个人回合从进入时起未离开市政厅，等待结束核验",stay.eligibleThisTurn()));
        }
        update.applyPresentation(new QuestObjectivePresentation(objectiveViews,conditions,"SUPPORTED",List.of()));
        if(distinct)update.setCheckAttributes(attributeChoices(gameId,playerId,instance,allGoals,states));
        return update;
    }
    private List<QuestCheckAttributeVO> attributeChoices(long game,long player,Map<String,Object> instance,List<Map<String,Object>> goals,Map<Long,Boolean> states) {
        var state=store.state(game);var session=store.one("SELECT * FROM game_session WHERE id=?",game);var p=store.player(game,player);
        var cell=store.config(game,ResourceKind.CELL,n(p,"current_cell_id"));var result=new ArrayList<QuestCheckAttributeVO>();
        for(var goal:goals){boolean done=states.get(n(goal,"_copyId")),eligible="IN_PROGRESS".equals(s(instance,"status")) && !done;String reason=null;
            if(!eligible)reason=done?"ATTRIBUTE_COMPLETED":"QUEST_FINALIZED";
            else if(!"RUNNING".equals(s(session,"status")) || !"MIDDLE".equals(s(state,"phase")) || n(state,"current_player_id")!=player || s(state,"paused_reason")!=null)reason="NOT_ACTIVE_TURN";
            else if(!tag(cell,s(goal,"required_cell_tag")))reason="WRONG_LOCATION";
            else if(rewards.head(game)!=null || !store.rows("SELECT id FROM pending_game_check WHERE game_id=? AND player_id=? AND status='WAITING_ROLL'",game,player).isEmpty())reason="PENDING_BLOCKED";
            else if(n(p,"current_social_points")<n(goal,"social_cost"))reason="SOCIAL_NOT_ENOUGH";
            result.add(new QuestCheckAttributeVO(s(goal,"attribute_type"),done,eligible,reason==null,reason));
        }return result;
    }
    private QuestTriggerResult result(long gameId,long playerId,List<QuestUpdateVO> updates,List<String> logs) {
        var p=store.player(gameId,playerId);return new QuestTriggerResult((int)n(p,"coins"),(int)n(p,"prestige"),updates,logs);
    }
}
