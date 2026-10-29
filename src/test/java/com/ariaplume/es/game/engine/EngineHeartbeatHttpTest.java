package com.ariaplume.es.game.engine;

import com.ariaplume.es.EsApplication;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import javax.sql.DataSource;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.Predicate;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 实际HTTP、真实计时：客户端停止续约，不调用离线接口；只读轮询不会延长租约。
class EngineHeartbeatHttpTest {
    @TestConfiguration static class Database {static DataSource source;@Bean @Primary DataSource heartbeatHttpDatabase(){return source;}}
    ConfigurableApplicationContext context;String base;long game,room;int calls;
    record Client(String token,long user) { }
    @Test void stoppedHeartbeatSurvivesRestartExpiresAndFallsBackWithoutOfflineNotification() throws Exception {
        Database.source=EngineTestDatabase.create();String kind;try(var c=Database.source.getConnection()){kind=c.getMetaData().getURL().startsWith("jdbc:mysql:")?"mysql":"h2";}
        try {
            launch();var a=register("心跳甲");var b=register("心跳乙");
            room=n(obj(call("POST","/api/v1/rooms",a,Map.of("roomName","心跳真实HTTP","maxPlayers",2))),"roomId");
            call("POST","/api/v1/rooms/"+room+"/join",b,Map.of());call("POST","/api/v1/rooms/"+room+"/ready",b,Map.of());call("POST","/api/v1/rooms/"+room+"/start-character-selection",a,Map.of());
            call("POST","/api/v1/rooms/"+room+"/select-character",a,Map.of("selectedCharacterId",108));call("POST","/api/v1/rooms/"+room+"/select-character",b,Map.of("selectedCharacterId",109));
            long until=System.nanoTime()+45_000_000_000L;
            while(System.nanoTime()<until){var r=obj(call("GET","/api/v1/rooms/"+room,a,null));if(r.get("currentGameId") instanceof Number id){game=id.longValue();break;}Thread.sleep(100);}
            assertTrue(game>0,"未按截止时间自动开局");var v=view(a);long pa=player(v,a.user),pb=player(v,b.user);
            String aPath="/api/v1/games/"+game+"/players/"+pa+"/connection?connected=true",bPath="/api/v1/games/"+game+"/players/"+pb+"/connection?connected=true";
            var ca=receipt(call("POST",aPath,a,Map.of("clientInstanceId",UUID.randomUUID().toString())));var cb=receipt(call("POST",bPath,b,Map.of("clientInstanceId",UUID.randomUUID().toString())));
            if(n(obj(v.get("engineState")),"currentPlayerId")==pb)call("POST","/api/v1/games/"+game+"/actions",b,Map.of("requestId",UUID.randomUUID().toString(),"stateVersion",n(v,"stateVersion"),"playerId",pb,"actionType","END_TURN","payload",Map.of()));
            v=view(a);assertNotNull(obj(v.get("engineState")).get("pendingReward"));long reward=n(obj(obj(v.get("engineState")).get("pendingReward")),"rewardId");long stable=n(v,"stateVersion");
            for(int beat=0;beat<3;beat++){Thread.sleep(800);ca=receipt(call("POST",aPath,a,identity(ca)));cb=receipt(call("POST",bPath,b,identity(cb)));assertEquals(stable,n(view(a),"stateVersion"));}
            String expiry=(String)ca.get("expiresAt");
            // 重启后沿用原持久化截止时间，不为旧连接重置15/10秒或测试缩短后的计时。
            context.close();Thread.sleep(3100);launch();
            var paused=await(a,state->"ALL_OFFLINE".equals(obj(state.get("engineState")).get("pausedReason")),12);
            assertTrue(list(paused.get("players")).stream().allMatch(p->n(p,"isConnected")==0));assertNull(obj(paused.get("engineState")).get("pendingReward"));assertTrue(n(paused,"stateVersion")>stable);
            long pausedVersion=n(paused,"stateVersion");Thread.sleep(250);assertEquals(pausedVersion,n(view(a),"stateVersion"));
            var fresh=receipt(call("POST",aPath,a,Map.of("clientInstanceId",UUID.randomUUID().toString())));assertNotEquals(ca.get("connectionId"),fresh.get("connectionId"));
            var resumed=await(a,state->n(obj(state.get("engineState")),"currentPlayerId")==pa && "MIDDLE".equals(obj(state.get("engineState")).get("phase")),5);
            assertEquals(1,n(list(resumed.get("players")).stream().filter(p->n(p,"playerId")==pa).findFirst().orElseThrow(),"isConnected"));
            var afterOldClose=obj(call("POST",aPath.replace("true","false"),a,identity(ca)));assertEquals(true,obj(obj(afterOldClose.get("engineState")).get("connection")).get("playerConnected"));
            assertEquals("AUTH_REQUIRED",exchange("POST",aPath,null,identity(fresh)).get("errorCode"));
            assertEquals("AUTH_PERMISSION_DENIED",exchange("POST",aPath,b,identity(fresh)).get("errorCode"));
            assertEquals("CONNECTION_ID_REQUIRED",exchange("POST",aPath,a,Map.of()).get("errorCode"));
            var evidence=Map.of("databaseKind",kind,"gameId",game,"requests",calls,"expiredConnectionDeadline",expiry,"originalRewardId",reward,
                    "stableHeartbeatVersion",stable,"allOfflinePausedVersion",pausedVersion,"stoppedWithoutOfflineRequest",true,"restartRecovered",true,"oldCloseDidNotKickNewConnection",true);
            var dir=Path.of("target/verification-core1-boundaries");Files.createDirectories(dir);Files.writeString(dir.resolve("heartbeat-http-"+kind+".json"),json(evidence),StandardCharsets.UTF_8);
        }finally{if(context!=null)context.close();}
    }
    void launch(){context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.port=0","--spring.sql.init.mode=never","--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=100","--es.engine.initial-delay-ms=100","--es.engine.scan-delay-ms=100","--es.game.pending-check.initial-delay-ms=3600000","--es.engine.connection.heartbeat-seconds=1","--es.engine.connection.timeout-seconds=3","--es.engine.connection.reconnect-wait-seconds=2","--es.engine.connection.initial-grace-seconds=8");base="http://127.0.0.1:"+((WebServerApplicationContext)context).getWebServer().getPort();}
    Client register(String name) throws Exception{String user="heartbeat_"+UUID.randomUUID().toString().replace("-","");String password="HeartbeatTestOnly123";call("POST","/api/v1/auth/register",null,Map.of("username",user,"password",password,"nickname",name));var login=obj(call("POST","/api/v1/auth/login",null,Map.of("username",user,"password",password)));return new Client(s(login,"accessToken"),n(obj(login.get("user")),"userId"));}
    Map<String,Object> view(Client c) throws Exception{return obj(call("GET","/api/v1/games/"+game+"/player-view",c,null));}
    Map<String,Object> await(Client client,Predicate<Map<String,Object>> ready,int seconds) throws Exception{long until=System.nanoTime()+seconds*1_000_000_000L;Map<String,Object> last=null;while(System.nanoTime()<until){last=view(client);if(ready.test(last))return last;Thread.sleep(100);}throw new AssertionError("心跳状态等待超时："+json(last));}
    Object call(String method,String path,Client client,Object body) throws Exception{var r=exchange(method,path,client,body);assertEquals(1,n(r,"code"),json(r));return r.get("data");}
    Map<String,Object> exchange(String method,String path,Client client,Object body) throws Exception{var c=(HttpURLConnection)URI.create(base+path).toURL().openConnection(Proxy.NO_PROXY);c.setRequestMethod(method);c.setConnectTimeout(5000);c.setReadTimeout(20000);c.setRequestProperty("Content-Type","application/json");if(client!=null)c.setRequestProperty("Authorization","Bearer "+client.token);if(body!=null){c.setDoOutput(true);try(var out=c.getOutputStream()){out.write(json(body).getBytes(StandardCharsets.UTF_8));}}try(var in=c.getResponseCode()<400?c.getInputStream():c.getErrorStream()){calls++;return object(new String(in.readAllBytes(),StandardCharsets.UTF_8));}finally{c.disconnect();}}
    long player(Map<String,Object> v,long user){return n(list(v.get("players")).stream().filter(p->n(p,"userId")==user).findFirst().orElseThrow(),"playerId");}
    Map<String,Object> identity(Map<String,Object> c){return Map.of("clientInstanceId",c.get("clientInstanceId"),"connectionId",c.get("connectionId"));}
    Map<String,Object> receipt(Object response){return obj(obj(obj(response).get("engineState")).get("connection"));}
    @SuppressWarnings("unchecked") static Map<String,Object> obj(Object v){return (Map<String,Object>)v;}
    @SuppressWarnings("unchecked") static List<Map<String,Object>> list(Object v){return (List<Map<String,Object>>)v;}
}
