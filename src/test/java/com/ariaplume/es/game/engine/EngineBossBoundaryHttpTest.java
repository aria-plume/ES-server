package com.ariaplume.es.game.engine;

import com.ariaplume.es.EsApplication;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.annotation.*;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.EnginePotionHttpTest.*;
import static org.junit.jupiter.api.Assertions.*;

// UNREVIEWED_LOCAL：仅验证反派HTTP边界与恢复，位置/资源/钥匙为隔离前置，未模拟开牌或私密选择。
class EngineBossBoundaryHttpTest {
    @TestConfiguration static class Database {static DataSource source;@Bean @Primary DataSource bossBoundaryData(){return source;}}
    final EnginePotionHttpTest c=new EnginePotionHttpTest();final List<Map<String,Object>> samples=new ArrayList<>();
    EngineStore store;EngineQuests038042IntegrationTest f;Agent actor,peer;long player,other;String secretKind="NOT_EXERCISED";boolean closed;
    final Path output=Path.of(System.getProperty("allcard.evidence","target/boss-boundary-"+UUID.randomUUID()),"http-samples.json").toAbsolutePath().normalize();
    String g(){return "/api/v1/games/"+c.game;}
    void save()throws Exception{Files.createDirectories(output.getParent());Files.writeString(output,json(Map.of("reviewStatus","UNREVIEWED_LOCAL","environment","ISOLATED_H2_LOOPBACK_REAL_HTTP","rawHttpSamples",samples,"secretBranch",secretKind,"contextClosed",closed,"fixtureBoundary","仅直接安排本局位置、余额/社交与真实钥匙；开牌、选择、秘密动作、读取/鉴权、原单重放均真实HTTP；不归档账号凭据/令牌")),StandardCharsets.UTF_8);}
    Map<String,Object> raw(String name,String method,String path,Agent who,Object body)throws Exception{
        var h=(java.net.HttpURLConnection)java.net.URI.create(c.base+path).toURL().openConnection(java.net.Proxy.NO_PROXY);h.setRequestMethod(method);h.setConnectTimeout(5000);h.setReadTimeout(30000);h.setRequestProperty("Content-Type","application/json");if(who!=null)h.setRequestProperty("Authorization","Bearer "+who.token());if(body!=null){h.setDoOutput(true);try(var out=h.getOutputStream()){out.write(json(body).getBytes(StandardCharsets.UTF_8));}}
        int status=h.getResponseCode();String text;try(var in=status<400?h.getInputStream():h.getErrorStream()){text=new String(in.readAllBytes(),StandardCharsets.UTF_8);}finally{h.disconnect();}var response=object(text);var row=new LinkedHashMap<String,Object>();row.put("name",name);row.put("method",method);row.put("path",path);row.put("requestBody",body);row.put("httpStatus",status);row.put("rawResponseBody",text);row.put("response",response);samples.add(row);save();return response;
    }
    Map<String,Object> get(String name,Agent who)throws Exception{var r=raw(name,"GET",g()+"/bosses",who,null);assertEquals(1,n(r,"code"),name+":"+s(r,"errorCode"));var data=map(r.get("data"));assertInstanceOf(Boolean.class,data.get("cozyFreeAvailable"));return data;}
    Map<String,Object> act(String name,String action,Map<String,Object> payload)throws Exception{var request=Map.of("requestId",UUID.randomUUID().toString(),"playerId",player,"stateVersion",n(store.one("SELECT state_version FROM game_session WHERE id=?",c.game),"state_version"),"actionType",action,"payload",payload);var first=raw(name,"POST",g()+"/actions",actor,request);assertEquals(1,n(first,"code"),name+":"+s(first,"errorCode"));assertEquals(json(first),json(raw(name+"-same-request-replay","POST",g()+"/actions",actor,request)));return map(first.get("data"));}
    Agent register(String nickname)throws Exception{String user="bosshttp_"+UUID.randomUUID().toString().replace("-","");String password=UUID.randomUUID().toString();var r=c.exchange("POST","/api/v1/auth/register",null,Map.of("username",user,"password",password,"nickname",nickname));assertEquals(1,n(r,"code"));r=c.exchange("POST","/api/v1/auth/login",null,Map.of("username",user,"password",password));assertEquals(1,n(r,"code"));var d=map(r.get("data"));return new Agent(s(d,"accessToken"),n(map(d.get("user")),"userId"));}
    @Test void currentBossRouteKeepsAuthorityAndPrivateRestore()throws Exception{
        if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null)throw new IllegalStateException("仅纯内存H2");Database.source=EngineTestDatabase.create();try(var connection=Database.source.getConnection()){assertTrue(connection.getMetaData().getURL().startsWith("jdbc:h2:mem:"));}
        try{
            c.context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.address=127.0.0.1","--server.port=0","--spring.config.name=boss-boundary-isolated","--spring.profiles.active=boss-boundary-isolated","--app.security.token-secret="+UUID.randomUUID(),"--mybatis.mapper-locations=classpath:/mapper/**/*.xml","--mybatis.configuration.map-underscore-to-camel-case=true","--es.engine.map-id=1","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200","--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000");c.base="http://127.0.0.1:"+((WebServerApplicationContext)c.context).getWebServer().getPort();System.out.println("BOSS_BOUNDARY_LOOPBACK_PORT="+((WebServerApplicationContext)c.context).getWebServer().getPort());
            c.a=register("反派甲");c.b=register("反派乙");var outsider=register("反派局外");c.room=n(map(c.call("POST","/api/v1/rooms",c.a,Map.of("roomName","未审核反派HTTP边界","maxPlayers",2))),"roomId");c.call("POST","/api/v1/rooms/"+c.room+"/join",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/ready",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/start-character-selection",c.a,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.a,Map.of("selectedCharacterId",105));c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.b,Map.of("selectedCharacterId",109));
            long deadline=System.nanoTime()+Duration.ofSeconds(45).toNanos();while(c.game==0 && System.nanoTime()<deadline){var room=map(c.call("GET","/api/v1/rooms/"+c.room,c.a,null));if(room.get("currentGameId") instanceof Number id)c.game=id.longValue();else Thread.sleep(100);}assertTrue(c.game>0);store=c.context.getBean(EngineStore.class);player=n(store.state(c.game),"current_player_id");other=n(store.one("SELECT id FROM game_player WHERE game_id=? AND id<>?",c.game,player),"id");actor=n(store.player(c.game,player),"user_id")==c.a.user()?c.a:c.b;peer=actor==c.a?c.b:c.a;
            f=new EngineQuests038042IntegrationTest();c.context.getAutowireCapableBeanFactory().autowireBean(f);f.game=c.game;f.first=player;f.second=other;
            assertTrue(Boolean.TRUE.equals(get("same-game-initial",actor).get("initialized")));assertEquals("AUTH_REQUIRED",s(raw("anonymous-denied","GET",g()+"/bosses",null,null),"errorCode"));assertEquals("AUTH_PERMISSION_DENIED",s(raw("outsider-denied","GET",g()+"/bosses",outsider,null),"errorCode"));
            for(String id:List.of("+"+c.game,"%2B"+c.game)){assertEquals(1,n(raw("signed-id-same-authority","GET","/api/v1/games/"+id+"/bosses",actor,null),"code"));assertEquals("AUTH_REQUIRED",s(raw("signed-id-anonymous-denied","GET","/api/v1/games/"+id+"/bosses",null,null),"errorCode"));}
            store.changed("UPDATE game_player SET prestige=0,coins=10,current_social_points=10 WHERE id=?",player);store.changed("UPDATE game_player SET prestige=20 WHERE id=?",other);f.at("HELL");long key=f.give(1032,player);act("open-real-key","BOSS_OPEN",Map.of("paymentSource","KEY","playerItemId",key));var offer=get("open-refresh-owner",actor);var peerOffer=get("open-refresh-peer",peer);assertEquals(json(offer.get("offer")),json(peerOffer.get("offer")));var codes=(List<?>)map(offer.get("offer")).get("bossCodes");assertEquals(3,codes.size());assertEquals("DISCARD",s(store.one("SELECT location FROM player_item WHERE id=?",key),"location"));String selected=List.of("QUEEN_CHRYSALIS","DISCORD","KING_SOMBRA").stream().filter(codes::contains).findFirst().orElse(String.valueOf(codes.get(0)));act("select-offered-boss","BOSS_RECRUIT",Map.of("bossCode",selected));var own=get("selected-refresh-owner",actor);assertFalse(own.containsKey("offer"));assertEquals(selected,s(map(own.get("active")),"code"));
            if(selected.equals("QUEEN_CHRYSALIS")){var choices=store.configs(c.game,ResourceKind.PARTNER,true).stream().map(p->s(p,"partner_code")).filter(p->!Set.of("PRINCESS_CADANCE","SHINING_ARMOR").contains(p)).limit(3).toList();act("private-infiltration-real-choice","BOSS_INFILTRATE",Map.of("partnerCodes",choices,"prestigeCodes",List.of(choices.get(0))));own=get("private-choice-owner-restored",actor);assertEquals(3,((List<?>)map(own.get("active")).get("infiltration")).size());secretKind="CHRYSALIS_INFILTRATION";}
            else if(selected.equals("DISCORD")){long cell=n(store.configs(c.game,ResourceKind.CELL,true).stream().filter(p->s(p,"cell_name")!=null && !s(p,"cell_name").isBlank()).findFirst().orElseThrow(),"id");act("private-hide-real-choice","BOSS_HIDE",Map.of("cellId",cell));own=get("private-choice-owner-restored",actor);assertEquals(cell,n(map(own.get("active")),"hideCell"));secretKind="DISCORD_HIDE";}
            else if(selected.equals("KING_SOMBRA")){assertTrue(map(own.get("active")).containsKey("heartCard"));secretKind="SOMBRA_UNREVEALED_HEART";}
            var publicView=get("private-fields-absent-peer",peer);for(String secret:List.of("infiltration","infiltrationPrestige","hideCell","heartCard"))assertFalse(map(publicView.get("active")).containsKey(secret));assertFalse(publicView.containsKey("definitions"));save();
            // 无私密分支时必须明确不通过，不能把字段本来不存在当成保密验证成功。
            assertNotEquals("NOT_EXERCISED",secretKind,"实际候选未含私密分支，本项未执行");
        }finally{if(c.context!=null)c.context.close();closed=true;save();System.out.println("BOSS_BOUNDARY_CONTEXT_CLOSED=true");}
    }
}
