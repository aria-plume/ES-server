package com.ariaplume.es.game.engine;

import com.ariaplume.es.EsApplication;
import com.ariaplume.es.auth.token.TokenProvider;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.test.util.ReflectionTestUtils;
import javax.sql.DataSource;
import java.time.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 单套H2、环回真实HTTP；凭据只在进程内，归档前删除凭据正文和请求头。
class GameAuthRenewalHttpTest {
    static final class TestClock extends Clock {
        final Instant origin=Instant.now();long seconds;
        public ZoneId getZone(){return ZoneOffset.UTC;}
        public Clock withZone(ZoneId zone){var self=this;return new Clock(){public ZoneId getZone(){return zone;}public Clock withZone(ZoneId next){return self.withZone(next);}public Instant instant(){return self.instant();}};}
        public Instant instant(){return origin.plusSeconds(seconds);}
    }
    @TestConfiguration static class Database {
        static DataSource source;static final TestClock time=new TestClock();
        @Bean @Primary DataSource renewalH2(){return source;}
        @Bean @Primary @Qualifier("authClock") Clock renewalClock(){return time;}
        @Bean @Primary @Qualifier("engineClock") Clock renewalConnectionClock(){return time.withZone(ZoneId.of("Asia/Shanghai"));}
    }
    String base;final List<Map<String,Object>> evidence=new ArrayList<>();
    Map<String,Object> request(String method,String path,String token,Object body,String error)throws Exception {
        var c=(java.net.HttpURLConnection)java.net.URI.create(base+path).toURL().openConnection(java.net.Proxy.NO_PROXY);
        c.setRequestMethod(method);c.setConnectTimeout(5000);c.setReadTimeout(20000);c.setRequestProperty("Content-Type","application/json");
        if(token!=null)c.setRequestProperty("Authorization","Bearer "+token);
        if(body!=null){c.setDoOutput(true);try(var out=c.getOutputStream()){out.write(json(body).getBytes(StandardCharsets.UTF_8));}}
        int status=c.getResponseCode();String cacheControl=Objects.toString(c.getHeaderField("Cache-Control"),"");Map<String,Object> response;
        try(var in=status<400?c.getInputStream():c.getErrorStream()){response=object(new String(in.readAllBytes(),StandardCharsets.UTF_8));}finally{c.disconnect();}
        assertEquals(error==null?1:0,n(response,"code"),path);if(error!=null){assertEquals(error,s(response,"errorCode"));assertNull(response.get("data"));}
        if(path.endsWith("/auth/renew") || path.equals("/api/v1/auth/login")){var safe=object(json(response));if(safe.get("data") instanceof Map<?,?> d){var data=object(d);if(path.endsWith("/auth/renew")){assertEquals(Set.of("accessToken","expiresIn"),d.keySet());assertTrue(cacheControl.contains("no-store"));}data.put("accessToken","<credential omitted>");if(data.containsKey("refreshToken"))data.put("refreshToken","<credential omitted>");if(data.get("user") instanceof Map<?,?> u)object(u).put("username","<isolated username omitted>");}
            evidence.add(Map.of("method",method,"path",path,"requestBody",path.endsWith("/auth/renew")?body:Map.of("username","<omitted>","password","<omitted>"),"httpStatus",status,"response",safe,"cacheControl",cacheControl,"credentialsOmitted",true,"authClockOffsetSeconds",Database.time.seconds));}
        return response.get("data") instanceof Map<?,?>?object(response.get("data")):Map.of();
    }
    Map<String,Object> login(String username)throws Exception {
        return request("POST","/api/v1/auth/login",null,Map.of("username",username,"password","IsolatedOnly123"),null);
    }
    String state(EngineStore store){var result=new TreeMap<String,Object>();for(String table:List.of("game_session","game_player","game_engine_state","room","room_member","game_player_runtime","game_player_connection","game_pending_reward","pending_game_check","game_event_log","game_public_operation","game_public_state","game_request_dedup")){var rows=store.rows("SELECT * FROM "+table).stream().map(EngineStore::json).sorted().toList();result.put(table,rows);}return json(result);}
    void connect(long game,long player,String token)throws Exception {request("POST","/api/v1/games/"+game+"/players/"+player+"/connection?connected=true",token,Map.of("clientInstanceId","renew_"+UUID.randomUUID().toString().replace("-","")),null);}
    @Test void ongoingOnlineGameRenewsPastTenHoursWithoutGameWrites()throws Exception {
        if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null)throw new IllegalStateException("只允许隔离H2");
        Database.source=EngineTestDatabase.create();try(var c=Database.source.getConnection()){assertTrue(c.getMetaData().getURL().startsWith("jdbc:h2:mem:"));}
        Database.time.seconds=0;
        try(var context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.address=127.0.0.1","--server.port=0","--spring.config.name=auth-renewal-isolated","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.engine.map-id=1","--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000","--es.room.character-selection.initial-delay-ms=3600000")){
            base="http://127.0.0.1:"+((WebServerApplicationContext)context).getWebServer().getPort();
            String user="renew_"+UUID.randomUUID().toString().replace("-","");request("POST","/api/v1/auth/register",null,Map.of("username",user,"password","IsolatedOnly123","nickname","隔离续期"),null);
            var logged=login(user);long uid=n(object(logged.get("user")),"userId");String original=s(logged,"accessToken");assertEquals(7200,n(logged,"expiresIn"));assertEquals(1,n(logged,"gameRenewalVersion"));assertFalse(logged.containsKey("sessionExpiresIn"));
            var store=context.getBean(EngineStore.class);var fixture=new EngineQuests038042IntegrationTest();context.getAutowireCapableBeanFactory().autowireBean(fixture);
            long room=fixture.room();var members=store.rows("SELECT id FROM room_member WHERE room_id=? ORDER BY seat_no",room);store.changed("UPDATE room_member SET user_id=? WHERE id=?",uid,n(members.get(0),"id"));store.changed("UPDATE room SET owner_user_id=? WHERE id=?",uid,room);
            long game=fixture.initializer.expiredRoom(room),player=n(store.one("SELECT id FROM game_player WHERE game_id=? AND user_id=?",game,uid),"id");String path="/api/v1/games/"+game+"/auth/renew";
            var tokens=context.getBean(TokenProvider.class);String legacy=ReflectionTestUtils.invokeMethod(tokens,"generateToken","access",uid,7200L);
            var safeGrant=tokens.issueAccessToken(uid);assertFalse(safeGrant.toString().contains(safeGrant.accessToken()));assertTrue(safeGrant.toString().contains("<redacted>"));
            long outsider=n(store.one("SELECT id FROM app_user WHERE id NOT IN(SELECT user_id FROM game_player WHERE game_id=?) ORDER BY id LIMIT 1",game),"id");String outsiderToken=tokens.generateAccessToken(outsider);
            connect(game,player,original);
            String before=state(store);request("POST",path,original,Map.of(),"AUTH_RENEWAL_TOO_EARLY");assertEquals(before,state(store));assertTrue(tokens.parseAccessToken(original)==uid);
            Database.time.seconds=6300;
            request("POST",path,null,Map.of(),"AUTH_REQUIRED");request("POST",path,"invalid-isolated",Map.of(),"AUTH_TOKEN_EXPIRED");
            before=state(store);request("POST",path,original,Map.of(),"AUTH_RENEWAL_CONNECTION_REQUIRED");assertEquals(before,state(store));assertTrue(tokens.parseAccessToken(original)==uid);
            connect(game,player,original);
            request("POST",path,legacy,Map.of(),"AUTH_SESSION_NOT_RENEWABLE");assertTrue(tokens.parseAccessToken(legacy)==uid);
            request("POST",path,outsiderToken,Map.of(),"AUTH_PERMISSION_DENIED");assertTrue(tokens.parseAccessToken(outsiderToken)==outsider);
            request("POST",path,original,Map.of("playerId",player),"PARAM_INVALID");
            request("POST","/api/v1/games/999999/auth/renew",original,Map.of(),"AUTH_PERMISSION_DENIED");
            store.changed("UPDATE room_member SET left_at=NOW() WHERE room_id=? AND user_id=?",room,uid);request("POST",path,original,Map.of(),"AUTH_PERMISSION_DENIED");store.changed("UPDATE room_member SET left_at=NULL WHERE room_id=? AND user_id=?",room,uid);
            store.changed("UPDATE room SET current_game_id=NULL WHERE id=?",room);request("POST",path,original,Map.of(),"AUTH_PERMISSION_DENIED");store.changed("UPDATE room SET current_game_id=? WHERE id=?",game,room);
            store.changed("UPDATE game_session SET status='FINISHED' WHERE id=?",game);request("POST",path,original,Map.of(),"AUTH_PERMISSION_DENIED");store.changed("UPDATE game_session SET status='RUNNING' WHERE id=?",game);
            long foreign=fixture.initializer.expiredRoom(fixture.room());request("POST","/api/v1/games/"+foreign+"/auth/renew",original,Map.of(),"AUTH_PERMISSION_DENIED");
            store.changed("UPDATE game_player SET is_connected=0 WHERE id=?",player);before=state(store);request("POST",path,original,Map.of(),"AUTH_RENEWAL_CONNECTION_REQUIRED");assertEquals(before,state(store));connect(game,player,original);
            before=state(store);var renewed=request("POST",path,original,Map.of(),null);assertEquals(before,state(store));String token=s(renewed,"accessToken");assertEquals(7200,n(renewed,"expiresIn"));
            var again=request("POST",path,original,Map.of(),null);assertEquals(7200,n(again,"expiresIn"));assertEquals(before,state(store));
            Database.time.seconds=7201;request("GET","/api/v1/games/"+game+"/quests?playerId="+player,original,null,"AUTH_TOKEN_EXPIRED");request("POST",path,original,Map.of(),"AUTH_TOKEN_EXPIRED");request("GET","/api/v1/games/"+game+"/quests?playerId="+player,token,null,null);
            for(long offset:List.of(12600L,18900L,25200L,31500L,37800L,44100L)){Database.time.seconds=offset;connect(game,player,token);before=state(store);renewed=request("POST",path,token,Map.of(),null);token=s(renewed,"accessToken");assertEquals(7200,n(renewed,"expiresIn"));assertEquals(before,state(store));request("GET","/api/v1/games/"+game+"/quests?playerId="+player,token,null,null);}
            before=state(store);request("POST","/api/v1/auth/logout",token,Map.of(),null);assertEquals(before,state(store));assertTrue(tokens.parseAccessToken(token)==uid);
            store.changed("UPDATE game_session SET status='FINISHED' WHERE id=?",game);request("POST",path,token,Map.of(),"AUTH_PERMISSION_DENIED");assertTrue(tokens.parseAccessToken(token)==uid);
            Database.time.seconds=51301;request("POST",path,token,Map.of(),"AUTH_TOKEN_EXPIRED");
            var dir=Path.of("target/auth-renewal-http",UUID.randomUUID().toString());Files.createDirectories(dir);Files.writeString(dir.resolve("evidence.json"),json(Map.of("environment","ISOLATED_H2_LOOPBACK_HTTP","credentialsOmitted",true,"samples",evidence,"clockAdvancedNotWaited",true,"gameStateUnchangedByRenewal",true)),StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
            System.out.println("AUTH_RENEWAL_HTTP_PASS evidence="+dir.toAbsolutePath());
        }
    }
}
