package com.ariaplume.es.game.engine.check;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.quest.EngineQuests;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.entity.GameCheckLog;
import com.ariaplume.es.game.mapper.GameCheckLogMapper;
import com.ariaplume.es.game.vo.CheckLogVO;
import com.ariaplume.es.rule.check.CheckArithmetic;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import org.springframework.stereotype.Service;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EngineChecks {
    private final EngineStore store;private final EngineAttributes attributes;private final EngineFacts facts;
    private final EngineQuests quests;private final PendingGameCheckMapper pending;private final GameCheckLogMapper logs;
    private final EngineBusinessChecks businesses;private final EngineCheckContext context;
    private final SecureRandom random=new SecureRandom();
    @org.springframework.beans.factory.annotation.Autowired private EngineServerDice serverDice;
    @org.springframework.beans.factory.annotation.Autowired
    private com.ariaplume.es.game.engine.map.EngineForestMoves forest;
    public EngineChecks(EngineStore store,EngineAttributes attributes,EngineFacts facts,EngineQuests quests,PendingGameCheckMapper pending,GameCheckLogMapper logs,EngineBusinessChecks businesses,EngineCheckContext context){
        this.store=store;this.attributes=attributes;this.facts=facts;this.quests=quests;this.pending=pending;this.logs=logs;this.businesses=businesses;this.context=context;
    }
    public PendingGameCheck create(long gameId,long playerId,long questId,String action,String attribute) {
        var instance=quests.active(gameId,playerId,questId);quests.validateLocation(gameId,playerId,instance);
        var config=store.admitted(gameId,ResourceKind.QUEST,questId);
        String trigger=s(config,"trigger_type");
        if(!Set.of("SOCIAL_CHECK","FULL_SOCIAL_CHECK").contains(trigger))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"任务不是主动判定任务");
        if(!("QUEST_"+trigger).equals(action))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"任务判定行动类型不匹配");
        String types=s(config,"check_attribute_types");
        if(types==null || !Arrays.asList(types.split(",")).contains(attribute))throw new BusinessException(ErrorCode.PARAM_INVALID,"属性不属于任务可判定类型");
        var target=quests.checkTarget(gameId,playerId,instance,attribute);
        if(pending.countActiveByGameAndPlayer(gameId,playerId)>0)throw new BusinessException(ErrorCode.CHECK_ROLL_PENDING);
        var p=store.player(gameId,playerId);int cost=(int)n(config,"required_social_cost");
        if(trigger.equals("FULL_SOCIAL_CHECK")) {
            cost=attributes.resolveBestAttribute(gameId,playerId,n(p,"initial_character_id"),"SOCIAL");
            if(n(p,"current_social_points")!=cost)throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH,"社交点必须满");
        }
        facts.resource(gameId,playerId,"SOCIAL",-cost,"QUEST_CHECK_COST",Map.of("playerQuestId",n(instance,"id")));
        var source=new LinkedHashMap<String,Object>();source.put("questCode",s(config,"quest_code"));
        if(target!=null){source.put("objectiveId",n(target,"_copyId"));source.put("objectiveKey",s(target,"objective_key"));source.put("objectiveAttribute",attribute);}
        return prepare(gameId,playerId,"QUEST",n(instance,"id"),questId,n(instance,"id"),action,trigger,attribute,(int)n(config,"difficulty_level"),cost,source);
    }
    public Map<String,Object> preview(long game,long player,String action,Long questId,Long playerQuestId,Long target,String selected){
        var out=new LinkedHashMap<String,Object>();out.put("actionType",action);out.put("diceProtocol",EngineServerDice.PROTOCOL);
        var p=store.player(game,player);String business;int cost,difficulty;List<String> types;
        if("WORK".equals(action)){
            business="WORK";
            var cell=store.config(game,ResourceKind.CELL,n(p,"current_cell_id"));
            var work=store.configs(game,ResourceKind.WORK,true).stream().filter(w->n(w,"cell_id")==n(p,"current_cell_id") || tag(cell,s(w,"required_cell_tag"))).sorted(Comparator.comparingLong(w->n(w,"id"))).findFirst().orElseThrow(()->new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"当前位置不是打工点"));
            types="ANY".equals(s(work,"attribute_type"))?List.of("STRENGTH","SPEED","SOCIAL","CHARM","MAGIC","MIND"):List.of(s(work,"attribute_type"));
            cost=(int)n(work,"social_cost");difficulty=(int)n(work,"difficulty");out.put("rule",work);
        }else if(Set.of("QUEST_SOCIAL_CHECK","QUEST_FULL_SOCIAL_CHECK").contains(action)){
            business="QUEST";if(questId==null)throw new BusinessException(ErrorCode.PARAM_INVALID,"缺少questId");
            var instance=quests.active(game,player,questId);quests.validateLocation(game,player,instance);
            if(playerQuestId!=null && playerQuestId!=n(instance,"id"))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"任务实例已变化");
            var config=store.admitted(game,ResourceKind.QUEST,questId);
            if(!action.equals("QUEST_"+s(config,"trigger_type")))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE);
            types=Arrays.asList(Objects.toString(config.get("check_attribute_types"),"").split(","));
            cost="QUEST_FULL_SOCIAL_CHECK".equals(action)?attributes.resolveBestAttribute(game,player,n(p,"initial_character_id"),"SOCIAL"):(int)n(config,"required_social_cost");
            difficulty=(int)n(config,"difficulty_level");out.put("questId",questId);out.put("playerQuestId",n(instance,"id"));out.put("content",s(config,"description"));
            if("QUEST_FULL_SOCIAL_CHECK".equals(action) && n(p,"current_social_points")!=cost)throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH,"社交点必须满");
        }else if("DRAW_PARTNER_OFFER".equals(action)){
            business="PARTNER_RECRUIT";types=List.of("SOCIAL");cost=2;difficulty=0;
            if(!tag(store.config(game,ResourceKind.CELL,n(p,"current_cell_id")),"PARTNER_SUMMON"))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"当前位置不可招募伙伴");
        }else if("MOVE_ONE_STEP".equals(action)){
            business="FOREST_MOVE";types=List.of();cost=0;difficulty=0;
            if(target==null)throw new BusinessException(ErrorCode.PARAM_INVALID,"缺少targetCellId");
            out.put("movement",forest.preparation(game,player,target));
            if(n(p,"current_speed_points")<1)throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH);
        }else throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"不支持该预览业务");
        out.put("businessType",business);out.put("socialCost",cost);out.put("speedCost","FOREST_MOVE".equals(business)?1:0);
        out.put("difficulty",types.isEmpty()?null:difficulty);out.put("modifier",types.isEmpty()?null:0);
        var choices=new ArrayList<Map<String,Object>>();
        for(String type:types){
            String reason=null;
            if(questId!=null)try{quests.checkTarget(game,player,quests.active(game,player,questId),type,false);}catch(BusinessException invalid){reason=invalid.getMessage();}
            var option=new LinkedHashMap<String,Object>();option.put("attributeType",type);option.put("attributeValue",attributes.resolveBestAttribute(game,player,n(p,"initial_character_id"),type));option.put("canSelect",reason==null);option.put("unavailableReason",reason);choices.add(option);
        }
        if(n(p,"current_social_points")<cost)throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH);
        String attribute=selected==null && types.size()==1?types.get(0):selected;
        if(attribute!=null && !types.contains(attribute))throw new BusinessException(ErrorCode.PARAM_INVALID,"所选属性不符合业务规则");
        if(attribute!=null && questId!=null)quests.checkTarget(game,player,quests.active(game,player,questId),attribute,false);
        out.put("attributeOptions",choices);out.put("attributeType",attribute);out.put("requiresAttributeSelection",types.size()>1);
        out.put("attributeValue",attribute==null?null:attributes.resolveBestAttribute(game,player,n(p,"initial_character_id"),attribute));
        out.put("canStart",types.isEmpty() || attribute!=null);out.put("unavailableReasonCode",types.size()>1 && attribute==null?"ATTRIBUTE_REQUIRED":null);
        out.put("pendingFixedDice",store.optional("SELECT id FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code='HONG_FANG_NEXT_CHECK' AND status='ACTIVE' ORDER BY id LIMIT 1",game,player)==null?null:6);
        return out;
    }
    public PendingGameCheck createWork(long game,long player,String attribute) {
        var rule=businesses.workRule(game,player,attribute);int cost=(int)n(rule,"social_cost");
        facts.resource(game,player,"SOCIAL",-cost,"WORK_COST",Map.of("workId",n(rule,"id")));
        return prepare(game,player,"WORK",n(rule,"id"),null,null,"WORK","WORK",attribute,(int)n(rule,"difficulty"),cost,Map.of("rule",rule));
    }
    public PendingGameCheck createRecruit(long game,long player) {
        long cell=n(store.player(game,player),"current_cell_id");
        if(!tag(store.config(game,ResourceKind.CELL,cell),"PARTNER_SUMMON"))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"当前位置不可招募伙伴");
        facts.resource(game,player,"SOCIAL",-2,"PARTNER_OFFER",Map.of());
        return prepare(game,player,"PARTNER_RECRUIT",cell,null,null,"DRAW_PARTNER_OFFER","PARTNER_RECRUIT","SOCIAL",0,2,Map.of("bands",List.of(4,6,8),"counts",List.of(1,2,3,4)));
    }
    public PendingGameCheck createForest(long game,long player,long target){
        var snapshot=forest.preparation(game,player,target);
        facts.resource(game,player,"SPEED",-1,"FOREST_MOVE_COST",snapshot);
        var check=prepare(game,player,"FOREST_MOVE",n(snapshot,"fromCellId"),null,null,"MOVE_ONE_STEP","FOREST_MOVE","DIRECTION",0,0,snapshot);
        facts.event(game,player,com.ariaplume.es.history.constant.GameEventTypes.FOREST_MOVE_PREPARED,"PENDING_CHECK",check.getId(),"MOVEMENT",check.getId(),"WAITING_ROLL",null,null,object(check.getPreparationJson()));
        return check;
    }
    private PendingGameCheck prepare(long gameId,long playerId,String business,long sourceId,Long questId,Long instanceId,String action,String trigger,String attribute,int difficulty,int cost,Map<String,Object> details) {
        if(pending.countActiveByGameAndPlayer(gameId,playerId)>0)throw new BusinessException(ErrorCode.CHECK_ROLL_PENDING);
        var p=store.player(gameId,playerId);
        var session=store.one("SELECT * FROM game_session WHERE id=?",gameId);
        var check=new PendingGameCheck();check.setGameId(gameId);check.setPlayerId(playerId);check.setUserId(n(p,"user_id"));
        check.setQuestId(questId);check.setPlayerQuestId(instanceId);check.setQuestPointId(null);check.setQuestPointCellId(n(p,"current_cell_id"));
        check.setTurnSeq(n(session,"current_turn_seq"));check.setStateVersion(n(session,"state_version"));check.setActionType(action);
        check.setTriggerType(trigger);check.setSourceType("V2_"+business);check.setAttributeType(attribute);
        boolean direction="FOREST_MOVE".equals(business);
        // DIRECTION 仅为存储类型标记，方向骰没有属性、修正或难度，不进入属性算法。
        check.setAttributeValue(direction?null:attributes.resolveBestAttribute(gameId,playerId,n(p,"initial_character_id"),attribute));
        check.setModifier(direction?null:0);check.setDifficulty(direction?null:difficulty);check.setDiceOverride(consumeDiceOverride(gameId,playerId));
        check.setSocialCost(cost);check.setRemainingSocial((int)n(store.player(gameId,playerId),"current_social_points"));
        check.setAttemptNo(1);check.setRollType("INITIAL");check.setStatus("WAITING_ROLL");check.setPaidRerollRequested(false);
        check.setContinueOnFailure(false);check.setFallbackUsed(false);check.setAttemptHistory("[]");check.setExpiresAt(LocalDateTime.now().plusSeconds(120).withNano(0));
        if(direction || EngineAdmission.activeDice(store.state(gameId))) {
            check.setBusinessType(business);check.setBusinessSourceId(sourceId);check.setPersonalTurnNo(n(store.clock(gameId,playerId),"personal_turn_no"));
            check.setAuthorizationRound(0);check.setFreeRerollUsed(false);check.setPaidRerollUsed(false);
            var snapshot=new LinkedHashMap<String,Object>(details);snapshot.put("businessType",business);snapshot.put("sourceId",sourceId);snapshot.put("cellId",n(p,"current_cell_id"));snapshot.put("socialCost",cost);
            snapshot.put("operationId",com.ariaplume.es.history.service.GameOperationEventScope.current().operationId());
            check.setPreparationJson(json(snapshot));
        }
        if(pending.insert(check)!=1 || check.getId()==null)throw new IllegalStateException("待判定未落库");return check;
    }
    public CheckLogVO automatic(long gameId,long playerId,String attribute,int difficulty,String source) {
        if(EngineAdmission.activeDice(store.state(gameId)))throw new BusinessException(ErrorCode.CHECK_ROLL_PENDING,"本批主动判定必须通过待投骰最终确认");
        int dice=random.nextInt(6)+1;Integer override=consumeDiceOverride(gameId,playerId);
        var result=CheckArithmetic.resolve(attribute,attributes.resolveBestAttribute(gameId,playerId,n(store.player(gameId,playerId),"initial_character_id"),attribute),0,difficulty,override==null?dice:override);
        record(gameId,playerId,source,result,null,dice,false);return result;
    }
    public record Resolution(CheckLogVO checkResult,com.ariaplume.es.work.vo.WorkResultVO workResult,Long partnerOfferId,com.ariaplume.es.game.vo.MovementResultVO movement) { }
    public Resolution finish(PendingGameCheck check,int dice,boolean fallback) {
        validate(check);
        if(EngineServerDice.enabled(check)){
            if(EngineServerDice.current(check).isEmpty() || n(EngineServerDice.current(check),"rawDice")!=dice)throw new BusinessException(ErrorCode.CHECK_DICE_NOT_GENERATED);
            serverDice.completed(check);
        }
        long oldVersion=check.getStateVersion();
        store.changed("UPDATE game_session SET state_version=state_version+1 WHERE id=? AND state_version=?",check.getGameId(),oldVersion);
        if("FOREST_MOVE".equals(check.getBusinessType())) {
            int effective=EngineServerDice.effective(check,dice);
            check.setStateVersion(oldVersion+1);check.setStatus("COMPLETED");check.setSubmittedDice(dice);check.setEffectiveDice(effective);
            check.setFinalValue(null);check.setSuccess(null);check.setFallbackUsed(fallback);check.setCompletedAt(LocalDateTime.now());
            check.setSettlementOperationId(com.ariaplume.es.history.service.GameOperationEventScope.current().operationId());
            check.setAttemptHistory(json(List.of(Map.of("authorizationRound",check.getAuthorizationRound(),"submittedDice",dice,"effectiveDice",effective))));
            if(pending.complete(check)!=1)throw new IllegalStateException("方向骰最终状态未落库");
            return new Resolution(null,null,null,forest.finish(check,effective,fallback));
        }
        var result=CheckArithmetic.resolve(check.getAttributeType(),check.getAttributeValue(),check.getModifier(),check.getDifficulty(),EngineServerDice.effective(check,dice));
        long version=n(store.one("SELECT * FROM game_session WHERE id=?",check.getGameId()),"state_version");
        check.setStateVersion(version);check.setStatus("COMPLETED");check.setSubmittedDice(dice);check.setEffectiveDice(result.getDice());
        check.setFinalValue(result.getFinalValue());check.setSuccess(result.getSuccess());check.setFallbackUsed(fallback);
        check.setCompletedAt(LocalDateTime.now());check.setQuestResolution("V2_QUEST".equals(check.getSourceType())?(result.getSuccess()?"SUCCESS":"FAILED_ATTEMPT"):null);
        check.setSettlementOperationId(com.ariaplume.es.history.service.GameOperationEventScope.current().operationId());
        check.setAttemptHistory(json(List.of(Map.of("attemptNo",check.getAttemptNo(),"submittedDice",dice,"effectiveDice",result.getDice(),"success",result.getSuccess()))));
        if(pending.complete(check)!=1)throw new IllegalStateException("最终判定条件写入失败");
        String logSource=switch(check.getSourceType()){case "V2_WORK"->"WORK";case "V2_PARTNER_RECRUIT"->"PARTNER_RECRUIT";default->"V2_QUEST";};
        record(check.getGameId(),check.getPlayerId(),logSource,result,check.getPlayerQuestId(),dice,fallback,check);
        com.ariaplume.es.work.vo.WorkResultVO work=null;Long offer=null;
        if("V2_WORK".equals(check.getSourceType()))work=businesses.settleWork(check.getGameId(),check.getPlayerId(),object(object(check.getPreparationJson()).get("rule")),result,check.getId());
        if("V2_PARTNER_RECRUIT".equals(check.getSourceType()))offer=businesses.revealPartners(check.getGameId(),check.getPlayerId(),result);
        return new Resolution(result,work,offer,null);
    }
    public void validate(PendingGameCheck check) {
        if(!"WAITING_ROLL".equals(check.getStatus()))throw new BusinessException("CANCELLED".equals(check.getStatus())?ErrorCode.CHECK_CANCELLED:ErrorCode.CHECK_ALREADY_COMPLETED);
        if(!context.valid(check,n(store.one("SELECT state_version FROM game_session WHERE id=?",check.getGameId()),"state_version")))throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
    }
    private Integer consumeDiceOverride(long gameId,long playerId) {
        var effect=store.optional("SELECT id,payload_json FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code='HONG_FANG_NEXT_CHECK' AND status='ACTIVE' ORDER BY id LIMIT 1",gameId,playerId);
        if(effect==null)return null;
        store.changed("UPDATE game_runtime_effect SET status='CONSUMED' WHERE id=? AND status='ACTIVE'",n(effect,"id"));return 6;
    }
    private void record(long gameId,long playerId,String source,CheckLogVO result,Long questInstance,int submitted,boolean fallback) {
        record(gameId,playerId,source,result,questInstance,submitted,fallback,null);
    }
    private void record(long gameId,long playerId,String source,CheckLogVO result,Long questInstance,int submitted,boolean fallback,PendingGameCheck pendingCheck) {
        var session=store.one("SELECT * FROM game_session WHERE id=?",gameId);var log=new GameCheckLog();
        log.setGameId(gameId);log.setPlayerId(playerId);log.setStateVersion(n(session,"state_version"));log.setSourceType(source);
        log.setDice(result.getDice());log.setAttributeType(result.getAttributeType());log.setAttributeValue(result.getAttributeValue());
        log.setModifier(result.getModifier());log.setDifficulty(result.getDifficulty());log.setFinalValue(result.getFinalValue());log.setResultType(result.getSuccess()?"CHECK_SUCCESS":"CHECK_FAIL");
        if(logs.insert(log)!=1 || log.getId()==null)throw new IllegalStateException("最终判定日志未落库");
        var data=new LinkedHashMap<String,Object>();data.put("checkLogId",log.getId());data.put("source",source);data.put("playerQuestId",questInstance);
        data.put("attributeType",result.getAttributeType());data.put("submittedDice",submitted);data.put("effectiveDice",result.getDice());
        data.put("finalValue",result.getFinalValue());data.put("difficulty",result.getDifficulty());data.put("fallbackUsed",fallback);
        if(pendingCheck!=null){data.put("checkId",pendingCheck.getId());data.put("authorizationRound",pendingCheck.getAuthorizationRound());data.put("preparation",pendingCheck.getPreparationJson()==null?null:object(pendingCheck.getPreparationJson()));}
        facts.event(gameId,playerId,"CHECK_ROLLED","CHECK",log.getId(),"CHECK",log.getId(),result.getSuccess()?"SUCCESS":"FAILURE","DICE",result.getDice(),data);
        facts.event(gameId,playerId,"CHECK_RESOLVED","CHECK",log.getId(),"CHECK",log.getId(),result.getSuccess()?"SUCCESS":"FAILURE","FINAL_VALUE",result.getFinalValue(),data);
    }
}
