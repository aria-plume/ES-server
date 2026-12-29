package com.ariaplume.es.game.engine;

import com.ariaplume.es.game.engine.pending.PendingPolicy;
import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.quest.EngineQuests;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.resource.EngineItemRules;
import com.ariaplume.es.game.engine.review.expansion.QuestPackRules;
import com.ariaplume.es.game.engine.resource.EngineCharacterRules;
import com.ariaplume.es.game.engine.pending.PendingQueue;
import com.ariaplume.es.game.vo.*;
import com.ariaplume.es.quest.entity.PlayerQuestDetail;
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
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.check.CoordinatedChecks coordinated;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.trials.TrialQuests trials;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.action.EngineItemActions shopActions;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.partnerquests.PartnerQuestReviewService reviewQuests;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.ReviewRuntime review;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.partner.PartnerIdentity identities;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.partner.PartnerTeam team;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.pending.PendingViews pendingViews;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.resource.EngineInventory inventory;

    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.action.PartnerRosterService roster;

    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.action.EngineItemUseEligibility itemUse;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.action.EngineThunderclouds clouds;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.action.EnginePartnerToken token;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.action.EngineApplePie applePie;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.action.EnginePaperPen paperPen;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.theft.EngineTheft theft;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.skill.SkillDispatcher partnerActions;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.action.EngineResourceExchange exchange;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.resource.EngineItemState itemState;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;
    private final EngineStore store;
    private final CurrentUserProvider users;
    private final EngineAttributes attributes;
    private final PendingQueue rewards;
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

    public EngineQueries(EngineStore store,CurrentUserProvider users,EngineAttributes attributes,PendingQueue rewards,EngineQuests quests,com.ariaplume.es.game.engine.connection.EngineConnectionPolicy connectionPolicy,com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper pending,com.ariaplume.es.game.engine.check.EngineRerolls rerolls,com.ariaplume.es.game.engine.resource.EngineDecks decks,com.ariaplume.es.game.engine.map.EngineMapRules maps) {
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
    public PlayerPublicDetailVO publicDetail(long gameId,long playerId,String authorization) {
        if(gameId<=0 || playerId<=0)throw new BusinessException(ErrorCode.PARAM_INVALID);
        // 身份与退房撤权先于目标查找；结束后即使房间已解绑，也不开放旧局详情。
        authorize(gameId,authorization);
        var session=store.one("SELECT status,state_version FROM game_session WHERE id=?",gameId);
        if(!"RUNNING".equals(s(session,"status")))throw new BusinessException(ErrorCode.GAME_PHASE_BLOCKED,"公共详情仅供当前进行中的对局查看");
        if(store.optional("SELECT id FROM game_player WHERE game_id=? AND id=?",gameId,playerId)==null)throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED);
        var taskViews=new ArrayList<PlayerPublicDetailVO.Quest>();
        for(var instance:store.rows("SELECT id,quest_id FROM player_quest WHERE game_id=? AND player_id=? AND status IN('IN_PROGRESS','READY_TO_SUBMIT','READY_TO_SETTLE') ORDER BY id",gameId,playerId)){
            var config=QuestPackRules.presentation(store.admitted(gameId,ResourceKind.QUEST,n(instance,"quest_id")));
            var progress=quests.snapshot(gameId,playerId,n(instance,"id"));
            var objectives=progress.getObjectives().stream().map(o->new PlayerPublicDetailVO.Objective(o.objectiveKey(),o.text(),o.completed(),o.currentValue(),o.requiredValue(),o.unit(),o.successful(),o.stateAvailable())).toList();
            var conditions=progress.getConditions().stream().map(c->new PlayerPublicDetailVO.Condition(c.conditionKey(),c.text(),c.satisfied())).toList();
            var checks=progress.getCheckAttributes()==null?List.<PlayerPublicDetailVO.CheckAttribute>of():progress.getCheckAttributes().stream().map(c->new PlayerPublicDetailVO.CheckAttribute(c.attributeType(),c.completed())).toList();
            taskViews.add(new PlayerPublicDetailVO.Quest(n(instance,"id"),n(config,"id"),s(config,"quest_code"),s(config,"quest_name"),s(config,"description"),s(config,"location_text"),progress.getStatus(),progress.getProgress(),progress.getTargetCount(),progress.getObjectivesStatus(),objectives,conditions,checks));
        }
        var itemViews=new ArrayList<PlayerPublicDetailVO.Item>();
        for(var owned:store.rows("SELECT * FROM player_item WHERE game_id=? AND player_id=? AND location IN('HAND','EQUIPPED') ORDER BY id",gameId,playerId)){
            var config=store.admitted(gameId,ResourceKind.ITEM,n(owned,"item_id"));var presentation=itemState.equipmentPresentation(gameId,playerId,owned);
            boolean trailer=n(config,"id")==1015,active=Boolean.TRUE.equals(presentation.get("effectActive"));int delta=trailer && active?itemState.trailerSpeed(gameId,playerId,n(owned,"id")):0;
            var machineIds=((List<?>)presentation.get("machinePlayerItemIds")).stream().map(id->((Number)id).longValue()).toList();
            var equipment=new PlayerPublicDetailVO.EquipmentState(active,s(presentation,"effectActivationSource"),machineIds,trailer?(delta==0?0:1):null,trailer?delta:null,trailer?-delta:null,trailer?(active?com.ariaplume.es.game.engine.resource.EngineItemRules.TRAILER_BASE_LOAD_BONUS:0):null);
            itemViews.add(new PlayerPublicDetailVO.Item(n(owned,"id"),n(config,"id"),s(config,"item_name"),s(config,"item_type"),itemState.category(gameId,playerId,owned),s(config,"description"),s(owned,"location"),equipment));
        }
        var partnerViews=new ArrayList<PlayerPublicDetailVO.Partner>();
        for(var owned:store.rows("SELECT id,partner_id,status FROM player_partner WHERE game_id=? AND player_id=? AND status IN('ACTIVE','PENDING_ACTIVE') ORDER BY id",gameId,playerId)){
            var config=store.admitted(gameId,ResourceKind.PARTNER,n(owned,"partner_id"));var values=store.config(gameId,ResourceKind.PARTNER_ATTRIBUTE,n(owned,"partner_id"));
            var a=new PlayerPublicDetailVO.Attributes(s(values,"attr_strength"),s(values,"attr_speed"),s(values,"attr_social"),s(values,"attr_charm"),s(values,"attr_magic"),s(values,"attr_mind"));
            partnerViews.add(new PlayerPublicDetailVO.Partner(n(owned,"id"),n(config,"id"),s(config,"partner_code"),s(config,"partner_name"),s(config,"description"),a,s(config,"skill_one"),s(config,"skill_two"),s(config,"bond_skill"),s(owned,"status")));
        }
        return new PlayerPublicDetailVO(gameId,playerId,n(session,"state_version"),List.copyOf(taskViews),List.copyOf(itemViews),List.copyOf(partnerViews));
    }
    public PlayerViewResponse view(long gameId,long viewer) {
        return viewWithActions(gameId,viewer).view();
    }
    public record ViewWithActions(PlayerViewResponse view,List<AvailableActionVO> actions){}
    public ViewWithActions viewWithActions(long gameId,long viewer) {
        var state=store.state(gameId);var session=store.one("SELECT * FROM game_session WHERE id=?",gameId);
        var list=new ArrayList<PlayerViewPlayerVO>();
        for(var p:store.rows("SELECT p.*,u.nickname FROM game_player p JOIN app_user u ON u.id=p.user_id WHERE p.game_id=? ORDER BY turn_order,p.id",gameId)) {
            var c=store.admitted(gameId,ResourceKind.CHARACTER,n(p,"initial_character_id"));
            var cell=store.config(gameId,ResourceKind.CELL,n(p,"current_cell_id"));
            // 同一玩家在本次投影中只计算一次，同时读取最高属性与最低心灵。
            var calculated=attributes.calculate(gameId,n(p,"id"));
            var a=calculated.highest();
            list.add(new PlayerViewPlayerVO(n(p,"id"),n(p,"user_id"),n(c,"id"),s(c,"code"),s(c,"name"),s(c,"title"),s(c,"skill_name"),s(c,"skill_text"),s(c,"skill_effect_id"),
                    (int)n(p,"turn_order"),n(cell,"id"),s(cell,"cell_code"),s(cell,"cell_name"),(int)n(p,"coins"),(int)n(p,"prestige"),roster.equivalentPrestige(gameId,n(p,"id")),
                    (int)n(p,"current_speed_points"),(int)n(p,"current_social_points"),(int)n(p,"is_connected"),s(p,"nickname"),
                    new EffectiveAttributesVO(a.get("strength"),a.get("speed"),a.get("social"),a.get("charm"),a.get("magic"),a.get("mind"))));
            list.get(list.size()-1).setActiveItemEffects(activeItemEffects(gameId,n(p,"id")));
            list.get(list.size()-1).setMindValues(a.get("mind"),calculated.lowestMind());
        }
        var response=new PlayerViewResponse(gameId,n(session,"map_config_id"),s(session,"status"),(int)n(session,"current_round"),n(session,"current_turn_user_id"),n(session,"current_turn_seq"),n(session,"state_version"),session.get("winner_user_id")==null?null:n(session,"winner_user_id"),list);
        var extra=new LinkedHashMap<String,Object>();extra.put("engineVersion",s(state,"engine_version"));extra.put("batchId",s(state,"batch_id"));extra.put("connectionPolicy",connectionPolicy.view());extra.put("movementRulesVersion",2);extra.put("questSubmissionVersion",1);
        if(EngineAdmission.partnerRecruitment(state))extra.put("partnerRecruitmentVersion",1);
        if(EngineAdmission.serverDice(state))extra.put("serverDiceVersion",1);
        extra.put("phase",s(state,"phase"));extra.put("phaseCursor",n(state,"phase_cursor"));extra.put("personalTurnNo",n(store.clock(gameId,viewer),"personal_turn_no"));
        extra.put("isExtraTurn",n(state,"is_extra")==1);extra.put("pausedReason",s(state,"paused_reason"));extra.put("currentPlayerId",n(state,"current_player_id"));
        extra.put("personalTurns",store.rows("SELECT player_id,personal_turn_no FROM game_player_runtime WHERE game_id=? ORDER BY player_id",gameId).stream().map(r->Map.of("playerId",n(r,"player_id"),"personalTurnNo",n(r,"personal_turn_no"))).toList());
        {
            var shared=shopAtCell(gameId,null).refreshAllowance(itemState.freeRefreshes(gameId,viewer));extra.put("publicShop",shared);extra.put("shops",List.of(shared));
            extra.put("shopAccessPoints",store.configs(gameId,ResourceKind.CELL,true).stream().filter(c->tag(c,"SHOP")).map(c->Map.of("cellId",n(c,"id"),"cellName",s(c,"cell_name"),"cellNameText",com.ariaplume.es.common.localization.ChineseTextMapper.mapCellNameText(s(c,"cell_name")))).toList());
        }
        var read=new ActionRead(gameId,viewer);
        extra.put("pendingReward","RUNNING".equals(s(session,"status"))?read.reward():null);
        var available=actions(gameId,viewer,state,session,read);
        extra.put("availableActions",available);
        extra.put("partnerReview",review.view(gameId,viewer));
        extra.put("characterSkillsVersion",1);extra.put("characterSkills",partnerActions.capabilities(gameId,viewer));
        extra.put("theftVersion",1);extra.put("theft",read.theftView());
        extra.put("itemState",itemState.view(gameId,viewer));extra.put("staffGapTargets",maps.staffTargets(gameId,viewer));
        extra.put("itemUseVersion",1);extra.put("itemUses",read.uses());
        extra.put("thunderclouds",clouds.view(gameId));extra.put("partnerToken",token.view(gameId,viewer));
        var selectedItems=read.items().stream().filter(i->"HAND".equals(s(i,"location"))).toList();
        extra.put("applePieTargets",selectedItems.stream().anyMatch(item->n(item,"item_id")==1019)?applePie.targets(gameId,viewer):List.of());
        extra.put("applePieStates",applePie.states(gameId));
        extra.put("paperPenTargets",selectedItems.stream().anyMatch(item->n(item,"item_id")==1022)?paperPen.targets(gameId,viewer):List.of());
        var check=read.check;
        extra.put("pendingCheck",check==null?null:rerolls.view(check));
        var result=store.optional("SELECT * FROM game_final_result WHERE game_id=?",gameId);
        extra.put("finalResult",result==null?null:Map.of("kind",s(result,"result_kind"),"winnerUserIds",objectsOrList(result.get("winner_user_ids")),"ranking",objectsOrList(result.get("ranking_json"))));
        publicOperations.authorizePlayer(gameId,viewer);extra.put("publicOperationVersion",2);extra.put("publicOperationTransport","POLLING");extra.put("publicOperationEffectsVersion",1);extra.put("publicOperation",publicOperations.marker(gameId));
        response.setEngineState(extra);return new ViewWithActions(response,available);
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
    public Map<String,Object> rewardView(long gameId,long viewer){return pendingViews.view(gameId,viewer);}
    // 每次投影单独创建，不能跨玩家、写操作或请求共享。
    private final class ActionRead {
        private final long game,player;
        private final com.ariaplume.es.rule.check.entity.PendingGameCheck check;
        private List<Map<String,Object>> items,uses,heldQuests;
        private Map<String,Object> theftData,rewardData;
        ActionRead(long game,long player){
            this.game=game;this.player=player;
            check=pending.selectActiveByGameAndPlayer(game,player);
        }
        List<Map<String,Object>> items(){
            if(items==null)items=store.rows("SELECT * FROM player_item WHERE game_id=? AND player_id=? AND location IN('HAND','EQUIPPED') ORDER BY id",game,player);
            return items;
        }
        List<Map<String,Object>> uses(){
            if(uses==null)uses=items().stream().map(i->itemUse.view(game,player,i)).toList();
            return uses;
        }
        List<Map<String,Object>> quests(){
            if(heldQuests==null)heldQuests=store.rows("SELECT * FROM player_quest WHERE game_id=? AND player_id=? AND status IN('IN_PROGRESS','READY_TO_SETTLE','READY_TO_SUBMIT')",game,player);
            return heldQuests;
        }
        Map<String,Object> theftView(){
            if(theftData==null)theftData=theft.availability(game,player);
            return theftData;
        }
        Map<String,Object> reward(){
            if(rewardData==null)rewardData=rewardView(game,player);
            return rewardData;
        }
    }
    public List<AvailableActionVO> actions(long gameId,long playerId) {
        return actions(gameId,playerId,store.state(gameId),store.one("SELECT * FROM game_session WHERE id=?",gameId),new ActionRead(gameId,playerId));
    }
    private List<AvailableActionVO> actions(long gameId,long playerId,Map<String,Object> state,Map<String,Object> session,ActionRead read) {
        var p=store.player(gameId,playerId);
        var head=rewards.head(gameId);boolean check=read.check!=null;
        var cell=store.config(gameId,ResourceKind.CELL,n(p,"current_cell_id"));var out=new ArrayList<AvailableActionVO>();
        var allowed=object(state.get("admission_json")).get("actions");
        if(!(allowed instanceof Collection<?> values))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"缺少本局行动准入清单");
        var actions=new TreeSet<>(values.stream().map(Object::toString).toList());actions.add("SUBMIT_QUEST");actions.add("STEAL");actions.add("USE_PARTNER_SKILL");
        // 本局动作准入仍取冻结清单，不静默升级历史manifest。
        if(EngineAdmission.partnerRecruitment(state))actions.add(EngineAdmission.DISMISS_PARTNER);
        boolean questCapacity=head==null || !PendingPolicy.paperQuest(head) || quests.hasCapacity(gameId,playerId);
        // 仅在原短路路径首次需要时读取；不跨玩家、调用或请求缓存。
        Boolean foreignCheck=null;
        java.util.function.Function<String,String> reviewReason=null;
        for(String action:actions) {
            if(Set.of("USE_ITEM","PLAY_ITEM").contains(action)){
                String key="USE_ITEM".equals(action)?"canUse":"canPlay";
                boolean usable=read.uses().stream().anyMatch(i->Boolean.TRUE.equals(i.get(key)));
                out.add(new AvailableActionVO(action,usable,usable?null:"当前没有符合该入口资格的本人实卡；请查看逐件原因"));continue;
            }
            if(EngineAdmission.DISMISS_PARTNER.equals(action)){
                var timing=roster.dismissalTiming(state,head,playerId,"RUNNING".equals(s(session,"status")),check);
                if(timing==null)timing=PendingPolicy.paperCapacity(head,questCapacity,action,false);
                var dismissal=roster.dismissalAvailability(gameId,playerId,null,timing);
                out.add(new AvailableActionVO(action,dismissal.canExecute(),dismissal.unavailableReason()));continue;
            }
            String reason=null;
            if(!"RUNNING".equals(s(session,"status")))reason="对局已结束";
            else {
                boolean pendingSkill=check && ("USE_CHARACTER_SKILL".equals(action) && com.ariaplume.es.game.engine.check.EngineServerDice.enabled(read.check) || "USE_PARTNER_SKILL".equals(action) && partnerActions.partnerActions(gameId,playerId).stream().anyMatch(v->Boolean.TRUE.equals(v.get("canExecute"))));
                var block=PendingPolicy.action(state,head,playerId,action,check,pendingSkill,
                        "USE_CHARACTER_SKILL".equals(action) && (theft.specialSkill(gameId,playerId) || coordinated.owns(read.check)),questCapacity);
                if(block!=null)reason=block.text();
            }
            if(reason==null){
                if(reviewReason==null)reviewReason=review.actionReasons(gameId,playerId,state,head);
                reason=reviewReason.apply(action);
            }
            if(reason==null && !check){
                if(foreignCheck==null)foreignCheck=review.foreignCheck(gameId,playerId);
                if(foreignCheck)reason="等待反派对抗另一方完成判定";
            }
            if(reason==null && head==null && Set.of("RESOLVE_TURN_START_EFFECT","RECRUIT_PARTNER_FROM_OFFER","RECRUIT_PARTNER").contains(action))reason="没有待领候选";

            if(reason==null && action.startsWith("SHOP_") && !tag(cell,"SHOP"))reason="请先到商店";
            else if(reason==null && action.equals("DRAW_PARTNER_OFFER") && !tag(cell,"PARTNER_SUMMON"))reason="请先到招募点";
            else if(reason==null && Set.of("ACCEPT_QUEST","REFRESH_QUEST_OFFERS").contains(action) && !tag(cell,"CITY_HALL") && !tag(cell,"QUEST_BOARD") && !tag(cell,"START"))reason="请先到任务板";
            if(reason==null)reason=actionResourceReason(gameId,playerId,action,p,cell,read);
            if(reason==null && head!=null && Set.of("RESOLVE_TURN_START_EFFECT","RECRUIT_PARTNER_FROM_OFFER","RECRUIT_PARTNER").contains(action)){
                var capability=read.reward();
                if(!Boolean.TRUE.equals(capability.get("canExecute")) && !Boolean.TRUE.equals(capability.get("canAbandon")))reason=(String)capability.get("executeUnavailableReason");
            }
            out.add(new AvailableActionVO(action,reason==null,reason));
        }
        return out;
    }
    private String actionResourceReason(long game,long player,String action,Map<String,Object> p,Map<String,Object> cell,ActionRead read) {
        if(action.equals("STEAL"))return (String)read.theftView().get("unavailableReason");
        if(action.equals("RESOURCE_EXCHANGE"))return exchange.reason(game,player);
        int social=(int)n(p,"current_social_points");
        if(Set.of("MOVE_ONE_STEP","USE_RAILWAY").contains(action) && n(p,"current_speed_points")<1)return "剩余速度不足";
        if(Set.of("MOVE_ONE_STEP","USE_RAILWAY").contains(action))return maps.movementReason(game,player,action.equals("USE_RAILWAY"));
        if(action.equals("WORK")) {
            var rule=store.configs(game,ResourceKind.WORK,true).stream().filter(w->n(w,"cell_id")==n(p,"current_cell_id") || tag(cell,s(w,"required_cell_tag"))).findFirst().orElse(null);
            if(rule==null)return "当前位置不是打工点";if(social<n(rule,"social_cost"))return "打工所需社交点不足";
        }
        if(action.equals("SHOP_REFRESH")){String blocked=shopActions.refreshReason(game,player);if(blocked!=null)return blocked;}
        int cost=switch(action){case "DRAW_PARTNER_OFFER"->2;case "SHOP_REFRESH"->itemState.freeRefreshes(game,player)>0?0:2;case "SHOP_SELL_ITEM"->EngineItemRules.SALE_SOCIAL_COST;case "ACCEPT_QUEST","REFRESH_QUEST_OFFERS","SHOP_BUY_ITEM"->1;default->0;};
        if(social<cost)return "社交点不足";
        if(action.equals("STAFF_GAP_MOVE")){
            long turn=n(store.clock(game,player),"personal_turn_no");
            if(!itemState.staffReady(game,player))return "本回合未选择仍装备的法杖魔法行动点";
            if(n(p,"current_speed_points")<4)return "跨缝需要4行动点";
            if(maps.staffTargets(game,player).isEmpty())return "没有合法跨缝对岸";
        }
        if(action.equals("ACCEPT_QUEST")) {
            if(!quests.hasCapacity(game,player))return "任务栏已满（上限2张）";
            if(store.rows("SELECT id FROM player_quest_offer WHERE game_id=? AND player_id=0",game).isEmpty())return "任务板没有可接取的任务";
        }
        if(action.equals("USE_CHARACTER_SKILL")) {
            return partnerActions.skillReason(game,player);
        }
        if(action.equals("USE_PARTNER_SKILL")){
            boolean usable=partnerActions.partnerActions(game,player).stream().anyMatch(s->Boolean.TRUE.equals(s.get("canExecute")));
            return usable?null:"当前没有可用的伙伴主动技能；甜贝儿请走重投入口";
        }
        if(Set.of("SHOP_SELL_ITEM","EQUIP_ITEM","UNEQUIP_ITEM","DISCARD_ITEM").contains(action)) {
            var owned=read.items();
            if(owned.isEmpty())return "没有可操作的道具";
            if(action.equals("SHOP_SELL_ITEM") && owned.stream().noneMatch(i->EngineItemRules.sale(store.admitted(game,ResourceKind.ITEM,n(i,"item_id")))!=null))return "没有可普通出售的道具；文物请走指定出售选择";
            if(action.equals("UNEQUIP_ITEM") && owned.stream().noneMatch(i->"EQUIPPED".equals(s(i,"location"))))return "没有已装备道具";
            if(action.equals("EQUIP_ITEM")){
                var equipment=owned.stream().filter(i->"HAND".equals(s(i,"location")) && "EQUIPMENT".equals(s(store.admitted(game,ResourceKind.ITEM,n(i,"item_id")),"item_type"))).toList();
                if(equipment.isEmpty())return "没有可使用或装备的对应手牌；奖杯仅出售触发";
                if(equipment.stream().noneMatch(i->itemState.equipAvailability(game,player,n(i,"id"))==null))return "没有符合伙伴栏、负重及替换规则的装备方案";
            }
            String once=action.equals("UNEQUIP_ITEM")?"UNEQUIP_MANUAL":null;
            if(once!=null && !store.rows("SELECT id FROM game_phase_execution WHERE game_id=? AND player_id=? AND personal_turn_no=? AND effect_code=?",game,player,n(store.clock(game,player),"personal_turn_no"),once).isEmpty())return "本个人回合已使用该整理次数";
        }
        if(action.equals("SHOP_BUY_ITEM") && !inventory.hasReceivableShopItem(game,player))return "没有容量合法的货架或本人预留商品";
        if(Set.of("ABANDON_QUEST","SUBMIT_QUEST_ITEM","PAY_QUEST_RESOURCE","QUEST_SOCIAL_CHECK","QUEST_FULL_SOCIAL_CHECK").contains(action)) {
            var owned=read.quests().stream().filter(q->"ABANDON_QUEST".equals(action)||"IN_PROGRESS".equals(s(q,"status"))).toList();
            if(owned.isEmpty())return "没有进行中的任务";
            if(action.equals("ABANDON_QUEST") && n(p,"prestige")<1)return "放弃任务需要1声望";
            String trigger=switch(action){case "SUBMIT_QUEST_ITEM"->"SUBMIT_ITEM";case "PAY_QUEST_RESOURCE"->"PAY_RESOURCE";case "QUEST_SOCIAL_CHECK"->"SOCIAL_CHECK";case "QUEST_FULL_SOCIAL_CHECK"->"FULL_SOCIAL_CHECK";default->null;};
            if(trigger!=null){String last=null;boolean legal=false;for(var instance:owned){var config=store.admitted(game,ResourceKind.QUEST,n(instance,"quest_id"));if(!trigger.equals(s(config,"trigger_type")))continue;try{quests.validateLocation(game,player,instance);int actual=(int)n(config,"required_social_cost");if(com.ariaplume.es.game.engine.review.trials.TrialQuests.supports(s(config,"quest_code")))actual=trials.cost(game,player,instance,null);else if("FULL_SOCIAL_CHECK".equals(trigger))actual=reviewQuests.fullCheckCost(game,player,instance,null);if(social<actual || "PAY_RESOURCE".equals(trigger) && (n(p,"coins")<n(config,"required_coin_cost") || n(p,"prestige")<n(config,"required_prestige_cost")))throw new BusinessException(com.ariaplume.es.common.enums.ErrorCode.RESOURCE_NOT_ENOUGH);legal=true;break;}catch(BusinessException unavailable){last=unavailable.getMessage();}}if(!legal)return last==null?"当前位置没有对应任务行动":last;}
        }
        if(action.equals("SUBMIT_QUEST") && read.quests().stream().filter(q->!"IN_PROGRESS".equals(s(q,"status"))).noneMatch(q->quests.submissionReason(game,player,q)==null))return "没有当前可提交的已达成任务";
        return null;
    }
    public PlayerQuestListResponse playerQuests(long gameId,long playerId) {
        var views=new ArrayList<PlayerQuestVO>();
        for(var instance:store.rows("SELECT * FROM player_quest WHERE game_id=? AND player_id=? AND status IN('IN_PROGRESS','READY_TO_SETTLE','READY_TO_SUBMIT') ORDER BY id",gameId,playerId)) {
            var fields=new LinkedHashMap<String,Object>(QuestPackRules.presentation(store.admitted(gameId,ResourceKind.QUEST,n(instance,"quest_id"))));fields.putAll(instance);
            var snapshot=quests.snapshot(gameId,playerId,n(instance,"id"));fields.put("progress",snapshot.getProgress());fields.put("status",snapshot.getStatus());
            fields.put("target_count",snapshot.getTargetCount());if(snapshot.getCheckAttributes()!=null)fields.put("completed_success_attributes",snapshot.getCheckAttributes().stream().filter(QuestCheckAttributeVO::completed).map(QuestCheckAttributeVO::attributeType).collect(java.util.stream.Collectors.joining(",")));
            fields.put("player_quest_id",n(instance,"id"));fields.put("quest_id",n(instance,"quest_id"));fields.remove("created_at");fields.remove("updated_at");
            var detail=DETAILS.convertValue(fields,PlayerQuestDetail.class);var vo=PlayerQuestViews.toPlayerQuestVO(detail);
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
            var c=QuestPackRules.presentation(store.admitted(gameId,ResourceKind.QUEST,n(offer,"quest_id")));
            views.add(new QuestOfferVO(n(offer,"id"),n(c,"id"),(int)n(offer,"slot_no"),s(c,"quest_code"),s(c,"quest_name"),s(c,"background"),s(c,"description"),s(c,"reward_text"),s(c,"location_text"),(int)n(c,"difficulty_level"),s(c,"check_attribute_types"),s(c,"trigger_type"),(int)n(c,"target_count"),(int)n(c,"reward_coins"),(int)n(c,"reward_prestige"),(int)n(c,"reward_item_count"),null,s(c,"required_cell_tag"),s(c,"required_quest_point_code"),c.get("required_item_id")==null?null:n(c,"required_item_id"),s(c,"required_item_category"),(int)n(c,"required_coin_cost"),(int)n(c,"required_social_cost"),(int)n(c,"required_prestige_cost"),s(c,"required_attribute_type"),(int)n(c,"required_attribute_value"),"READY",s(c,"implementation_note")));
        }
        return new QuestOfferListResponse(gameId,playerId,1,views);
    }
    public PlayerInventoryResponse inventory(long gameId,long playerId) {
        var views=new ArrayList<PlayerItemVO>();
        for(var p:store.rows("SELECT * FROM player_item WHERE game_id=? AND player_id=? AND location IN('HAND','EQUIPPED') ORDER BY id",gameId,playerId)) {
            var c=store.admitted(gameId,ResourceKind.ITEM,n(p,"item_id"));views.add(new PlayerItemVO(n(p,"id"),n(c,"id"),s(c,"item_name"),s(c,"item_type"),itemState.category(gameId,playerId,p),(int)n(c,"buy_price"),(int)n(c,"sell_price"),s(c,"description"),s(c,"item_tag"),s(p,"location"),null));
            var equipmentState=new LinkedHashMap<String,Object>(itemState.equipmentPresentation(gameId,playerId,p));
            if(n(c,"id")==1015){boolean active=itemState.effectActive(gameId,playerId,n(p,"id"));int delta=active?itemState.trailerSpeed(gameId,playerId,n(p,"id")):0;equipmentState.putAll(Map.of("state",delta==0?0:1,"speedDelta",delta,"loadDelta",-delta,"baseLoadBonus",active?com.ariaplume.es.game.engine.resource.EngineItemRules.TRAILER_BASE_LOAD_BONUS:0));}
            views.get(views.size()-1).setEquipmentState(equipmentState);
            views.get(views.size()-1).setSalePreview(EngineItemRules.sale(c));
            views.get(views.size()-1).setUseEligibility(itemUse.view(gameId,playerId,p));
        }
        return new PlayerInventoryResponse(gameId,playerId,views.size(),views);
    }
    public CurrentShopResponse shop(long gameId,long playerId) {
        return shopAtCell(gameId,n(store.player(gameId,playerId),"current_cell_id")).refreshAllowance(itemState.freeRefreshes(gameId,playerId));
    }
    private CurrentShopResponse shopAtCell(long gameId,Long cell) {
        var c=cell==null?null:store.config(gameId,ResourceKind.CELL,cell);var shelves=new ArrayList<ShopShelfItemVO>();
        for(var shelf:decks.shopRows(gameId,cell)) {var item=store.admitted(gameId,ResourceKind.ITEM,n(shelf,"item_id"));shelves.add(new ShopShelfItemVO(n(shelf,"id"),n(item,"id"),s(item,"item_name"),s(item,"item_type"),s(item,"item_category"),(int)n(item,"buy_price"),(int)n(item,"sell_price"),s(item,"description"),s(item,"item_tag")));}
        var reserved=new ArrayList<ReservedShopItemVO>();
        for(var row:store.rows("SELECT * FROM player_reserved_shop_item WHERE game_id=? AND status='ACTIVE' ORDER BY id",gameId)){
            var item=store.admitted(gameId,ResourceKind.ITEM,n(row,"item_id"));reserved.add(new ReservedShopItemVO(n(row,"id"),n(item,"id"),s(item,"item_name"),s(item,"item_type"),s(item,"item_category"),(int)n(row,"buy_price"),(int)n(item,"sell_price"),s(item,"description"),s(item,"item_tag")).ownership(n(row,"player_id"),n(row,"item_card_id")));
        }
        var response=new CurrentShopResponse(cell,c==null?"公共商店":s(c,"cell_name"),2,3,shelves,reserved);
        decks.publicShop(gameId);
        return response.publicInventory(gameId,c==null?null:tag(c,"SHOP"),n(store.one("SELECT state_version FROM game_session WHERE id=?",gameId),"state_version"));
    }
    Map<String,Object> replacementShelf(long game,long cell,long slot){return decks.shopRows(game,cell).stream().filter(row->n(row,"slot_no")==slot).findFirst().orElse(null);}
    public PlayerPartnerListResponse partners(long gameId,long playerId) {
        var views=new ArrayList<PlayerPartnerVO>();
        var state=store.state(gameId);boolean dismissalSupported=EngineAdmission.partnerRecruitment(state);
        var active=pending.selectActiveByGameAndPlayer(gameId,playerId);var checkView=active==null?null:rerolls.view(active);
        for(var p:store.rows("SELECT * FROM player_partner WHERE game_id=? AND player_id=? AND status IN('ACTIVE','PENDING_ACTIVE') ORDER BY id",gameId,playerId)) {
            var c=store.admitted(gameId,ResourceKind.PARTNER,n(p,"partner_id"));var a=store.configs(gameId,ResourceKind.PARTNER_ATTRIBUTE,false).stream().filter(r->n(r,"partner_id")==n(c,"id")).findFirst().orElseThrow();
            views.add(new PlayerPartnerVO(n(p,"id"),n(c,"id"),s(c,"partner_code"),s(c,"partner_name"),s(c,"partner_type"),s(c,"description"),s(a,"attr_strength"),s(a,"attr_speed"),s(a,"attr_magic"),s(a,"attr_charm"),s(a,"attr_mind"),s(a,"attr_social"),s(c,"recruit_condition"),s(c,"skill_one"),s(c,"skill_two"),s(c,"bond_skill"),s(p,"status")));
            var identity=identities.identity(gameId,p);boolean partnerActive="ACTIVE".equals(s(p,"status"));views.get(views.size()-1).setIdentity(Map.of("countsAsPartner",identity.partner(),"slots",identity.slots(),"attributes",partnerActive && identity.attributes(),"skills",partnerActive && identity.skills(),"bonds",partnerActive && identity.bonds(),"families",identity.families(),"structure",Map.of("attributes",identity.attributes(),"skills",identity.skills(),"bonds",identity.bonds())));
            views.get(views.size()-1).setSkills(partnerActions.partnerViews(gameId,playerId,p,checkView));
        }
        var result=new PlayerPartnerListResponse(gameId,playerId,views);
        result.setBorrowedSkills(partnerActions.borrowedPartnerViews(gameId,playerId,checkView));
        result.setTeam(team.view(gameId,playerId));
        if(dismissalSupported){
            var session=store.one("SELECT status,state_version FROM game_session WHERE id=?",gameId);
            boolean check=store.optional("SELECT id FROM pending_game_check WHERE game_id=? AND player_id=? AND status='WAITING_ROLL' LIMIT 1",gameId,playerId)!=null;
            var head=rewards.head(gameId);
            var timing=roster.dismissalTiming(state,head,playerId,"RUNNING".equals(s(session,"status")),check);
            if(timing==null && head!=null && PendingPolicy.paperQuest(head))timing=PendingPolicy.paperCapacity(head,quests.hasCapacity(gameId,playerId),"DISMISS_PARTNER",false);
            var p=store.player(gameId,playerId);
            result.setDismissal(roster.dismissalAvailability(gameId,playerId,null,timing),n(session,"state_version"));
            for(var v:views)v.setDismissal(roster.dismissalAvailability(gameId,playerId,v.getPlayerPartnerId(),timing));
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
        var fare=rail?maps.railwayFare(gameId,playerId):null;
        return maps.edges(gameId,playerId,rail).stream()
                .map(e->n(e,"from_cell_id")==from?n(e,"to_cell_id"):n(e,"from_cell_id")).distinct().sorted().map(id->{var c=cell(gameId,id);c.setMovementCosts(1,rail?fare.coins():0,roll);if(rail)c.setRailwayFareSource(fare.source());return c;}).toList();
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
