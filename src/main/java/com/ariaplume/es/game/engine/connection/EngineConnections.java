package com.ariaplume.es.game.engine.connection;

import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.check.EnginePendingVersions;
import com.ariaplume.es.game.dto.PlayerConnectionRequest;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.quest.event.QuestRewardItemEventService;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import java.time.*;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EngineConnections {
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;
    private final EngineStore store;private final EngineFacts facts;private final EnginePendingVersions versions;
    private final QuestRewardItemEventService events;private final Clock clock;private final EngineConnectionPolicy policy;
    public EngineConnections(EngineStore store,EngineFacts facts,EnginePendingVersions versions,QuestRewardItemEventService events,
                             @Qualifier("engineClock") Clock clock,EngineConnectionPolicy policy){
        this.store=store;this.facts=facts;this.versions=versions;this.events=events;this.clock=clock;this.policy=policy;
    }
    public LocalDateTime now(){return LocalDateTime.now(clock).truncatedTo(java.time.temporal.ChronoUnit.MICROS);}
    public void initialize(long game,long player){store.changed("UPDATE game_player_runtime SET connection_grace_until=? WHERE game_id=? AND player_id=?",now().plusSeconds(policy.initialGraceSeconds),game,player);}
    // 所有入口均由调用方先锁game_session，连接行在该对局锁内创建或更新。
    public Map<String,Object> heartbeat(long game,long player,boolean connected,PlayerConnectionRequest request) {
        if(request==null || request.getClientInstanceId()==null || request.getClientInstanceId().isBlank())throw new BusinessException(ErrorCode.CONNECTION_ID_REQUIRED);
        String client=request.getClientInstanceId();if(client.length()>64 || !client.matches("[A-Za-z0-9_-]+"))throw new BusinessException(ErrorCode.PARAM_INVALID,"clientInstanceId必须为64字以内的字母、数字、横线或下划线");
        LocalDateTime received=now();
        var lease=store.optional("SELECT * FROM game_player_connection WHERE game_id=? AND player_id=? AND client_instance_id=?",game,player,client);
        String token=request.getConnectionId();
        if(lease==null) {
            if(!connected || token!=null)throw new BusinessException(ErrorCode.CONNECTION_STATE_CONFLICT);
            expirePlayer(game,player,received);
            String id=UUID.randomUUID().toString();
            store.changed("INSERT INTO game_player_connection(game_id,player_id,client_instance_id,connection_id,last_heartbeat_at,expires_at) VALUES(?,?,?,?,?,?)",game,player,client,id,received,received.plusSeconds(policy.timeoutSeconds));
        } else {
            if(token!=null && !Objects.equals(token,s(lease,"connection_id")))throw new BusinessException(ErrorCode.CONNECTION_STATE_CONFLICT);
            if(!connected && token==null)throw new BusinessException(ErrorCode.CONNECTION_ID_REQUIRED);
            if(connected) {
                if(lease.get("closed_at")!=null)throw new BusinessException(ErrorCode.CONNECTION_CLOSED);
                if(!time(lease.get("expires_at")).isAfter(received))throw new BusinessException(ErrorCode.CONNECTION_EXPIRED);
                // 建连响应丢失后按相同clientInstanceId重试，也实际续约，不重放旧响应。
                store.changed("UPDATE game_player_connection SET last_heartbeat_at=?,expires_at=? WHERE id=? AND closed_at IS NULL",received,received.plusSeconds(policy.timeoutSeconds),n(lease,"id"));
            }else if(lease.get("closed_at")==null) {
                LocalDateTime closed=time(lease.get("expires_at")).isBefore(received)?time(lease.get("expires_at")):received;
                store.changed("UPDATE game_player_connection SET closed_at=? WHERE id=? AND closed_at IS NULL",closed,n(lease,"id"));
            }
        }
        expirePlayer(game,player,received);
        if(connected && n(store.player(game,player),"is_connected")==0)transition(game,player,true,null,"HEARTBEAT_RECONNECTED");
        var current=store.one("SELECT * FROM game_player_connection WHERE game_id=? AND player_id=? AND client_instance_id=?",game,player,client);
        var result=new LinkedHashMap<String,Object>();result.put("clientInstanceId",client);result.put("connectionId",s(current,"connection_id"));
        result.put("serverTime",received.toString());result.put("lastHeartbeatAt",time(current.get("last_heartbeat_at")).toString());result.put("expiresAt",time(current.get("expires_at")).toString());
        result.put("serverTimeZone",clock.getZone().getId());result.put("serverUtcOffset",clock.getZone().getRules().getOffset(clock.instant()).toString());
        result.put("connectionActive",current.get("closed_at")==null && time(current.get("expires_at")).isAfter(received));result.put("playerConnected",n(store.player(game,player),"is_connected")==1);
        result.putAll(policy.view());return result;
    }
    public void expireAll(long game){var received=now();for(var p:store.rows("SELECT id FROM game_player WHERE game_id=? ORDER BY id",game))expirePlayer(game,n(p,"id"),received);}
    private void expirePlayer(long game,long player,LocalDateTime received) {
        var p=store.player(game,player);if(n(p,"is_connected")==0)return;
        var aggregate=store.one("SELECT COUNT(*) AS c,MAX(COALESCE(closed_at,expires_at)) AS boundary FROM game_player_connection WHERE game_id=? AND player_id=?",game,player);
        LocalDateTime boundary=n(aggregate,"c")==0?time(store.clock(game,player).get("connection_grace_until")):time(aggregate.get("boundary"));
        if(boundary==null)throw new BusinessException(ErrorCode.GAME_ENGINE_SCHEMA_REQUIRED,"缺少首次连接宽限，需核对心跳迁移");
        if(!boundary.isAfter(received))transition(game,player,false,boundary,"LEASE_EXPIRED_OR_CLOSED");
    }
    private void transition(long game,long player,boolean online,LocalDateTime disconnected,String reason) {
        long version=versions.increment(game,-1);
        store.changed("UPDATE game_player SET is_connected=?,disconnected_at=? WHERE game_id=? AND id=? AND is_connected=?",online?1:0,disconnected,game,player,online?0:1);
        if(online && "ALL_OFFLINE".equals(s(store.state(game),"paused_reason")))store.changed("UPDATE game_engine_state SET paused_reason=NULL WHERE game_id=? AND paused_reason='ALL_OFFLINE'",game);
        try(var scope=GameOperationEventScope.open(game,"CONNECTION:"+game+":"+version,"CONNECTION_STATE_CHANGED","SYSTEM",null)){
            var metadata=new LinkedHashMap<String,Object>();metadata.put("reason",reason);if(disconnected!=null)metadata.put("disconnectedAt",disconnected.toString());
            facts.event(game,player,online?"PLAYER_CONNECTED":"PLAYER_DISCONNECTED","PLAYER",player,"CONNECTION",null,"SUCCESS","CONNECTION",online?1:-1,metadata);events.flush(scope);
            publicOperations.capture(game,player,"CONNECTION_CHANGED","SYSTEM",null,null);
        }
    }
    public boolean fallbackDue(Map<String,Object> player){return n(player,"is_connected")==0 && time(player.get("disconnected_at"))!=null && !time(player.get("disconnected_at")).plusSeconds(policy.reconnectSeconds).isAfter(now());}
}
