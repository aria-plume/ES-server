package com.ariaplume.es.game.engine.quest;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.pending.PendingQueue;
import com.ariaplume.es.game.engine.review.partnerquests.PartnerQuestReviewService;
import com.ariaplume.es.game.engine.review.expansion.QuestPackRules;
import com.ariaplume.es.history.entity.GameEventLog;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.quest.vo.*;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EngineQuests {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.economy.EconomyReviewService economy;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private PartnerQuestReviewService partnerQuests;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.investigation.TreasureQuests treasureQuests;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.trials.TrialQuests trials;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.skill.PartnerPresentations partnerPresentations;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.resource.EngineInventory inventory;


    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.skill.SkillDispatcher skills;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.reward.RewardSettlementService rewardSettlement;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;
    public static final int MAX_HELD_QUESTS=2;
    public int questLimit(long game,long player){return economy.questLimit(game,player);}
    public boolean hasCapacity(long game,long player){return partnerQuests.hasCapacity(game,player);}
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.reward.EngineItemChoices itemChoices;
    private final EngineStore store;private final EngineFacts facts;private final EngineDecks decks;
    private final PendingQueue rewards;private final EngineAttributes attributes;
    private final EngineStayProgress stays;
    public EngineQuests(EngineStore store,EngineFacts facts,EngineDecks decks,PendingQueue rewards,EngineAttributes attributes,EngineStayProgress stays){
        this.store=store;this.facts=facts;this.decks=decks;this.rewards=rewards;this.attributes=attributes;this.stays=stays;
    }
    public Map<String,Object> active(long gameId,long playerId,long questId) {
        store.admitted(gameId,ResourceKind.QUEST,questId);goals(gameId,questId);
        var q=store.optional("SELECT * FROM player_quest WHERE game_id=? AND player_id=? AND quest_id=? AND status='IN_PROGRESS'",gameId,playerId,questId);
        if(q==null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"任务不在进行中");return q;
    }
    public Map<String,Object> held(long game,long player,long instance) {
        var q=store.optional("SELECT * FROM player_quest WHERE id=? AND game_id=? AND player_id=? AND status IN('IN_PROGRESS','READY_TO_SETTLE','READY_TO_SUBMIT')",instance,game,player);
        if(q==null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"任务实例不属于当前玩家或已结束");
        store.admitted(game,ResourceKind.QUEST,n(q,"quest_id"));goals(game,n(q,"quest_id"));return q;
    }
    public Map<String,Object> goal(long gameId,long questId){
        var config=store.admitted(gameId,ResourceKind.QUEST,questId);
        if(EngineAttributeQuestRules.supports(config))throw goalError(questId,"多目标任务不能退化为MAIN单目标");
        var row=store.optional("SELECT o.*,q.source_id AS parent_source_id FROM game_copy_quest_objective o LEFT JOIN game_copy_quest q ON q.game_id=o.game_id AND q.id=o.parent_copy_id WHERE o.game_id=? AND o.source_id=?",gameId,-questId);
        if(row==null || n(row,"admitted")!=1)throw goalError(questId,"缺少启用的本局目标副本");
        Map<String,Object> goal;
        try{goal=object(row.get("config_json"));}catch(RuntimeException invalid){throw goalError(questId,"目标副本JSON损坏");}
        if(QuestPackRules.supports(s(config,"quest_code"))){
            var expected=QuestPackRules.goal(config);
            if(n(row,"parent_source_id")!=questId || !Objects.equals(s(row,"logical_code"),s(expected,"objective_key")) || store.rows("SELECT id FROM game_copy_quest_objective WHERE game_id=? AND parent_copy_id=?",gameId,n(row,"parent_copy_id")).size()!=1)throw goalError(questId,"未审核任务目标身份不符");
            for(var entry:expected.entrySet()){var actual=goal.get(entry.getKey());if(entry.getValue() instanceof Number num?!(actual instanceof Number a) || a.longValue()!=num.longValue():!Objects.equals(actual,entry.getValue()))throw goalError(questId,"未审核目标规则损坏："+entry.getKey());}
        }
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
        return checkTarget(game,player,instance,attribute,true);
    }
    public Map<String,Object> checkTarget(long game,long player,Map<String,Object> instance,String attribute,boolean lock) {
        partnerQuests.validateAttempt(game,player,instance,attribute);
        var config=store.admitted(game,ResourceKind.QUEST,n(instance,"quest_id"));if(com.ariaplume.es.game.engine.review.trials.TrialQuests.supports(s(config,"quest_code")))trials.validate(game,player,instance,attribute);if(!EngineAttributeQuestRules.supports(config))return null;
        var all=goals(game,n(instance,"quest_id"));var goal=all.stream().filter(g->Objects.equals(attribute,s(g,"attribute_type"))).findFirst().orElseThrow(()->new BusinessException(ErrorCode.PARAM_INVALID,"属性不属于该任务目标"));
        if(targetStates(n(instance,"id"),all,lock).get(n(goal,"_copyId")))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"该属性目标已成功，请选择尚未成功的属性");
        return goal;
    }
    public boolean pendingTargetValid(com.ariaplume.es.rule.check.entity.PendingGameCheck c) {
        var config=store.admitted(c.getGameId(),ResourceKind.QUEST,c.getQuestId());if(!EngineAttributeQuestRules.supports(config))return true;
        var all=goals(c.getGameId(),c.getQuestId());var source=object(c.getPreparationJson());
        return all.stream().anyMatch(g->n(g,"_copyId")==n(source,"objectiveId") && Objects.equals(s(g,"objective_key"),s(source,"objectiveKey")) && Objects.equals(s(g,"attribute_type"),c.getAttributeType())
                && !targetStates(c.getPlayerQuestId(),all,true).get(n(g,"_copyId")));
    }
    public void accept(long gameId,long playerId,long questId) {
        accept(gameId,playerId,questId,false);
    }
    public void accept(long gameId,long playerId,long questId,boolean orangeSkill) {
        acceptBoard(gameId,playerId,questId,orangeSkill,null);
    }
    // 只由已校验并扣费的伙伴主动技能调用；客户端不能自报免付费来源。
    public void acceptFromPartner(com.ariaplume.es.game.engine.partner.PartnerActiveEffect.Context context,long questId) {
        acceptBoard(context.game(),context.player(),questId,false,s(context.skill(),"effect_id"));
    }
    private void acceptBoard(long gameId,long playerId,long questId,boolean orangeSkill,String paidEffect) {
        var config=store.admitted(gameId,ResourceKind.QUEST,questId);var acceptingGoals=goals(gameId,questId);
        var player=store.player(gameId,playerId);var cell=store.config(gameId,ResourceKind.CELL,n(player,"current_cell_id"));
        if(orangeSkill && !skills.questLocationBypass(gameId,playerId))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"任意地点接取资格已失效");
        if(paidEffect==null && !orangeSkill && !tag(cell,"CITY_HALL") && !tag(cell,"QUEST_BOARD") && !tag(cell,"START"))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"当前位置不可接任务");
        if(!hasCapacity(gameId,playerId))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"任务栏已满（上限"+questLimit(gameId,playerId)+"张）");
        var offer=store.optional("SELECT * FROM player_quest_offer WHERE game_id=? AND player_id=0 AND quest_id=?",gameId,questId);
        if(offer==null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"公共任务板没有该任务");
        if(paidEffect==null)facts.resource(gameId,playerId,"SOCIAL",-1,"QUEST_ACCEPT",Map.of("questId",questId));
        var session=store.one("SELECT * FROM game_session WHERE id=?",gameId);
        long instance=store.insert("INSERT INTO player_quest(game_id,player_id,quest_id,progress,status,accepted_round,accepted_turn_seq) VALUES(?,?,?,0,'IN_PROGRESS',?,?)",gameId,playerId,questId,n(session,"current_round"),n(session,"current_turn_seq"));
        long turn=n(store.clock(gameId,playerId),"personal_turn_no");
        long watermark=n(store.one("SELECT COALESCE(MAX(id),0) AS watermark FROM game_event_log WHERE game_id=?",gameId),"watermark");
        store.changed("INSERT INTO game_quest_runtime(player_quest_id,game_id,accepted_personal_turn,accepted_phase,accepted_event_id,remaining_turns) VALUES(?,?,?,?,?,?)",
                instance,gameId,turn,s(store.state(gameId),"phase"),watermark,n(config,"required_max_turns_after_accept")>0?n(config,"required_max_turns_after_accept"):null);
        if(EngineStayQuestRules.supports(config))stays.accepted(gameId,playerId,instance,n(acceptingGoals.get(0),"target_cell_id"));
        decks.lifecycle().transition(gameId,DeckKind.QUEST,n(store.one("SELECT id FROM game_quest_deck WHERE game_id=? AND quest_id=?",gameId,questId),"id"),"OFFER","HELD",Map.of("player_quest_id",instance,"owner_player_id",playerId));
        publicOperations.questAccepted(gameId,playerId,offer,n(store.one("SELECT id FROM game_quest_deck WHERE game_id=? AND player_quest_id=? AND status='HELD'",gameId,instance),"id"),instance,orangeSkill);
        store.changed("DELETE FROM player_quest_offer WHERE id=? AND game_id=?",n(offer,"id"),gameId);
        GameOperationEventScope.current().markQuestAccepted(instance);
        facts.event(gameId,playerId,"QUEST_ACCEPTED","PLAYER_QUEST",instance,"QUEST",questId,"SUCCESS","QUEST_STATUS",null,Map.of("playerQuestId",instance,"questId",questId,"questCode",s(config,"quest_code"),"source",paidEffect!=null?paidEffect:orangeSkill?"ORANGE_FEATHER_SKILL":"MANUAL"));
        for(var candidate:decks.replenishQuests(gameId))facts.event(gameId,playerId,"QUEST_OFFER_REVEALED","QUEST_OFFER",n(candidate,"offerId"),"QUEST",n(candidate,"questId"),"SUCCESS","CARD_STATUS",null,candidate);
    }
    public void acceptStorybook(long gameId,long playerId,long questId,long cardId){
        acceptReward(gameId,playerId,questId,cardId,"STORYBOOK");
    }
    public void acceptReward(long gameId,long playerId,long questId,long cardId,String source){
        var config=store.admitted(gameId,ResourceKind.QUEST,questId);var acceptingGoals=goals(gameId,questId);
        if(!PartnerQuestReviewService.slotFree(config) && !hasCapacity(gameId,playerId))throw new BusinessException(ErrorCode.GAME_REWARD_CAPACITY,"任务栏已满（上限"+questLimit(gameId,playerId)+"张）");
        if(!store.rows("SELECT id FROM player_quest WHERE game_id=? AND player_id=? AND quest_id=? AND status IN('IN_PROGRESS','READY_TO_SETTLE','READY_TO_SUBMIT')",gameId,playerId,questId).isEmpty())throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"已经持有该任务");
        if(store.optional("SELECT id FROM game_quest_deck WHERE game_id=? AND id=? AND quest_id=? AND owner_player_id=? AND status='PENDING'",gameId,cardId,questId,playerId)==null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"任务候选实卡已变化");
        var session=store.one("SELECT * FROM game_session WHERE id=?",gameId);long turn=n(store.clock(gameId,playerId),"personal_turn_no");
        long instance=store.insert("INSERT INTO player_quest(game_id,player_id,quest_id,progress,status,accepted_round,accepted_turn_seq) VALUES(?,?,?,0,'IN_PROGRESS',?,?)",gameId,playerId,questId,n(session,"current_round"),n(session,"current_turn_seq"));
        long watermark=n(store.one("SELECT COALESCE(MAX(id),0) AS watermark FROM game_event_log WHERE game_id=?",gameId),"watermark");
        store.changed("INSERT INTO game_quest_runtime(player_quest_id,game_id,accepted_personal_turn,accepted_phase,accepted_event_id,remaining_turns) VALUES(?,?,?,?,?,?)",instance,gameId,turn,s(store.state(gameId),"phase"),watermark,n(config,"required_max_turns_after_accept")>0?n(config,"required_max_turns_after_accept"):null);
        if(EngineStayQuestRules.supports(config))stays.accepted(gameId,playerId,instance,n(acceptingGoals.get(0),"target_cell_id"));
        decks.lifecycle().transition(gameId,DeckKind.QUEST,cardId,"PENDING","HELD",Map.of("player_quest_id",instance,"owner_player_id",playerId));
        GameOperationEventScope.current().markQuestAccepted(instance);
        com.ariaplume.es.history.service.GameOperationEventScope.current().rewardDisplay().acquire(playerId,"QUEST",instance,questId,cardId,source);
        facts.event(gameId,playerId,"QUEST_ACCEPTED","PLAYER_QUEST",instance,"QUEST",questId,"SUCCESS","QUEST_STATUS",null,Map.of("playerQuestId",instance,"questId",questId,"questCode",s(config,"quest_code"),"source",source));
    }
    public void validateLocation(long gameId,long playerId,Map<String,Object> instance) {
        var config=store.admitted(gameId,ResourceKind.QUEST,n(instance,"quest_id"));goals(gameId,n(instance,"quest_id"));
        if(com.ariaplume.es.game.engine.review.trials.TrialQuests.supports(s(config,"quest_code"))){trials.validate(gameId,playerId,instance,null);return;}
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
        if(Set.of("QUEST_COMPLETED","QUEST_ACCEPTED","QUEST_TARGETS_ACHIEVED","QUEST_ABANDONED","QUEST_TERMINATED").contains(event.getEventType()))return result(gameId,playerId,updates,logs);
        var metadata=object(event.getMetadata());
        for(var instance:store.rows("SELECT * FROM player_quest WHERE game_id=? AND player_id=? AND status='IN_PROGRESS' ORDER BY id",gameId,playerId)) {
            long instanceId=n(instance,"id"),questId=n(instance,"quest_id");
            var scope=GameOperationEventScope.current();if(scope!=null && scope.excludesQuest(instanceId) && !(QuestPackRules.EVENT.equals(event.getEventType()) && n(metadata,"playerQuestId")==instanceId && "QUEST_PACK".equals(s(metadata,"source"))))continue;
            var config=store.admitted(gameId,ResourceKind.QUEST,questId);var allGoals=goals(gameId,questId);
            boolean pack=QuestPackRules.supports(s(config,"quest_code"));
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
            if(pack && (!QuestPackRules.EVENT.equals(event.getEventType()) || !"QUEST_PACK".equals(s(metadata,"source")) || n(metadata,"playerQuestId")!=instanceId || n(metadata,"questId")!=questId || !s(config,"quest_code").equals(s(metadata,"questCode")) || !Objects.equals(event.getObjectId(),questId) || !Objects.equals(event.getTargetId(),instanceId) || !"PLAYER_QUEST".equals(event.getTargetType()) || !Objects.equals(event.getOperationId(),s(metadata,"sourceOperationId")) || !(metadata.get("units") instanceof Number count) || count.longValue()<=0 || count.longValue()>Integer.MAX_VALUE))continue;
            if(PartnerQuestReviewService.CODES.contains(s(config,"quest_code"))
                    && (!("QUEST_RESOURCE_PAID".equals(event.getEventType())?"QUEST_PAYMENT":"PARTNER_QUEST").equals(s(metadata,"source")) || n(metadata,"playerQuestId")!=instanceId
                    || n(metadata,"questId")!=questId || !PartnerQuestReviewService.eventType(config).equals(event.getEventType())))continue;
            if("CHECK_RESOLVED".equals(event.getEventType()) && metadata.get("playerQuestId")==null)continue;
            if(metadata.get("playerQuestId")!=null && n(metadata,"playerQuestId")!=instanceId)continue;
            if(distinct && !matchesAttributeFact(event,instance,goal,metadata))continue;
            if(EngineOrdinaryQuestRules.supports(config) && !matchesOrdinaryFact(event,instance,goal,metadata))continue;
            if(!pack){
            String required=s(config,"required_cell_tag");
            if(required!=null && !eventTags(metadata).contains(required))continue;
            long ownTurn=n(metadata,"personalTurnNo");
            if(ownTurn-n(timer,"accepted_personal_turn")<n(config,"required_min_turns_after_accept"))continue;
            if(s(config,"required_attribute_type")!=null && n(object(metadata.get("effectiveAttributes")),s(config,"required_attribute_type").toLowerCase(Locale.ROOT))<n(config,"required_attribute_value"))continue;
            if("ANY".equals(s(config,"required_partner_mode")) && n(metadata,"ownedPartnerCount")==0)continue;
            if(s(config,"required_item_category")!=null && !Objects.equals(s(config,"required_item_category"),s(metadata,"itemCategory")))continue;
            }
            }
            int increment=pack?Math.toIntExact(n(metadata,"units")):1;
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
            }else {progress=(int)Math.min(n(goal,"target_count"),n(instance,"progress")+(long)increment);complete=progress>=n(goal,"target_count");if(pack && "OFFICIAL_QUEST_030".equals(s(config,"quest_code")) && Boolean.TRUE.equals(metadata.get("forceComplete"))){if(n(metadata,"targetSteps")!=8 || n(metadata,"lowestMind")>=2 || progress<8)throw goalError(questId,"八步提前达标证据不完整");complete=true;}}
            store.changed("UPDATE player_quest SET progress=?,status=?,completed_at=NULL WHERE id=? AND status='IN_PROGRESS'",progress,complete?"READY_TO_SUBMIT":"IN_PROGRESS",instanceId);
            if(!distinct) {
                store.jdbc().update("INSERT IGNORE INTO player_quest_objective_progress(player_quest_id,objective_id,completed_count,internal_count) VALUES(?,?,0,0)",instanceId,objectiveId);
                store.changed("UPDATE player_quest_objective_progress SET internal_count=?,completed_count=? WHERE player_quest_id=? AND objective_id=?",progress,complete?1:0,instanceId,objectiveId);
            }
            if(complete) {
                int margin=0;
                if(!pack && (n(config,"reward_coin_per_margin")!=0 || n(config,"reward_prestige_per_margin")!=0)) {
                    if(!"CHECK_RESOLVED".equals(event.getEventType()) || !(metadata.get("finalValue") instanceof Number))throw new BusinessException(ErrorCode.GAME_RULE_DEPENDENCY_MISSING,"边际奖励缺少权威判定最终值");
                    int base=(int)(config.get("reward_margin_base")==null?n(metadata,"difficulty"):n(config,"reward_margin_base"));
                    margin=Math.max(0,(int)n(metadata,"finalValue")-base);
                    if(config.get("reward_margin_cap")!=null)margin=Math.min(margin,Math.max(0,(int)n(config,"reward_margin_cap")));
                }
                int coins=Math.toIntExact(n(config,"reward_coins")+margin*n(config,"reward_coin_per_margin")),prestige=Math.toIntExact(n(config,"reward_prestige")+margin*n(config,"reward_prestige_per_margin")),items=Math.toIntExact(n(config,"reward_item_count"));
                if(pack){if(metadata.containsKey("baseCoins"))coins=packReward(metadata,"baseCoins");if(metadata.containsKey("basePrestige"))prestige=packReward(metadata,"basePrestige");if(metadata.containsKey("baseItems"))items=packReward(metadata,"baseItems");}
                var plan=rewardSettlement.prepare(gameId,playerId,"QUEST_REWARD",Map.of("COINS",coins,"PRESTIGE",prestige,"ITEM_COUNT",items),Map.of("playerQuestId",instanceId,"questId",questId));
                plan=economy.freezeQuestDelivery(plan);
                var partnerRewards=partnerPresentations.rewards(plan);int partnerCoins=partnerRewards.stream().mapToInt(r->(int)n(r,"coinsGranted")).sum();
                var frozen=new LinkedHashMap<String,Object>(Map.<String,Object>of("playerQuestId",instanceId,"questId",questId,"questCode",s(config,"quest_code"),"coins",plan.adjusted().get("COINS")-partnerCoins,"prestige",plan.adjusted().get("PRESTIGE"),"itemCount",plan.adjusted().get("ITEM_COUNT"),"partnerCoins",partnerCoins));
                frozen.put("rewardPlan",plan);
                if(pack)frozen.put("packEvidence",new LinkedHashMap<>(metadata));
                frozen.put("partnerRewards",partnerRewards);
                rewardSettlement.commitPlan(gameId,playerId,plan);
                frozen.put("rewardCandidateCount",plan.adjusted().getOrDefault("CANDIDATE_COUNT",1));
                long turn=n(store.clock(gameId,playerId),"personal_turn_no");String phase=s(store.state(gameId),"phase");
                frozen.put("submissionProtocolVersion",1);frozen.put("achievedPersonalTurn",turn);frozen.put("achievedPhase",phase);
                frozen.put("earliestSubmitPersonalTurn",turn+("END".equals(phase)?1:0));frozen.put("evidenceEventId",event.getId());
                frozen.put("margin",margin);frozen.put("lockedObjectiveKeys",allGoals.stream().map(g->s(g,"objective_key")).toList());
                store.changed("UPDATE game_quest_runtime SET settlement_json=? WHERE player_quest_id=? AND game_id=?",json(frozen),instanceId,gameId);
                facts.event(gameId,playerId,"QUEST_TARGETS_ACHIEVED","PLAYER_QUEST",instanceId,"QUEST",questId,"READY_TO_SUBMIT","QUEST_STATUS",null,Map.of("evidenceEventId",event.getId(),"earliestSubmitPersonalTurn",n(frozen,"earliestSubmitPersonalTurn")));
                logs.add("任务「"+s(config,"quest_name")+"」目标已锁定，等待主动提交，尚未发奖。");
            }
            updates.add(snapshot(gameId,playerId,instanceId));
            }
        }
        return result(gameId,playerId,updates,logs);
    }
    private int packReward(Map<String,Object> metadata,String key){var raw=metadata.get(key);if(!(raw instanceof Integer || raw instanceof Long) || ((Number)raw).longValue()<0 || ((Number)raw).longValue()>Integer.MAX_VALUE)throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"任务基础奖励证据损坏");return ((Number)raw).intValue();}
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
        // 循环后的实卡可以已有新主人；提交事实应核对未改写的历史实例，而非当前实卡占用。
        String ownership="";
        return Objects.equals(s(goal,"item_category"),s(data,"itemCategory")) && !store.rows("SELECT p.id FROM player_item p JOIN game_item_card c ON c.id=p.item_card_id AND c.game_id=p.game_id AND c.item_id=p.item_id WHERE p.id=? AND p.item_card_id=? AND p.game_id=? AND p.player_id=? AND p.item_id=? AND p.location='DISCARD'"+ownership,n(data,"playerItemId"),n(data,"gameItemCardId"),event.getGameId(),event.getPlayerId(),event.getObjectId()).isEmpty();
    }
    private List<String> eventTags(Map<String,Object> metadata){return Arrays.stream(Objects.toString(metadata.get("cellTags"),"").split(",")).map(String::trim).toList();}
    public void settleFrozen(long gameId,long playerId,Map<String,Object> frozen) {
        // 旧END效果只迁移未领奖快照，绝不在自动阶段兑现或重发历史奖励。
        long instance=n(frozen,"playerQuestId");
        var q=store.one("SELECT * FROM player_quest WHERE id=? AND game_id=? AND player_id=?",instance,gameId,playerId);
        if("READY_TO_SETTLE".equals(s(q,"status"))) {
            var converted=submissionSnapshot(gameId,playerId,q);
            store.changed("UPDATE game_quest_runtime SET settlement_json=? WHERE player_quest_id=? AND game_id=?",json(converted),instance,gameId);
            store.changed("UPDATE player_quest SET status='READY_TO_SUBMIT',completed_at=NULL WHERE id=? AND status='READY_TO_SETTLE'",instance);
            var affected=new com.ariaplume.es.game.entity.GamePlayer();affected.setId(playerId);affected.setUserId(n(store.player(gameId,playerId),"user_id"));
            GameOperationEventScope.current().collect(affected,result(gameId,playerId,List.of(snapshot(gameId,playerId,instance)),List.of("旧待领奖任务已转为主动提交，不自动发奖。")));
        }
    }
    public QuestSettlementVO submitQuest(long gameId,long playerId,long instance) {
        var q=held(gameId,playerId,instance);String reason=submissionReason(gameId,playerId,q);
        if(reason!=null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"不能提交任务："+com.ariaplume.es.common.localization.ChineseTextMapper.questSubmissionReasonText(reason));
        var frozen=submissionSnapshot(gameId,playerId,q);
        if(treasureQuests.suppress(gameId,playerId,n(q,"quest_id")))frozen=suppressReward(frozen);
        store.changed("UPDATE player_quest SET status='COMPLETED',completed_at=CURRENT_TIMESTAMP WHERE id=? AND game_id=? AND player_id=? AND status=?",instance,gameId,playerId,s(q,"status"));
        payout(gameId,playerId,frozen);
        if(!Boolean.TRUE.equals(frozen.get("rewardSuppressed")))itemChoices.lockStorybooks(gameId,playerId,instance);
        var actual=object(store.one("SELECT settlement_json FROM game_quest_runtime WHERE player_quest_id=?",instance).get("settlement_json"));
        var p=store.player(gameId,playerId);
        return new QuestSettlementVO(instance,n(q,"quest_id"),(int)(n(actual,"coins")+n(actual,"partnerCoins")),(int)n(actual,"prestige"),(int)n(actual,"partnerCoins"),(int)n(p,"coins"),(int)n(p,"prestige"),(int)n(actual,"pendingItemRewardCount"));
    }
    private void payout(long gameId,long playerId,Map<String,Object> frozen) {
        long instance=n(frozen,"playerQuestId"),questId=n(frozen,"questId");
        // 同局任务牌只可从 HELD 进入一次弃牌；重复结算在资源写入之前失败。
        discard(gameId,questId,instance,playerId,"COMPLETED");
        var source=Map.<String,Object>of("playerQuestId",instance,"questId",questId,"questCode",s(frozen,"questCode"),"rewardSuppressed",Boolean.TRUE.equals(frozen.get("rewardSuppressed")));
        rewardSettlement.payFrozenQuest(gameId,playerId,frozen);
        partnerPresentations.rewards(gameId,playerId,com.ariaplume.es.game.engine.skill.PartnerPresentations.frozenRewards(frozen),Map.of("playerQuestId",instance,"questId",questId));
        int pendingRewards=rewardSettlement.payFrozenCards(gameId,playerId,frozen);

        var actual=new LinkedHashMap<String,Object>(frozen);actual.put("pendingItemRewardCount",pendingRewards);
        store.changed("UPDATE game_quest_runtime SET settlement_json=? WHERE player_quest_id=? AND game_id=?",json(actual),instance,gameId);
        facts.event(gameId,playerId,"QUEST_COMPLETED","PLAYER_QUEST",instance,"QUEST",questId,"SUCCESS","QUEST_STATUS",null,source);
        var affected=new com.ariaplume.es.game.entity.GamePlayer();affected.setId(playerId);affected.setUserId(n(store.player(gameId,playerId),"user_id"));
        GameOperationEventScope.current().collect(affected,result(gameId,playerId,List.of(snapshot(gameId,playerId,instance)),List.of("任务提交成功，冻结奖励已结算。")));
    }
    private boolean ready(Map<String,Object> q){return Set.of("READY_TO_SUBMIT","READY_TO_SETTLE").contains(s(q,"status"));}
    private Map<String,Object> suppressReward(Map<String,Object> frozen){
        var actual=new LinkedHashMap<>(frozen);actual.put("rewardBeforeSuppression",new LinkedHashMap<>(frozen));actual.put("rewardSuppressed",true);
        for(String key:List.of("coins","prestige","itemCount","partnerCoins","pendingItemRewardCount"))actual.put(key,0);
        actual.put("partnerRewards",List.of());
        var old=object(frozen.get("rewardPlan"));if(old!=null){var plan=new LinkedHashMap<>(old);var adjusted=new LinkedHashMap<String,Object>();object(old.get("adjusted")).forEach((key,value)->adjusted.put(key,0));plan.put("adjusted",adjusted);plan.put("cards",List.of());plan.put("suppressedBy","OFFICIAL_QUEST_072");actual.put("rewardPlan",plan);}
        return actual;
    }
    public Map<String,Object> submissionSnapshot(long game,long player,Map<String,Object> q) {
        var r=store.one("SELECT settlement_json FROM game_quest_runtime WHERE game_id=? AND player_quest_id=?",game,n(q,"id"));
        if(r.get("settlement_json")==null)throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"任务缺少达成奖励快照");
        var f=new LinkedHashMap<>(object(r.get("settlement_json")));
        for(String key:List.of("playerQuestId","questId","coins","prestige","itemCount","partnerCoins"))if(!(f.get(key) instanceof Number value) || value.longValue()<0)throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"任务奖励快照损坏："+key);
        if(n(f,"playerQuestId")!=n(q,"id") || n(f,"questId")!=n(q,"quest_id") || !(f.get("questCode") instanceof String code) || code.isBlank())throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"任务奖励快照归属或配置身份错误");
        if("READY_TO_SETTLE".equals(s(q,"status")) && !f.containsKey("submissionProtocolVersion")) {
            // 从历史消费事实恢复达成回合；不依据当前地点、伙伴或公共模板重算奖励。
            var proof=store.optional("SELECT e.* FROM quest_event_consumption c JOIN game_event_log e ON e.id=c.event_id WHERE c.player_quest_id=? AND e.game_id=? AND e.player_id=? ORDER BY e.id DESC LIMIT 1",n(q,"id"),game,player);
            if(proof==null)throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"旧待领奖任务缺少达成事件，需人工核验");
            var meta=object(proof.get("metadata"));if(!(meta.get("personalTurnNo") instanceof Number))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"旧达成事件缺少个人回合依据");
            long turn=n(meta,"personalTurnNo");boolean end=Set.of("TURN_ENDED","TURN_COMPLETED").contains(s(proof,"event_type"));
            f.put("submissionProtocolVersion",1);f.put("achievedPersonalTurn",turn);f.put("achievedPhase",end?"END":"MIDDLE");f.put("earliestSubmitPersonalTurn",turn+(end?1:0));f.put("evidenceEventId",n(proof,"id"));
        }
        if(n(f,"submissionProtocolVersion")!=1 || !(f.get("achievedPersonalTurn") instanceof Number) || !(f.get("earliestSubmitPersonalTurn") instanceof Number) || n(f,"earliestSubmitPersonalTurn")<n(f,"achievedPersonalTurn") || n(f,"evidenceEventId")<=0)throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"任务缺少完整主动提交依据");
        return f;
    }
    public String submissionReason(long game,long player,Map<String,Object> q) {
        if(!ready(q))return "IN_PROGRESS".equals(s(q,"status"))?"TARGETS_NOT_ACHIEVED":"QUEST_FINALIZED";
        var f=submissionSnapshot(game,player,q);var engine=store.state(game);var session=store.one("SELECT status FROM game_session WHERE id=?",game);
        if(!"RUNNING".equals(s(session,"status")))return "GAME_NOT_RUNNING";
        if(n(engine,"current_player_id")!=player)return "NOT_OWN_TURN";
        if(s(engine,"paused_reason")!=null)return "GAME_PAUSED";
        if(!"MIDDLE".equals(s(engine,"phase")))return "NOT_MIDDLE_PHASE";
        if(n(store.clock(game,player),"personal_turn_no")<n(f,"earliestSubmitPersonalTurn"))return "PERSONAL_TURN_NOT_REACHED";
        if(!store.rows("SELECT id FROM pending_game_check WHERE game_id=? AND player_id=? AND status='WAITING_ROLL'",game,player).isEmpty())return "CHECK_ROLL_PENDING";
        if(rewards.head(game)!=null)return "PENDING_REWARD_BLOCKED";
        return null;
    }
    public boolean hasActivePartner(long gameId,long playerId,String code) {
        return store.rows("SELECT partner_id FROM player_partner WHERE game_id=? AND player_id=? AND status='ACTIVE'",gameId,playerId).stream()
                .anyMatch(p->code.equals(s(store.admitted(gameId,ResourceKind.PARTNER,n(p,"partner_id")),"partner_code")));
    }
    public void terminate(long gameId,long playerId,long questId,boolean voluntary,String reason) {
        var instance=voluntary?store.optional("SELECT * FROM player_quest WHERE game_id=? AND player_id=? AND quest_id=? AND status IN('IN_PROGRESS','READY_TO_SETTLE','READY_TO_SUBMIT')",gameId,playerId,questId):active(gameId,playerId,questId);
        if(instance==null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"任务已经结束");
        if(voluntary)facts.resource(gameId,playerId,"PRESTIGE",-1,"QUEST_ABANDON",Map.of("playerQuestId",n(instance,"id")));
        store.changed("UPDATE player_quest SET status='FAILED',completed_at=CURRENT_TIMESTAMP WHERE id=? AND status=?",n(instance,"id"),s(instance,"status"));
        store.changed("UPDATE game_quest_runtime SET terminal_reason=? WHERE player_quest_id=?",reason,n(instance,"id"));
        discard(gameId,questId,n(instance,"id"),playerId,voluntary?"ABANDONED":"TERMINATED");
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
    private void discard(long gameId,long questId,long instance,long player,String reason) {
        decks.lifecycle().discard(gameId,DeckKind.QUEST,n(store.one("SELECT id FROM game_quest_deck WHERE game_id=? AND quest_id=?",gameId,questId),"id"),"HELD",player,reason,Map.of("playerQuestId",instance));
    }
    public QuestUpdateVO snapshot(long gameId,long playerId,long instanceId) {
        var instance=store.one("SELECT * FROM player_quest WHERE id=? AND game_id=? AND player_id=?",instanceId,gameId,playerId);
        var config=store.admitted(gameId,ResourceKind.QUEST,n(instance,"quest_id"));var allGoals=goals(gameId,n(config,"id"));var goal=allGoals.get(0);
        boolean distinct="DISTINCT_TARGET".equals(s(goal,"progress_mode"));
        var states=distinct?targetStates(instanceId,allGoals,false):Map.<Long,Boolean>of();
        int actualProgress=distinct?(int)states.values().stream().filter(Boolean::booleanValue).count():(int)n(instance,"progress");
        var runtime=store.one("SELECT settlement_json FROM game_quest_runtime WHERE player_quest_id=? AND game_id=?",instanceId,gameId);
        boolean complete="COMPLETED".equals(s(instance,"status"));boolean locked=ready(instance);
        if(complete && distinct && actualProgress!=allGoals.size())throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"完成任务缺少三项真实成功目标");
        var settled=locked?submissionSnapshot(gameId,playerId,instance):runtime.get("settlement_json")==null?Map.<String,Object>of():object(runtime.get("settlement_json"));
        if(complete && settled.isEmpty())throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"任务缺少最终奖励事实快照");
        // 伙伴任务的模板阈值由专项判定消费，任务展示与达标统一取冻结的单目标次数。
        int total=Math.toIntExact(n((PartnerQuestReviewService.CODES.contains(s(config,"quest_code")) || QuestPackRules.supports(s(config,"quest_code")))?goal:config,"target_count"));
        if("OFFICIAL_QUEST_030".equals(s(config,"quest_code")))total=locked || complete?Math.toIntExact(n(object(settled.get("packEvidence")),"targetSteps")):attributes.calculate(gameId,playerId).lowestMind()<2?8:12;
        var update=new QuestUpdateVO(instanceId,n(config,"id"),s(config,"quest_name"),actualProgress,total,locked?"READY_TO_SUBMIT":s(instance,"status"),
                complete?(int)(n(settled,"coins")+n(settled,"partnerCoins")):0,complete?(int)n(settled,"prestige"):0,complete?(int)n(settled,"pendingItemRewardCount"):0,List.of());
        var cell=store.config(gameId,ResourceKind.CELL,n(store.player(gameId,playerId),"current_cell_id"));
        var conditions=new ArrayList<QuestConditionVO>();
        boolean spending="RESOURCE_AMOUNT_SUM".equals(s(goal,"progress_mode"));
        boolean staying=EngineStayQuestRules.supports(config);
        boolean forest=QuestPackRules.forestCheck(config);
        String place=forest?"当前位于"+QuestPackRules.FOREST:Objects.toString(goal.get("location_text"),"当前位于任务指定地点");
        if(s(config,"required_cell_tag")!=null)conditions.add(new QuestConditionVO("CURRENT_LOCATION",spending?"当前位于水晶集市商店（购买时必须在此）":place,staying?n(cell,"id")==n(goal,"target_cell_id"):questLocationMatches(config,cell) && (!spending || tag(cell,"SHOP"))));
        var timer=store.one("SELECT * FROM game_quest_runtime WHERE player_quest_id=? AND game_id=?",instanceId,gameId);
        if(n(config,"required_min_turns_after_accept")>0)conditions.add(new QuestConditionVO("WAIT_OWN_TURN","接取后达到规定的个人回合间隔",n(store.clock(gameId,playerId),"personal_turn_no")-n(timer,"accepted_personal_turn")>=n(config,"required_min_turns_after_accept")));
        if(config.get("required_attribute_type")!=null)conditions.add(new QuestConditionVO("CURRENT_ATTRIBUTE","当前指定属性达到任务要求",attributes.resolveBestAttribute(gameId,playerId,n(store.player(gameId,playerId),"initial_character_id"),s(config,"required_attribute_type"))>=n(config,"required_attribute_value")));
        if("ANY".equals(s(config,"required_partner_mode")))conditions.add(new QuestConditionVO("CURRENT_PARTNER","当前至少拥有一名伙伴",inventory.realPartnerCount(gameId,playerId)>0));
        var objectiveViews=new ArrayList<QuestObjectiveVO>();
        for(var g:allGoals){int current=distinct?(states.get(n(g,"_copyId"))?1:0):actualProgress;int objectiveTarget="OFFICIAL_QUEST_030".equals(s(config,"quest_code"))?total:(int)n(g,"target_count");objectiveViews.add(new QuestObjectiveVO(s(g,"objective_key"),forest?s(QuestPackRules.presentation(config),"description"):s(g,"text"),current>=objectiveTarget,current,objectiveTarget,Objects.toString(g.get("unit"),"次"),null,true));}
        if(staying) {
            var stay=stays.view(gameId,playerId,instance,goal);update.setStayState(stay);
            var progressRow=store.optional("SELECT * FROM player_quest_objective_progress WHERE player_quest_id=? AND objective_id=?",instanceId,n(goal,"_copyId"));
            if(actualProgress<0 || actualProgress>2 || (progressRow==null?actualProgress!=0:n(progressRow,"internal_count")!=actualProgress || n(progressRow,"completed_count")!=(actualProgress==2?1:0)))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"014展示进度缺少一致的目标事实");
            conditions.add(new QuestConditionVO("EXCLUDE_ACCEPTING_TURN","接取任务的个人回合不计",stay.currentPersonalTurn()>stay.acceptedPersonalTurn()));
            conditions.add(new QuestConditionVO("COMPLETE_STAY_ELIGIBLE","本个人回合从进入时起未离开市政厅，等待结束核验",stay.eligibleThisTurn()));
        }
        update.applyPresentation(new QuestObjectivePresentation(objectiveViews,conditions,"SUPPORTED",List.of()));
        if(distinct)update.setCheckAttributes(attributeChoices(gameId,playerId,instance,allGoals,states));
        boolean protocol=locked || n(settled,"submissionProtocolVersion")==1;
        String reason=submissionReason(gameId,playerId,instance);
        update.setSubmission(new QuestSubmissionVO(1,protocol,protocol?n(settled,"achievedPersonalTurn"):null,protocol?n(settled,"earliestSubmitPersonalTurn"):null,reason==null,reason,
                protocol?new QuestSubmissionVO.RewardPreview((int)n(settled,"coins"),(int)n(settled,"prestige"),(int)n(settled,"partnerCoins"),(int)n(settled,"itemCount")):null,
                complete?new QuestSubmissionVO.RewardPaid((int)(n(settled,"coins")+n(settled,"partnerCoins")),(int)n(settled,"prestige"),(int)n(settled,"partnerCoins"),(int)n(settled,"pendingItemRewardCount")):null));
        return update;
    }
    private boolean questLocationMatches(Map<String,Object> config,Map<String,Object> cell){return "OFFICIAL_QUEST_040".equals(s(config,"quest_code"))?Set.of("TWILIGHT_CASTLE","SWEET_APPLE_ACRES","SUGARCUBE_CORNER","FLUTTERSHY_COTTAGE","RAINBOW_DASH_HOUSE","FASHION_SHOP").stream().anyMatch(t->tag(cell,t)):tag(cell,s(config,"required_cell_tag"));}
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
