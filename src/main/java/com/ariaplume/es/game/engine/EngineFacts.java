package com.ariaplume.es.game.engine;

import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.history.service.StructuredGameEventService;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EngineFacts {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.ReviewRuntime review;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.skill.SkillEventReactions skillEvents;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.partner.PartnerIdentity partnerIdentity;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.skill.SkillDispatcher characters;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;
    private final EngineStore store;
    private final GameSessionMapper sessions;
    private final GamePlayerMapper players;
    private final com.ariaplume.es.game.engine.attribute.EngineAttributes attributes;
    public EngineFacts(EngineStore store,GameSessionMapper sessions,GamePlayerMapper players,com.ariaplume.es.game.engine.attribute.EngineAttributes attributes) {
        this.store=store;this.sessions=sessions;this.players=players;this.attributes=attributes;
    }
    public void event(long gameId,long playerId,String type,String targetType,Long targetId,
                      String objectType,Long objectId,String result,String change,Integer amount,Map<String,Object> details) {
        var scope=GameOperationEventScope.current();
        if(scope==null)throw new IllegalStateException("新引擎事实缺少原操作身份");
        var p=store.player(gameId,playerId);var cell=store.config(gameId,ResourceKind.CELL,n(p,"current_cell_id"));
        var metadata=new LinkedHashMap<String,Object>(details);
        scope.rewardDisplay().record(playerId,type,targetId,objectId,amount,details);
        // 历史地点记录事实发生时的公共格子与标签，不在延后消费时重读当前地点。
        metadata.put("cellId",n(p,"current_cell_id"));metadata.put("cellTags",s(cell,"interaction_tags"));
        metadata.put("cellName",s(cell,"cell_name"));
        metadata.put("personalTurnNo",n(store.clock(gameId,playerId),"personal_turn_no"));
        metadata.put("effectiveAttributes",attributes.calculate(gameId,playerId).highest());
        metadata.put("ownedPartnerCount",partnerIdentity.partnerCount(gameId,playerId));
        metadata.put("heldPartnerInstanceCount",partnerIdentity.held(gameId,playerId).size());
        var session=sessions.selectById(gameId);
        GameOperationEventScope.recordEvent(session,players.selectById(playerId),new StructuredGameEventService.EventDraft(
                scope.operationId(),scope.actionType(),type,scope.origin(),1,targetType,targetId,null,null,
                objectType,objectId,null,result,change,amount,json(metadata),session.getStateVersion()));
        skillEvents.fact(gameId,playerId,type,metadata);
        var reviewMetadata=new LinkedHashMap<String,Object>(metadata);reviewMetadata.put("resultType",result);
        review.fact(gameId,playerId,type,Collections.unmodifiableMap(reviewMetadata));
    }
    // 任务效果已写入后才记录改善，数值为当前生效的有符号修正。
    public void investigationDiscount(long game,long player,long instance,String questCode,Map<String,Object> cell,int previous,int current){
        if(current>=previous)return;
        long target=n(cell,"id");
        event(game,player,"INVESTIGATION_DIFFICULTY","PLAYER_QUEST",instance,"CELL",target,
                "SUCCESS","INVESTIGATION_DIFFICULTY",current,Map.of("playerQuestId",instance,"questCode",questCode,
                        "targetCellId",target,"targetCellName",s(cell,"cell_name"),"previousValue",previous));
    }
    public void resource(long gameId,long playerId,String resource,int delta,String source,Map<String,Object> details) {
        if(delta==0)return;
        String column=switch(resource){case "COINS"->"coins";case "PRESTIGE"->"prestige";
            case "SOCIAL"->"current_social_points";case "SPEED"->"current_speed_points";default->throw new IllegalArgumentException("未知资源");};
        var p=store.player(gameId,playerId);int before=(int)n(p,column);int after=Math.addExact(before,delta);
        if(after<0)throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.RESOURCE_NOT_ENOUGH);
        store.changed("UPDATE game_player SET "+column+"=? WHERE id=? AND game_id=? AND "+column+"=?",after,playerId,gameId,before);
        var data=new LinkedHashMap<String,Object>(details);data.put("source",source);data.put("beforeValue",before);data.put("afterValue",after);
        event(gameId,playerId,resource+(delta>0?"_GAINED":"_SPENT"),"PLAYER",playerId,"RESOURCE",null,"SUCCESS",resource,delta,data);
    }
    // 所有开放的实际位移共用此入口；原地请求不产生离开或到达事实。
    public boolean position(long game,long affectedPlayer,long target,String reason,Map<String,Object> details){
        if(!org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive())throw new IllegalStateException("真实位移必须处于原对局事务内");
        var p=store.player(game,affectedPlayer);long from=n(p,"current_cell_id");store.admitted(game,ResourceKind.CELL,target);
        if(from==target)return false;
        var data=new LinkedHashMap<String,Object>(details);data.put("source",reason);data.put("fromCellId",from);data.put("targetCellId",target);
        if(EngineAdmission.completeStay(store.state(game))) {
            var proof=new LinkedHashMap<String,Object>(data);proof.put("operationId",GameOperationEventScope.current().operationId());proof.put("turnSeq",n(store.one("SELECT current_turn_seq FROM game_session WHERE id=?",game),"current_turn_seq"));
            long id=store.insert("INSERT INTO game_phase_execution(game_id,player_id,personal_turn_no,phase,effect_code,priority,status,result_json) VALUES(?,?,?,'EVENT',?,0,'DONE',?)",game,affectedPlayer,n(store.clock(game,affectedPlayer),"personal_turn_no"),"POSITION:"+UUID.randomUUID(),json(proof));
            data.put("positionExecutionId",id);
        }
        store.changed("UPDATE game_player SET current_cell_id=? WHERE id=? AND game_id=? AND current_cell_id=?",target,affectedPlayer,game,from);
        event(game,affectedPlayer,"ARRIVE_CELL","CELL",target,"CELL",target,"SUCCESS","POSITION",null,data);
        characters.arrived(game,affectedPlayer,from,target);
        return true;
    }
    // 身份先落到既有阶段执行表，缓冲事实随后发布，重启不会重复生成同一回合边界。
    public void turnBoundary(long game,long player,String type,String phase,String code){
        long turn=n(store.clock(game,player),"personal_turn_no");
        if(store.optional("SELECT id FROM game_phase_execution WHERE game_id=? AND player_id=? AND personal_turn_no=? AND phase=? AND effect_code=?",game,player,turn,phase,code)!=null)return;
        var data=new LinkedHashMap<String,Object>();data.put("source","TURN_LIFECYCLE");data.put("phaseCode",code);data.put("cellId",n(store.player(game,player),"current_cell_id"));data.put("turnSeq",n(store.one("SELECT current_turn_seq FROM game_session WHERE id=?",game),"current_turn_seq"));data.put("operationId",GameOperationEventScope.current().operationId());
        long id=store.insert("INSERT INTO game_phase_execution(game_id,player_id,personal_turn_no,phase,effect_code,priority,status,result_json) VALUES(?,?,?,?,?,0,'DONE',?)",game,player,turn,phase,code,json(data));
        data.put("phaseExecutionId",id);event(game,player,type,"PLAYER",player,"TURN",id,"SUCCESS",null,null,data);
    }
}
