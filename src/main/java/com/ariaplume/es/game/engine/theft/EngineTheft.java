package com.ariaplume.es.game.engine.theft;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.attribute.*;
import com.ariaplume.es.game.engine.check.*;
import com.ariaplume.es.game.engine.action.EnginePaperPen;
import com.ariaplume.es.game.engine.review.steal.StealReviewService;
import com.ariaplume.es.game.engine.review.wish.WishBookTheft;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.pending.PendingQueue;
import com.ariaplume.es.game.engine.turn.EnginePhases;
import com.ariaplume.es.game.publicoperation.GamePublicOperations;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.quest.event.QuestRewardItemEventService;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 新偷窃只协调既有权威骰与真实实卡；调用方统一先持有对局锁，再锁双方判定。
@Service
public class EngineTheft {
    private static final Set<String> CARD_TARGETS=Set.of("SHOP","PLAYER_ITEM","PLAYER_PARTNER","PLAYER_QUEST");
    @org.springframework.beans.factory.annotation.Autowired private StealReviewService review;
    @org.springframework.beans.factory.annotation.Autowired private WishBookTheft wishBook;
    @org.springframework.beans.factory.annotation.Autowired private EnginePaperPen paper;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.action.PartnerRosterService roster;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.reward.RewardSettlementService rewardSettlement;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.action.EngineThunderclouds clouds;
    @org.springframework.beans.factory.annotation.Autowired private EngineTheftPenalty penalties;
    @org.springframework.beans.factory.annotation.Autowired private EngineTheftEquipment suppression;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.action.EngineOpponentTargets opponentTargets;
    @org.springframework.beans.factory.annotation.Autowired private EngineItemState itemState;
    @org.springframework.beans.factory.annotation.Autowired private EngineEquipmentChanges equipmentChanges;
    private final EngineStore store;private final EngineAttributes attributes;private final PendingGameCheckMapper pending;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineChecks checks;
    @org.springframework.beans.factory.annotation.Autowired private EngineServerDice dice;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EnginePendingVersions versions;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private PendingQueue rewards;
    @org.springframework.beans.factory.annotation.Autowired private EngineDecks decks;
    @org.springframework.beans.factory.annotation.Autowired private EngineFacts facts;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EnginePhases phases;
    @org.springframework.beans.factory.annotation.Autowired private QuestRewardItemEventService events;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private GamePublicOperations publicOps;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.connection.EngineConnections connections;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineCheckContext context;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.publicoperation.PublicOperationProjector projector;
    public EngineTheft(EngineStore store,EngineAttributes attributes,PendingGameCheckMapper pending){this.store=store;this.attributes=attributes;this.pending=pending;}
    public static boolean owns(PendingGameCheck c){return c!=null && "THEFT".equals(c.getBusinessType());}
    public Map<String,Object> active(long game){try{return store.optional("SELECT * FROM game_theft WHERE game_id=? AND status IN('CHECKING','SELECTING','REWARD_PENDING')",game);}catch(org.springframework.jdbc.BadSqlGrammarException absent){throw new BusinessException(ErrorCode.GAME_ENGINE_SCHEMA_REQUIRED,"请先核验core9_theft_v1结构迁移");}}
    public Map<String,Object> row(long game,long id){return store.one("SELECT * FROM game_theft WHERE game_id=? AND id=?",game,id);}
    public Map<String,Object> row(PendingGameCheck c){return row(c.getGameId(),c.getBusinessSourceId());}
    public boolean confirmed(Map<String,Object> t,long player){return n(t,n(t,"attacker_player_id")==player?"attacker_confirmed":"defender_confirmed")==1;}
    private boolean opposed(Map<String,Object> t){return t.get("defender_player_id")!=null;}
    private PendingGameCheck attack(Map<String,Object> t){return pending.selectById(n(t,"attacker_check_id"));}
    private PendingGameCheck defense(Map<String,Object> t){return opposed(t)?pending.selectById(n(t,"defender_check_id")):null;}
    private void fail(String code){throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,textReason(code));}
    private String textReason(String code){if(code==null)return null;return switch(code){case "SOCIAL_NOT_ENOUGH"->"同流合污需要2社交点";case "FLASH_SENTRY_PROTECTED"->"目标受闪卫保护";case "NO_PRESTIGE"->"对手没有可转移的声望";case "MIND_TOO_HIGH"->"团队最低有效心灵不满足偷窃门槛";case "SOCIAL_ALREADY_SPENT"->"本个人回合已经实际支出社交点";case "TARGET_COOLDOWN"->"该目标仍在偷窃冷却中";case "PARTNER_THEFT_SUCCESS_LIMIT"->"本局已成功偷取过伙伴";case "NO_ELIGIBLE_CARD"->"目标当前没有允许偷取的实卡";case "DEFENDER_DRAW_FIRST"->"请先等待被偷方出点";case "SIDE_CONFIRMED"->"本人结果已经锁定";case "WAIT_BOTH_ROLLS"->"请等待双方完成出点";default->"当前不可操作："+code;};}
    public String timing(long game,long player){return timing(game,player,review.skills(game,player));}
    private String timing(long game,long player,StealReviewService.Skills skills){var p=store.player(game,player);var state=store.state(game);
        if(!"RUNNING".equals(s(store.one("SELECT status FROM game_session WHERE id=?",game),"status")))return "GAME_FINISHED";
        if(n(state,"current_player_id")!=player)return "NOT_YOUR_TURN";if(!"MIDDLE".equals(s(state,"phase")))return "MIDDLE_REQUIRED";
        if(s(state,"paused_reason")!=null)return "GAME_PAUSED";if(n(p,"is_connected")!=1)return "PLAYER_OFFLINE";
        if(active(game)!=null)return "THEFT_PENDING";if(rewards.head(game)!=null)return "REWARD_PENDING";
        if(pending.countActiveByGameAndPlayer(game,player)>0)return "CHECK_ROLL_PENDING";
        if(skills.alliance()>0)return n(p,"current_social_points")<2?"SOCIAL_NOT_ENOUGH":null;
        try{EngineSocialCosts.fullCheckCost(store,game,player);}catch(BusinessException e){return "SOCIAL_ALREADY_SPENT";}return null;
    }
    private String key(String type,long cell,Long target){return type.startsWith("PLAYER_")?"PLAYER:"+target:"CELL:"+cell;}
    private boolean cooling(long game,long player,String key){return !store.rows("SELECT id FROM game_theft WHERE game_id=? AND attacker_player_id=? AND target_key=? AND personal_turn_no>=?",game,player,key,n(store.clock(game,player),"personal_turn_no")-1).isEmpty();}
    public List<Map<String,Object>> selectable(long game,String type,Long victim){
        var active=active(game);
        long actor=active==null?n(store.state(game),"current_player_id"):n(active,"attacker_player_id");
        var cards=selectable(game,actor,type,victim);
        if(active==null || !"SELECTING".equals(s(active,"status")) || !type.equals(s(active,"target_type")))return cards;
        // 队首展示和提交取冻结候选与当前合法实卡的交集，原槽换牌后不可替选。
        var reward=store.one("SELECT candidates_json FROM game_pending_reward WHERE game_id=? AND id=? AND player_id=? AND kind='THEFT_SELECTION' AND source_id=?",
                game,n(active,"selection_reward_id"),actor,n(active,"id"));
        var frozen=objects(reward.get("candidates_json"));
        return cards.stream().filter(c->frozen.stream().anyMatch(old->sameCard(old,c))).toList();
    }
    private boolean sameCard(Map<String,Object> old,Map<String,Object> current){
        if(n(old,"cardId")!=n(current,"cardId"))return false;
        for(String key:List.of("gameItemCardId","gamePartnerCardId","gameQuestCardId","itemId","partnerId","questId"))
            if(n(old,key)!=n(current,key))return false;
        return true;
    }
    private List<Map<String,Object>> selectable(long game,long actor,String type,Long victim){
        var out=new ArrayList<Map<String,Object>>();
        if(type.equals("PLAYER_QUEST") && victim!=null){
            for(var task:paper.transferable(game,victim)){
                long instance=n(task,"playerQuestId");
                out.add(Map.of("cardId",instance,"playerQuestId",instance,"questId",n(task,"questId"),
                        "gameQuestCardId",n(task,"gameQuestCardId"),"progress",n(task,"progress"),"status",s(task,"status")));
            }
        }
        if(type.equals("SHOP"))for(var shelf:decks.shopRows(game,null))out.add(Map.of("cardId",n(shelf,"id"),"shelfSlotId",n(shelf,"id"),"gameItemCardId",n(shelf,"item_card_id"),"itemId",n(shelf,"item_id")));
        if(type.equals("PLAYER_ITEM"))for(var i:store.rows("SELECT i.* FROM player_item i JOIN game_item_card c ON c.id=i.item_card_id AND c.game_id=i.game_id AND c.item_id=i.item_id AND c.owner_player_id=i.player_id AND c.player_item_id=i.id AND c.card_status='HAND' WHERE i.game_id=? AND i.player_id=? AND i.location='HAND' ORDER BY i.id",game,victim))out.add(Map.of("cardId",n(i,"id"),"playerItemId",n(i,"id"),"gameItemCardId",n(i,"item_card_id"),"itemId",n(i,"item_id")));
        if(type.equals("PLAYER_PARTNER"))for(var p:store.rows("SELECT p.* FROM player_partner p JOIN game_partner_card c ON c.id=p.partner_card_id AND c.game_id=p.game_id AND c.partner_id=p.partner_id AND c.player_partner_id=p.id AND c.owner_player_id=p.player_id AND c.card_status='PLAYER' WHERE p.game_id=? AND p.player_id=? AND p.status IN('ACTIVE','PENDING_ACTIVE') ORDER BY p.id",game,victim))out.add(Map.of("cardId",n(p,"id"),"playerPartnerId",n(p,"id"),"gamePartnerCardId",n(p,"partner_card_id"),"partnerId",n(p,"partner_id")));
        if("SHOP".equals(type) || "PLAYER_ITEM".equals(type))
            out.removeIf(card->review.forbiddenItem(game,actor,n(card,"gameItemCardId")));
        return out;
    }
    public Map<String,Object> availability(long game,long player){
        return availability(game,player,review.skills(game,player));
    }
    private Map<String,Object> availability(long game,long player,StealReviewService.Skills skills){
        var p=store.player(game,player);var a=attributes.calculate(game,player);long cell=n(p,"current_cell_id");var c=store.config(game,ResourceKind.CELL,cell);
        String reason=timing(game,player,skills);var targets=new ArrayList<Map<String,Object>>();
        boolean shadow=skills.shadowLock();
        if(a.lowestMind()<=1 || shadow){
            if(store.configs(game,ResourceKind.WORK,true).stream().anyMatch(w->n(w,"cell_id")==cell || tag(c,s(w,"required_cell_tag"))))targets.add(target(game,player,"WORK",cell,null,null));
            if(tag(c,"SHOP"))targets.add(target(game,player,"SHOP",cell,null,null));
        }
        if(a.lowestMind()<=0 || shadow)for(var other:store.rows("SELECT id,prestige FROM game_player WHERE game_id=? AND current_cell_id=? AND id<>? ORDER BY id",game,cell,player)){
            long id=n(other,"id");
            String protection=opponentTargets.reason(game,player,id);
            if(protection==null && review.guarded(game,id))protection="FLASH_SENTRY_PROTECTED";
            targets.add(target(game,player,"PLAYER_COINS",cell,id,protection));
            targets.add(target(game,player,"PLAYER_ITEM",cell,id,protection));
            if(a.lowestMind()<=-1 || shadow)targets.add(target(game,player,"PLAYER_PARTNER",cell,id,protection));
            if(skills.canStealQuest(a.lowestMind()))targets.add(target(game,player,"PLAYER_QUEST",cell,id,protection));
            if(shadow)targets.add(target(game,player,"PLAYER_PRESTIGE",cell,id,protection==null && n(other,"prestige")<=0?"NO_PRESTIGE":protection));
        }
        if(reason==null && targets.stream().noneMatch(t->Boolean.TRUE.equals(t.get("canExecute"))))reason=a.lowestMind()>1 && !shadow?"MIND_TOO_HIGH":"NO_LEGAL_TARGET";
        var out=new LinkedHashMap<String,Object>();out.put("version",1);out.put("canExecute",reason==null);out.put("unavailableReasonCode",reason);out.put("unavailableReason",textReason(reason));out.put("targets",targets);out.put("socialCost",skills.cost(Math.toIntExact(n(p,"current_social_points"))));out.put("lowestMind",a.lowestMind());out.put("highestMind",a.highest().get("mind"));out.put("attributeOptions",AttributeCalculator.KEYS.stream().map(k->Map.of("attributeType",k.toUpperCase(Locale.ROOT),"attributeValue",a.highest().get(k))).toList());out.put("active",activeView(game));return out;
    }
    private Map<String,Object> target(long game,long player,String type,long cell,Long victim,String reason){
        if(reason==null && cooling(game,player,key(type,cell,victim)))reason="TARGET_COOLDOWN";
        if(reason==null && victim!=null && pending.countActiveByGameAndPlayer(game,victim)>0)reason="TARGET_CHECK_PENDING";
        if(reason==null && type.equals("PLAYER_PARTNER") && !wishBook.available(game,player))reason="PARTNER_THEFT_SUCCESS_LIMIT";
        if(reason==null && CARD_TARGETS.contains(type) && selectable(game,player,type,victim).isEmpty())reason="NO_ELIGIBLE_CARD";
        var out=new LinkedHashMap<String,Object>();out.put("targetType",type);out.put("cellId",cell);out.put("targetPlayerId",victim);out.put("canExecute",reason==null);out.put("unavailableReasonCode",reason);out.put("unavailableReason",textReason(reason));
        int base=type.equals("WORK")?7:type.equals("SHOP")?8:0;
        int reduction=base==0?0:equippedReduction(game,player);
        int cloudModifier=clouds.modifier(game,player,base);
        int reviewModifier=base>0?checks.reviewDifficultyDelta(game,player):0;
        out.put("baseDifficulty",base==0?null:base);out.put("difficultyReduction",reduction);
        out.put("cloudDifficultyModifier",cloudModifier);out.put("reviewDifficultyModifier",reviewModifier);
        out.put("difficulty",base==0?null:base-reduction+cloudModifier+reviewModifier);
        out.put("theftModifier",itemState.equippedCount(game,player,1001)*2);out.put("disableLimit",victim==null?0:suppression.limit(game,player));out.put("disableCandidates",victim==null || reason!=null || suppression.limit(game,player)==0?List.of():suppression.candidates(game,victim));return out;
    }
    private int equippedReduction(long game,long player){return itemState.glassesReduction(game,player,attributes.calculate(game,player).highest().get("charm"));}
    public PendingGameCheck start(long game,long player,Map<String,Object> payload){
        if(!Set.of("targetType","targetPlayerId","attributeType","disabledTargets").containsAll(payload.keySet()))throw new BusinessException(ErrorCode.PARAM_INVALID);
        String type=s(payload,"targetType"),attr=s(payload,"attributeType");if(attr==null || !attr.equals(attr.toUpperCase(Locale.ROOT)) || !AttributeCalculator.KEYS.contains(attr.toLowerCase(Locale.ROOT)))throw new BusinessException(ErrorCode.PARAM_INVALID,"请选择服务端给出的六维属性编号");
        Long target=payload.get("targetPlayerId")==null?null:com.ariaplume.es.game.engine.pending.PendingParameters.positive(payload,"targetPlayerId");
        var skills=review.skills(game,player);
        var available=availability(game,player,skills);if(!Boolean.TRUE.equals(available.get("canExecute")))fail(s(available,"unavailableReasonCode"));
        var choice=((List<?>)available.get("targets")).stream().map(EngineStore::object).filter(t->Objects.equals(type,s(t,"targetType")) && Objects.equals(target,t.get("targetPlayerId")==null?null:n(t,"targetPlayerId"))).findFirst().orElseThrow(()->new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"目标不是本局当前允许的偷窃目标"));
        if(!Boolean.TRUE.equals(choice.get("canExecute")))fail(s(choice,"unavailableReasonCode"));
        var disabled=suppression.freeze(game,player,target,payload.get("disabledTargets"));
        int cost=Math.toIntExact(n(available,"socialCost"));long cell=n(store.player(game,player),"current_cell_id"),turn=n(store.clock(game,player),"personal_turn_no");
        long id=store.insert("INSERT INTO game_theft(flow_id,game_id,attacker_player_id,defender_player_id,target_type,target_key,cell_id,attribute_type,personal_turn_no,social_cost,status) VALUES(?,?,?,?,?,?,?,?,?,?,'CHECKING')",UUID.randomUUID().toString(),game,player,target,type,key(type,cell,target),cell,attr,turn,cost);
        facts.resource(game,player,"SOCIAL",-cost,"THEFT_COST",Map.of("theftId",id));
        review.started(game,player,id,type,skills);
        var attack=checks.prepareTheft(game,player,id,attr,target==null?Math.toIntExact(n(choice,"baseDifficulty")):0,cost,false,disabled);PendingGameCheck defense=null;
        if(target!=null)defense=checks.prepareTheft(game,target,id,attr,0,0,true,disabled);else dice.draw(attack,false);
        store.changed("UPDATE game_theft SET attacker_check_id=?,defender_check_id=? WHERE id=? AND game_id=?",attack.getId(),defense==null?null:defense.getId(),id,game);
        facts.event(game,player,"THEFT_STARTED","THEFT",id,"PLAYER",target,"PREPARED",null,null,Map.of("theftId",id,"targetType",type,"cellId",cell,"socialCost",cost));publish(game,id,player,"THEFT_PREPARED");return attack;
    }
    public boolean valid(PendingGameCheck c,long version){
        // 写事务使用锁内当前读，避免连接认证较早的一致读快照漏掉已确认状态或个人回合。
        boolean writing=org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive() && !org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly();String lock=writing?" FOR UPDATE":"";
        var t=store.one("SELECT * FROM game_theft WHERE game_id=? AND id=?"+lock,c.getGameId(),c.getBusinessSourceId());var state=store.one("SELECT * FROM game_engine_state WHERE game_id=?"+lock,c.getGameId());var session=store.one("SELECT * FROM game_session WHERE id=?"+lock,c.getGameId());var p=store.one("SELECT * FROM game_player WHERE game_id=? AND id=?"+lock,c.getGameId(),c.getPlayerId());var clock=store.one("SELECT * FROM game_player_runtime WHERE game_id=? AND player_id=?"+lock,c.getGameId(),c.getPlayerId());
        var snapshot=object(c.getPreparationJson());boolean defender=n(t,"defender_player_id")==c.getPlayerId();
        if(snapshot.containsKey("theftModifier") && (!(snapshot.get("theftModifier") instanceof Number) || n(snapshot,"theftModifier")!=c.getModifier()))return false;
        var original=object(attack(t).getPreparationJson());
        if(!Objects.equals(snapshot.get("disabledTargets"),original.get("disabledTargets")))return false;
        int base=opposed(t)?0:"WORK".equals(s(t,"target_type"))?7:8;
        if(snapshot.containsKey("reviewDifficultyModifier") && !(snapshot.get("reviewDifficultyModifier") instanceof Number))return false;
        if(base==0 && (n(snapshot,"reviewDifficultyModifier")!=0 || c.getDifficulty()!=0))return false;
        if(!"STEAL".equals(c.getActionType()) || !"THEFT".equals(c.getTriggerType()) || !Objects.equals(c.getAttributeType(),s(t,"attribute_type")) || !Objects.equals(snapshot.get("defender"),defender) || n(snapshot,"theftId")!=n(t,"id") || c.getSocialCost()!=(defender?0:n(t,"social_cost")) || n(snapshot,"baseDifficulty")!=base
                || c.getDifficulty()!=base-n(snapshot,"difficultyReduction")+n(snapshot,"cloudDifficultyModifier")+n(snapshot,"reviewDifficultyModifier"))return false;
        return "CHECKING".equals(s(t,"status")) && "RUNNING".equals(s(session,"status")) && "MIDDLE".equals(s(state,"phase")) && n(state,"current_player_id")==n(t,"attacker_player_id") && Objects.equals(c.getStateVersion(),version) && Objects.equals(c.getTurnSeq(),n(session,"current_turn_seq")) && Objects.equals(c.getPersonalTurnNo(),n(clock,"personal_turn_no")) && Objects.equals(c.getUserId(),n(p,"user_id")) && n(p,"current_cell_id")==n(t,"cell_id") && c.getQuestPointCellId()==n(t,"cell_id") && (n(t,"attacker_check_id")==c.getId() && n(t,"attacker_player_id")==c.getPlayerId() || n(t,"defender_check_id")==c.getId() && n(t,"defender_player_id")==c.getPlayerId());
    }
    public String controlReason(PendingGameCheck c,boolean drawing){
        var t=row(c);if(!"CHECKING".equals(s(t,"status")))return "THEFT_FINALIZED";if(confirmed(t,c.getPlayerId()))return "SIDE_CONFIRMED";
        if(drawing){if(c.getPlayerId()==n(t,"attacker_player_id") && opposed(t) && EngineServerDice.current(defense(t)).isEmpty())return "DEFENDER_DRAW_FIRST";return null;}
        if(EngineServerDice.current(attack(t)).isEmpty() || opposed(t) && EngineServerDice.current(defense(t)).isEmpty())return "WAIT_BOTH_ROLLS";return null;
    }
    public boolean specialSkill(long game,long player){var c=pending.selectActiveByGameAndPlayer(game,player);return owns(c) && controlReason(c,false)==null;}
    public void ensureControl(PendingGameCheck c,boolean drawing){String reason=controlReason(c,drawing);if(reason!=null)fail(reason);}
    private Map<String,Object> frozen(PendingGameCheck c){return Map.of("checkId",c.getId(),"authorizationRound",c.getAuthorizationRound(),"rawDice",n(EngineServerDice.current(c),"rawDice"),"effectiveDice",n(EngineServerDice.current(c),"effectiveDice"),"skillBonus",EngineServerDice.skillBonus(c),"attributeValue",c.getAttributeValue(),"modifier",c.getModifier(),"finalValue",total(c));}
    private int total(PendingGameCheck c){return Math.addExact(Math.addExact(c.getAttributeValue(),c.getModifier()),Math.addExact((int)n(EngineServerDice.current(c),"effectiveDice"),EngineServerDice.skillBonus(c)));}
    public void confirm(PendingGameCheck c,boolean fallback){
        ensureControl(c,false);if(EngineServerDice.current(c).isEmpty())throw new BusinessException(ErrorCode.CHECK_DICE_NOT_GENERATED);
        boolean attacker=n(row(c),"attacker_player_id")==c.getPlayerId();String side=attacker?"attacker":"defender";
        store.changed("UPDATE game_theft SET "+side+"_confirmed=1,"+side+"_result_json=? WHERE game_id=? AND id=? AND status='CHECKING' AND "+side+"_confirmed=0",json(frozen(c)),c.getGameId(),c.getBusinessSourceId());
        var t=row(c);publish(c.getGameId(),n(t,"id"),c.getPlayerId(),"THEFT_SIDE_CONFIRMED");
        if(n(t,"attacker_confirmed")==1 && (!opposed(t) || n(t,"defender_confirmed")==1))settle(t,fallback);
    }
    private void settle(Map<String,Object> t,boolean fallback){
        long game=n(t,"game_id"),id=n(t,"id"),actor=n(t,"attacker_player_id");var a=pending.selectByIdForUpdate(n(t,"attacker_check_id"));var d=opposed(t)?pending.selectByIdForUpdate(n(t,"defender_check_id")):null;
        int attack=Math.toIntExact(n(object(t.get("attacker_result_json")),"finalValue"));boolean won=d==null?attack>=a.getDifficulty():attack>n(object(t.get("defender_result_json")),"finalValue");
        if(won && "PLAYER_PARTNER".equals(s(t,"target_type")))wishBook.claimSuccess(game,actor,id);
        checks.completeTheft(a,won,fallback);if(d!=null)checks.completeTheft(d,!won,fallback);
        var result=new LinkedHashMap<String,Object>();result.put("theftId",id);result.put("success",won);result.put("targetType",s(t,"target_type"));result.put("attackerResult",object(t.get("attacker_result_json")));if(d!=null)result.put("defenderResult",object(t.get("defender_result_json")));int gained=0;
        if(won && "WORK".equals(s(t,"target_type"))){gained=rewardSettlement.grant(game,actor,"COINS",2,"THEFT_WORK_PAYOUT",Map.of("theftId",id)).adjusted().get("COINS");}
        if(won && "PLAYER_COINS".equals(s(t,"target_type"))){long victim=n(t,"defender_player_id");gained=Math.min(3,(int)n(store.player(game,victim),"coins"));facts.resource(game,victim,"COINS",-gained,"THEFT_TRANSFER",Map.of("theftId",id,"toPlayerId",actor));facts.resource(game,actor,"COINS",gained,"THEFT_TRANSFER",Map.of("theftId",id,"fromPlayerId",victim));}
        result.put("actualGains",Map.of("coins",gained));result.put("coinsAfter",n(store.player(game,actor),"coins"));
        var skills=review.skills(game,actor);
        review.settle(game,actor,t,won,skills,result);
        long penaltyReward=won?0:penalties.begin(game,actor,id,result,skills);
        store.changed("UPDATE game_theft SET success=?,status=?,result_json=?,completed_at=NOW() WHERE game_id=? AND id=? AND status='CHECKING'",won?1:0,won?"COMPLETED":penaltyReward>0?"REWARD_PENDING":"FAILED",json(result),game,id);
        if(penaltyReward>0)store.changed("UPDATE game_theft SET selection_reward_id=? WHERE game_id=? AND id=?",penaltyReward,game,id);
        facts.event(game,actor,"THEFT_RESOLVED","THEFT",id,"PLAYER",t.get("defender_player_id")==null?null:n(t,"defender_player_id"),won?"SUCCESS":"FAILURE",null,null,result);
        publish(game,id,actor,"THEFT_RESOLVED");
        if(won && CARD_TARGETS.contains(s(t,"target_type"))){var cards=selectable(game,actor,s(t,"target_type"),opposed(t)?n(t,"defender_player_id"):null);long reward=rewards.enqueue(game,actor,"THEFT_SELECTION","THEFT_SELECTION",id,cards);if(reward>0){store.changed("UPDATE game_theft SET status='SELECTING',selection_reward_id=? WHERE id=? AND game_id=?",reward,id,game);publish(game,id,actor,"THEFT_CANDIDATES_REVEALED");}}
        events.flush(GameOperationEventScope.current());if(!won)penalties.finish(game,id);else phases.resume(game);events.flush(GameOperationEventScope.current());
        if(!won && penaltyReward==0)publicOps.capture(game,actor,"SYSTEM_ADVANCE",GameOperationEventScope.current().origin(),null,null);
    }
    public void select(long game,long player,Map<String,Object> head,Map<String,Object> candidate,boolean abandon){
        var t=row(game,n(head,"source_id"));if(!"SELECTING".equals(s(t,"status")) || n(t,"selection_reward_id")!=n(head,"id") || n(t,"attacker_player_id")!=player)fail("THEFT_SELECTION_EXPIRED");
        if(abandon){com.ariaplume.es.game.engine.pending.PendingContext.finish(game,n(head,"id"),"ABANDONED",false,null);store.changed("UPDATE game_theft SET status='COMPLETED' WHERE id=? AND game_id=?",n(t,"id"),game);com.ariaplume.es.game.engine.pending.PendingContext.afterClose(()->publish(game,n(t,"id"),player,"THEFT_SELECTION_ABANDONED"));return;}
        var current=selectable(game,s(t,"target_type"),opposed(t)?n(t,"defender_player_id"):null).stream().filter(c->sameCard(candidate,c)).findFirst().orElseThrow(()->new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"选定实卡已失效，请刷新；不会替选其他卡"));
        if("PLAYER_QUEST".equals(s(t,"target_type"))){
            long theftId=n(t,"id");
            com.ariaplume.es.game.engine.pending.PendingContext.finish(game,n(head,"id"),"CLAIMED",false,null);
            com.ariaplume.es.game.engine.pending.PendingContext.afterClose(()->{
                long reward=paper.moveToPending(game,player,n(t,"defender_player_id"),current,theftId);
                store.changed("UPDATE game_theft SET status='REWARD_PENDING',received_reward_id=? WHERE id=? AND game_id=? AND status='SELECTING'",reward,theftId,game);
                publish(game,theftId,player,"THEFT_CARD_SELECTED");
            });
            return;
        }
        long victim=t.get("defender_player_id")==null?0:n(t,"defender_player_id");var effectiveBefore=victim==0?Set.<Long>of():equipmentChanges.snapshot(game,victim);
        long id=n(t,"id");boolean partner="PLAYER_PARTNER".equals(s(t,"target_type"));long real=n(current,partner?"gamePartnerCardId":"gameItemCardId");var bind=new LinkedHashMap<String,Object>();bind.put("owner_player_id",player);
        if(partner){roster.detachForTheft(game,n(t,"defender_player_id"),n(current,"playerPartnerId"),player);}
        else{String before;if("SHOP".equals(s(t,"target_type"))){before="SHELF";store.changed("DELETE FROM shop_shelf WHERE game_id=? AND id=? AND item_card_id=?",game,n(current,"shelfSlotId"),real);bind.put("shop_shelf_id",null);}else{before="HAND";store.changed("UPDATE player_item SET location='STOLEN' WHERE id=? AND game_id=? AND player_id=? AND location='HAND'",n(current,"playerItemId"),game,n(t,"defender_player_id"));}bind.put("player_item_id",null);decks.lifecycle().transition(game,DeckKind.ITEM,real,before,"PENDING",bind);}
        com.ariaplume.es.game.engine.pending.PendingContext.finish(game,n(head,"id"),"CLAIMED",false,null);
        com.ariaplume.es.game.engine.pending.PendingContext.afterClose(()->{
        var received=Map.<String,Object>of("cardId",real,partner?"partnerId":"itemId",n(current,partner?"partnerId":"itemId"));long reward=rewards.enqueue(game,player,partner?"PARTNER":"ITEM","THEFT_TRANSFER",id,List.of(received));
        store.changed("UPDATE game_theft SET status='REWARD_PENDING',received_reward_id=? WHERE id=? AND game_id=?",reward,id,game);
        facts.event(game,player,partner?"PARTNER_TRANSFERRED":"ITEM_TRANSFERRED","THEFT",id,partner?"PARTNER_CARD":"ITEM_CARD",real,"SUCCESS","OWNER",null,current);
        if(victim>0)equipmentChanges.reconcile(game,victim,effectiveBefore,true,partner?"PARTNER_CAPACITY_LOSS":"MACHINE_PASSIVE_LOSS");
        if("SHOP".equals(s(t,"target_type")))decks.replenishPublicShop(game);publish(game,id,player,"THEFT_CARD_SELECTED");
        });
    }
    public void received(long game,long player,Map<String,Object> head,boolean abandon){
        var t=row(game,n(head,"source_id"));var card=objects(head.get("candidates_json")).get(0);boolean partner="PARTNER".equals(s(head,"kind"));var outcome=new LinkedHashMap<String,Object>();outcome.put("rewardId",n(head,"id"));outcome.put("kind",s(head,"kind"));outcome.put("abandoned",abandon);outcome.put("received",!abandon);outcome.put("card",card);
        if(!abandon && "QUEST".equals(s(head,"kind"))){
            var held=store.one("SELECT player_quest_id FROM game_quest_deck WHERE game_id=? AND owner_player_id=? AND id=? AND quest_id=? AND status='HELD'",game,player,n(card,"cardId"),n(card,"questId"));
            outcome.put("actualGains",Map.of("quests",List.of(Map.of("playerQuestId",n(held,"player_quest_id"),"questId",n(card,"questId"),"gameQuestCardId",n(card,"cardId")))));
        }
        else if(!abandon){var owned=store.one(partner?"SELECT id FROM player_partner WHERE game_id=? AND player_id=? AND partner_card_id=? AND status='PENDING_ACTIVE'":"SELECT id FROM player_item WHERE game_id=? AND player_id=? AND item_card_id=? AND location='HAND'",game,player,n(card,"cardId"));outcome.put("actualGains",Map.of(partner?"partners":"items",List.of(Map.of(partner?"playerPartnerId":"playerItemId",n(owned,"id"),partner?"partnerId":"itemId",n(card,partner?"partnerId":"itemId"),partner?"gamePartnerCardId":"gameItemCardId",n(card,"cardId")))));}
        else outcome.put("actualGains",Map.of());var result=new LinkedHashMap<>(object(t.get("result_json")));result.put("rewardOutcomes",List.of(outcome));store.changed("UPDATE game_theft SET status='COMPLETED',result_json=? WHERE game_id=? AND id=? AND status='REWARD_PENDING'",json(result),game,n(t,"id"));publish(game,n(t,"id"),player,abandon?"THEFT_REWARD_ABANDONED":"THEFT_REWARD_CLAIMED");
    }
    public void publish(long game,long id,long actor,String type){publish(game,id,actor,type,Map.of());}
    public void publish(long game,long id,long actor,String type,Map<String,Object> details){publicOps.theft(game,actor,type,view(row(game,id)),details);}
    public Map<String,Object> activeView(long game){var t=active(game);return t==null?null:view(t);}
    // 结束入口只终结协调与未确认判定，不改分数、不补跑END、不重写实卡历史归属。
    public void ended(long game){
        var t=active(game);
        if(t==null)return;
        long version=n(store.one("SELECT state_version FROM game_session WHERE id=?",game),"state_version");
        for(String key:List.of("attacker_check_id","defender_check_id"))if(t.get(key)!=null){
            var c=pending.selectByIdForUpdate(n(t,key));
            if(c!=null && "WAITING_ROLL".equals(c.getStatus()) && pending.cancelWithReason(c.getId(),version,GameOperationEventScope.current().operationId(),"GAME_ENDED")!=1)
                throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
        }
        if("REWARD_PENDING".equals(s(t,"status")) && object(t.get("result_json")).get("escape") instanceof Map<?,?> raw){
            var escape=object(raw);
            if("CHECKING".equals(s(escape,"status"))){
                var check=pending.selectByIdForUpdate(n(escape,"checkId"));
                if(check==null || check.getGameId()!=game || check.getPlayerId()!=n(t,"attacker_player_id") || !"PARTNER_SKILL".equals(check.getBusinessType())
                        || pending.cancelWithReason(check.getId(),version,GameOperationEventScope.current().operationId(),"GAME_ENDED")!=1)
                    throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
                penalties.cancelEscape(check);
            }
        }
        store.changed("UPDATE game_theft SET status='CANCELLED',completed_at=NOW() WHERE id=? AND game_id=? AND status=?",n(t,"id"),game,s(t,"status"));
        facts.event(game,n(t,"attacker_player_id"),"THEFT_CANCELLED","THEFT",n(t,"id"),"THEFT",n(t,"id"),"CANCELLED",null,null,Map.of("reason","GAME_ENDED"));
        publish(game,n(t,"id"),n(t,"attacker_player_id"),"THEFT_CANCELLED");
    }
    public Map<String,Object> view(Map<String,Object> t){
        // 内部发布去重标记不透传到本人或公共轮询DTO。
        if(t.get("result_json")!=null){
            var result=new LinkedHashMap<>(object(t.get("result_json")));
            if(result.get("penalty") instanceof Map<?,?>){var penalty=new LinkedHashMap<>(object(result.get("penalty")));penalty.remove("outcomeRecorded");result.put("penalty",penalty);}
            t=new LinkedHashMap<>(t);t.put("result_json",json(result));
        }
        var waiting=new ArrayList<Long>();String stage="TERMINAL";
        if("CHECKING".equals(s(t,"status"))){if(opposed(t) && EngineServerDice.current(defense(t)).isEmpty()){stage="DEFENDER_DRAW";waiting.add(n(t,"defender_player_id"));}else if(EngineServerDice.current(attack(t)).isEmpty()){stage="ATTACKER_DRAW";waiting.add(n(t,"attacker_player_id"));}else{stage="CONFIRMING";if(n(t,"attacker_confirmed")==0)waiting.add(n(t,"attacker_player_id"));if(opposed(t) && n(t,"defender_confirmed")==0)waiting.add(n(t,"defender_player_id"));}}
        else if(Set.of("SELECTING","REWARD_PENDING").contains(s(t,"status"))){stage="SELECTING".equals(s(t,"status"))?"SELECT_CARD":"CLAIM_REWARD";waiting.add(n(t,"attacker_player_id"));}
        if(penalties.waiting(t))stage="PENALTY_CHOICE";
        if("REWARD_PENDING".equals(s(t,"status")) && object(t.get("result_json")).get("penalty") instanceof Map<?,?> penalty && "ESCAPE_CHECK".equals(penalty.get("status")))stage="ESCAPE_CHECK";
        var out=new LinkedHashMap<String,Object>();out.put("theftId",n(t,"id"));out.put("flowId",s(t,"flow_id"));out.put("stage",stage);out.put("waitingForPlayerIds",waiting);out.put("status",s(t,"status"));out.put("attackerPlayerId",n(t,"attacker_player_id"));out.put("defenderPlayerId",t.get("defender_player_id"));out.put("targetType",s(t,"target_type"));out.put("cellId",n(t,"cell_id"));out.put("attributeType",s(t,"attribute_type"));out.put("socialCost",n(t,"social_cost"));out.put("attacker",side(attack(t),n(t,"attacker_confirmed")==1));if(opposed(t))out.put("defender",side(defense(t),n(t,"defender_confirmed")==1));out.put("result",t.get("result_json")==null?null:object(t.get("result_json")));out.put("selectionRewardId",t.get("selection_reward_id"));out.put("receivedRewardId",t.get("received_reward_id"));
        if("SELECTING".equals(s(t,"status"))){
            var candidates=new ArrayList<Map<String,Object>>();
            long game=n(t,"game_id");
            for(var c:selectable(game,s(t,"target_type"),opposed(t)?n(t,"defender_player_id"):null)){
                var candidate=new LinkedHashMap<>(c);
                ResourceKind kind=c.containsKey("questId")?ResourceKind.QUEST:c.containsKey("partnerId")?ResourceKind.PARTNER:ResourceKind.ITEM;
                String key=kind==ResourceKind.QUEST?"questId":kind==ResourceKind.PARTNER?"partnerId":"itemId";
                candidate.put("face",projector.face(game,kind,n(c,key)));
                candidates.add(candidate);
            }
            out.put("selectionCandidates",candidates);
        }
        return out;
    }
    private Map<String,Object> side(PendingGameCheck c,boolean confirmed){
        var out=new LinkedHashMap<String,Object>();out.put("playerId",c.getPlayerId());out.put("checkId",c.getId());out.put("authorizationRound",c.getAuthorizationRound());out.put("stateVersion",c.getStateVersion());out.put("attributeValue",c.getAttributeValue());out.put("modifier",c.getModifier());out.put("difficulty",c.getDifficulty()==0?null:c.getDifficulty());out.put("expiresAt",c.getExpiresAt()==null?null:c.getExpiresAt().toString());out.put("confirmed",confirmed);
        var preparation=object(c.getPreparationJson());out.put("disabledTargets",preparation.getOrDefault("disabledTargets",List.of()));out.put("modifierSources",preparation.getOrDefault("modifierSources",List.of()));
        if("CANCELLED".equals(c.getStatus())){out.put("diceState","CANCELLED");return out;}
        out.put("diceState",s(EngineServerDice.state(c),"phase"));
        if(!EngineServerDice.current(c).isEmpty()){
            var point=EngineServerDice.current(c);var publicPoint=new LinkedHashMap<String,Object>();for(String key:List.of("authorizationRound","effectiveDice","fixedEffectSource","skillBonus","skillEffectSource","finalValuePreview","generatedAt"))if(point.containsKey(key))publicPoint.put(key,point.get(key));out.put("currentRoll",publicPoint);
        }return out;
    }
    public void maintain(long game,boolean onlyDamage){
        var t=active(game);if(t==null || !"CHECKING".equals(s(t,"status")))return;
        var sides=new ArrayList<PendingGameCheck>();if(opposed(t))sides.add(pending.selectByIdForUpdate(n(t,"defender_check_id")));sides.add(pending.selectByIdForUpdate(n(t,"attacker_check_id")));
        try(var scope=GameOperationEventScope.open(game,"THEFT_SYSTEM:"+n(t,"id")+":"+n(store.one("SELECT state_version FROM game_session WHERE id=?",game),"state_version"),"STEAL","SYSTEM",null)){
            for(var c:sides)if(context.damage(c)!=null || !context.valid(c,n(store.one("SELECT state_version FROM game_session WHERE id=?",game),"state_version"))){long version=versions.increment(game,-1);for(var other:sides)if(pending.cancelWithReason(other.getId(),version,scope.operationId(),"THEFT_SNAPSHOT_INVALID")!=1)throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);store.changed("UPDATE game_theft SET status='CANCELLED',completed_at=NOW() WHERE id=? AND game_id=? AND status='CHECKING'",n(t,"id"),game);facts.event(game,c.getPlayerId(),"THEFT_CANCELLED","THEFT",n(t,"id"),"CHECK",c.getId(),"CANCELLED",null,null,Map.of("reason","THEFT_SNAPSHOT_INVALID"));events.flush(scope);publish(game,n(t,"id"),c.getPlayerId(),"THEFT_CANCELLED");return;}
            if(onlyDamage)return;
            for(var c:sides){if(confirmed(row(c),c.getPlayerId()))continue;boolean due=!c.getExpiresAt().isAfter(LocalDateTime.now()) || connections.fallbackDue(store.player(game,c.getPlayerId()));if(!due)continue;if(controlReason(c,true)==null && EngineServerDice.current(c).isEmpty()){versions.increment(game,-1);c=pending.selectByIdForUpdate(c.getId());dice.draw(c,false);publish(game,n(t,"id"),c.getPlayerId(),"THEFT_DICE_GENERATED");}}
            for(var c:sides){c=pending.selectByIdForUpdate(c.getId());if(!"CHECKING".equals(s(row(c),"status")))break;if(confirmed(row(c),c.getPlayerId()))continue;if((!c.getExpiresAt().isAfter(LocalDateTime.now()) || connections.fallbackDue(store.player(game,c.getPlayerId()))) && controlReason(c,false)==null){versions.increment(game,-1);confirm(pending.selectByIdForUpdate(c.getId()),true);}}
            events.flush(scope);
        }
    }
}
