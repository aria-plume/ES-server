package com.ariaplume.es.game.engine;

import com.ariaplume.es.EsApplication;
import com.ariaplume.es.game.engine.resource.EngineDecks;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.annotation.*;
import javax.sql.DataSource;
import java.time.Duration;
import java.util.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 确定性牌序只发生于隔离开局初始化；注册之后所有进度、支付及生效均走真实 HTTP。
class EngineActiveDiceHttpTest {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.action.PartnerRosterService roster;

    @TestConfiguration static class Database {
        static DataSource source;
        @Bean @Primary DataSource diceHttpDataSource(){return source;}
        @Bean @Primary EngineDecks diceHttpDecks(EngineStore store,EngineFacts facts){return new EngineDecks(store,facts){
            @Override public void initialize(long game){
                super.initialize(game);
                EngineTestDatabase.orderPartners(store,game,"SWEETIE_BELLE");
                EngineTestDatabase.shopFixture(store,game,List.of(1017L,1017L,1013L));
                EngineTestDatabase.orderQuestCodes(store,this,game,List.of("OFFICIAL_QUEST_013","OFFICIAL_QUEST_016","OFFICIAL_QUEST_046"));
            }
        };}
    }
    final EnginePotionHttpTest c=new EnginePotionHttpTest();final Map<String,Object> evidence=new LinkedHashMap<>();
    Process child;int processStarts;boolean mysql;
    @Test void registerRecruitActivateAndRerollThreeBusinessTypesThroughHttp() throws Exception {
        Database.source=EngineTestDatabase.create();String kind;try(var db=Database.source.getConnection()){mysql=db.getMetaData().getURL().startsWith("jdbc:mysql:");kind=mysql?"MYSQL_INNODB":"H2";}
        try {
            launch();c.a=c.register("甜贝儿主测");c.b=c.register("甜贝儿协测");c.room=n(map(c.call("POST","/api/v1/rooms",c.a,Map.of("roomName","主动投骰HTTP","maxPlayers",2))),"roomId");
            c.call("POST","/api/v1/rooms/"+c.room+"/join",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/ready",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/start-character-selection",c.a,Map.of());
            c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.a,Map.of("selectedCharacterId",105));c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.b,Map.of("selectedCharacterId",109));
            long until=System.nanoTime()+Duration.ofSeconds(45).toNanos();while(c.game==0 && System.nanoTime()<until){var r=map(c.call("GET","/api/v1/rooms/"+c.room,c.a,null));if(r.get("currentGameId") instanceof Number id)c.game=id.longValue();else Thread.sleep(150);}assertTrue(c.game>0);
            for(var p:list(c.view().get("players")))c.players.put(n(p,"userId"),n(p,"playerId"));c.hero=c.players.get(c.a.user());c.live=true;c.heartbeat();c.ownTurn();assertEquals(0,n(c.own(),"prestige"));assertEquals(3,n(c.own(),"coins"));
            long q13=accept("OFFICIAL_QUEST_013");go(90000107);social(2);var q=prepare("QUEST_SOCIAL_CHECK",Map.of("questId",q13,"attributeType","SOCIAL"));
            var denied=c.exchange("POST",path(q,"reroll"),c.a,authorization(q));assertEquals("CHECK_REROLL_UNAVAILABLE",s(denied,"errorCode"));confirm(q,6);claim(q13);assertEquals(2,n(c.own(),"prestige"));
            go(90000101);long q16=accept("OFFICIAL_QUEST_016");go(90000103);go(90000109);social(2);confirm(prepare("QUEST_SOCIAL_CHECK",Map.of("questId",q16,"attributeType","MAGIC")),6);claim(q16);abandonReward();assertEquals(5,n(c.own(),"prestige"));
            go(90000103);go(90000104);for(int i=0;i<2;i++){social(2);var work=prepare("WORK",Map.of("attributeType","MAGIC"));long coins=n(c.own(),"coins");assertEquals(coins,n(c.own(),"coins"));confirm(work,6);}assertEquals(7,n(c.own(),"coins"));
            go(90000103);social(2);var recruit=prepare("DRAW_PARTNER_OFFER",Map.of());assertNull(map(c.view().get("engineState")).get("pendingReward"));confirm(recruit,6);
            var reward=map(map(c.view().get("engineState")).get("pendingReward"));var sweetie=list(reward.get("candidates")).stream().filter(x->"SWEETIE_BELLE".equals(s(map(x.get("configuration")),"partner_code"))).findFirst().orElseThrow();
            var conditions=list(sweetie.get("recruitConditions"));assertEquals(2,conditions.size());assertEquals(true,conditions.get(1).get("runtime_enabled"));
            assertEquals(true,conditions.get(0).get("canExecute"));assertEquals(false,conditions.get(1).get("canExecute"));
            assertEquals("NO_ELIGIBLE_ITEM",s(conditions.get(1),"unavailableReasonCode"));evidence.put("recruitConditions",conditions);
            var receipt=c.action("RECRUIT_PARTNER_FROM_OFFER",Map.of("rewardId",n(reward,"rewardId"),"cardId",n(sweetie,"cardId"),"conditionIndex",1));
            assertEquals(4,n(map(map(map(receipt.get("partnerRecruit")).get("payment")).get("cost")),"prestige"));assertEquals(1,n(c.own(),"prestige"));
            var partners=list(map(c.call("GET","/api/v1/games/"+c.game+"/partners?playerId="+c.hero,c.a,null)).get("partners"));assertEquals("PENDING_ACTIVE",s(partners.get(0),"status"));
            var endRequest=c.body("END_TURN",Map.of());String actionsPath="/api/v1/games/"+c.game+"/actions";
            var ended=map(c.call("POST",actionsPath,c.a,endRequest));
            assertEquals(c.players.get(c.b.user()).longValue(),n(map(map(ended.get("playerViewState")).get("engineState")),"currentPlayerId"));
            partners=list(map(c.call("GET","/api/v1/games/"+c.game+"/partners?playerId="+c.hero,c.a,null)).get("partners"));
            assertEquals("ACTIVE",s(partners.get(0),"status"));evidence.put("partnerActiveBeforeNextOwnTurn",partners.get(0));
            stop();launch();
            partners=list(map(c.call("GET","/api/v1/games/"+c.game+"/partners?playerId="+c.hero,c.a,null)).get("partners"));
            assertEquals("ACTIVE",s(partners.get(0),"status"));assertEquals(json(ended),json(c.call("POST",actionsPath,c.a,endRequest)));
            evidence.put("partnerActiveAfterRestartAndReplay",partners.get(0));c.ownTurn();
            go(90000101);go(90000102);social(2);long potion1=c.buyPotion(),potion2=c.buyPotion();go(90000101);long q46=accept("OFFICIAL_QUEST_046");go(90000104);c.action("USE_ITEM",Map.of("playerItemId",potion1));c.end();c.ownTurn();
            assertEquals(3,n(c.own(),"currentSocialPoints"));var work=prepare("WORK",Map.of("attributeType","MAGIC"));evidence.put("workPreparation",work);var workFinal=chain(work,true);evidence.put("workFinal",workFinal);assertTrue(n(c.own(),"coins")>=2);c.action("USE_ITEM",Map.of("playerItemId",potion2));
            c.end();c.ownTurn();go(90000105);go(90000115);social(3);var task=prepare("QUEST_SOCIAL_CHECK",Map.of("questId",q46,"attributeType","CHARM"));evidence.put("questPreparation",task);evidence.put("questFinal",chain(task,false));
            c.end();c.ownTurn();go(90000106);go(90000101);go(90000103);social(2);var offered=prepare("DRAW_PARTNER_OFFER",Map.of());evidence.put("recruitPreparation",offered);evidence.put("recruitFinal",chain(offered,false));abandonReward();
            social(2);var roster=map(c.call("GET","/api/v1/games/"+c.game+"/partners?playerId="+c.hero,c.a,null));
            assertEquals(true,map(roster.get("dismissal")).get("canExecute"));
            long instance=n(list(roster.get("partners")).get(0),"playerPartnerId"),socialBefore=n(c.own(),"currentSocialPoints");
            var dismissal=c.body("DISMISS_PARTNER",Map.of("playerPartnerId",instance));
            var dismissed=map(c.call("POST",actionsPath,c.a,dismissal));
            assertEquals("DISMISSED",s(map(dismissed.get("partnerDismissal")),"status"));assertEquals(socialBefore-2,n(c.own(),"currentSocialPoints"));
            assertEquals(json(dismissed),json(c.call("POST",actionsPath,c.a,dismissal)));evidence.put("partnerDismissal",dismissed);
            Thread.sleep(5100);c.heartbeat();assertTrue(c.heartbeats>=4);evidence.put("finalView",c.view());evidence.put("requests",c.calls);evidence.put("heartbeatRequests",c.heartbeats);evidence.put("databaseKind",kind);evidence.put("directRuntimeWrites",false);evidence.put("validIntermediateDiceSubmitted",false);evidence.put("invalidDicePayloadRejectionVerified",true);
            evidence.put("independentJvmStarts",processStarts);Files.createDirectories(Path.of("target/verification-active-dice"));Files.writeString(Path.of("target/verification-active-dice/http-"+kind.toLowerCase(Locale.ROOT)+".json"),json(evidence),StandardCharsets.UTF_8);
            System.out.println("主动投骰真实HTTP："+kind+"，请求="+c.calls+"，心跳="+c.heartbeats);
        }finally{c.live=false;stop();}
    }
    Map<String,Object> chain(Map<String,Object> prepared,boolean restart) throws Exception {
        assertEquals(true,prepared.get("canReroll"));long cost=n(c.own(),"currentSocialPoints");var request=authorization(prepared);assertFalse(request.containsKey("dice"));
        var forbidden=new LinkedHashMap<>(request);forbidden.put("requestId",UUID.randomUUID().toString());forbidden.put("dice",6);assertEquals("PARAM_INVALID",s(c.exchange("POST",path(prepared,"reroll"),c.a,forbidden),"errorCode"));
        var free=map(c.call("POST",path(prepared,"reroll"),c.a,request));assertEquals(1,n(free,"authorizationRound"));assertEquals(cost,n(c.own(),"currentSocialPoints"));
        assertEquals(json(free),json(c.call("POST",path(prepared,"reroll"),c.a,request)));
        if(restart){stop();launch();var restored=map(c.call("GET","/api/v1/games/"+c.game+"/checks/pending",c.a,null));assertEquals(free.get("checkId"),restored.get("checkId"));assertEquals(free.get("authorizationRound"),restored.get("authorizationRound"));assertEquals(free.get("expiresAt"),restored.get("expiresAt"));free=restored;evidence.put("reconnectedAuthorization",restored);}
        if(!Boolean.TRUE.equals(free.get("canReroll"))){assertEquals("SOCIAL_NOT_ENOUGH",s(free,"rerollUnavailableReason"));assertEquals("RESOURCE_NOT_ENOUGH",s(c.exchange("POST",path(free,"reroll"),c.a,authorization(free)),"errorCode"));return confirm(free,6);}
        var paid=map(c.call("POST",path(free,"reroll"),c.a,authorization(free)));assertEquals(2,n(paid,"authorizationRound"));assertEquals(cost-1,n(c.own(),"currentSocialPoints"));assertEquals(false,paid.get("canReroll"));return confirm(paid,6);
    }
    long accept(String code) throws Exception{social(1);var offers=list(map(c.call("GET","/api/v1/games/"+c.game+"/quest-offers?playerId="+c.hero,c.a,null)).get("offers"));var q=offers.stream().filter(o->code.equals(s(o,"questCode"))).findFirst().orElseThrow();long id=n(q,"questId");c.action("ACCEPT_QUEST",Map.of("questId",id));return id;}
    void claim(long quest)throws Exception{var q=list(map(c.call("GET","/api/v1/games/"+c.game+"/quests?playerId="+c.hero,c.a,null)).get("quests")).stream().filter(v->n(v,"questId")==quest).findFirst().orElseThrow();assertEquals("READY_TO_SUBMIT",s(q,"status"));c.action("SUBMIT_QUEST",Map.of("playerQuestId",n(q,"playerQuestId")));}
    Map<String,Object> prepare(String action,Map<String,Object> payload) throws Exception{var invalid=new LinkedHashMap<>(payload);invalid.put("dice",6);long before=n(c.view(),"stateVersion");assertEquals("PARAM_INVALID",s(c.exchange("POST","/api/v1/games/"+c.game+"/actions",c.a,c.body(action,invalid)),"errorCode"));assertEquals(before,n(c.view(),"stateVersion"));var result=map(c.call("POST","/api/v1/games/"+c.game+"/actions",c.a,c.body(action,payload)));assertEquals("CHECK_ROLL_PENDING",s(result,"resultType"));var pending=map(result.get("pendingCheck"));assertEquals("WAITING_ROLL",s(pending,"status"));return pending;}
    Map<String,Object> confirm(Map<String,Object> check,int dice) throws Exception{var body=new LinkedHashMap<>(authorization(check));body.put("dice",dice);var result=map(c.call("POST",path(check,"roll"),c.a,body));assertEquals("COMPLETED",s(map(result.get("pendingCheck")),"status"));assertEquals(json(result),json(c.call("POST",path(check,"roll"),c.a,body)));return result;}
    Map<String,Object> authorization(Map<String,Object> check){return Map.of("requestId",UUID.randomUUID().toString(),"stateVersion",n(check,"stateVersion"),"authorizationRound",n(check,"authorizationRound"));}
    String path(Map<String,Object> check,String command){return "/api/v1/games/"+c.game+"/checks/"+n(check,"checkId")+"/"+command;}
    void social(int minimum) throws Exception{c.ownTurn();if(n(c.own(),"currentSocialPoints")<minimum){c.end();c.ownTurn();}assertTrue(n(c.own(),"currentSocialPoints")>=minimum);}
    void go(long cell) throws Exception{c.move(cell);}
    void abandonReward() throws Exception{var reward=map(c.view().get("engineState")).get("pendingReward");if(reward instanceof Map<?,?>){var r=map(reward);c.action("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(r,"rewardId"),"abandon",true));}}
    void launch() throws Exception {
        if(!mysql){c.context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.port=0","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200","--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000");c.base="http://127.0.0.1:"+((WebServerApplicationContext)c.context).getWebServer().getPort();return;}
        String url;try(var connection=Database.source.getConnection()){url=connection.getMetaData().getURL();}
        var directory=Path.of("target/verification-active-dice");Files.createDirectories(directory);var log=directory.resolve("mysql-child-"+(++processStarts)+".log");
        String classpath=System.getProperty("surefire.test.class.path",System.getProperty("java.class.path"));var arguments=Files.createTempFile(directory,"child-arguments-",".txt");
        Files.writeString(arguments,"-Dfile.encoding=UTF-8\n-Djava.net.preferIPv4Stack=true\n-Djdk.net.unixdomain.tmpdir=D:/ES/target\n-classpath\n\""+classpath.replace("\\","\\\\").replace("\"","\\\"")+"\"\n"+EngineActiveDiceHttpProcess.class.getName()+"\n",StandardCharsets.UTF_8);
        var builder=new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java.exe").toString(),"@"+arguments.toAbsolutePath()).redirectErrorStream(true).redirectOutput(log.toFile());builder.environment().put("ES_ACTIVE_DICE_CHILD_URL",url);child=builder.start();
        long until=System.nanoTime()+Duration.ofSeconds(45).toNanos();
        while(System.nanoTime()<until){if(Files.exists(log))for(String line:Files.readAllLines(log,StandardCharsets.UTF_8))if(line.startsWith("ACTIVE_DICE_CHILD_PORT=")){c.base="http://127.0.0.1:"+Integer.parseInt(line.substring("ACTIVE_DICE_CHILD_PORT=".length()));c.leases.clear();c.lastHeartbeat=0;return;}if(!child.isAlive())throw new IllegalStateException("隔离HTTP子进程退出："+Files.readString(log,StandardCharsets.UTF_8));Thread.sleep(100);}
        throw new IllegalStateException("隔离HTTP子进程启动超时，日志="+log);
    }
    void stop() throws Exception {if(c.context!=null){c.context.close();c.context=null;}if(child!=null){child.destroy();if(!child.waitFor(20,java.util.concurrent.TimeUnit.SECONDS)){child.destroyForcibly();assertTrue(child.waitFor(10,java.util.concurrent.TimeUnit.SECONDS));}child=null;}}
    @SuppressWarnings("unchecked") static Map<String,Object> map(Object value){return (Map<String,Object>)value;}
    @SuppressWarnings("unchecked") static List<Map<String,Object>> list(Object value){return (List<Map<String,Object>>)value;}
}
