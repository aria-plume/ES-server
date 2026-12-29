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
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 真 HTTP：数据库仅由夹具建立。注册后直至胜利和再开局，所有游玩操作只走接口。
class EngineHttpLoopTest {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.resource.EngineInventory inventory;

    @TestConfiguration static class Database {
        static DataSource source;
        @Bean @Primary DataSource engineHttpDataSource(){return source;}
    }
    private ConfigurableApplicationContext context;
    private String base;
    private long game,room;
    private Agent a,b;
    private List<Map<String,Object>> cells,edges;
    private final Map<String,Integer> actions=new TreeMap<>();
    private long acceptedTurn;
    private int rails;
    private boolean bSkill;
    private int calls;
    private boolean restartedReward,restartedCheck;
    private long heartbeatGame,lastHeartbeat;
    private final Map<Long,Map<String,Object>> connections=new HashMap<>();
    private final Map<Long,Long> connectedPlayers=new HashMap<>();
    record Agent(String token,long user) { }

    @Test void registeredPlayersPlayToVictoryRestartAndReuseRoom() throws Exception {
        Database.source=EngineTestDatabase.create();
        String databaseKind;
        try(var connection=Database.source.getConnection()){databaseKind=connection.getMetaData().getURL().startsWith("jdbc:mysql:")?"MYSQL_INNODB":"H2";}
        try {
            launch();a=register("主测");b=register("协测");
            room=n(map(call("POST","/api/v1/rooms",a,Map.of("roomName","新引擎HTTP闭环","maxPlayers",2))),"roomId");
            call("POST","/api/v1/rooms/"+room+"/join",b,Map.of());
            select();
            // 服务关闭期间截止时间与成员选择不丢失，重启扫描仍能正式开局。
            context.close();launch();game=awaitGame();
            startHeartbeats();
            var map=map(call("GET","/api/v1/games/"+game+"/map",a,null));cells=list(map.get("cells"));edges=list(map.get("edges"));
            assertEquals("IN_GAME",s(map(call("GET","/api/v1/me/active-session",a,null)),"phase"));
            for(String id:List.of(Long.toString(game),"+"+game,"%2B"+game)) {
                // 反派查询已接现行引擎；正号路由仍须通过同一身份边界。
                var bosses=exchange("GET","/api/v1/games/"+id+"/bosses",a,null);
                assertEquals(1,n(bosses,"code"));
                assertTrue(Boolean.TRUE.equals(map(bosses.get("data")).get("initialized")));
                var anonymous=exchange("GET","/api/v1/games/"+id+"/bosses",null,null);
                assertEquals("AUTH_REQUIRED",s(anonymous,"errorCode"));
            }
            boolean won=false;
            String milestone="";int unchanged=0;
            for(int bounded=0;bounded<3500;bounded++) {
                var view=view(a);if("FINISHED".equals(s(view,"gameStatus"))){won=true;break;}
                var hero=list(view.get("players")).stream().filter(p->n(p,"userId")==a.user()).findFirst().orElseThrow();String currentMilestone=n(hero,"prestige")+":"+n(hero,"coins");
                if(currentMilestone.equals(milestone))unchanged++;else{milestone=currentMilestone;unchanged=0;}
                assertTrue(unchanged<150,"HTTP机器人连续150步没有资源或声望进展，停止并检查任务规划，统计="+actions);
                var engine=map(view.get("engineState"));var player=player(view,n(engine,"currentPlayerId"));Agent actor=n(player,"userId")==a.user()?a:b;
                var reward=engine.get("pendingReward");
                if(reward instanceof Map<?,?>) {
                    if(!restartedReward){long id=n(map(reward),"rewardId");context.close();launch();assertEquals(id,n(map(map(view(actor).get("engineState")).get("pendingReward")),"rewardId"));restartedReward=true;}
                    resolve(actor,map(reward),player);continue;
                }
                var waiting=call("GET","/api/v1/games/"+game+"/checks/pending",actor,null);
                if(waiting instanceof Map<?,?>) {
                    var check=map(waiting);
                    if(!restartedCheck){context.close();launch();var restored=map(call("GET","/api/v1/games/"+game+"/checks/pending",actor,null));assertEquals(check.get("checkId"),restored.get("checkId"));assertEquals(check.get("expiresAt"),restored.get("expiresAt"));restartedCheck=true;}
                    // 新卡可产生服务端权威判定，机器人必须按实例协议确认，不能提交客户端骰点。
                    boolean serverDice="SERVER_DICE_V1".equals(s(check,"diceProtocol"));
                    if(serverDice && check.get("currentRoll")==null){call("POST","/api/v1/games/"+game+"/checks/"+n(check,"checkId")+"/draw",actor,Map.of("requestId",UUID.randomUUID().toString(),"stateVersion",n(check,"stateVersion"),"authorizationRound",n(check,"authorizationRound")));continue;}
                    var rollBody=new LinkedHashMap<String,Object>();rollBody.put("requestId",UUID.randomUUID().toString());rollBody.put("stateVersion",n(check,"stateVersion"));rollBody.put("authorizationRound",n(check,"authorizationRound"));if(!serverDice)rollBody.put("dice",6);String path="/api/v1/games/"+game+"/checks/"+n(check,"checkId")+(serverDice?"/confirm":"/roll");
                    var first=call("POST",path,actor,rollBody);assertEquals(json(first),json(call("POST",path,actor,rollBody)));continue;
                }
                if(n(player,"userId")==b.user()){support(player);continue;}
                if(n(player,"prestige")>=20){act(a,"END_TURN",Map.of());continue;}
                var inventory=inventory(a,n(player,"playerId"));
                var equipment=inventory.stream().filter(i->"EQUIPMENT".equals(s(i,"itemType")) && "HAND".equals(s(i,"location"))).findFirst().orElse(null);
                if(equipment!=null && inventory.stream().filter(i->"EQUIPPED".equals(s(i,"location"))).count()<2){act(a,"PLAY_ITEM",Map.of("playerItemId",n(equipment,"playerItemId")));continue;}
                var quests=list(map(call("GET","/api/v1/games/"+game+"/quests?playerId="+n(player,"playerId"),a,null)).get("quests"));
                if(quests.isEmpty()) {
                    if(!travel(a,player,tagCell("START")))continue;
                    if(n(player,"currentSocialPoints")<1){act(a,"END_TURN",Map.of());continue;}
                    var offers=list(map(call("GET","/api/v1/games/"+game+"/quest-offers?playerId="+n(player,"playerId"),a,null)).get("offers"));
                    assertFalse(offers.isEmpty(),"声望未胜利前首批牌堆已耗尽");acceptedTurn=n(engine,"personalTurnNo");
                    act(a,"ACCEPT_QUEST",Map.of("questId",n(offers.get(0),"questId")));continue;
                }
                var q=quests.get(0);String trigger=s(q,"triggerType");
                if("READY_TO_SUBMIT".equals(s(q,"status"))){act(a,"SUBMIT_QUEST",Map.of("playerQuestId",n(q,"playerQuestId")));continue;}
                if("RECRUIT_PARTNER".equals(trigger) || "ARRIVE_QUEST_POINT_WITH_PARTNER".equals(trigger)) {
                    var owned=list(map(call("GET","/api/v1/games/"+game+"/partners?playerId="+n(player,"playerId"),a,null)).get("partners"));
                    if(owned.isEmpty()){recruit(player);continue;}
                }
                if("SUBMIT_ITEM".equals(trigger) && inventory.stream().noneMatch(i->q.get("requiredItemCategory")==null || Objects.equals(q.get("requiredItemCategory"),i.get("itemCategory")))){supply(player,q.get("requiredItemCategory")==null?null:s(q,"requiredItemCategory"));continue;}
                if("PAY_RESOURCE".equals(trigger) && n(player,"coins")<n(q,"requiredCoinCost")){earn(a,player,(int)n(q,"requiredCoinCost"));continue;}
                if("SHOP_SPEND_COINS".equals(trigger)){purchaseForQuest(player);continue;}
                if("ARRIVE_QUEST_POINT".equals(trigger) && q.get("requiredAttributeType")!=null
                        && n(map(player.get("effectiveAttributes")),s(q,"requiredAttributeType").toLowerCase(Locale.ROOT))<n(q,"requiredAttributeValue")
                        && inventory.stream().noneMatch(i->n(i,"itemId")==1005)){supply(player,"NEED_FLOWER");continue;}
                long target=q.get("requiredCellTag")==null?n(player,"currentCellId"):tagCell(s(q,"requiredCellTag"));
                if(!travel(a,player,target))continue;
                if("OFFICIAL_QUEST_007".equals(s(q,"questCode")) && n(engine,"personalTurnNo")==acceptedTurn){act(a,"END_TURN",Map.of());continue;}
                switch(trigger) {
                    case "STAY_END_TURN" -> act(a,"END_TURN",Map.of());
                    case "RECRUIT_PARTNER" -> {
                        // 已有伙伴不能倒算为接取后的招募；小卡池已被占用时选择合法放弃，继续争取其他任务。
                        if(n(player,"prestige")>=1)act(a,"ABANDON_QUEST",Map.of("questId",n(q,"questId")));
                        else fail("招募测试任务需另行获取声望后放弃，当前机器人规划未覆盖");
                    }
                    case "SUBMIT_ITEM" -> {var item=inventory.stream().filter(i->q.get("requiredItemCategory")==null || Objects.equals(q.get("requiredItemCategory"),i.get("itemCategory"))).findFirst().orElseThrow();act(a,"SUBMIT_QUEST_ITEM",Map.of("questId",n(q,"questId"),"playerItemId",n(item,"playerItemId")));}
                    case "PAY_RESOURCE" -> act(a,"PAY_QUEST_RESOURCE",Map.of("questId",n(q,"questId")));
                    case "SOCIAL_CHECK","FULL_SOCIAL_CHECK" -> {
                        if("FULL_SOCIAL_CHECK".equals(trigger)){
                            var eligibility=map(call("GET","/api/v1/games/"+game+"/checks/preview?actionType=QUEST_FULL_SOCIAL_CHECK&questId="+n(q,"questId")+"&playerQuestId="+n(q,"playerQuestId"),a,null));
                            if(!Boolean.TRUE.equals(eligibility.get("canStart")) && !"ATTRIBUTE_REQUIRED".equals(s(eligibility,"unavailableReasonCode"))){act(a,"END_TURN",Map.of());continue;}
                        }else if(n(player,"currentSocialPoints")<n(q,"requiredSocialCost")){act(a,"END_TURN",Map.of());continue;}
                        // 多目标客户端必须排除已成功属性，不能始终重复当前最高属性。
                        var candidates=q.get("checkAttributes") instanceof List<?> ? list(q.get("checkAttributes")).stream().filter(v->Boolean.TRUE.equals(v.get("eligible"))).map(v->s(v,"attributeType")).toList():Arrays.asList(s(q,"checkAttributeTypes").split(","));
                        assertFalse(candidates.isEmpty(),"进行中判定任务没有可选择的属性目标");
                        var attrs=map(player.get("effectiveAttributes"));String attribute=candidates.stream().max(Comparator.comparingLong(v->n(attrs,v.toLowerCase(Locale.ROOT)))).orElseThrow();
                        act(a,trigger.equals("FULL_SOCIAL_CHECK")?"QUEST_FULL_SOCIAL_CHECK":"QUEST_SOCIAL_CHECK",Map.of("questId",n(q,"questId"),"attributeType",attribute));
                    }
                    case "WORK" -> {if(n(player,"currentSocialPoints")<2)act(a,"END_TURN",Map.of());else act(a,"WORK",Map.of("attributeType",best(player)));}
                    case "ARRIVE_QUEST_POINT","ARRIVE_QUEST_POINT_WITH_PARTNER" -> {
                        if(q.get("requiredAttributeType")!=null && n(map(player.get("effectiveAttributes")),s(q,"requiredAttributeType").toLowerCase(Locale.ROOT))<n(q,"requiredAttributeValue")) {
                            var flower=inventory.stream().filter(i->n(i,"itemId")==1005).findFirst().orElse(null);
                            if(flower==null){supply(player,"NEED_FLOWER");continue;}
                            if(n(player,"currentSpeedPoints")<2){act(a,"END_TURN",Map.of());continue;}
                            act(a,"PLAY_ITEM",Map.of("playerItemId",n(flower,"playerItemId")));
                        }
                        if(n(player,"currentSpeedPoints")<2){act(a,"END_TURN",Map.of());continue;}
                        long neighbor=neighbors(target).get(0);act(a,"MOVE_ONE_STEP",Map.of("targetCellId",neighbor));
                    }
                    default -> fail("HTTP机器人未定义准入任务执行器："+trigger);
                }
            }
            assertTrue(won,"未在有界请求数内完成真实声望胜利，统计="+actions);
            var finalView=view(a);var finalResult=map(map(finalView.get("engineState")).get("finalResult"));assertEquals("PRESTIGE",s(finalResult,"kind"));
            assertTrue(((List<?>)finalResult.get("winnerUserIds")).stream().anyMatch(id->((Number)id).longValue()==a.user()));
            assertEquals("WAITING",s(map(call("GET","/api/v1/rooms/"+room,a,null)),"status"));
            assertEquals("WAITING",s(map(call("GET","/api/v1/me/active-session",a,null)),"phase"));
            heartbeatGame=0;long previous=game;select();game=awaitGame();assertNotEquals(previous,game);assertEquals("RUNNING",s(view(a),"gameStatus"));
            assertTrue(actions.getOrDefault("USE_RAILWAY",0)>=2);
            assertTrue(restartedReward);assertTrue(restartedCheck);
            var evidence=Map.of("databaseKind",databaseKind,"firstGameId",previous,"nextGameId",game,"requests",calls,"actions",actions,"firstResult",finalResult,"rewardRestartRestored",restartedReward,"checkRestartRestored",restartedCheck);
            var output=java.nio.file.Path.of("target/verification-engine-v2");java.nio.file.Files.createDirectories(output);java.nio.file.Files.writeString(output.resolve(databaseKind.equals("H2")?"http-result-h2.json":"http-result-mysql.json"),json(evidence),java.nio.charset.StandardCharsets.UTF_8);
            System.out.println("新引擎真实HTTP验收：首局="+previous+"，再开局="+game+"，请求数="+calls+"，行动统计="+actions);
        } finally {if(context!=null)context.close();}
    }
    private void launch() {
        context=new SpringApplicationBuilder(EsApplication.class,Database.class).run("--server.port=0","--spring.sql.init.mode=never","--spring.devtools.restart.enabled=false","--es.room.character-selection.initial-delay-ms=100","--es.room.character-selection.scan-delay-ms=200","--es.engine.initial-delay-ms=100","--es.game.pending-check.initial-delay-ms=100");
        int port=((WebServerApplicationContext)context).getWebServer().getPort();base="http://127.0.0.1:"+port;
    }
    private Agent register(String name) throws Exception {
        String user="http_"+UUID.randomUUID().toString().replace("-","");String password="EngineTestOnly123";
        call("POST","/api/v1/auth/register",null,Map.of("username",user,"password",password,"nickname",name));
        var login=map(call("POST","/api/v1/auth/login",null,Map.of("username",user,"password",password)));return new Agent(s(login,"accessToken"),n(map(login.get("user")),"userId"));
    }
    private void select() throws Exception {
        call("POST","/api/v1/rooms/"+room+"/ready",b,Map.of());call("POST","/api/v1/rooms/"+room+"/start-character-selection",a,Map.of());
        call("POST","/api/v1/rooms/"+room+"/select-character",a,Map.of("selectedCharacterId",105));call("POST","/api/v1/rooms/"+room+"/select-character",b,Map.of("selectedCharacterId",109));
    }
    private long awaitGame() throws Exception {
        long until=System.nanoTime()+Duration.ofSeconds(45).toNanos();while(System.nanoTime()<until){var r=map(call("GET","/api/v1/rooms/"+room,a,null));if(r.get("currentGameId") instanceof Number id)return id.longValue();Thread.sleep(200);}throw new AssertionError("服务端倒计时自动开局未恢复");
    }
    private Map<String,Object> view(Agent agent) throws Exception{return map(call("GET","/api/v1/games/"+game+"/player-view",agent,null));}
    private Map<String,Object> player(Map<String,Object> view,long id){return list(view.get("players")).stream().filter(p->n(p,"playerId")==id).findFirst().orElseThrow();}
    private List<Map<String,Object>> inventory(Agent agent,long id) throws Exception{return list(map(call("GET","/api/v1/games/"+game+"/items?playerId="+id,agent,null)).get("items"));}
    private void act(Agent agent,String action,Map<String,Object> payload) throws Exception {
        var v=view(agent);var p=list(v.get("players")).stream().filter(row->n(row,"userId")==agent.user()).findFirst().orElseThrow();
        call("POST","/api/v1/games/"+game+"/actions",agent,Map.of("requestId",UUID.randomUUID().toString(),"playerId",n(p,"playerId"),"stateVersion",n(v,"stateVersion"),"actionType",action,"payload",payload));actions.merge(action,1,Integer::sum);
    }
    private void resolve(Agent actor,Map<String,Object> reward,Map<String,Object> player) throws Exception {
        var candidates=list(reward.get("candidates"));
        if(!Boolean.TRUE.equals(reward.get("canResolve"))){actor=actor==a?b:a;reward=map(map(view(actor).get("engineState")).get("pendingReward"));candidates=list(reward.get("candidates"));}
        // 整局机器人保留原任务路线，新增可选装备控制由专项验证，此处合法选择跳过。
        if(Set.of("STAFF_START","TRAILER_START","STORYBOOK_TRIGGER","TELESCOPE").contains(s(reward,"kind"))){act(actor,"RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(reward,"rewardId"),"abandon",true));return;}
        if(reward.get("unavailableReason")!=null){act(actor,"RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(reward,"rewardId"),"abandon",true));return;}
        var selected=candidates.get(0);int condition=1;
        if("PARTNER".equals(s(reward,"kind"))) {
            selected=candidates.stream().filter(c->"BIG_MAC".equals(s(map(c.get("configuration")),"partner_code"))).findFirst().orElse(candidates.get(0));
            var cfg=map(selected.get("configuration"));if("BIG_MAC".equals(s(cfg,"partner_code")))condition=2;
            else {
                long user=actor.user();var latest=view(actor);var own=list(latest.get("players")).stream().filter(p->n(p,"userId")==user).findFirst().orElseThrow();
                if(n(own,"prestige")<6){act(actor,"RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(reward,"rewardId"),"abandon",true));return;}
            }
        }
        act(actor,"RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(reward,"rewardId"),"cardId",n(selected,"cardId"),"conditionIndex",condition));
    }
    private void recruit(Map<String,Object> player) throws Exception {if(n(player,"coins")<5){earn(a,player,5);return;}if(!travel(a,player,tagCell("PARTNER_SUMMON")))return;if(n(player,"currentSocialPoints")<2)act(a,"END_TURN",Map.of());else act(a,"DRAW_PARTNER_OFFER",Map.of());}
    private void earn(Agent agent,Map<String,Object> player,int needed) throws Exception {if(!travel(agent,player,tagCell("WEATHER_FACTORY")))return;if(n(player,"currentSocialPoints")<2)act(agent,"END_TURN",Map.of());else act(agent,"WORK",Map.of("attributeType",best(player)));}
    private String best(Map<String,Object> player){var a=map(player.get("effectiveAttributes"));return a.keySet().stream().max(Comparator.comparingLong(k->n(a,k))).orElseThrow().toUpperCase(Locale.ROOT);}
    private void supply(Map<String,Object> player,String category) throws Exception {
        if(n(player,"coins")<4){earn(a,player,4);return;}if(!travel(a,player,tagCell("SHOP")))return;
        var shop=map(call("GET","/api/v1/games/"+game+"/shop/current?playerId="+n(player,"playerId"),a,null));var items=list(shop.get("items"));
        var selected=items.stream().filter(i->category==null || (category.equals("NEED_FLOWER")?n(i,"itemId")==1005:category.equals(s(i,"itemCategory")))).min(Comparator.comparingLong(i->n(i,"buyPrice"))).orElse(null);
        if(selected==null){if(n(player,"currentSocialPoints")<2)act(a,"END_TURN",Map.of());else act(a,"SHOP_REFRESH",Map.of());return;}
        if(n(player,"currentSocialPoints")<1){act(a,"END_TURN",Map.of());return;}
        var inventory=inventory(a,n(player,"playerId"));
        if(inventory.size()>=3){act(a,"DISCARD_ITEM",Map.of("playerItemId",n(inventory.get(0),"playerItemId")));return;}
        act(a,"SHOP_BUY_ITEM",Map.of("shelfSlotId",n(selected,"shelfSlotId")));
    }
    private void purchaseForQuest(Map<String,Object> player) throws Exception {
        // 累计消费任务必须先规划赚钱，再去市场，不能每步被普通地点导航拉回市场。
        if(n(player,"coins")<2){earn(a,player,2);return;}
        if(!travel(a,player,tagCell("CRYSTAL_MARKET")))return;
        if(n(player,"currentSocialPoints")<1){act(a,"END_TURN",Map.of());return;}
        var owned=inventory(a,n(player,"playerId"));
        if(owned.size()>=3) {
            var consumable=owned.stream().filter(i->"CONSUMABLE".equals(s(i,"itemType")) && "HAND".equals(s(i,"location")) && !Set.of(1023L,1030L).contains(n(i,"itemId"))).findFirst().orElse(null);
            if(consumable!=null){act(a,"PLAY_ITEM",Map.of("playerItemId",n(consumable,"playerItemId")));return;}
            boolean discard=list(map(view(a).get("engineState")).get("availableActions")).stream().anyMatch(x->"DISCARD_ITEM".equals(s(x,"actionType")) && Boolean.TRUE.equals(x.get("available")));
            if(discard)act(a,"DISCARD_ITEM",Map.of("playerItemId",n(owned.get(0),"playerItemId")));else act(a,"END_TURN",Map.of());return;
        }
        var shop=map(call("GET","/api/v1/games/"+game+"/shop/current?playerId="+n(player,"playerId"),a,null));
        var selected=list(shop.get("items")).stream().filter(i->n(i,"buyPrice")<=n(player,"coins")).max(Comparator.comparingLong(i->n(i,"buyPrice"))).orElseThrow();
        act(a,"SHOP_BUY_ITEM",Map.of("shelfSlotId",n(selected,"shelfSlotId")));
    }
    private void support(Map<String,Object> player) throws Exception {
        if(!bSkill){act(b,"USE_CHARACTER_SKILL",Map.of());bSkill=true;return;}
        if(rails<2) {
            if(n(player,"coins")<2-rails){earn(b,player,2-rails);return;}
            if(rails==0 && !travel(b,player,tagCell("STATION")))return;
            if(n(player,"currentSpeedPoints")<1){act(b,"END_TURN",Map.of());return;}
            act(b,"USE_RAILWAY",Map.of("targetCellId",rails==0?90000119L:tagCell("STATION")));rails++;return;
        }
        act(b,"END_TURN",Map.of());
    }
    private boolean travel(Agent agent,Map<String,Object> player,long target) throws Exception {
        long from=n(player,"currentCellId");if(from==target)return true;if(n(player,"currentSpeedPoints")<1){act(agent,"END_TURN",Map.of());return false;}
        var previous=new HashMap<Long,Long>();var queue=new ArrayDeque<Long>();queue.add(from);previous.put(from,from);
        while(!queue.isEmpty() && !previous.containsKey(target)){long current=queue.remove();for(long neighbor:neighbors(current))if(!previous.containsKey(neighbor)){previous.put(neighbor,current);queue.add(neighbor);}}
        assertTrue(previous.containsKey(target),"原基础通行条件下不可达目标 "+target);long next=target;while(previous.get(next)!=from)next=previous.get(next);
        long destination=next;
        var legal=list(call("GET","/api/v1/games/"+game+"/players/"+n(player,"playerId")+"/movable-cells",agent,null));
        assertTrue(legal.stream().anyMatch(c->n(c,"cellId")==destination),"本次计划目标必须由服务端确认可移动");
        act(agent,"MOVE_ONE_STEP",Map.of("targetCellId",next));return false;
    }
    // 公共地图没有道路准入；仅规划基础通路，实际下一步必须再查询服务端合法目标。
    private List<Long> neighbors(long cell){var out=new ArrayList<Long>();for(var e:edges)if(Boolean.TRUE.equals(e.get("passable")) && !"EVERFREE".equalsIgnoreCase(Objects.toString(e.get("requiredAbility"),"").trim())){if(n(e,"fromCellId")==cell)out.add(n(e,"toCellId"));if(n(e,"toCellId")==cell)out.add(n(e,"fromCellId"));}return out;}
    private long tagCell(String tag){return n(cells.stream().filter(c->((List<?>)c.get("interactionTags")).contains(tag)).findFirst().orElseThrow(()->new AssertionError("缺少测试地点 "+tag)),"cellId");}
    private Object call(String method,String path,Agent agent,Object body) throws Exception {
        heartbeatIfDue();
        var result=exchange(method,path,agent,body);assertEquals(1,n(result,"code"),()->method+" "+path+" 请求="+json(body)+" 响应="+json(result));return result.get("data");
    }
    private void startHeartbeats() throws Exception {
        var initial=view(a);connections.clear();connectedPlayers.clear();
        for(var p:list(initial.get("players")))connectedPlayers.put(n(p,"userId"),n(p,"playerId"));
        heartbeatGame=game;lastHeartbeat=0;heartbeatIfDue();
    }
    private void heartbeatIfDue() throws Exception {
        if(heartbeatGame==0 || heartbeatGame!=game || System.nanoTime()-lastHeartbeat<Duration.ofSeconds(5).toNanos())return;
        lastHeartbeat=System.nanoTime();
        for(var agent:List.of(a,b)) {
            var lease=connections.get(agent.user());var body=lease==null?Map.of("clientInstanceId",UUID.randomUUID().toString()):Map.of("clientInstanceId",s(lease,"clientInstanceId"),"connectionId",s(lease,"connectionId"));
            String path="/api/v1/games/"+game+"/players/"+connectedPlayers.get(agent.user())+"/connection?connected=true";
            var result=exchange("POST",path,agent,body);
            if("ACTION_NOT_AVAILABLE".equals(result.get("errorCode"))){heartbeatGame=0;return;}
            if(Set.of("CONNECTION_EXPIRED","CONNECTION_CLOSED").contains(Objects.toString(result.get("errorCode"),"")))result=exchange("POST",path,agent,Map.of("clientInstanceId",UUID.randomUUID().toString()));
            assertEquals(1,n(result,"code"),json(result));connections.put(agent.user(),map(map(map(result.get("data")).get("engineState")).get("connection")));
        }
    }
    private Map<String,Object> exchange(String method,String path,Agent agent,Object body) throws Exception {
        var connection=(java.net.HttpURLConnection)URI.create(base+path).toURL().openConnection(java.net.Proxy.NO_PROXY);
        connection.setRequestMethod(method);connection.setConnectTimeout(5000);connection.setReadTimeout(20000);connection.setRequestProperty("Content-Type","application/json");
        if(agent!=null)connection.setRequestProperty("Authorization","Bearer "+agent.token());
        if(body!=null){connection.setDoOutput(true);try(var out=connection.getOutputStream()){out.write(json(body).getBytes(java.nio.charset.StandardCharsets.UTF_8));}}
        String raw;
        try(var in=connection.getResponseCode()<400?connection.getInputStream():connection.getErrorStream()){raw=new String(in.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8);}finally{connection.disconnect();}
        calls++;return object(raw);
    }
    @SuppressWarnings("unchecked") private static Map<String,Object> map(Object v){return (Map<String,Object>)v;}
    @SuppressWarnings("unchecked") private static List<Map<String,Object>> list(Object v){return (List<Map<String,Object>>)v;}
}
