package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.quest.EngineQuests;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.reward.EngineRewards;
import com.ariaplume.es.game.vo.*;
import com.ariaplume.es.quest.entity.PlayerQuestDetail;
import com.ariaplume.es.quest.service.impl.PlayerQuestQueryServiceImpl;
import com.ariaplume.es.quest.vo.*;
import com.ariaplume.es.partner.vo.*;
import com.ariaplume.es.shop.vo.*;
import org.springframework.stereotype.Service;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 只读适配层：全部局内牌面来自副本，账号昵称仍属于账号域。
@Service
@org.springframework.transaction.annotation.Transactional(readOnly=true,isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
public class EngineQueries {
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;
    private final EngineStore store;
    private final CurrentUserProvider users;
    private final EngineAttributes attributes;
    private final EngineRewards rewards;
    private final EngineQuests quests;
    private final com.ariaplume.es.game.engine.connection.EngineConnectionPolicy connectionPolicy;
    private final com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper pending;
    private final com.ariaplume.es.game.engine.check.EngineRerolls rerolls;
    private final com.ariaplume.es.game.engine.resource.EngineDecks decks;
    private final com.ariaplume.es.game.engine.map.EngineMapRules maps;
    @org.springframework.beans.factory.annotation.Autowired
    private com.ariaplume.es.map.service.MapService mapService;
    private static final JsonMapper DETAILS=JsonMapper.builder().propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();

    public EngineQueries(EngineStore store,CurrentUserProvider users,EngineAttributes attributes,EngineRewards rewards,EngineQuests quests,com.ariaplume.es.game.engine.connection.EngineConnectionPolicy connectionPolicy,com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper pending,com.ariaplume.es.game.engine.check.EngineRerolls rerolls,com.ariaplume.es.game.engine.resource.EngineDecks decks,com.ariaplume.es.game.engine.map.EngineMapRules maps) {
        this.store=store;this.users=users;this.attributes=attributes;this.rewards=rewards;this.quests=quests;this.connectionPolicy=connectionPolicy;
        this.pending=pending;this.rerolls=rerolls;this.decks=decks;this.maps=maps;
    }
    public long authorize(long gameId,String authorization) {
        long userId=users.getCurrentUserId(authorization);
        var p=store.optional("SELECT id FROM game_player WHERE game_id=? AND user_id=?",gameId,userId);
        if(p==null)throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED);
        publicOperations.authorizePlayer(gameId,n(p,"id"));
        store.state(gameId);return n(p,"id");
    }
    public void own(long gameId,long playerId,String authorization) {
        if(authorize(gameId,authorization)!=playerId)throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED,"只能操作自己的玩家");
    }
    public PlayerViewResponse view(long gameId,long viewer) {
        var state=store.state(gameId);var session=store.one("SELECT * FROM game_session WHERE id=?",gameId);
        var list=new ArrayList<PlayerViewPlayerVO>();
        for(var p:store.rows("SELECT p.*,u.nickname FROM game_player p JOIN app_user u ON u.id=p.user_id WHERE p.game_id=? ORDER BY turn_order,p.id",gameId)) {
            var c=store.admitted(gameId,ResourceKind.CHARACTER,n(p,"initial_character_id"));
            var cell=store.config(gameId,ResourceKind.CELL,n(p,"current_cell_id"));
            var a=attributes.calculate(gameId,n(p,"id")).highest();
            list.add(new PlayerViewPlayerVO(n(p,"id"),n(p,"user_id"),n(c,"id"),s(c,"code"),s(c,"name"),s(c,"title"),s(c,"skill_name"),s(c,"skill_text"),s(c,"skill_effect_id"),
                    (int)n(p,"turn_order"),n(cell,"id"),s(cell,"cell_code"),s(cell,"cell_name"),(int)n(p,"coins"),(int)n(p,"prestige"),rewards.equivalentPrestige(gameId,n(p,"id")),
                    (int)n(p,"current_speed_points"),(int)n(p,"current_social_points"),(int)n(p,"is_connected"),s(p,"nickname"),
                    new EffectiveAttributesVO(a.get("strength"),a.get("speed"),a.get("social"),a.get("charm"),a.get("magic"),a.get("mind"))));
            list.get(list.size()-1).setActiveItemEffects(activeItemEffects(gameId,n(p,"id")));
        }
        var response=new PlayerViewResponse(gameId,n(session,"map_config_id"),s(session,"status"),(int)n(session,"current_round"),n(session,"current_turn_user_id"),n(session,"current_turn_seq"),n(session,"state_version"),session.get("winner_user_id")==null?null:n(session,"winner_user_id"),list);
        var extra=new LinkedHashMap<String,Object>();extra.put("engineVersion",s(state,"engine_version"));extra.put("batchId",s(state,"batch_id"));extra.put("connectionPolicy",connectionPolicy.view());extra.put("movementRulesVersion",2);extra.put("questSubmissionVersion",1);
        if(EngineAdmission.partnerRecruitment(state))extra.put("partnerRecruitmentVersion",1);
        if(EngineAdmission.serverDice(state))extra.put("serverDiceVersion",1);
        extra.put("phase",s(state,"phase"));extra.put("phaseCursor",n(state,"phase_cursor"));extra.put("personalTurnNo",n(store.clock(gameId,viewer),"personal_turn_no"));
        extra.put("isExtraTurn",n(state,"is_extra")==1);extra.put("pausedReason",s(state,"paused_reason"));extra.put("currentPlayerId",n(state,"current_player_id"));
        extra.put("personalTurns",store.rows("SELECT player_id,personal_turn_no FROM game_player_runtime WHERE game_id=? ORDER BY player_id",gameId).stream().map(r->Map.of("playerId",n(r,"player_id"),"personalTurnNo",n(r,"personal_turn_no"))).toList());
        if(decks.publicShop(gameId)){
            var shared=shopAtCell(gameId,null);extra.put("publicShop",shared);extra.put("shops",List.of(shared));
            extra.put("shopAccessPoints",store.configs(gameId,ResourceKind.CELL,true).stream().filter(c->tag(c,"SHOP")).map(c->Map.of("cellId",n(c,"id"),"cellName",s(c,"cell_name"),"cellNameText",com.ariaplume.es.common.localization.ChineseTextMapper.mapCellNameText(s(c,"cell_name")))).toList());
        }else extra.put("shops",store.configs(gameId,ResourceKind.CELL,true).stream().filter(c->tag(c,"SHOP")).map(c->shopAtCell(gameId,n(c,"id"))).toList());
        extra.put("pendingReward","RUNNING".equals(s(session,"status"))?rewardView(gameId,viewer):null);extra.put("availableActions",actions(gameId,viewer));
        var check=pending.selectActiveByGameAndPlayer(gameId,viewer);
        extra.put("pendingCheck",check==null?null:rerolls.view(check));
        var result=store.optional("SELECT * FROM game_final_result WHERE game_id=?",gameId);
        extra.put("finalResult",result==null?null:Map.of("kind",s(result,"result_kind"),"winnerUserIds",objectsOrList(result.get("winner_user_ids")),"ranking",objectsOrList(result.get("ranking_json"))));
        publicOperations.authorizePlayer(gameId,viewer);extra.put("publicOperationVersion",2);extra.put("publicOperationTransport","POLLING");extra.put("publicOperation",publicOperations.marker(gameId));
        response.setEngineState(extra);return response;
    }
    private List<ItemAttributeEffectVO> activeItemEffects(long gameId,long playerId) {
        long turn=n(store.clock(gameId,playerId),"personal_turn_no");var views=new ArrayList<ItemAttributeEffectVO>();
        for(var row:store.rows("SELECT e.*,i.id AS source_instance,i.item_id AS source_item,i.item_card_id AS source_card FROM game_runtime_effect e LEFT JOIN player_item i ON i.game_id=e.game_id AND i.player_id=e.player_id AND e.source_key=CONCAT('ITEM:',i.id) WHERE e.game_id=? AND e.player_id=? AND e.source_code='ITEM_ATTRIBUTE' AND e.status='ACTIVE' AND e.starts_personal_turn<=? AND e.expires_personal_turn>=? ORDER BY e.id",gameId,playerId,turn,turn)) {
            var payload=object(row.get("payload_json"));var values=new LinkedHashMap<String,Integer>();
            for(String key:com.ariaplume.es.game.engine.attribute.AttributeCalculator.KEYS)values.put(key,(int)n(payload,key));
            var source=payload.get("source")==null?Map.<String,Object>of():object(payload.get("source"));
            views.add(new ItemAttributeEffectVO(n(row,"id"),row.get("source_item")==null?null:n(row,"source_item"),row.get("source_instance")==null?null:n(row,"source_instance"),row.get("source_card")==null?null:n(row,"source_card"),s(source,"operationId"),"PERSONAL_TURN",n(row,"starts_personal_turn"),n(row,"expires_personal_turn"),turn,s(row,"status"),true,Map.copyOf(values)));
        }
        return views;
    }
    private Object objectsOrList(Object json){return JsonMapper.builder().build().readValue(text(json),Object.class);}
    public Map<String,Object> rewardView(long gameId,long viewer) {
        var head=rewards.head(gameId);if(head==null)return null;
        var view=new LinkedHashMap<String,Object>();view.put("rewardId",n(head,"id"));view.put("playerId",n(head,"player_id"));view.put("kind",s(head,"kind"));view.put("sourceType",s(head,"source_type"));
        if(n(head,"player_id")==viewer && head.get("draw_summary_json")!=null)view.put("drawResult",object(head.get("draw_summary_json")));
        boolean authority=n(head,"player_id")==viewer;String kind=s(head,"kind");String capacityReason=authority?rewards.unavailable(gameId,viewer,kind):null;
        String reason=!authority?"等待队首所属玩家处理":capacityReason;
        boolean replacement="PARTNER".equals(kind) && rewards.partnerCount(gameId,n(head,"player_id"))>=3;
        if(authority && replacement && n(store.player(gameId,viewer),"current_social_points")>=2)reason=null;
        var actualCandidates=objects(head.get("candidates_json"));
        if(authority && actualCandidates.stream().noneMatch(c->rewards.candidateExecutionReason(gameId,head,c)==null))reason=actualCandidates.stream().map(c->rewards.candidateExecutionReason(gameId,head,c)).filter(Objects::nonNull).findFirst().orElse("没有可执行候选");
        if(authority && "FORCED_TARGET".equals(kind) && rewards.legalForcedCandidates(gameId,head).isEmpty())reason="当前没有合法目标，由系统记录跳过后继续";
        boolean running="RUNNING".equals(s(store.one("SELECT status FROM game_session WHERE id=?",gameId),"status"));
        boolean pending=!store.rows("SELECT id FROM pending_game_check WHERE game_id=? AND player_id=? AND status='WAITING_ROLL'",gameId,n(head,"player_id")).isEmpty();
        boolean recruitV2="PARTNER".equals(kind) && EngineAdmission.partnerRecruitment(store.state(gameId));
        if(!running)reason="对局已结束";else if(pending)reason="先完成待掷骰判定";
        view.put("canResolve",authority);view.put("hasAuthority",authority);view.put("capacitySatisfied",authority?actualCandidates.stream().anyMatch(c->rewards.candidateCapacityReason(gameId,head,c)==null):null);view.put("requiresReplacement",replacement);
        view.put("canExecute",authority && reason==null);view.put("executeUnavailableReason",reason);view.put("unavailableReason",reason);
        boolean abandon=authority && running && !pending && rewards.canAbandon(kind);view.put("canAbandon",abandon);
        view.put("abandonUnavailableReason",abandon?null:!authority?"无权处理他人的队首":!rewards.canAbandon(kind)?"强制待办不能放弃":reason);
        if(n(head,"player_id")==viewer) {
            var candidates=new ArrayList<Map<String,Object>>();
            for(var candidate:objects(head.get("candidates_json"))) {
                var data=new LinkedHashMap<String,Object>(candidate);
                String candidateReason=rewards.candidateExecutionReason(gameId,head,candidate);data.put("canExecute",candidateReason==null);data.put("executeUnavailableReason",candidateReason);data.put("capacitySatisfied",rewards.candidateCapacityReason(gameId,head,candidate)==null);
                if(Set.of("ITEM","PARTNER","TREASURE").contains(s(head,"kind"))) {
                    ResourceKind resourceKind=switch(s(head,"kind")){case "ITEM"->ResourceKind.ITEM;case "PARTNER"->ResourceKind.PARTNER;default->ResourceKind.TREASURE;};
                    data.put("configuration",store.admitted(gameId,resourceKind,n(candidate,switch(resourceKind){case ITEM->"itemId";case PARTNER->"partnerId";default->"investigationCardId";})));
                    if(resourceKind==ResourceKind.PARTNER) {
                        long partner=n(candidate,"partnerId");data.put("attributes",store.config(gameId,ResourceKind.PARTNER_ATTRIBUTE,partner));
                        data.put("skills",store.configs(gameId,ResourceKind.PARTNER_SKILL,false).stream().filter(r->n(r,"partner_id")==partner && n(r,"enabled")==1).toList());
                        data.put("recruitConditions",recruitV2?rewards.recruitOptions(gameId,viewer,head,candidate,running,pending):
                                store.configs(gameId,ResourceKind.PARTNER_RECRUIT,true).stream().filter(r->n(r,"partner_id")==partner).sorted(Comparator.comparingLong(r->n(r,"sort_order"))).toList());
                    }
                } else {data.remove("effectPayload");if("FORCED_TARGET".equals(kind))data.put("eligible",rewards.forcedTargetValid(gameId,head,candidate));}
                candidates.add(data);
            }
            view.put("candidates",candidates);
        } else view.put("candidates",List.of());
        return view;
    }
    public List<AvailableActionVO> actions(long gameId,long playerId) {
        var state=store.state(gameId);var p=store.player(gameId,playerId);var session=store.one("SELECT * FROM game_session WHERE id=?",gameId);
        var head=rewards.head(gameId);boolean check=!store.rows("SELECT id FROM pending_game_check WHERE game_id=? AND player_id=? AND status='WAITING_ROLL'",gameId,playerId).isEmpty();
        var cell=store.config(gameId,ResourceKind.CELL,n(p,"current_cell_id"));var out=new ArrayList<AvailableActionVO>();
        var allowed=object(state.get("admission_json")).get("actions");
        if(!(allowed instanceof Collection<?> values))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"缺少本局行动准入清单");
        var actions=new TreeSet<>(values.stream().map(Object::toString).toList());actions.add("SUBMIT_QUEST");
        if(EngineAdmission.partnerRecruitment(state))actions.add(EngineAdmission.DISMISS_PARTNER);
        for(String action:actions) {
            if(EngineAdmission.DISMISS_PARTNER.equals(action)){
                var timing=rewards.dismissalTiming(state,head,playerId,"RUNNING".equals(s(session,"status")),check);
                var dismissal=rewards.dismissalAvailability(timing,rewards.partnerCount(gameId,playerId)>0,p);
                out.add(new AvailableActionVO(action,dismissal.canExecute(),dismissal.unavailableReason()));continue;
            }
            String reason=null;
            if(!"RUNNING".equals(s(session,"status")))reason="对局已结束";
            else if(head!=null && n(head,"player_id")!=playerId)reason="等待其他玩家处理队首";
            else if(n(state,"current_player_id")!=playerId && head==null)reason="尚未轮到你";
            else if(s(state,"paused_reason")!=null)reason="对局暂停，等待重连";
            else if(head!=null && !Set.of("RESOLVE_TURN_START_EFFECT","RECRUIT_PARTNER_FROM_OFFER","RECRUIT_PARTNER").contains(action) && !EngineRewards.ORGANIZE_ACTIONS.contains(action))reason="先处理队首奖励";
            else if(head!=null && n(state,"current_player_id")!=playerId && EngineRewards.ORGANIZE_ACTIONS.contains(action))reason="非自己的回合不能整理资源";
            else if(head!=null && Set.of("RECRUIT_PARTNER","RECRUIT_PARTNER_FROM_OFFER").contains(action) && !"PARTNER".equals(s(head,"kind")))reason="队首不是伙伴候选";
            else if(check && !("USE_CHARACTER_SKILL".equals(action) && com.ariaplume.es.game.engine.check.EngineServerDice.enabled(pendingForSkill(gameId,playerId))))reason="先完成待掷骰判定";
            else if(head==null && !"MIDDLE".equals(s(state,"phase")))reason="服务端正在处理回合阶段";
            else if(action.equals("RESOLVE_INVESTIGATION_CARD"))reason="调查尚未开放";
            else if(head==null && Set.of("RESOLVE_TURN_START_EFFECT","RECRUIT_PARTNER_FROM_OFFER","RECRUIT_PARTNER").contains(action))reason="没有待领候选";
            else if(action.startsWith("SHOP_") && !tag(cell,"SHOP"))reason="请先到商店";
            else if(action.equals("DRAW_PARTNER_OFFER") && !tag(cell,"PARTNER_SUMMON"))reason="请先到招募点";
            else if(Set.of("ACCEPT_QUEST","REFRESH_QUEST_OFFERS").contains(action) && !tag(cell,"CITY_HALL") && !tag(cell,"QUEST_BOARD") && !tag(cell,"START"))reason="请先到任务板";
            if(reason==null)reason=actionResourceReason(gameId,playerId,action,p,cell);
            if(reason==null && head!=null && Set.of("RESOLVE_TURN_START_EFFECT","RECRUIT_PARTNER_FROM_OFFER","RECRUIT_PARTNER").contains(action)){
                var capability=rewardView(gameId,playerId);
                if(!Boolean.TRUE.equals(capability.get("canExecute")) && !Boolean.TRUE.equals(capability.get("canAbandon")))reason=(String)capability.get("executeUnavailableReason");
            }
            out.add(new AvailableActionVO(action,reason==null,reason));
        }
        return out;
    }
    private com.ariaplume.es.rule.check.entity.PendingGameCheck pendingForSkill(long game,long player){
        var row=store.one("SELECT preparation_json FROM pending_game_check WHERE game_id=? AND player_id=? AND status='WAITING_ROLL'",game,player);
        var c=new com.ariaplume.es.rule.check.entity.PendingGameCheck();c.setPreparationJson(s(row,"preparation_json"));return c;
    }
    private String actionResourceReason(long game,long player,String action,Map<String,Object> p,Map<String,Object> cell) {
        int social=(int)n(p,"current_social_points");
        if(Set.of("MOVE_ONE_STEP","USE_RAILWAY").contains(action) && n(p,"current_speed_points")<1)return "剩余速度不足";
        if(Set.of("MOVE_ONE_STEP","USE_RAILWAY").contains(action))return maps.movementReason(game,player,action.equals("USE_RAILWAY"));
        if(action.equals("USE_RAILWAY") && (!tag(cell,"STATION") || n(p,"coins")<1))return "需要在车站支付1金币和1速度";
        if(action.equals("WORK")) {
            var rule=store.configs(game,ResourceKind.WORK,true).stream().filter(w->n(w,"cell_id")==n(p,"current_cell_id") || tag(cell,s(w,"required_cell_tag"))).findFirst().orElse(null);
            if(rule==null)return "当前位置不是打工点";if(social<n(rule,"social_cost"))return "打工所需社交点不足";
        }
        int cost=switch(action){case "DRAW_PARTNER_OFFER","SHOP_REFRESH"->2;case "ACCEPT_QUEST","REFRESH_QUEST_OFFERS","SHOP_BUY_ITEM","SHOP_SELL_ITEM"->1;default->0;};
        if(social<cost)return "社交点不足";
        if(action.equals("ACCEPT_QUEST")) {
            if(store.rows("SELECT id FROM player_quest WHERE game_id=? AND player_id=? AND status IN('IN_PROGRESS','READY_TO_SETTLE','READY_TO_SUBMIT')",game,player).size()>=3)return "任务栏已满";
            if(store.rows("SELECT id FROM player_quest_offer WHERE game_id=? AND player_id=0",game).isEmpty())return "任务板没有可接取的任务";
        }
        if(action.equals("USE_CHARACTER_SKILL")) {
            String code=s(store.admitted(game,ResourceKind.CHARACTER,n(p,"initial_character_id")),"skill_effect_id");
            if(n(store.clock(game,player),"skill_used")!=0 || !Set.of("CHARACTER_HONG_FANG_SET_DICE_6","CHARACTER_YE_LING_EXTRA_TURN_PENDING").contains(code))return "没有尚未使用的主动角色技能";
        }
        if(Set.of("SHOP_SELL_ITEM","PLAY_ITEM","EQUIP_ITEM","USE_ITEM","UNEQUIP_ITEM","DISCARD_ITEM").contains(action)) {
            var owned=store.rows("SELECT * FROM player_item WHERE game_id=? AND player_id=? AND location IN('HAND','EQUIPPED')",game,player);
            if(owned.isEmpty())return "没有可操作的道具";
            if(action.equals("UNEQUIP_ITEM") && owned.stream().noneMatch(i->"EQUIPPED".equals(s(i,"location"))))return "没有已装备道具";
            if(Set.of("EQUIP_ITEM","USE_ITEM").contains(action) && owned.stream().noneMatch(i->"HAND".equals(s(i,"location")) && (action.equals("EQUIP_ITEM")?"EQUIPMENT":"CONSUMABLE").equals(s(store.admitted(game,ResourceKind.ITEM,n(i,"item_id")),"item_type"))))return "没有对应类型的手牌";
            String once=action.equals("DISCARD_ITEM")?"DISCARD_MANUAL":action.equals("UNEQUIP_ITEM")?"UNEQUIP_MANUAL":null;
            if(once!=null && !store.rows("SELECT id FROM game_phase_execution WHERE game_id=? AND player_id=? AND personal_turn_no=? AND effect_code=?",game,player,n(store.clock(game,player),"personal_turn_no"),once).isEmpty())return "本个人回合已使用该整理次数";
        }
        if(action.equals("SHOP_BUY_ITEM") && rewards.itemCount(game,player)>=rewards.capacity(game,player))return "负重已满";
        if(Set.of("ABANDON_QUEST","SUBMIT_QUEST_ITEM","PAY_QUEST_RESOURCE","QUEST_SOCIAL_CHECK","QUEST_FULL_SOCIAL_CHECK").contains(action)) {
            var owned=store.rows("SELECT quest_id FROM player_quest WHERE game_id=? AND player_id=? AND "+("ABANDON_QUEST".equals(action)?"status IN('IN_PROGRESS','READY_TO_SETTLE','READY_TO_SUBMIT')":"status='IN_PROGRESS'"),game,player);
            if(owned.isEmpty())return "没有进行中的任务";
            if(action.equals("ABANDON_QUEST") && n(p,"prestige")<1)return "放弃任务需要1声望";
            String trigger=switch(action){case "SUBMIT_QUEST_ITEM"->"SUBMIT_ITEM";case "PAY_QUEST_RESOURCE"->"PAY_RESOURCE";case "QUEST_SOCIAL_CHECK"->"SOCIAL_CHECK";case "QUEST_FULL_SOCIAL_CHECK"->"FULL_SOCIAL_CHECK";default->null;};
            if(trigger!=null && owned.stream().map(q->store.admitted(game,ResourceKind.QUEST,n(q,"quest_id"))).noneMatch(q->trigger.equals(s(q,"trigger_type")) && (q.get("required_cell_tag")==null || tag(cell,s(q,"required_cell_tag")))))return "当前位置没有对应任务行动";
        }
        if(action.equals("SUBMIT_QUEST") && store.rows("SELECT * FROM player_quest WHERE game_id=? AND player_id=? AND status IN('READY_TO_SUBMIT','READY_TO_SETTLE')",game,player).stream().noneMatch(q->quests.submissionReason(game,player,q)==null))return "没有当前可提交的已达成任务";
        return null;
    }
    public PlayerQuestListResponse playerQuests(long gameId,long playerId) {
        var views=new ArrayList<PlayerQuestVO>();
        for(var instance:store.rows("SELECT * FROM player_quest WHERE game_id=? AND player_id=? AND status IN('IN_PROGRESS','READY_TO_SETTLE','READY_TO_SUBMIT') ORDER BY id",gameId,playerId)) {
            var fields=new LinkedHashMap<String,Object>(store.admitted(gameId,ResourceKind.QUEST,n(instance,"quest_id")));fields.putAll(instance);
            var snapshot=quests.snapshot(gameId,playerId,n(instance,"id"));fields.put("progress",snapshot.getProgress());fields.put("status",snapshot.getStatus());
            if(snapshot.getCheckAttributes()!=null)fields.put("completed_success_attributes",snapshot.getCheckAttributes().stream().filter(QuestCheckAttributeVO::completed).map(QuestCheckAttributeVO::attributeType).collect(java.util.stream.Collectors.joining(",")));
            fields.put("player_quest_id",n(instance,"id"));fields.put("quest_id",n(instance,"quest_id"));fields.remove("created_at");fields.remove("updated_at");
            var detail=DETAILS.convertValue(fields,PlayerQuestDetail.class);var vo=PlayerQuestQueryServiceImpl.toPlayerQuestVO(detail);
            vo.applyPresentation(new QuestObjectivePresentation(snapshot.getObjectives(),snapshot.getConditions(),snapshot.getObjectivesStatus(),snapshot.getObjectiveNotes()));vo.setCheckAttributes(snapshot.getCheckAttributes());vo.setStayState(snapshot.getStayState());vo.setSubmission(snapshot.getSubmission());views.add(vo);
        }
        var response=new PlayerQuestListResponse(gameId,playerId,views);
        response.setCompletedQuests(store.rows("SELECT id FROM player_quest WHERE game_id=? AND player_id=? AND status='COMPLETED' ORDER BY id",gameId,playerId)
                .stream().map(q->quests.snapshot(gameId,playerId,n(q,"id"))).toList());
        return response;
    }
    public QuestOfferListResponse offers(long gameId,long playerId) {
        var views=new ArrayList<QuestOfferVO>();
        for(var offer:store.rows("SELECT * FROM player_quest_offer WHERE game_id=? AND player_id=0 ORDER BY slot_no,id",gameId)) {
            var c=store.admitted(gameId,ResourceKind.QUEST,n(offer,"quest_id"));
            views.add(new QuestOfferVO(n(offer,"id"),n(c,"id"),(int)n(offer,"slot_no"),s(c,"quest_code"),s(c,"quest_name"),s(c,"background"),s(c,"description"),s(c,"reward_text"),s(c,"location_text"),(int)n(c,"difficulty_level"),s(c,"check_attribute_types"),s(c,"trigger_type"),(int)n(c,"target_count"),(int)n(c,"reward_coins"),(int)n(c,"reward_prestige"),(int)n(c,"reward_item_count"),null,s(c,"required_cell_tag"),s(c,"required_quest_point_code"),c.get("required_item_id")==null?null:n(c,"required_item_id"),s(c,"required_item_category"),(int)n(c,"required_coin_cost"),(int)n(c,"required_social_cost"),(int)n(c,"required_prestige_cost"),s(c,"required_attribute_type"),(int)n(c,"required_attribute_value"),"READY",s(c,"implementation_note")));
        }
        return new QuestOfferListResponse(gameId,playerId,1,views);
    }
    public PlayerInventoryResponse inventory(long gameId,long playerId) {
        var views=new ArrayList<PlayerItemVO>();
        for(var p:store.rows("SELECT * FROM player_item WHERE game_id=? AND player_id=? AND location IN('HAND','EQUIPPED') ORDER BY id",gameId,playerId)) {
            var c=store.admitted(gameId,ResourceKind.ITEM,n(p,"item_id"));views.add(new PlayerItemVO(n(p,"id"),n(c,"id"),s(c,"item_name"),s(c,"item_type"),s(c,"item_category"),(int)n(c,"buy_price"),(int)n(c,"sell_price"),s(c,"description"),s(c,"item_tag"),s(p,"location"),null));
        }
        return new PlayerInventoryResponse(gameId,playerId,views.size(),views);
    }
    public CurrentShopResponse shop(long gameId,long playerId) {
        return shopAtCell(gameId,n(store.player(gameId,playerId),"current_cell_id"));
    }
    private CurrentShopResponse shopAtCell(long gameId,Long cell) {
        var c=cell==null?null:store.config(gameId,ResourceKind.CELL,cell);var shelves=new ArrayList<ShopShelfItemVO>();
        for(var shelf:decks.shopRows(gameId,cell)) {var item=store.admitted(gameId,ResourceKind.ITEM,n(shelf,"item_id"));shelves.add(new ShopShelfItemVO(n(shelf,"id"),n(item,"id"),s(item,"item_name"),s(item,"item_type"),s(item,"item_category"),(int)n(item,"buy_price"),(int)n(item,"sell_price"),s(item,"description"),s(item,"item_tag")));}
        var response=new CurrentShopResponse(cell,c==null?"公共商店":s(c,"cell_name"),2,3,shelves,List.of());
        return decks.publicShop(gameId)?response.publicInventory(gameId,c==null?null:tag(c,"SHOP"),n(store.one("SELECT state_version FROM game_session WHERE id=?",gameId),"state_version")):response;
    }
    Map<String,Object> replacementShelf(long game,long cell,long slot){return decks.shopRows(game,cell).stream().filter(row->n(row,"slot_no")==slot).findFirst().orElse(null);}
    public PlayerPartnerListResponse partners(long gameId,long playerId) {
        var views=new ArrayList<PlayerPartnerVO>();
        var state=store.state(gameId);boolean dismissalSupported=EngineAdmission.partnerRecruitment(state);
        for(var p:store.rows("SELECT * FROM player_partner WHERE game_id=? AND player_id=? AND status IN('ACTIVE','PENDING_ACTIVE') ORDER BY id",gameId,playerId)) {
            var c=store.admitted(gameId,ResourceKind.PARTNER,n(p,"partner_id"));var a=store.configs(gameId,ResourceKind.PARTNER_ATTRIBUTE,false).stream().filter(r->n(r,"partner_id")==n(c,"id")).findFirst().orElseThrow();
            views.add(new PlayerPartnerVO(n(p,"id"),n(c,"id"),s(c,"partner_code"),s(c,"partner_name"),s(c,"partner_type"),s(c,"description"),s(a,"attr_strength"),s(a,"attr_speed"),s(a,"attr_magic"),s(a,"attr_charm"),s(a,"attr_mind"),s(a,"attr_social"),s(c,"recruit_condition"),s(c,"skill_one"),s(c,"skill_two"),s(c,"bond_skill"),s(p,"status")));
        }
        var result=new PlayerPartnerListResponse(gameId,playerId,views);
        if(dismissalSupported){
            var session=store.one("SELECT status,state_version FROM game_session WHERE id=?",gameId);
            boolean check=store.optional("SELECT id FROM pending_game_check WHERE game_id=? AND player_id=? AND status='WAITING_ROLL' LIMIT 1",gameId,playerId)!=null;
            var timing=rewards.dismissalTiming(state,rewards.head(gameId),playerId,"RUNNING".equals(s(session,"status")),check);
            var p=store.player(gameId,playerId);
            result.setDismissal(rewards.dismissalAvailability(timing,!views.isEmpty(),p),n(session,"state_version"));
            for(var v:views)v.setDismissal(rewards.dismissalAvailability(timing,true,p));
        }
        return result;
    }
    public com.ariaplume.es.work.vo.CurrentWorkResponse work(long gameId,long playerId) {
        var p=store.player(gameId,playerId);var cell=store.config(gameId,ResourceKind.CELL,n(p,"current_cell_id"));
        var w=store.configs(gameId,ResourceKind.WORK,true).stream().filter(r->n(r,"cell_id")==n(p,"current_cell_id") || tag(cell,s(r,"required_cell_tag"))).findFirst().orElse(null);
        return w==null?null:new com.ariaplume.es.work.vo.CurrentWorkResponse(n(cell,"id"),s(cell,"cell_name"),s(w,"attribute_type"),(int)n(w,"difficulty"),(int)n(w,"social_cost"),(int)n(w,"reward_coins"));
    }
    public com.ariaplume.es.map.vo.MapCellVO cell(long gameId,long cellId) {
        var c=store.config(gameId,ResourceKind.CELL,cellId);
        var view=new com.ariaplume.es.map.vo.MapCellVO(cellId,s(c,"cell_code"),s(c,"cell_name"),c.get("q")==null?null:(int)n(c,"q"),c.get("r")==null?null:(int)n(c,"r"),Arrays.stream(Objects.toString(c.get("interaction_tags"),"").split(",")).filter(t->!t.isBlank()).toList());
        var runtime=store.optional("SELECT investigation_available FROM game_cell_runtime WHERE game_id=? AND cell_id=?",gameId,cellId);
        view.setInvestigationAvailable(runtime!=null && n(runtime,"investigation_available")==1);return view;
    }
    public List<com.ariaplume.es.map.vo.MapCellVO> movable(long gameId,long playerId) {
        return movable(gameId,playerId,"MOVE_ONE_STEP");
    }
    public List<com.ariaplume.es.map.vo.MapCellVO> movable(long gameId,long playerId,String action) {
        if(!Set.of("MOVE_ONE_STEP","USE_RAILWAY").contains(action))throw new BusinessException(ErrorCode.PARAM_INVALID,"actionType只允许MOVE_ONE_STEP或USE_RAILWAY");
        if(actions(gameId,playerId).stream().noneMatch(a->action.equals(a.getActionType()) && Boolean.TRUE.equals(a.getAvailable())))return List.of();
        long from=n(store.player(gameId,playerId),"current_cell_id");
        boolean rail="USE_RAILWAY".equals(action),roll=!rail && maps.forest(gameId,playerId);
        return maps.edges(gameId,playerId,rail).stream()
                .map(e->n(e,"from_cell_id")==from?n(e,"to_cell_id"):n(e,"from_cell_id")).distinct().sorted().map(id->{var c=cell(gameId,id);c.setMovementCosts(1,rail?1:0,roll);return c;}).toList();
    }
    public com.ariaplume.es.map.vo.MapResponse map(long gameId) {
        store.state(gameId);
        var response=mapService.getGameMap(gameId);
        return new com.ariaplume.es.map.vo.MapResponse(response.getMapId(),response.getMapName(),
                response.getCells().stream().map(c->cell(gameId,c.getCellId())).toList(),response.getEdges());
    }
    public com.ariaplume.es.map.vo.CellDetailResponse cellDetail(long gameId,long cellId) {
        var c=cell(gameId,cellId);return new com.ariaplume.es.map.vo.CellDetailResponse(cellId,c.getCellCode(),c.getCellName(),c.getQ(),c.getR(),c.getInteractionTags(),store.rows("SELECT id FROM game_player WHERE game_id=? AND current_cell_id=? ORDER BY id",gameId,cellId).stream().map(p->n(p,"id")).toList());
    }
}
