package com.ariaplume.es.game.engine.pending;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class PendingEffects {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.reward.RewardSettlementService rewardSettlement;

    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.action.EngineOpponentTargets opponentTargets;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineStore store;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.turn.EngineSettlement settlement;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineFacts facts;
    public void applyPayload(long gameId,long playerId,Map<String,Object> payload,String source,long sourceId) {
        if(Boolean.TRUE.equals(payload.get("ordinaryOnly")) && n(store.state(gameId),"is_extra")==1)return;
        if(payload.get("requiredTag")!=null && !tag(store.config(gameId,ResourceKind.CELL,n(store.player(gameId,playerId),"current_cell_id")),s(payload,"requiredTag")))return;
        if(payload.get("resource")!=null)facts.resource(gameId,playerId,s(payload,"resource"),(int)n(payload,"amount"),source,Map.of("effectId",sourceId));
        if(payload.get("drawItems")!=null)rewardSettlement.itemChoice(gameId,playerId,(int)n(payload,"drawItems"),source,sourceId);
        if(Boolean.TRUE.equals(payload.get("extraTurn")))store.insert("INSERT INTO game_extra_turn_qualification(game_id,player_id,source_code,source_key,priority,status) VALUES(?,?,?,?,?,'QUEUED')",gameId,playerId,source,"EFFECT:"+sourceId+":"+n(store.clock(gameId,playerId),"personal_turn_no"),(int)n(payload,"priority"));
        if(Boolean.TRUE.equals(payload.get("skipCurrent")))store.changed("UPDATE game_engine_state SET phase='END',phase_cursor=0 WHERE game_id=?",gameId);
        if(payload.get("skipNext") instanceof Number turns)store.changed("UPDATE game_player_runtime SET skip_turns=skip_turns+? WHERE game_id=? AND player_id=?",turns.intValue(),gameId,playerId);
        if(Boolean.TRUE.equals(payload.get("specialWin"))) {
            var winner=new com.ariaplume.es.game.entity.GamePlayer();winner.setId(playerId);winner.setUserId(n(store.player(gameId,playerId),"user_id"));settlement.finishGameImmediately(gameId,winner,null,"特殊直接胜利");
        }
    }
    public boolean forcedTargetValid(long game,Map<String,Object> head,Map<String,Object> candidate) {
        var target=store.optional("SELECT * FROM game_player WHERE game_id=? AND id=?",game,n(candidate,"targetPlayerId"));
        if(target==null)return false;
        if(opponentTargets.reason(game,n(head,"player_id"),n(target,"id"))!=null)return false;
        var payload=object(candidate.get("effectPayload"));
        if(payload.get("requiredTag")!=null && !tag(store.config(game,ResourceKind.CELL,n(target,"current_cell_id")),s(payload,"requiredTag")))return false;
        if(Boolean.TRUE.equals(payload.get("ordinaryOnly")) && n(store.state(game),"is_extra")==1)return false;
        if(payload.get("resource")!=null && n(payload,"amount")<0) {
            String column=switch(s(payload,"resource")){case "COINS"->"coins";case "PRESTIGE"->"prestige";case "SOCIAL"->"current_social_points";case "SPEED"->"current_speed_points";default->throw new BusinessException(ErrorCode.GAME_RULE_DEPENDENCY_MISSING,"强制效果资源未实现");};
            if(n(target,column)+n(payload,"amount")<0)return false;
        }
        return true;
    }
    public List<Map<String,Object>> legalForcedCandidates(long game,Map<String,Object> head) {
        return objects(head.get("candidates_json")).stream().filter(c->forcedTargetValid(game,head,c)).toList();
    }
}
