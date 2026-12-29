package com.ariaplume.es.game.engine;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.EngineServerDiceHttpTest.*;
import static org.junit.jupiter.api.Assertions.*;

// 独立隔离数据库，正常HTTP取得伙伴；骰点来自实际SecureRandom，未命中时正常结算后再试。
class Core9HongFangHttpTest {
    @ParameterizedTest @ValueSource(ints={2,6})
    void 当前改六与合法重投重启旁观确认(int wanted)throws Exception{
        var h=new EngineServerDiceHttpTest();var c=h.c;Database.source=EngineTestDatabase.create();String kind;
        try(var connection=Database.source.getConnection()){kind=connection.getMetaData().getURL().startsWith("jdbc:mysql:")?"mysql":"h2";}
        try{
            h.launch();c.a=c.register("当前改点甲");c.b=c.register("当前改点乙");c.room=n(map(c.call("POST","/api/v1/rooms",c.a,Map.of("roomName","红方真实HTTP","maxPlayers",2))),"roomId");
            c.call("POST","/api/v1/rooms/"+c.room+"/join",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/ready",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/start-character-selection",c.a,Map.of());
            c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.a,Map.of("selectedCharacterId",105));c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.b,Map.of("selectedCharacterId",109));
            long until=System.nanoTime()+Duration.ofSeconds(45).toNanos();while(c.game==0 && System.nanoTime()<until){var room=map(c.call("GET","/api/v1/rooms/"+c.room,c.a,null));if(room.get("currentGameId") instanceof Number id)c.game=id.longValue();else Thread.sleep(150);}assertTrue(c.game>0);
            for(var p:list(c.view().get("players")))c.players.put(n(p,"userId"),n(p,"playerId"));c.hero=c.players.get(c.a.user());c.live=true;c.heartbeat();c.ownTurn();
            var before=h.capture("preRollRejected","POST","/api/v1/games/"+c.game+"/public-operations/preview/open",Map.of("requestId",UUID.randomUUID().toString(),"actionType","WORK","attributeType","MAGIC"));
            var noRollBody=c.body("USE_CHARACTER_SKILL",Map.of());var denied=c.exchange("POST","/api/v1/games/"+c.game+"/actions",c.a,noRollBody);assertEquals("ACTION_NOT_AVAILABLE",s(denied,"errorCode"));h.samples.put("skillWithoutPointRejected",new HttpExchange("POST","/api/v1/games/"+c.game+"/actions",noRollBody,denied));
            // 只用既有任务和正常候选招募，不能直接写声望、伙伴或技能次数。
            long q=h.accept("OFFICIAL_QUEST_013");c.move(90000107);h.solve(q,"SOCIAL");h.claim(q);c.move(90000101);q=h.accept("OFFICIAL_QUEST_016");c.move(90000103);c.move(90000109);h.solve(q,"MAGIC");h.claim(q);h.abandon();
            c.move(90000103);h.social(2);var recruitment=h.pendingFromAction(h.prepare("DRAW_PARTNER_OFFER",Map.of()));h.confirm(recruitment);var reward=map(map(c.view().get("engineState")).get("pendingReward"));var sweetie=list(reward.get("candidates")).stream().filter(x->"SWEETIE_BELLE".equals(s(map(x.get("configuration")),"partner_code"))).findFirst().orElseThrow();c.action("RECRUIT_PARTNER_FROM_OFFER",Map.of("rewardId",n(reward,"rewardId"),"cardId",n(sweetie,"cardId"),"conditionIndex",1));c.end();c.ownTurn();c.move(90000104);
            Map<String,Object> check=null;int attempts=0;
            for(;attempts<80;attempts++){h.social(2);var preparation=h.prepare("WORK",Map.of("attributeType","MAGIC"));check=h.pendingFromAction(preparation);if(n(map(check.get("currentRoll")),"rawDice")==wanted){h.samples.put("targetPrepared",preparation);break;}h.confirm(check);c.end();c.ownTurn();}assertTrue(attempts<80,"真实随机在有界尝试内未命中目标样例");
            h.capture("beforeSkill","GET","/api/v1/games/"+c.game+"/checks/pending",null);var point=map(check.get("currentRoll"));var expiry=check.get("expiresAt");long version=n(check,"stateVersion");var request=c.body("USE_CHARACTER_SKILL",Map.of());String actions="/api/v1/games/"+c.game+"/actions";
            var skill=h.capture("skillCurrentSix","POST",actions,request);var modified=map(skill.data().get("pendingCheck"));assertEquals(wanted,n(map(modified.get("currentRoll")),"rawDice"));assertEquals(6,n(map(modified.get("currentRoll")),"effectiveDice"));assertEquals(point.get("generatedAt"),map(modified.get("currentRoll")).get("generatedAt"));assertEquals(expiry,modified.get("expiresAt"));assertEquals(version+1,n(modified,"stateVersion"));assertFalse(modified.containsKey("pendingFixedDice"));assertEquals(json(skill.response()),json(h.capture("skillReplay","POST",actions,request).response()));
            var observer=c.exchange("GET","/api/v1/games/"+c.game+"/public-operations/snapshot",c.b,null);assertEquals(1,n(observer,"code"));h.samples.put("observerSnapshot",new HttpExchange("GET","/api/v1/games/"+c.game+"/public-operations/snapshot",null,observer));assertTrue(json(observer).contains("CURRENT_ROLL" ) || json(observer).contains("CHARACTER_HONG_FANG_SET_DICE_6"));
            var eventPage=c.exchange("GET","/api/v1/games/"+c.game+"/public-operations?limit=100",c.b,null);h.samples.put("observerOperations",new HttpExchange("GET","/api/v1/games/"+c.game+"/public-operations?limit=100",null,eventPage));assertTrue(json(eventPage).contains("CURRENT_ROLL"));
            c.context.close();c.context=null;h.launch();c.leases.clear();c.lastHeartbeat=0;c.heartbeat();var restored=h.capture("restartRestored","GET","/api/v1/games/"+c.game+"/checks/pending",null).data();assertEquals(json(modified.get("currentRoll")),json(restored.get("currentRoll")));assertEquals(expiry,restored.get("expiresAt"));
            if(wanted==2){var authorized=h.capture("rerollAuthorized","POST",h.path(restored,"reroll"),h.body(restored)).data();assertEquals("WAITING_DRAW",authorized.get("diceState"));assertFalse(authorized.containsKey("currentRoll"));var disabled=c.body("USE_CHARACTER_SKILL",Map.of());var refusal=c.exchange("POST",actions,c.a,disabled);assertEquals("ACTION_NOT_AVAILABLE",s(refusal,"errorCode"));h.samples.put("usedSkillWaitingDrawRejected",new HttpExchange("POST",actions,disabled,refusal));restored=h.capture("rerollDraw","POST",h.path(authorized,"draw"),h.body(authorized)).data();assertEquals(n(map(restored.get("currentRoll")),"rawDice"),n(map(restored.get("currentRoll")),"effectiveDice"));assertFalse(map(restored.get("currentRoll")).containsValue("CHARACTER_HONG_FANG_SET_DICE_6"));}
            var confirmation=h.body(restored);var finalExchange=h.capture("finalConfirmed","POST",h.path(restored,"confirm"),confirmation);var result=finalExchange.data();assertEquals(n(restored,"checkId"),n(map(result.get("pendingCheck")),"checkId"));assertEquals(n(map(restored.get("currentRoll")),"rawDice"),n(result,"submittedDice"));assertEquals(n(map(restored.get("currentRoll")),"effectiveDice"),n(result,"effectiveDice"));assertEquals(json(finalExchange.response()),json(h.capture("finalConfirmReplay","POST",h.path(restored,"confirm"),confirmation).response()));var file=Path.of("target/core9-hongfang-http-20261210/"+kind+"-raw"+wanted+"-"+UUID.randomUUID()+".json");Files.createDirectories(file.getParent());Files.writeString(file,json(Map.of("databaseKind",kind,"naturalAttempts",attempts+1,"heartbeats",c.heartbeats,"samples",h.samples,"runtimeDirectWrites",false)),StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);System.out.println("HONG_HTTP_EVIDENCE="+file.toAbsolutePath());
        }finally{c.live=false;if(c.context!=null)c.context.close();}
    }
}
