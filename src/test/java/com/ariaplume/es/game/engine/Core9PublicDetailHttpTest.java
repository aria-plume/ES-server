package com.ariaplume.es.game.engine;

import com.ariaplume.es.EsApplication;
import com.ariaplume.es.game.engine.check.EngineServerDice;
import com.ariaplume.es.game.engine.resource.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.annotation.*;
import org.springframework.test.util.ReflectionTestUtils;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.time.Duration;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.EnginePotionHttpTest.*;
import static org.junit.jupiter.api.Assertions.*;

// 一个隔离HTTP专项同时取样；夹具前置与真正只读请求分开，归档不保存凭据或请求头。
class Core9PublicDetailHttpTest {
    @TestConfiguration static class Database {static DataSource source;@Bean @Primary DataSource publicDetailData(){return source;}}
    final EnginePotionHttpTest c=new EnginePotionHttpTest();final List<Map<String,Object>> samples=new ArrayList<>();
    EngineQuests038042IntegrationTest f;EngineStore store;Agent target,viewer;long targetId,viewerId;
    String path(long player){return "/api/v1/games/"+c.game+"/players/"+player+"/public-detail";}
    Map<String,Object> get(String name,String path,Agent agent,String expected)throws Exception{
        var http=(java.net.HttpURLConnection)java.net.URI.create(c.base+path).toURL().openConnection(java.net.Proxy.NO_PROXY);http.setRequestMethod("GET");http.setConnectTimeout(5000);http.setReadTimeout(20000);if(agent!=null)http.setRequestProperty("Authorization","Bearer "+agent.token());
        int status=http.getResponseCode();String raw;try(var input=status<400?http.getInputStream():http.getErrorStream()){raw=new String(input.readAllBytes(),StandardCharsets.UTF_8);}finally{http.disconnect();}
        var response=object(raw);assertEquals(expected==null?1:0,n(response,"code"),name);if(expected!=null)assertEquals(expected,s(response,"errorCode"),name);
        var record=new LinkedHashMap<String,Object>();record.put("name",name);record.put("method","GET");record.put("path",path);record.put("requestBody",null);record.put("httpStatus",status);record.put("response",response);record.put("rawResponseBody",raw);samples.add(record);return response.get("data") instanceof Map<?,?>?map(response.get("data")):Map.of();
    }
    Map<String,Object> act(String action,Map<String,Object> payload)throws Exception{return map(c.call("POST","/api/v1/games/"+c.game+"/actions",target,Map.of("requestId",UUID.randomUUID().toString(),"playerId",targetId,"stateVersion",n(store.one("SELECT state_version FROM game_session WHERE id=?",c.game),"state_version"),"actionType",action,"payload",payload)));}
    void accept(long quest)throws Exception{f.at("START");f.scoped("PUBLIC_DETAIL_OFFER_FIXTURE",()->EngineTestDatabase.offerFixture(store,f.decks,c.game,quest));act("ACCEPT_QUEST",Map.of("questId",quest));}
    long partner(String code,String status){
        long partner=n(store.one("SELECT source_id FROM game_copy_partner WHERE game_id=? AND logical_code=?",c.game,code),"source_id");var card=store.one("SELECT id FROM game_partner_card WHERE game_id=? AND partner_id=? AND card_status='DECK'",c.game,partner);
        long instance=store.insert("INSERT INTO player_partner(game_id,player_id,partner_id,partner_card_id,status) VALUES(?,?,?,?,?)",c.game,targetId,partner,n(card,"id"),status);store.changed("UPDATE game_partner_card SET card_status='PLAYER',owner_player_id=?,player_partner_id=?,deck_position=NULL WHERE id=?",targetId,instance,n(card,"id"));store.changed("INSERT INTO game_partner_activation(player_partner_id,game_id,player_id,effective_personal_turn) VALUES(?,?,?,?)",instance,c.game,targetId,n(store.clock(c.game,targetId),"personal_turn_no")+(status.equals("ACTIVE")?0:1));return instance;
    }
    String fingerprint()throws Exception{
        var all=new TreeMap<String,Object>();for(var table:store.rows("SELECT table_name FROM information_schema.tables WHERE table_schema='public' AND table_type='BASE TABLE' ORDER BY table_name")){
            String name=s(table,"table_name");var rows=new ArrayList<String>();for(var row:store.rows("SELECT * FROM "+name)){var stable=new TreeMap<String,Object>();row.forEach((k,v)->stable.put(k,v instanceof java.sql.Clob?text(v):v));rows.add(json(stable));}Collections.sort(rows);all.put(name,rows);
        }return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json(all).getBytes(StandardCharsets.UTF_8)));
    }
    void whitelist(Map<String,Object> data){
        assertEquals(Set.of("gameId","playerId","stateVersion","quests","items","partners"),data.keySet());
        for(var q:list(data.get("quests"))){assertEquals(Set.of("playerQuestId","questId","questCode","questName","description","locationText","status","progress","targetCount","objectivesStatus","objectives","conditions","checkAttributes"),q.keySet());for(var a:list(q.get("checkAttributes")))assertEquals(Set.of("attributeType","completed"),a.keySet());}
        for(var i:list(data.get("items")))assertEquals(Set.of("playerItemId","itemId","itemName","itemType","itemCategory","description","location","equipmentState"),i.keySet());
        for(var p:list(data.get("partners")))assertEquals(Set.of("playerPartnerId","partnerId","partnerCode","partnerName","description","attributes","skillOne","skillTwo","bondSkill","status"),p.keySet());
        for(String forbidden:List.of("submission","rewardPreview","rewardPaid","canSubmit","canExecute","available","eligible","unavailableReason","dismissal","recruitConditions","chain","remainingUses","socialCost","pendingCheck","pendingReward","candidates","source_operation_id","preparation_json"))assertFalse(json(data).contains("\""+forbidden+"\":"),forbidden);
    }
    @Test void 同局公共白名单只读鉴权和生命周期通过一个真实HTTP场景()throws Exception{
        if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null && !System.getenv("ES_ENGINE_V2_MYSQL_URL").isBlank())throw new IllegalStateException("本批只允许一套现成隔离H2");Database.source=EngineTestDatabase.create();try(var identity=Database.source.getConnection()){assertTrue(identity.getMetaData().getURL().startsWith("jdbc:h2:mem:"));}
        try{
            c.context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.address=127.0.0.1","--server.port=0","--es.engine.map-id=1","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200","--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000");c.base="http://127.0.0.1:"+((WebServerApplicationContext)c.context).getWebServer().getPort();
            var outsider=c.register("详情隔离局外");c.a=c.register("详情隔离甲");c.b=c.register("详情隔离乙");c.room=n(map(c.call("POST","/api/v1/rooms",c.a,Map.of("roomName","公共详情隔离HTTP","maxPlayers",2))),"roomId");c.call("POST","/api/v1/rooms/"+c.room+"/join",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/ready",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/start-character-selection",c.a,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.a,Map.of("selectedCharacterId",105));c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.b,Map.of("selectedCharacterId",109));
            long until=System.nanoTime()+Duration.ofSeconds(45).toNanos();while(c.game==0 && System.nanoTime()<until){var room=map(c.call("GET","/api/v1/rooms/"+c.room,c.a,null));if(room.get("currentGameId") instanceof Number id)c.game=id.longValue();else Thread.sleep(150);}assertTrue(c.game>0);store=c.context.getBean(EngineStore.class);for(var p:list(c.view().get("players")))c.players.put(n(p,"userId"),n(p,"playerId"));targetId=n(store.state(c.game),"current_player_id");target=targetId==c.players.get(c.a.user())?c.a:c.b;viewer=target==c.a?c.b:c.a;viewerId=c.players.get(viewer.user());c.hero=targetId;
            f=new EngineQuests038042IntegrationTest();c.context.getAutowireCapableBeanFactory().autowireBean(f);f.game=c.game;f.first=targetId;f.second=viewerId;f.q42=f.id("OFFICIAL_QUEST_042");long q49=f.id("OFFICIAL_QUEST_049");f.scoped("PUBLIC_DETAIL_RESOURCE_FIXTURE",()->f.facts.resource(c.game,targetId,"SOCIAL",20,"ISOLATED_FIXTURE",Map.of()));
            ReflectionTestUtils.setField(c.context.getBean(EngineServerDice.class),"random",new SecureRandom(){@Override public int nextInt(int bound){return 5;}});
            accept(q49);f.at("CANTERLOT_TRAIN_STATION");var prepared=map(act("QUEST_SOCIAL_CHECK",Map.of("questId",q49,"attributeType","SPEED","diceProtocol","SERVER_DICE_V1")).get("pendingCheck"));c.call("POST","/api/v1/games/"+c.game+"/checks/"+n(prepared,"checkId")+"/confirm",target,Map.of("requestId",UUID.randomUUID().toString(),"stateVersion",n(prepared,"stateVersion"),"authorizationRound",n(prepared,"authorizationRound")));
            accept(f.q42);long potion=f.give(1017,targetId);f.at("TWILIGHT_CASTLE");act("SUBMIT_QUEST_ITEM",Map.of("questId",f.q42,"playerItemId",potion));long machine=f.give(1006,targetId);act("EQUIP_ITEM",Map.of("playerItemId",machine));long trailer=f.give(1015,targetId);act("EQUIP_ITEM",Map.of("playerItemId",trailer));long shoe1=f.give(1018,targetId),shoe2=f.give(1018,targetId);f.scoped("FIXTURE_VERSION",()->c.context.getBean(com.ariaplume.es.game.engine.check.EnginePendingVersions.class).increment(c.game,-1));
            c.live=true;c.heartbeat();c.live=false;String machineBefore=fingerprint();var hand=get("machineHandEffects",path(targetId),viewer,null);whitelist(hand);assertEquals(4,list(hand.get("items")).size());for(long shoe:List.of(shoe1,shoe2)){var item=list(hand.get("items")).stream().filter(i->n(i,"playerItemId")==shoe).findFirst().orElseThrow();assertEquals("HAND",s(item,"location"));assertTrue((boolean)map(item.get("equipmentState")).get("effectActive"));assertEquals("MACHINE",s(map(item.get("equipmentState")),"effectActivationSource"));}assertEquals(machineBefore,fingerprint());
            f.scoped("PUBLIC_DETAIL_PARTNER_FIXTURE",()->{partner("SWEETIE_BELLE","ACTIVE");partner("BIG_MAC","PENDING_ACTIVE");c.context.getBean(com.ariaplume.es.game.engine.check.EnginePendingVersions.class).increment(c.game,-1);});long foreignGame=f.initializer.expiredRoom(f.room());long foreignPlayer=n(store.one("SELECT MIN(id) id FROM game_player WHERE game_id=?",foreignGame),"id");
            String before=fingerprint();var detail=get("targetNonEmpty",path(targetId),viewer,null);whitelist(detail);assertEquals(targetId,n(detail,"playerId"));assertEquals(Set.of("ACTIVE","PENDING_ACTIVE"),new HashSet<>(list(detail.get("partners")).stream().map(p->s(p,"status")).toList()));assertEquals(4,list(detail.get("items")).size());assertEquals(2,list(detail.get("items")).stream().filter(i->n(i,"itemId")==1018).count());var q=list(detail.get("quests")).stream().filter(v->n(v,"questId")==q49).findFirst().orElseThrow();assertEquals(1,n(q,"progress"));assertEquals(3,list(q.get("objectives")).size());assertEquals(1,list(q.get("objectives")).stream().filter(o->Boolean.TRUE.equals(o.get("completed"))).count());assertEquals("READY_TO_SUBMIT",list(detail.get("quests")).stream().filter(v->n(v,"questId")==f.q42).findFirst().orElseThrow().get("status"));
            var own=get("targetSelf",path(targetId),target,null);assertEquals(json(detail),json(own));var empty=get("viewerEmpty",path(viewerId),viewer,null);whitelist(empty);for(String field:List.of("quests","items","partners"))assertTrue(list(empty.get(field)).isEmpty());assertEquals(n(c.view(),"stateVersion"),n(detail,"stateVersion"));
            get("outsiderDenied",path(targetId),outsider,"AUTH_PERMISSION_DENIED");get("crossGameTargetDenied",path(foreignPlayer),viewer,"AUTH_PERMISSION_DENIED");get("missingAuthentication",path(targetId),null,"AUTH_REQUIRED");for(String endpoint:List.of("quests","items","partners"))get("private"+endpoint+"Denied","/api/v1/games/"+c.game+"/"+endpoint+"?playerId="+targetId,viewer,"AUTH_PERMISSION_DENIED");assertEquals(before,fingerprint());
            f.at("CANTERLOT_TRAIN_STATION");act("QUEST_SOCIAL_CHECK",Map.of("questId",q49,"attributeType","MAGIC","diceProtocol","SERVER_DICE_V1"));f.scoped("PUBLIC_DETAIL_BLOCKED_FIXTURE",()->f.rewardSettlement.itemChoice(c.game,viewerId,1,"PUBLIC_DETAIL_FIXTURE",viewerId));var lease=c.leases.get(target.user());var disconnected=c.exchange("POST","/api/v1/games/"+c.game+"/players/"+targetId+"/connection?connected=false",target,Map.of("clientInstanceId",s(lease,"clientInstanceId"),"connectionId",s(lease,"connectionId")));assertEquals(1,n(disconnected,"code"));store.changed("UPDATE game_engine_state SET paused_reason='ALL_OFFLINE' WHERE game_id=?",c.game);before=fingerprint();var blocked=get("offlinePausedPendingAndFifo",path(targetId),viewer,null);whitelist(blocked);assertEquals(2,list(blocked.get("quests")).size());assertEquals(before,fingerprint());
            store.changed("UPDATE room_member SET left_at=NOW() WHERE room_id=? AND user_id=? AND left_at IS NULL",c.room,viewer.user());before=fingerprint();get("leftRoomDenied",path(targetId),viewer,"AUTH_PERMISSION_DENIED");assertEquals(before,fingerprint());c.context.getBean(com.ariaplume.es.game.engine.turn.EngineSettlement.class).abort(c.game,c.a.user());assertNull(store.one("SELECT current_game_id FROM room WHERE id=?",c.room).get("current_game_id"));before=fingerprint();get("finishedGameDeniedAfterUnbind",path(targetId),target,"GAME_PHASE_BLOCKED");assertEquals(before,fingerprint());
            // 无论从工程根还是独立work运行，都只写本工作目录的专属target，并拒绝覆盖历史样例。
            var evidence=Path.of("target","public-detail-http").toAbsolutePath().normalize();var run=evidence.resolve(UUID.randomUUID().toString()).normalize();assertTrue(run.startsWith(evidence));Files.createDirectories(run);var out=run.resolve("http-samples.json");
            Files.writeString(out,json(Map.of("environment","ISOLATED_H2_REAL_HTTP","setup","真实注册/房间选角；隔离夹具设位置/资源、真实实卡与伙伴；任务经原行动/权威确认达成，暂停/退房标记仅为读取边界夹具；未改业务规则/配置","rawHttpSamples",samples,"readOnlyFingerprintsEqual",true,"targetPlayerId",targetId,"viewerPlayerId",viewerId)),StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE);System.out.println("公共详情HTTP原包："+out);
        }finally{c.live=false;if(c.context!=null)c.context.close();}
    }
}
