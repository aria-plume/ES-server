package com.ariaplume.es.game.engine;

import com.ariaplume.es.EsApplication;
import com.ariaplume.es.game.engine.check.EngineServerDice;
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

// 隔离启动真实 HTTP，随机结果只取服务端返回值；配置牌序不改变费用或奖励。
class EngineServerDiceHttpTest {
    @TestConfiguration static class Database {
        static DataSource source;
        @Bean @Primary DataSource diceHttpSource(){return source;}
        @Bean @Primary EngineDecks orderedDecks(EngineStore store,EngineFacts facts){return new EngineDecks(store,facts){
            @Override public void initialize(long game){super.initialize(game);EngineTestDatabase.orderPartners(store,game,"SWEETIE_BELLE");EngineTestDatabase.orderQuestCodes(store,this,game,List.of("OFFICIAL_QUEST_013","OFFICIAL_QUEST_016","OFFICIAL_QUEST_046","OFFICIAL_QUEST_010"));}
        };}
    }
    final EnginePotionHttpTest c=new EnginePotionHttpTest();final Map<String,Object> evidence=new LinkedHashMap<>();
    final Map<String,HttpExchange> samples=new LinkedHashMap<>();
    // 保存收到的完整统一包装；data()只供流程读取，不能重新包装投影充当HTTP原件。
    record HttpExchange(String method,String path,Object requestBody,Map<String,Object> response){
        Map<String,Object> data(){return map(response.get("data"));}
    }
    @Test void fourBusinessesServerDiceRecoveryRerollsAndConfirmationThroughHttp()throws Exception{
        Database.source=EngineTestDatabase.create();
        String databaseKind;try(var connection=Database.source.getConnection()){databaseKind=connection.getMetaData().getURL().startsWith("jdbc:mysql:")?"mysql-innodb":"h2";}evidence.put("databaseKind",databaseKind);
        // 独立测试地图的招募点同时是森林出发格；不更新正式地图或任何运行进度。
        new org.springframework.jdbc.core.JdbcTemplate(Database.source).update("UPDATE map_cell SET interaction_tags=CONCAT(interaction_tags,',MAZE') WHERE id=90000103 AND map_id=900001");
        try{
            launch();c.a=c.register("服务端骰甲");c.b=c.register("服务端骰乙");c.room=n(map(c.call("POST","/api/v1/rooms",c.a,Map.of("roomName","服务端投骰HTTP","maxPlayers",2))),"roomId");
            c.call("POST","/api/v1/rooms/"+c.room+"/join",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/ready",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/start-character-selection",c.a,Map.of());
            c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.a,Map.of("selectedCharacterId",105));c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.b,Map.of("selectedCharacterId",109));
            long until=System.nanoTime()+Duration.ofSeconds(45).toNanos();while(c.game==0 && System.nanoTime()<until){var room=map(c.call("GET","/api/v1/rooms/"+c.room,c.a,null));if(room.get("currentGameId") instanceof Number id)c.game=id.longValue();else Thread.sleep(150);}assertTrue(c.game>0);
            for(var p:list(c.view().get("players")))c.players.put(n(p,"userId"),n(p,"playerId"));c.hero=c.players.get(c.a.user());c.live=true;c.heartbeat();c.ownTurn();assertEquals(1,n(map(c.view().get("engineState")),"serverDiceVersion"));
            long q=accept("OFFICIAL_QUEST_013");c.move(90000107);solve(q,"SOCIAL");claim(q);assertEquals(2,n(c.own(),"prestige"));
            c.move(90000101);q=accept("OFFICIAL_QUEST_016");c.move(90000103);c.move(90000109);solve(q,"MAGIC");claim(q);abandon();assertEquals(5,n(c.own(),"prestige"));
            c.move(90000103);c.move(90000104);social(2);long beforeVersion=n(c.view(),"stateVersion");
            String previewPath="/api/v1/games/"+c.game+"/checks/preview?actionType=WORK";
            var unselected=capture("workPreviewUnselected","GET",previewPath,null).data();
            assertEquals(false,unselected.get("canStart"));assertEquals("ATTRIBUTE_REQUIRED",s(unselected,"unavailableReasonCode"));assertTrue(unselected.containsKey("attributeType"));assertNull(unselected.get("attributeType"));assertEquals(6,list(unselected.get("attributeOptions")).size());
            var preview=capture("workPreviewSelected","GET",previewPath+"&attributeType=MAGIC",null).data();assertEquals(true,preview.get("canStart"));assertEquals(beforeVersion,n(c.view(),"stateVersion"));
            var work=pendingFromAction(prepare("WORK",Map.of("attributeType","MAGIC")));String saved=json(work.get("currentRoll"));var expiry=work.get("expiresAt");
            assertEquals(0,n(c.own(),"currentSocialPoints"));
            var insufficient=capture("workPreviewInsufficient","GET",previewPath+"&attributeType=MAGIC",null).data();assertEquals(false,insufficient.get("canStart"));assertEquals("RESOURCE_NOT_ENOUGH",s(insufficient,"unavailableReasonCode"));assertFalse(insufficient.containsKey("attributeType"));assertFalse(insufficient.containsKey("attributeOptions"));assertFalse(insufficient.containsKey("stateVersion"));
            c.context.close();c.context=null;launch();c.leases.clear();c.lastHeartbeat=0;c.heartbeat();var recovered=capture("workRecovered","GET","/api/v1/games/"+c.game+"/checks/pending",null).data();assertEquals(saved,json(recovered.get("currentRoll")));assertEquals(expiry,recovered.get("expiresAt"));
            var skill=capture("hongAfterPointSkill","POST","/api/v1/games/"+c.game+"/actions",c.body("USE_CHARACTER_SKILL",Map.of()));
            assertFalse(skill.response().containsKey("pendingCheck"));
            var skillPending=map(map(map(skill.data().get("playerViewState")).get("engineState")).get("pendingCheck"));
            assertEquals(n(map(work.get("currentRoll")),"rawDice"),n(map(skillPending.get("currentRoll")),"rawDice"));assertEquals(6,n(map(skillPending.get("currentRoll")),"effectiveDice"));assertFalse(skillPending.containsKey("pendingFixedDice"));assertEquals(expiry,skillPending.get("expiresAt"));assertEquals("CHARACTER_HONG_FANG_SET_DICE_6",s(map(skillPending.get("currentRoll")),"fixedEffectSource"));assertEquals(json(skill.data().get("pendingCheck")),json(skillPending));
            var refreshed=capture("hongPendingRefresh","GET","/api/v1/games/"+c.game+"/checks/pending",null).data();assertEquals(json(skillPending),json(refreshed));
            var worked=confirm(refreshed);assertNotNull(worked.get("workResult"));
            c.move(90000103);social(2);var recruit=pendingFromAction(prepare("DRAW_PARTNER_OFFER",Map.of()));assertNull(map(c.view().get("engineState")).get("pendingReward"));var offer=confirm(recruit);
            var summaries=list(offer.get("pendingRewardsCreated"));assertEquals(1,summaries.size());assertEquals(1,n(summaries.get(0),"claimCount"));assertTrue(n(summaries.get(0),"rewardId")>0);
            var reward=map(map(c.view().get("engineState")).get("pendingReward"));var sweetie=list(reward.get("candidates")).stream().filter(x->"SWEETIE_BELLE".equals(s(map(x.get("configuration")),"partner_code"))).findFirst().orElseThrow();
            recruitPartner(Map.of("rewardId",n(reward,"rewardId"),"cardId",n(sweetie,"cardId"),"conditionIndex",1));afterPartnerRecruitment();c.end();c.ownTurn();
            social(1);var forest=pendingFromAction(prepare("MOVE_ONE_STEP",Map.of("targetCellId",90000101)));assertNull(forest.get("attributeType"));assertNull(forest.get("difficulty"));
            var free=capture("forestRerollAuthorized","POST",path(forest,"reroll"),body(forest)).data();assertPendingRoot(free,"WAITING_DRAW");assertFalse(free.containsKey("currentRoll"));assertEquals(false,free.get("canConfirm"));
            var newPoint=capture("forestDrawGenerated","POST",path(free,"draw"),body(free)).data();assertPendingRoot(newPoint,"ROLLED");assertNotNull(newPoint.get("currentRoll"));assertEquals(n(free,"authorizationRound"),n(map(newPoint.get("currentRoll")),"authorizationRound"));
            newPoint=afterFreeForestDraw(newPoint);
            var invalid=new LinkedHashMap<>(body(newPoint));invalid.put("dice",6);assertEquals("PARAM_INVALID",s(c.exchange("POST",path(newPoint,"confirm"),c.a,invalid),"errorCode"));
            var moved=confirm(newPoint);assertNull(moved.get("checkResult"));assertNotNull(moved.get("movement"));assertTrue(c.heartbeats>0);evidence.put("heartbeats",c.heartbeats);evidence.put("samples",samples);evidence.put("sampleFormatVersion",2);
            assertEquals(4,samples.keySet().stream().filter(k->k.startsWith("firstActions.")).count());
            var directory=evidenceDirectory().resolve("run-"+UUID.randomUUID());Files.createDirectories(directory);
            Files.writeString(directory.resolve("http-"+databaseKind+".json"),json(evidence),StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
            System.out.println("SERVER_DICE_SAMPLE_EVIDENCE="+directory.resolve("http-"+databaseKind+".json").toAbsolutePath());
        }finally{if(c.context!=null)c.context.close();}
    }
    Path evidenceDirectory(){return Path.of("target/verification-server-dice-samples-20261127");}
    Map<String,Object> afterFreeForestDraw(Map<String,Object> point)throws Exception{return point;}
    void recruitPartner(Map<String,Object> payload)throws Exception{c.action("RECRUIT_PARTNER_FROM_OFFER",payload);}
    void afterPartnerRecruitment()throws Exception{}
    void launch(){c.context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.address=127.0.0.1","--server.port=0","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200","--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000");c.base="http://127.0.0.1:"+((WebServerApplicationContext)c.context).getWebServer().getPort();}
    void social(int minimum)throws Exception{c.ownTurn();if(n(c.own(),"currentSocialPoints")<minimum){c.end();c.ownTurn();}assertTrue(n(c.own(),"currentSocialPoints")>=minimum);}
    long accept(String code)throws Exception{social(1);var offers=list(map(c.call("GET","/api/v1/games/"+c.game+"/quest-offers?playerId="+c.hero,c.a,null)).get("offers"));long q=n(offers.stream().filter(x->code.equals(s(x,"questCode"))).findFirst().orElseThrow(),"questId");c.action("ACCEPT_QUEST",Map.of("questId",q));return q;}
    void solve(long q,String attribute)throws Exception{for(int i=0;i<40;i++){social(2);var point=pendingFromAction(prepare("QUEST_SOCIAL_CHECK",Map.of("questId",q,"attributeType",attribute)));var result=confirm(point);if(Boolean.TRUE.equals(map(result.get("checkResult")).get("success")))return;}fail("合法随机重试仍未完成任务");}
    void claim(long q)throws Exception{var quest=list(map(c.call("GET","/api/v1/games/"+c.game+"/quests?playerId="+c.hero,c.a,null)).get("quests")).stream().filter(x->n(x,"questId")==q).findFirst().orElseThrow();assertEquals("READY_TO_SUBMIT",s(quest,"status"));c.action("SUBMIT_QUEST",Map.of("playerQuestId",n(quest,"playerQuestId")));}
    void abandon()throws Exception{var reward=map(c.view().get("engineState")).get("pendingReward");if(reward instanceof Map<?,?>)c.action("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(map(reward),"rewardId"),"abandon",true));}
    HttpExchange prepare(String action,Map<String,Object> payload)throws Exception{
        var p=new LinkedHashMap<>(payload);p.put("diceProtocol",EngineServerDice.PROTOCOL);var req=c.body(action,p);
        String business=switch(action){case "WORK"->"WORK";case "DRAW_PARTNER_OFFER"->"PARTNER_RECRUIT";case "MOVE_ONE_STEP"->"FOREST_MOVE";default->"QUEST";};
        var sample=capture("firstActions."+business,"POST","/api/v1/games/"+c.game+"/actions",req);var pending=pendingFromAction(sample);assertEquals(business,s(pending,"businessType"));
        assertEquals(json(sample.response()),json(capture(null,"POST",sample.path(),req).response()));return sample;
    }
    Map<String,Object> confirm(Map<String,Object> point)throws Exception{
        var request=body(point);var sample=capture("confirm."+s(point,"businessType"),"POST",path(point,"confirm"),request);var result=sample.data();
        assertFalse(result.containsKey("resultType"));assertNotNull(result.get("playerViewState"));assertTrue(result.containsKey("checkResult"));assertTrue(result.containsKey("questUpdates"));
        assertEquals("COMPLETED",s(map(result.get("pendingCheck")),"status"));assertEquals(json(sample.response()),json(capture(null,"POST",sample.path(),request).response()));assertEquals(n(map(point.get("currentRoll")),"rawDice"),n(result,"submittedDice"));return result;
    }
    HttpExchange capture(String key,String method,String path,Object request)throws Exception{
        c.heartbeat();var response=c.exchange(method,path,c.a,request);
        assertTrue(response.keySet().containsAll(Set.of("code","msg","errorCode","data")));assertEquals(1,n(response,"code"),()->path+" "+json(response));assertNull(response.get("errorCode"));assertInstanceOf(Map.class,response.get("data"));
        var sample=new HttpExchange(method,path,request,response);if(key!=null)samples.putIfAbsent(key,sample);return sample;
    }
    Map<String,Object> pendingFromAction(HttpExchange sample){
        var data=sample.data();assertEquals("CHECK_ROLL_PENDING",s(data,"resultType"));assertNotNull(data.get("playerViewState"));assertNotNull(data.get("actionType"));assertFalse(data.containsKey("checkId"));assertFalse(data.containsKey("currentRoll"));
        var point=map(data.get("pendingCheck"));assertPendingRoot(point,"ROLLED");assertNotNull(point.get("currentRoll"));assertTrue(n(map(point.get("currentRoll")),"effectiveDice")>=1);assertTrue(n(map(point.get("currentRoll")),"effectiveDice")<=6);return point;
    }
    void assertPendingRoot(Map<String,Object> point,String state){assertTrue(n(point,"checkId")>0);assertEquals(state,s(point,"diceState"));assertFalse(point.containsKey("pendingCheck"));assertFalse(point.containsKey("playerViewState"));assertFalse(point.containsKey("resultType"));}
    Map<String,Object> body(Map<String,Object> check){return Map.of("requestId",UUID.randomUUID().toString(),"stateVersion",n(check,"stateVersion"),"authorizationRound",n(check,"authorizationRound"));}
    String path(Map<String,Object> check,String command){return "/api/v1/games/"+c.game+"/checks/"+n(check,"checkId")+"/"+command;}
    @SuppressWarnings("unchecked") static Map<String,Object> map(Object v){return (Map<String,Object>)v;}
    @SuppressWarnings("unchecked") static List<Map<String,Object>> list(Object v){return (List<Map<String,Object>>)v;}
}
