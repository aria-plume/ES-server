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

// 初始化只固定真实牌序；开始注册后不直接写位置、金币、个人回合或任务进度。
class Core9CardErrataHttpTest {
    @TestConfiguration static class Database {
        static DataSource source;
        @Bean @Primary DataSource errataHttpSource(){return source;}
        @Bean @Primary EngineDecks errataDecks(EngineStore store,EngineFacts facts){return new EngineDecks(store,facts){
            @Override public void initialize(long game){super.initialize(game);EngineTestDatabase.shopFixture(store,game,List.of(1017L,1017L,1018L));EngineTestDatabase.orderQuestCodes(store,this,game,List.of("OFFICIAL_QUEST_021","OFFICIAL_QUEST_022","OFFICIAL_QUEST_018"));}
        };}
    }
    final EnginePotionHttpTest c=new EnginePotionHttpTest();
    final Map<String,Object> samples=new LinkedHashMap<>();
    Map<String,Long> cells=new HashMap<>();List<Map<String,Object>> edges;
    @Test void 正常注册选角移动购买药剂及满社交资格费用投骰提交闭环()throws Exception{
        Database.source=EngineTestDatabase.create();String kind;try(var db=Database.source.getConnection()){kind=db.getMetaData().getURL().startsWith("jdbc:mysql:")?"mysql":"h2";}
        try{
            c.context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.address=127.0.0.1","--server.port=0","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.engine.map-id=1","--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200","--es.engine.initial-delay-ms=3600000","--es.game.pending-check.initial-delay-ms=3600000");
            c.base="http://127.0.0.1:"+((WebServerApplicationContext)c.context).getWebServer().getPort();
            c.a=c.register("勘误主测");c.b=c.register("勘误协测");c.room=n(map(c.call("POST","/api/v1/rooms",c.a,Map.of("roomName","勘误隔离HTTP","maxPlayers",2))),"roomId");
            c.call("POST","/api/v1/rooms/"+c.room+"/join",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/ready",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/start-character-selection",c.a,Map.of());
            c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.a,Map.of("selectedCharacterId",110));c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.b,Map.of("selectedCharacterId",105));
            long until=System.nanoTime()+Duration.ofSeconds(45).toNanos();while(c.game==0 && System.nanoTime()<until){var room=map(c.call("GET","/api/v1/rooms/"+c.room,c.a,null));if(room.get("currentGameId") instanceof Number id)c.game=id.longValue();else Thread.sleep(150);}assertTrue(c.game>0);
            for(var p:list(c.view().get("players")))c.players.put(n(p,"userId"),n(p,"playerId"));c.hero=c.players.get(c.a.user());c.live=true;c.heartbeat();c.ownTurn();
            // 路线只从本局公开地图读取；每一步仍调用真实移动接口。
            var mapResponse=sample("map","GET","/api/v1/games/"+c.game+"/map",null);var publicMap=map(mapResponse.get("data"));
            for(var cell:list(publicMap.get("cells")))cells.put(s(cell,"cellCode"),n(cell,"cellId"));edges=list(publicMap.get("edges"));
            assertEquals(7,list(publicMap.get("cells")).stream().filter(cell->Objects.toString(cell.get("interactionTags"),"").contains("PONYVILLE_BUILDING")).count());
            go("A4");for(int i=0;n(c.own(),"coins")<2 && i<20;i++){c.ownTurn();if(n(c.own(),"currentSocialPoints")<1){c.end();continue;}prepareConfirm("WORK",Map.of("attributeType","STRENGTH"),"earn"+i);}
            assertTrue(n(c.own(),"coins")>=2);go("A9");long potion=c.buyPotion();
            var shop=sample("shop","GET","/api/v1/games/"+c.game+"/shop/current?playerId="+c.hero,null);assertTrue(list(map(shop.get("data")).get("items")).stream().anyMatch(i->n(i,"itemId")==1018 && "马蹄铁".equals(s(i,"itemName"))));
            go("A10");c.end();c.ownTurn();long q21=accept("OFFICIAL_QUEST_021"),q22=accept("OFFICIAL_QUEST_022");
            var board=sample("offers018","GET","/api/v1/games/"+c.game+"/quest-offers?playerId="+c.hero,null);var eighteen=list(map(board.get("data")).get("offers")).stream().filter(q->"OFFICIAL_QUEST_018".equals(s(q,"questCode"))).findFirst().orElseThrow();assertEquals("共度难关",s(eighteen,"questName"));assertEquals("韵律之树（B22）",s(eighteen,"locationText"));
            go("A7");var denied=preview("sameTurnRejected",q21,"MIND");assertEquals("RESOURCE_NOT_ENOUGH",s(denied,"unavailableReasonCode"));assertEquals(false,denied.get("canStart"));
            c.end();c.ownTurn();long original=n(c.own(),"currentSocialPoints");assertEquals(4,original);sample("usePotion","POST","/api/v1/games/"+c.game+"/actions",c.body("USE_ITEM",Map.of("playerItemId",potion)));
            assertEquals(5,n(map(c.own().get("effectiveAttributes")),"social"));assertEquals(original,n(c.own(),"currentSocialPoints"));
            var positive=preview("potionAllowed",q21,"MIND");assertEquals(true,positive.get("canStart"));assertEquals(original,n(positive,"socialCost"));
            var first=prepareConfirm("QUEST_FULL_SOCIAL_CHECK",Map.of("questId",q21,"attributeType","MIND"),"quest21First");assertEquals(0,n(c.own(),"currentSocialPoints"));
            finishQuest(q21,"MIND",first,"quest21");go("A2");c.end();c.ownTurn();
            var unselected=preview("attributeRequired",q22,null);assertEquals("ATTRIBUTE_REQUIRED",s(unselected,"unavailableReasonCode"));assertTrue(unselected.containsKey("attributeType"));assertNull(unselected.get("attributeType"));
            var second=prepareConfirm("QUEST_FULL_SOCIAL_CHECK",Map.of("questId",q22,"attributeType","MIND"),"quest22First");finishQuest(q22,"MIND",second,"quest22");
            var completed=sample("completed","GET","/api/v1/games/"+c.game+"/quests?playerId="+c.hero,null);assertEquals(2,list(map(completed.get("data")).get("completedQuests")).size());
            var dir=Path.of("target/core9-card-errata-http");Files.createDirectories(dir);Files.writeString(dir.resolve("http-"+kind+".json"),json(Map.of("verification","ISOLATED_REAL_HTTP","databaseKind",kind,"samples",samples,"heartbeats",c.heartbeats,"directRuntimeWrites",false)),StandardCharsets.UTF_8);
        }finally{c.live=false;if(c.context!=null)c.context.close();}
    }
    Map<String,Object> sample(String key,String method,String path,Object body)throws Exception{c.heartbeat();var r=c.exchange(method,path,c.a,body);assertEquals(1,n(r,"code"),()->path+json(r));samples.put(key,Map.of("method",method,"path",path,"requestBody",body==null?Map.of():body,"response",r));return r;}
    Map<String,Object> preview(String name,long q,String attribute)throws Exception{return map(sample(name,"GET","/api/v1/games/"+c.game+"/checks/preview?actionType=QUEST_FULL_SOCIAL_CHECK&questId="+q+(attribute==null?"":"&attributeType="+attribute),null).get("data"));}
    long accept(String code)throws Exception{var offers=list(map(c.call("GET","/api/v1/games/"+c.game+"/quest-offers?playerId="+c.hero,c.a,null)).get("offers"));long q=n(offers.stream().filter(o->code.equals(s(o,"questCode"))).findFirst().orElseThrow(),"questId");c.action("ACCEPT_QUEST",Map.of("questId",q));return q;}
    Map<String,Object> prepareConfirm(String action,Map<String,Object> payload,String name)throws Exception{
        var p=new LinkedHashMap<>(payload);p.put("diceProtocol","SERVER_DICE_V1");var body=c.body(action,p);var original=sample(name+"Prepared","POST","/api/v1/games/"+c.game+"/actions",body);
        assertEquals(json(original),json(c.exchange("POST","/api/v1/games/"+c.game+"/actions",c.a,body)));var check=map(map(original.get("data")).get("pendingCheck"));
        var confirm=Map.of("requestId",UUID.randomUUID().toString(),"stateVersion",n(check,"stateVersion"),"authorizationRound",n(check,"authorizationRound"));String path="/api/v1/games/"+c.game+"/checks/"+n(check,"checkId")+"/confirm";var r=sample(name+"Confirmed","POST",path,confirm);assertEquals(json(r),json(c.exchange("POST",path,c.a,confirm)));return map(r.get("data"));
    }
    void finishQuest(long q,String attribute,Map<String,Object> first,String name)throws Exception{
        var result=first;for(int i=0;!Boolean.TRUE.equals(map(result.get("checkResult")).get("success")) && i<30;i++){c.end();c.ownTurn();result=prepareConfirm("QUEST_FULL_SOCIAL_CHECK",Map.of("questId",q,"attributeType",attribute),name+"Retry"+i);}
        assertEquals(true,map(result.get("checkResult")).get("success"));var own=list(map(c.call("GET","/api/v1/games/"+c.game+"/quests?playerId="+c.hero,c.a,null)).get("quests")).stream().filter(x->n(x,"questId")==q).findFirst().orElseThrow();assertEquals("READY_TO_SUBMIT",s(own,"status"));
        sample(name+"Submit","POST","/api/v1/games/"+c.game+"/actions",c.body("SUBMIT_QUEST",Map.of("playerQuestId",n(own,"playerQuestId"))));
    }
    void go(String code)throws Exception{
        long target=cells.get(code),from=n(c.own(),"currentCellId");var queue=new ArrayDeque<Long>();var previous=new HashMap<Long,Long>();queue.add(from);previous.put(from,from);
        while(!queue.isEmpty() && !previous.containsKey(target)){long at=queue.remove();for(var edge:edges){if(!"NORMAL".equals(s(edge,"edgeType")))continue;long a=n(edge,"fromCellId"),b=n(edge,"toCellId"),next=a==at?b:b==at?a:0;if(next>0 && !previous.containsKey(next)){previous.put(next,at);queue.add(next);}}}
        assertTrue(previous.containsKey(target),"普通道路不可达"+code);var path=new ArrayList<Long>();for(long at=target;at!=from;at=previous.get(at))path.add(at);Collections.reverse(path);for(long cell:path)c.move(cell);
    }
    @SuppressWarnings("unchecked") static Map<String,Object> map(Object x){return (Map<String,Object>)x;}
    @SuppressWarnings("unchecked") static List<Map<String,Object>> list(Object x){return (List<Map<String,Object>>)x;}
}
