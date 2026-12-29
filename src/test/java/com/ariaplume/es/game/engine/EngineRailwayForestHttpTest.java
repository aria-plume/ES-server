package com.ariaplume.es.game.engine;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 复用既有正式地图隔离服务器和正常认证流程；不直接写玩家资源、位置、进度或伙伴。
class EngineRailwayForestHttpTest {
    final EnginePublicMapHttpTest server=new EnginePublicMapHttpTest();
    final EnginePotionHttpTest c=server.c;
    final Map<String,Object> evidence=new LinkedHashMap<>();
    List<Map<String,Object>> cells,edges;
    @Test
    @EnabledIfEnvironmentVariable(named="ES_ENGINE_V2_MYSQL_URL",matches=".+")
    void realOldJarGameAndCachedFreeRailwayReceiptSurviveUpgrade()throws Exception{
        EnginePublicMapHttpTest.Database.source=EngineTestDatabase.create();server.mysql=true;
        try{
            launchAcceptedOldJar();registerPair();
            var offered=list(map(c.call("GET","/api/v1/games/"+c.game+"/quest-offers?playerId="+c.hero,c.a,null)).get("offers"));c.action("ACCEPT_QUEST",Map.of("questId",n(offered.get(0),"questId")));abandonReward();
            travel(tagged("TWILIGHT_CASTLE"));while(n(c.own(),"coins")<8){server.social(2);c.action("WORK",Map.of("attributeType","MAGIC"));}abandonReward();
            travel(cell("A15"));server.speed();long coins=n(c.own(),"coins");var body=c.body("MOVE_ONE_STEP",Map.of("targetCellId",cell("F4")));
            var free=map(c.call("POST",actions(),c.a,body));assertEquals(coins,n(c.own(),"coins"));assertFalse(map(free.get("movement")).containsKey("costCoins"));
            var jdbc=new org.springframework.jdbc.core.JdbcTemplate(EnginePublicMapHttpTest.Database.source);
            var preserved=new LinkedHashMap<String,Object>();for(String table:List.of("player_quest","game_copy_quest","game_copy_quest_objective","game_item_card","game_partner_card"))preserved.put(table,jdbc.queryForList("SELECT * FROM "+table+" WHERE game_id=? ORDER BY id",c.game));
            long game=c.game,hero=c.hero;server.stop();server.launch();
            assertEquals(free,map(c.call("POST",actions(),c.a,body)));assertEquals(game,c.game);assertEquals(hero,c.hero);assertEquals(coins,n(c.own(),"coins"));
            for(String table:preserved.keySet())assertEquals(json(preserved.get(table)),json(jdbc.queryForList("SELECT * FROM "+table+" WHERE game_id=? ORDER BY id",c.game)),table);
            assertEquals(2,n(map(c.view().get("engineState")),"movementRulesVersion"));assertTrue(list(c.call("GET",movable("MOVE_ONE_STEP"),c.a,null)).stream().noneMatch(x->n(x,"cellId")==cell("A15")));
            server.speed();var paid=c.action("USE_RAILWAY",Map.of("targetCellId",cell("A15")));assertEquals(coins-1,n(c.own(),"coins"));
            travel(cell("B19"));server.speed();var check=map(map(c.call("POST",actions(),c.a,c.body("MOVE_ONE_STEP",Map.of("targetCellId",cell("B20"))))).get("pendingCheck"));
            var result=c.call("POST",path(check,"roll"),c.a,Map.of("requestId",UUID.randomUUID().toString(),"stateVersion",n(check,"stateVersion"),"authorizationRound",0,"dice",3));assertEquals(cell("B20"),n(c.own(),"currentCellId"));
            var proof=new LinkedHashMap<String,Object>();proof.put("acceptedOldJarSha256","c104084cae9bda9393ff105d6f9e7d6220de142690499795cd2e45b557f8366b");proof.put("gameId",game);proof.put("playerId",hero);proof.put("historicalFreeReceipt",free);proof.put("newPaidRailway",paid);proof.put("newForestRoll",result);proof.put("preservedTables",preserved.keySet());proof.put("requests",c.calls);proof.put("heartbeats",c.heartbeats);proof.put("runtimeDirectWrites",false);
            Files.createDirectories(Path.of("target/verification-railway-forest"));Files.writeString(Path.of("target/verification-railway-forest/old-jar-upgrade-mysql.json"),json(proof),StandardCharsets.UTF_8);
        }finally{c.live=false;server.stop();}
    }
    void launchAcceptedOldJar()throws Exception{
        var jar=Path.of("target/verification-map-restore/ES-CORE_9-public-map-20261031.jar");assertEquals("c104084cae9bda9393ff105d6f9e7d6220de142690499795cd2e45b557f8366b",HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(jar))));
        String url;try(var db=EnginePublicMapHttpTest.Database.source.getConnection()){url=db.getMetaData().getURL();}assertTrue(url.startsWith("jdbc:mysql://127.0.0.1:33317/es_engine_isolated_"));
        var folder=Path.of("target/verification-railway-forest");Files.createDirectories(folder);var log=folder.resolve("accepted-old-process.log");
        server.child=new ProcessBuilder(Path.of(System.getProperty("java.home"),"bin","java.exe").toString(),"-Dfile.encoding=UTF-8","-Djava.net.preferIPv4Stack=true","-Djdk.net.unixdomain.tmpdir=D:/ES/target","-jar",jar.toAbsolutePath().toString(),"--server.address=127.0.0.1","--server.port=0","--spring.sql.init.mode=never","--spring.datasource.url="+url,"--spring.datasource.username=root","--spring.datasource.password=","--spring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver","--es.engine.map-id=1","--es.engine.batch=CORE_9_PUBLIC_SHOP","--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200","--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000").redirectErrorStream(true).redirectOutput(log.toFile()).start();
        long until=System.nanoTime()+Duration.ofSeconds(90).toNanos();boolean ready=false;while(!ready && System.nanoTime()<until){if(Files.exists(log))for(String line:Files.readAllLines(log,StandardCharsets.UTF_8)){var match=java.util.regex.Pattern.compile("Tomcat started on port (\\d+)").matcher(line);if(match.find()){c.base="http://127.0.0.1:"+match.group(1);ready=true;}}if(!server.child.isAlive())throw new IllegalStateException("旧验收JAR隔离进程退出，见"+log);if(!ready)Thread.sleep(100);}assertTrue(ready);
    }
    void registerPair()throws Exception{
        c.a=c.register("升级主测");c.b=c.register("升级协测");c.room=n(map(c.call("POST","/api/v1/rooms",c.a,Map.of("roomName","同局升级HTTP","maxPlayers",2))),"roomId");
        for(String action:List.of("join","ready"))c.call("POST","/api/v1/rooms/"+c.room+"/"+action,c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/start-character-selection",c.a,Map.of());
        c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.a,Map.of("selectedCharacterId",105));c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.b,Map.of("selectedCharacterId",109));
        long until=System.nanoTime()+Duration.ofSeconds(45).toNanos();while(c.game==0 && System.nanoTime()<until){var r=map(c.call("GET","/api/v1/rooms/"+c.room,c.a,null));if(r.get("currentGameId") instanceof Number id)c.game=id.longValue();else Thread.sleep(150);}assertTrue(c.game>0);
        for(var p:list(c.view().get("players")))c.players.put(n(p,"userId"),n(p,"playerId"));c.hero=c.players.get(c.a.user());c.live=true;c.heartbeat();c.ownTurn();var m=map(c.call("GET","/api/v1/games/"+c.game+"/map",c.a,null));cells=list(m.get("cells"));edges=list(m.get("edges"));
    }
    @Test void earnRecruitActivateForestRerollRestartAndThreePaidStationsThroughHttp()throws Exception{
        EnginePublicMapHttpTest.Database.source=EngineTestDatabase.create();
        try(var db=EnginePublicMapHttpTest.Database.source.getConnection()){server.mysql=db.getMetaData().getURL().startsWith("jdbc:mysql:");}
        try{
            server.launch();c.a=c.register("森林主测");c.b=c.register("森林协测");
            c.room=n(map(c.call("POST","/api/v1/rooms",c.a,Map.of("roomName","铁路森林HTTP","maxPlayers",2))),"roomId");
            for(String action:List.of("join","ready"))c.call("POST","/api/v1/rooms/"+c.room+"/"+action,c.b,Map.of());
            c.call("POST","/api/v1/rooms/"+c.room+"/start-character-selection",c.a,Map.of());
            c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.a,Map.of("selectedCharacterId",105));
            c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.b,Map.of("selectedCharacterId",109));
            long until=System.nanoTime()+Duration.ofSeconds(45).toNanos();
            while(c.game==0 && System.nanoTime()<until){var room=map(c.call("GET","/api/v1/rooms/"+c.room,c.a,null));if(room.get("currentGameId") instanceof Number id)c.game=id.longValue();else Thread.sleep(150);}assertTrue(c.game>0);
            for(var p:list(c.view().get("players")))c.players.put(n(p,"userId"),n(p,"playerId"));c.hero=c.players.get(c.a.user());c.live=true;c.heartbeat();c.ownTurn();
            var map=map(c.call("GET","/api/v1/games/"+c.game+"/map",c.a,null));cells=list(map.get("cells"));edges=list(map.get("edges"));assertEquals(138,cells.size());assertEquals(385,edges.size());assertEquals(2,n(map(c.view().get("engineState")),"movementRulesVersion"));
            accept("OFFICIAL_QUEST_014");for(int i=0;i<3;i++){c.end();c.ownTurn();}claim("OFFICIAL_QUEST_014");assertEquals(2,n(c.own(),"prestige"));accept("OFFICIAL_QUEST_052");
            travel(tagged("TWILIGHT_CASTLE"));while(n(c.own(),"coins")<8){server.social(2);c.action("WORK",Map.of("attributeType","MAGIC"));}
            travel(tagged("WEATHER_FACTORY"));for(int i=0;n(c.own(),"coins")<18 && i<12;i++){server.social(2);c.action("WORK",Map.of("attributeType","STRENGTH"));}assertTrue(n(c.own(),"coins")>=18);
            travel(tagged("CRYSTAL_MARKET"));long discard=0;
            for(int price:List.of(2,2,1)){server.social(1);if(discard!=0 && price==1)c.action("DISCARD_ITEM",Map.of("playerItemId",discard));var shop=map(c.call("GET","/api/v1/games/"+c.game+"/shop/current?playerId="+c.hero,c.a,null));var item=list(shop.get("items")).stream().filter(x->n(x,"buyPrice")==price).findFirst().orElseThrow();var bought=c.action("SHOP_BUY_ITEM",Map.of("shelfSlotId",n(item,"shelfSlotId")));if(discard==0)discard=n(map(map(bought.get("shopBuy")).get("boughtItem")),"playerItemId");}
            claim("OFFICIAL_QUEST_052");assertEquals(5,n(c.own(),"prestige"));abandonReward();
            travel(tagged("FRIENDSHIP_SCHOOL"));server.social(2);c.action("DRAW_PARTNER_OFFER",Map.of());
            var head=map(map(c.view().get("engineState")).get("pendingReward"));var sweetie=list(head.get("candidates")).stream().filter(x->"SWEETIE_BELLE".equals(s(map(x.get("configuration")),"partner_code"))).findFirst().orElseThrow();
            c.action("RECRUIT_PARTNER_FROM_OFFER",Map.of("rewardId",n(head,"rewardId"),"cardId",n(sweetie,"cardId"),"conditionIndex",1));c.end();c.ownTurn();
            travel(cell("B19"));server.social(2);long from=n(c.own(),"currentCellId");if(from!=cell("B19"))travel(cell("B19"));
            var targets=list(c.call("GET",movable("MOVE_ONE_STEP"),c.a,null));assertTrue(targets.stream().anyMatch(x->n(x,"cellId")==cell("B20") && Boolean.TRUE.equals(x.get("requiresRoll"))));evidence.put("forestTargets",targets);
            long points=n(c.own(),"currentSpeedPoints");var prepareBody=c.body("MOVE_ONE_STEP",Map.of("targetCellId",cell("B20")));var prepared=map(c.call("POST",actions(),c.a,prepareBody));var check=map(prepared.get("pendingCheck"));
            assertEquals("FOREST_MOVE",s(check,"businessType"));assertNull(prepared.get("movement"));assertEquals(cell("B19"),n(c.own(),"currentCellId"));assertEquals(points-1,n(c.own(),"currentSpeedPoints"));assertEquals(json(prepared),json(c.call("POST",actions(),c.a,prepareBody)));evidence.put("forestPreparation",prepared);
            var freeBody=authorization(check);var free=map(c.call("POST",path(check,"reroll"),c.a,freeBody));assertEquals(json(free),json(c.call("POST",path(check,"reroll"),c.a,freeBody)));assertEquals(1,n(free,"authorizationRound"));
            long social=n(c.own(),"currentSocialPoints");var paid=map(c.call("POST",path(free,"reroll"),c.a,authorization(free)));assertEquals(social-1,n(c.own(),"currentSocialPoints"));assertEquals(2,n(paid,"authorizationRound"));evidence.put("freeAuthorization",free);evidence.put("paidAuthorization",paid);
            server.stop();server.launch();var restored=map(c.call("GET","/api/v1/games/"+c.game+"/checks/pending",c.a,null));assertEquals(paid.get("checkId"),restored.get("checkId"));assertEquals(paid.get("preparation"),restored.get("preparation"));assertEquals(paid.get("expiresAt"),restored.get("expiresAt"));assertEquals(2,n(restored,"authorizationRound"));evidence.put("restoredPending",restored);
            var rollBody=Map.of("requestId",UUID.randomUUID().toString(),"stateVersion",n(restored,"stateVersion"),"authorizationRound",2,"dice",3);var rolled=map(c.call("POST",path(restored,"roll"),c.a,rollBody));assertNull(rolled.get("checkResult"));assertEquals(cell("B20"),n(map(rolled.get("movement")),"actualTargetCellId"));assertEquals(points-1,n(c.own(),"currentSpeedPoints"));assertEquals(json(rolled),json(c.call("POST",path(restored,"roll"),c.a,rollBody)));evidence.put("forestFinal",rolled);
            // 红方只能修改已经出点的当前轮；确认不再接收客户端骰点。
            if(n(c.own(),"currentSpeedPoints")<1){c.end();c.ownTurn();}
            c.call("POST",actions(),c.a,c.body("MOVE_ONE_STEP",Map.of("targetCellId",cell("B21"),"diceProtocol","SERVER_DICE_V1")));c.call("POST",actions(),c.a,c.body("USE_CHARACTER_SKILL",Map.of()));var fixed=map(c.call("GET","/api/v1/games/"+c.game+"/checks/pending",c.a,null));assertEquals(6,n(map(fixed.get("currentRoll")),"effectiveDice"));var fixedResult=map(c.call("POST",path(fixed,"confirm"),c.a,Map.of("requestId",UUID.randomUUID().toString(),"stateVersion",n(fixed,"stateVersion"),"authorizationRound",0)));assertEquals(6,n(fixedResult,"effectiveDice"));assertEquals(cell("B30"),n(map(fixedResult.get("movement")),"actualTargetCellId"));evidence.put("fixedSixRightDeviation",fixedResult);
            travel(cell("B24"));server.speed();var stay=map(map(c.call("POST",actions(),c.a,c.body("MOVE_ONE_STEP",Map.of("targetCellId",cell("B25"))))).get("pendingCheck"));
            var stayed=map(c.call("POST",path(stay,"roll"),c.a,Map.of("requestId",UUID.randomUUID().toString(),"stateVersion",n(stay,"stateVersion"),"authorizationRound",0,"dice",6)));
            assertEquals("STAYED",s(map(stayed.get("movement")),"movementOutcome"));assertEquals("ROAD_CLOSED",s(map(stayed.get("movement")),"stayReason"));assertEquals(cell("B24"),n(c.own(),"currentCellId"));evidence.put("forestStayed",stayed);
            travel(cell("A15"));assertTrue(list(c.call("GET",movable("USE_RAILWAY"),c.a,null)).stream().anyMatch(x->n(x,"cellId")==cell("F4")));assertTrue(list(c.call("GET",movable("MOVE_ONE_STEP"),c.a,null)).stream().noneMatch(x->n(x,"cellId")==cell("F4")));
            long coins=n(c.own(),"coins");var train=new ArrayList<Object>();for(String next:List.of("F4","E8","D1")){server.speed();var result=c.action("USE_RAILWAY",Map.of("targetCellId",cell(next)));assertEquals(1,n(map(result.get("movement")),"costCoins"));train.add(result);}assertEquals(coins-3,n(c.own(),"coins"));evidence.put("threeStations",train);
            evidence.put("httpRequests",c.calls);evidence.put("heartbeats",c.heartbeats);evidence.put("databaseKind",server.mysql?"MYSQL_INNODB":"H2");evidence.put("independentJvmStarts",server.starts);evidence.put("postInitializationDirectWrites",false);
            var out=Path.of("target/verification-railway-forest");Files.createDirectories(out);Files.writeString(out.resolve("http-"+(server.mysql?"mysql":"h2")+".json"),json(evidence),StandardCharsets.UTF_8);
        }finally{c.live=false;server.stop();}
    }
    void accept(String code)throws Exception{server.social(1);var q=list(map(c.call("GET","/api/v1/games/"+c.game+"/quest-offers?playerId="+c.hero,c.a,null)).get("offers")).stream().filter(x->code.equals(s(x,"questCode"))).findFirst().orElseThrow();c.action("ACCEPT_QUEST",Map.of("questId",n(q,"questId")));}
    void claim(String code)throws Exception{var q=list(map(c.call("GET","/api/v1/games/"+c.game+"/quests?playerId="+c.hero,c.a,null)).get("quests")).stream().filter(x->code.equals(s(x,"questCode"))).findFirst().orElseThrow();assertEquals("READY_TO_SUBMIT",s(q,"status"));c.action("SUBMIT_QUEST",Map.of("playerQuestId",n(q,"playerQuestId")));}
    void abandonReward()throws Exception{var head=map(c.view().get("engineState")).get("pendingReward");if(head instanceof Map<?,?> r)c.action("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(map(r),"rewardId"),"abandon",true));}
    long cell(String code){return n(cells.stream().filter(x->code.equals(s(x,"cellCode"))).findFirst().orElseThrow(),"cellId");}
    long tagged(String tag){return n(cells.stream().filter(x->((Collection<?>)x.get("interactionTags")).contains(tag)).findFirst().orElseThrow(),"cellId");}
    String actions(){return "/api/v1/games/"+c.game+"/actions";}
    String movable(String type){return "/api/v1/games/"+c.game+"/players/"+c.hero+"/movable-cells?actionType="+type;}
    String path(Map<String,Object> check,String action){return "/api/v1/games/"+c.game+"/checks/"+n(check,"checkId")+"/"+action;}
    Map<String,Object> authorization(Map<String,Object> check){return Map.of("requestId",UUID.randomUUID().toString(),"stateVersion",n(check,"stateVersion"),"authorizationRound",n(check,"authorizationRound"));}
    void travel(long target)throws Exception{
        c.ownTurn();long from=n(c.own(),"currentCellId");var queue=new ArrayDeque<Long>();var before=new HashMap<Long,Long>();queue.add(from);before.put(from,from);
        while(!queue.isEmpty() && !before.containsKey(target)){long current=queue.remove();for(var e:edges)if(Boolean.TRUE.equals(e.get("passable")) && (n(e,"fromCellId")==current || n(e,"toCellId")==current)){long next=n(e,"fromCellId")==current?n(e,"toCellId"):n(e,"fromCellId");if(before.putIfAbsent(next,current)==null)queue.add(next);}}
        assertTrue(before.containsKey(target));var path=new ArrayList<Long>();for(long at=target;at!=from;at=before.get(at))path.add(at);Collections.reverse(path);
        for(long next:path){server.speed();long current=n(c.own(),"currentCellId");var edge=edges.stream().filter(e->n(e,"fromCellId")==current && n(e,"toCellId")==next || n(e,"toCellId")==current && n(e,"fromCellId")==next).findFirst().orElseThrow();var result=c.action("STATION_ROUTE".equals(s(edge,"edgeType"))?"USE_RAILWAY":"MOVE_ONE_STEP",Map.of("targetCellId",next));
            if("MOVE_ONE_STEP".equals(s(result,"actionType")) && result.get("movement") instanceof Map<?,?>){evidence.putIfAbsent("ordinaryMove",result);if(((Collection<?>)cells.stream().filter(x->n(x,"cellId")==next).findFirst().orElseThrow().get("interactionTags")).contains("MAZE"))evidence.putIfAbsent("outsideEnteringForest",result);}
            assertEquals(next,n(c.own(),"currentCellId"));}
    }
    @SuppressWarnings("unchecked") static Map<String,Object> map(Object value){return (Map<String,Object>)value;}
    @SuppressWarnings("unchecked") static List<Map<String,Object>> list(Object value){return (List<Map<String,Object>>)value;}
}
