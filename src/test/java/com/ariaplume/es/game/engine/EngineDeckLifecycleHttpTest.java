package com.ariaplume.es.game.engine;

import com.ariaplume.es.EsApplication;
import com.ariaplume.es.game.engine.resource.EngineDecks;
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
import static org.junit.jupiter.api.Assertions.*;

// 仅初始化固定正式任务及伙伴牌序；注册后的移动、费用、循环接取、领取及放弃全部使用认证HTTP。
class EngineDeckLifecycleHttpTest {
    @TestConfiguration static class Database {
        static DataSource source;
        @Bean @Primary DataSource lifecycleHttpDataSource(){return EngineTestDatabase.requireIsolated(source);}
        @Bean @Primary EngineDecks lifecycleHttpDecks(EngineStore store,EngineFacts facts){return new EngineDecks(store,facts){@Override public void initialize(long game){super.initialize(game);EngineTestDatabase.orderQuestCodes(store,this,game,List.of("OFFICIAL_QUEST_013","OFFICIAL_QUEST_038","OFFICIAL_QUEST_006"));EngineTestDatabase.orderPartners(store,game,"LYRA");}};}
    }
    final EnginePotionHttpTest c=new EnginePotionHttpTest();final EngineActiveDiceHttpTest process=new EngineActiveDiceHttpTest();
    final Map<String,Object> evidence=new LinkedHashMap<>();List<Map<String,Object>> cells,edges;boolean mysql;int restarts,refreshes;
    @Test void normalPlayRepeatsQuestReturnsCandidatesShowsShortDrawAndRestoresAfterRestart()throws Exception{
        Database.source=EngineTestDatabase.create();try(var connection=Database.source.getConnection()){mysql=connection.getMetaData().getURL().startsWith("jdbc:mysql:");}
        try{
            launch(false);c.a=c.register("循环牌堆主测");c.b=c.register("循环牌堆协测");c.room=n(map(c.call("POST","/api/v1/rooms",c.a,Map.of("roomName","四类牌堆HTTP验收","maxPlayers",2))),"roomId");c.call("POST","/api/v1/rooms/"+c.room+"/join",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/ready",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/start-character-selection",c.a,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.a,Map.of("selectedCharacterId",105));c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.b,Map.of("selectedCharacterId",109));
            long until=System.nanoTime()+Duration.ofSeconds(45).toNanos();while(c.game==0 && System.nanoTime()<until){var room=map(c.call("GET","/api/v1/rooms/"+c.room,c.a,null));if(room.get("currentGameId") instanceof Number id)c.game=id.longValue();else Thread.sleep(150);}assertTrue(c.game>0);
            for(var player:list(c.view().get("players")))c.players.put(n(player,"userId"),n(player,"playerId"));c.hero=c.players.get(c.a.user());c.live=true;c.heartbeat();c.ownTurn();
            var map=map(c.call("GET","/api/v1/games/"+c.game+"/map",c.a,null));cells=list(map.get("cells"));edges=list(map.get("edges"));assertEquals(EngineAdmission.CORE_9,s(map(c.view().get("engineState")),"batchId"));
            long q13=offer("OFFICIAL_QUEST_013"),q38=offer("OFFICIAL_QUEST_038");act("ACCEPT_QUEST",Map.of("questId",q13));travel(cell("SUGARCUBE_CORNER"));social(2);act("QUEST_SOCIAL_CHECK",Map.of("questId",q13,"attributeType","SOCIAL"));act("SUBMIT_QUEST",Map.of("playerQuestId",n(quest(q13,false),"playerQuestId")));assertEquals(2,n(c.own(),"prestige"));
            travel(cell("CITY_HALL"));social(1);act("ACCEPT_QUEST",Map.of("questId",q38));long original=n(quest(q38,false),"playerQuestId");travel(cell("SUGARCUBE_CORNER"));for(int i=0;i<3;i++)check38(q38,original);act("SUBMIT_QUEST",Map.of("playerQuestId",original));assertEquals(3,n(quest(q38,true),"progress"));evidence.put("firstCompletion",quest(q38,true));assertEquals(6,n(c.own(),"coins"));
            travel(cell("CITY_HALL"));for(int bounded=0;!isOffered(q38) && bounded<40;bounded++){social(1);evidence.put("lastRefresh",act("REFRESH_QUEST_OFFERS",Map.of()));refreshes++;}assertTrue(isOffered(q38),"真实弃牌循环后应能再次出现038");social(1);evidence.put("reaccepted",act("ACCEPT_QUEST",Map.of("questId",q38)));long fresh=n(quest(q38,false),"playerQuestId");assertNotEquals(original,fresh);assertEquals(0,n(quest(q38,false),"progress"));
            travel(cell("SUGARCUBE_CORNER"));check38(q38,fresh);assertEquals(1,n(quest(q38,false),"progress"));var progress=quest(q38,false);restart();assertEquals(json(progress),json(quest(q38,false)));evidence.put("newInstanceRestored",quest(q38,false));check38(q38,fresh);evidence.put("secondAchievementAction",check38(q38,fresh));evidence.put("secondCompletionAction",act("SUBMIT_QUEST",Map.of("playerQuestId",fresh)));
            var completed=list(map(c.call("GET","/api/v1/games/"+c.game+"/quests?playerId="+c.hero,c.a,null)).get("completedQuests")).stream().filter(q->n(q,"questId")==q38).toList();assertEquals(2,completed.size());assertEquals(Set.of(original,fresh),new HashSet<>(completed.stream().map(q->n(q,"playerQuestId")).toList()));evidence.put("separateCompletedInstances",completed);assertEquals(9,n(c.own(),"coins"));assertEquals(4,n(c.own(),"prestige"));
            travel(cell("PARTNER_SUMMON"));social(2);act("DRAW_PARTNER_OFFER",Map.of());evidence.put("firstRecruit",recruit("LYRA","DEFAULT_PRESTIGE"));
            c.end();c.ownTurn();social(2);var allRemaining=act("DRAW_PARTNER_OFFER",Map.of());var allDraw=list(allRemaining.get("deckDraws")).get(0);assertEquals(5,n(allDraw,"requestedCount"));assertEquals(5,n(allDraw,"actualCount"));
            evidence.put("secondRecruit",recruit("BIG_MAC","COINS_SPEND"));social(2);var shortage=act("DRAW_PARTNER_OFFER",Map.of());var draw=list(shortage.get("deckDraws")).get(0);assertEquals(5,n(draw,"requestedCount"));assertEquals(4,n(draw,"actualCount"));assertEquals("DECK_INSUFFICIENT",s(draw,"shortageCode"));evidence.put("shortDraw",shortage);
            var pending=head();assertEquals(4,list(pending.get("candidates")).size());var other=map(map(c.call("GET","/api/v1/games/"+c.game+"/player-view",c.b,null)).get("engineState"));assertFalse(json(other.get("pendingReward")).contains("partnerId"));assertNull(map(other.get("pendingReward")).get("drawResult"));restart();assertEquals(json(pending),json(head()));evidence.put("pendingCandidatesRestored",head());
            var body=c.body("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head(),"rewardId"),"abandon",true));var path="/api/v1/games/"+c.game+"/actions";var returned=map(c.call("POST",path,c.a,body));assertEquals(json(returned),json(c.call("POST",path,c.a,body)));assertNull(map(c.view().get("engineState")).get("pendingReward"));evidence.put("abandonedCandidates",returned);Thread.sleep(5100);c.heartbeat();
            evidence.put("databaseKind",mysql?"MYSQL_INNODB":"H2");evidence.put("requests",c.calls);evidence.put("heartbeatRequests",c.heartbeats);evidence.put("applicationRestarts",restarts);evidence.put("independentRestartJvms",process.processStarts);evidence.put("questRefreshActions",refreshes);evidence.put("postInitializationDirectWrites",false);var dir=Path.of("target/verification-core9-decks");Files.createDirectories(dir);Files.writeString(dir.resolve("http-"+(mysql?"mysql":"h2")+".json"),json(evidence),StandardCharsets.UTF_8);System.out.println("正式牌堆真实HTTP："+(mysql?"MYSQL_INNODB":"H2")+" 请求="+c.calls+" 心跳="+c.heartbeats+" 重启="+restarts+" 任务刷新="+refreshes);
        }finally{c.live=false;stop();}
    }
    Map<String,Object> act(String action,Map<String,Object> payload)throws Exception{var response=map(c.call("POST","/api/v1/games/"+c.game+"/actions",c.a,c.body(action,payload)));if(response.get("pendingCheck") instanceof Map<?,?>){var check=map(response.get("pendingCheck"));response=map(c.call("POST","/api/v1/games/"+c.game+"/checks/"+n(check,"checkId")+"/roll",c.a,Map.of("requestId",UUID.randomUUID().toString(),"stateVersion",n(check,"stateVersion"),"authorizationRound",n(check,"authorizationRound"),"dice",6)));}return response;}
    Map<String,Object> check38(long quest,long instance)throws Exception{social(1);return act("QUEST_SOCIAL_CHECK",Map.of("questId",quest,"playerQuestId",instance,"attributeType","STRENGTH"));}
    void social(int cost)throws Exception{c.ownTurn();if(n(c.own(),"currentSocialPoints")<cost){c.end();c.ownTurn();}assertTrue(n(c.own(),"currentSocialPoints")>=cost);}
    Map<String,Object> head()throws Exception{return map(map(c.view().get("engineState")).get("pendingReward"));}
    Map<String,Object> recruit(String code,String method)throws Exception{var reward=head();var card=list(reward.get("candidates")).stream().filter(p->code.equals(s(map(p.get("configuration")),"partner_code"))).findFirst().orElseThrow();var option=list(card.get("recruitConditions")).stream().filter(o->method.equals(s(o,"condition_type"))).findFirst().orElseThrow();assertEquals(true,option.get("canExecute"));return act("RECRUIT_PARTNER_FROM_OFFER",Map.of("rewardId",n(reward,"rewardId"),"cardId",n(card,"cardId"),"conditionIndex",n(option,"conditionIndex")));}
    long offer(String code)throws Exception{return n(offers().stream().filter(o->code.equals(s(o,"questCode"))).findFirst().orElseThrow(),"questId");}
    boolean isOffered(long quest)throws Exception{return offers().stream().anyMatch(o->n(o,"questId")==quest);}
    List<Map<String,Object>> offers()throws Exception{return list(map(c.call("GET","/api/v1/games/"+c.game+"/quest-offers?playerId="+c.hero,c.a,null)).get("offers"));}
    Map<String,Object> quest(long quest,boolean completed)throws Exception{return list(map(c.call("GET","/api/v1/games/"+c.game+"/quests?playerId="+c.hero,c.a,null)).get(completed?"completedQuests":"quests")).stream().filter(q->n(q,"questId")==quest).findFirst().orElseThrow();}
    long cell(String tag){return n(cells.stream().filter(p->((Collection<?>)p.get("interactionTags")).contains(tag)).findFirst().orElseThrow(),"cellId");}
    void travel(long target)throws Exception{c.ownTurn();long from=n(c.own(),"currentCellId");var previous=new HashMap<Long,Long>();var queue=new ArrayDeque<Long>();queue.add(from);previous.put(from,from);while(!queue.isEmpty() && !previous.containsKey(target)){long at=queue.remove();for(var edge:edges)if("NORMAL".equals(s(edge,"edgeType")) && (n(edge,"fromCellId")==at || n(edge,"toCellId")==at)){long to=n(edge,"fromCellId")==at?n(edge,"toCellId"):n(edge,"fromCellId");if(previous.putIfAbsent(to,at)==null)queue.add(to);}}assertTrue(previous.containsKey(target));var path=new ArrayList<Long>();for(long at=target;at!=from;at=previous.get(at))path.add(at);Collections.reverse(path);for(long step:path)c.move(step);}
    void launch(boolean restoring)throws Exception{if(mysql && restoring){process.mysql=true;EngineActiveDiceHttpTest.Database.source=Database.source;process.launch();c.base=process.c.base;}else{c.context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.address=127.0.0.1","--server.port=0","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.engine.batch="+EngineAdmission.CORE_9,"--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200","--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000");c.base="http://127.0.0.1:"+((WebServerApplicationContext)c.context).getWebServer().getPort();}c.leases.clear();c.lastHeartbeat=0;}
    void restart()throws Exception{stop();restarts++;launch(true);}
    void stop()throws Exception{if(c.context!=null){c.context.close();c.context=null;}process.stop();}
    @SuppressWarnings("unchecked") static Map<String,Object> map(Object value){return (Map<String,Object>)value;}
    @SuppressWarnings("unchecked") static List<Map<String,Object>> list(Object value){return (List<Map<String,Object>>)value;}
}
