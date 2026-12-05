package com.ariaplume.es.game.engine;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import java.net.*;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 复用四业务真实HTTP流程；旁观者只读取公共源，不代替操作者结算。
class EnginePublicOperationHttpTest extends EngineServerDiceHttpTest {
    final List<Map<String,Object>> publicEvidence=new ArrayList<>();
    Long recruitmentQuest;
    @Override Path evidenceDirectory(){return Path.of("target/verification-public-completion-20261204/http");}
    @Override Map<String,Object> afterFreeForestDraw(Map<String,Object> point)throws Exception{
        long social=n(c.own(),"currentSocialPoints");assertTrue(social>=1);var request=body(point);
        var authorized=capture("forestPaidRerollAuthorized","POST",path(point,"reroll"),request);
        assertEquals("WAITING_DRAW",authorized.data().get("diceState"));assertFalse(authorized.data().containsKey("currentRoll"));
        assertEquals(social-1,n(c.own(),"currentSocialPoints"));
        assertEquals(json(authorized.response()),json(capture(null,"POST",path(point,"reroll"),request).response()));
        var drawn=capture("forestPaidDrawGenerated","POST",path(point,"draw"),body(authorized.data())).data();
        var refused=c.exchange("POST",path(drawn,"reroll"),c.a,body(drawn));assertEquals("CHECK_REROLL_UNAVAILABLE",s(refused,"errorCode"));
        publicEvidence.add(Map.of("trigger","exhaustedRerollRejected","method","POST","path",path(drawn,"reroll"),"response",refused));return drawn;
    }
    @Override void claim(long quest)throws Exception{
        var q=list(map(c.call("GET","/api/v1/games/"+c.game+"/quests?playerId="+c.hero,c.a,null)).get("quests")).stream().filter(x->n(x,"questId")==quest).findFirst().orElseThrow();assertEquals("READY_TO_SUBMIT",s(q,"status"));
        c.end();c.ownTurn();String publicPath="/api/v1/games/"+c.game+"/public-operations";
        capture("crossTurnQuestSubmit."+quest,"POST","/api/v1/games/"+c.game+"/actions",c.body("SUBMIT_QUEST",Map.of("playerQuestId",n(q,"playerQuestId"))));
        var before=capture("crossTurnQuestResult."+quest,"GET",publicPath+"/snapshot",null);
        assertEquals("SUBMIT_QUEST",map(playerFlow(before.data(),c.hero).get("result")).get("actionType"));
        if(map(c.view().get("engineState")).get("pendingReward") instanceof Map<?,?>){
            String old=s(playerFlow(before.data(),c.hero),"flowId");
            var opened=capture("pendingRewardReopened."+quest,"POST",publicPath+"/preview/open",Map.of("requestId",UUID.randomUUID().toString(),"actionType","QUEST_SOCIAL_CHECK","questId",quest));
            var restored=capture("pendingRewardRestored."+quest,"GET",publicPath+"/snapshot",null);
            assertEquals(old,playerFlow(restored.data(),c.hero).get("parentFlowId"));assertNotEquals(old,s(opened.data(),"flowId"));assertFalse(list(playerFlow(restored.data(),c.hero).get("rewards")).isEmpty());
        }
    }
    @Override void abandon()throws Exception{
        var pending=map(c.view().get("engineState")).get("pendingReward");if(pending instanceof Map<?,?>)capture("linkedRewardAbandoned","POST","/api/v1/games/"+c.game+"/actions",c.body("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(map(pending),"rewardId"),"abandon",true)));
        if(recruitmentQuest==null){c.move(90000103);c.move(90000101);recruitmentQuest=accept("OFFICIAL_QUEST_010");}
    }
    @Override void recruitPartner(Map<String,Object> payload)throws Exception{
        capture("partnerClaimAdvancesQuest","POST","/api/v1/games/"+c.game+"/actions",c.body("RECRUIT_PARTNER_FROM_OFFER",payload));
    }
    @Override void afterPartnerRecruitment()throws Exception{
        assertNotNull(recruitmentQuest);String publicPath="/api/v1/games/"+c.game+"/public-operations";var before=capture("recruitQuestBeforeClose","GET",publicPath+"/snapshot",null);
        String source=s(playerFlow(before.data(),c.hero),"flowId");capture("recruitQuestSourceClosed","POST",publicPath+"/preview/close",Map.of("requestId",UUID.randomUUID().toString(),"flowId",source));
        capture("recruitQuestUnrelatedPreview","POST",publicPath+"/preview/open",Map.of("requestId",UUID.randomUUID().toString(),"actionType","DRAW_PARTNER_OFFER"));
        assertNewPreview(playerFlow(capture("recruitQuestFreshSnapshot","GET",publicPath+"/snapshot",null).data(),c.hero));
        claim(recruitmentQuest);var restored=capture("recruitQuestSubmittedSnapshot","GET",publicPath+"/snapshot",null).data();var flow=playerFlow(restored,c.hero);assertEquals(source,flow.get("parentFlowId"));
        var result=map(flow.get("result"));assertEquals("SUBMIT_QUEST",result.get("actionType"));assertEquals(2,n(map(result.get("questSettlement")),"prestigeGranted"));assertEquals(2,n(list(result.get("actualGains")).get(0),"quantity"));
    }
    static Map<String,Object> playerFlow(Map<String,Object> snapshot,long player){return map(map(map(snapshot.get("view")).get("flows")).get(Long.toString(player)));}
    static void assertNewPreview(Map<String,Object> flow){
        assertEquals("PREVIEW",flow.get("phase"));assertNotNull(flow.get("preview"));
        for(String key:List.of("checkId","check","currentRoll","result","rewardOutcomes"))assertFalse(flow.containsKey(key),key);
    }
    @Test void freshWorkPreviewAfterClosingResultAndSecondWorkThroughHttp()throws Exception{
        Database.source=EngineTestDatabase.create();
        String databaseKind;try(var connection=Database.source.getConnection()){databaseKind=connection.getMetaData().getURL().startsWith("jdbc:mysql:")?"mysql-innodb":"h2";}
        try{
            launch();c.a=c.register("新预览甲");c.b=c.register("新预览乙");c.room=n(map(c.call("POST","/api/v1/rooms",c.a,Map.of("roomName","新预览独立回归","maxPlayers",2))),"roomId");
            c.call("POST","/api/v1/rooms/"+c.room+"/join",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/ready",c.b,Map.of());c.call("POST","/api/v1/rooms/"+c.room+"/start-character-selection",c.a,Map.of());
            // 丹青原配置有4社交，可在同一回合合法支付两次打工费用，不修改规则或运行资源。
            c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.a,Map.of("selectedCharacterId",110));c.call("POST","/api/v1/rooms/"+c.room+"/select-character",c.b,Map.of("selectedCharacterId",105));
            long until=System.nanoTime()+java.time.Duration.ofSeconds(45).toNanos();while(c.game==0 && System.nanoTime()<until){var room=map(c.call("GET","/api/v1/rooms/"+c.room,c.a,null));if(room.get("currentGameId") instanceof Number id)c.game=id.longValue();else Thread.sleep(150);}assertTrue(c.game>0);
            for(var player:list(c.view().get("players")))c.players.put(n(player,"userId"),n(player,"playerId"));c.hero=c.players.get(c.a.user());c.live=true;c.heartbeat();c.ownTurn();c.move(90000103);c.move(90000104);
            String publicPath="/api/v1/games/"+c.game+"/public-operations",actions="/api/v1/games/"+c.game+"/actions";
            long ownTurn=n(map(c.view().get("engineState")),"personalTurnNo"),previousCheck=0;String oldFlow=null;
            for(int i=0;i<2;i++){
                var playerBefore=json(c.own());long version=n(c.view(),"stateVersion");var opening=Map.of("requestId",UUID.randomUUID().toString(),"actionType","WORK","attributeType","MAGIC");
                var opened=capture("previewFix.open"+i,"POST",publicPath+"/preview/open",opening);String flowId=s(opened.data(),"flowId");
                var snapshot=capture("previewFix.fresh"+i,"GET",publicPath+"/snapshot",null).data();assertNewPreview(playerFlow(snapshot,c.hero));assertEquals(playerBefore,json(c.own()));assertEquals(version,n(c.view(),"stateVersion"));assertNull(c.call("GET","/api/v1/games/"+c.game+"/checks/pending",c.a,null));
                assertEquals(json(opened.response()),json(capture(null,"POST",publicPath+"/preview/open",opening).response()));
                if(oldFlow!=null){var late=capture("previewFix.lateClose","POST",publicPath+"/preview/close",Map.of("requestId",UUID.randomUUID().toString(),"flowId",oldFlow));assertEquals(false,late.data().get("changed"));assertEquals(flowId,s(playerFlow(map(c.call("GET",publicPath+"/snapshot",c.b,null)),c.hero),"flowId"));}
                long social=n(c.own(),"currentSocialPoints");var request=c.body("WORK",Map.of("attributeType","MAGIC","diceProtocol","SERVER_DICE_V1"));var prepared=capture("previewFix.prepare"+i,"POST",actions,request);var point=pendingFromAction(prepared);assertNotEquals(previousCheck,n(point,"checkId"));assertEquals(social-2,n(c.own(),"currentSocialPoints"));
                assertEquals(json(prepared.response()),json(capture(null,"POST",actions,request).response()));
                var confirmBody=body(point);var result=capture("previewFix.confirm"+i,"POST",path(point,"confirm"),confirmBody);assertEquals(json(result.response()),json(capture(null,"POST",path(point,"confirm"),confirmBody).response()));
                var restored=capture("previewFix.result"+i,"GET",publicPath+"/snapshot",null).data();var summary=map(playerFlow(restored,c.hero).get("result"));assertEquals("RESULT",playerFlow(restored,c.hero).get("phase"));assertEquals(n(map(result.data().get("workResult")),"rewardCoins"),n(map(summary.get("workResult")),"rewardCoins"));assertNotNull(summary.get("actualGains"));assertFalse(summary.containsKey("coinsAfter"));
                assertEquals(json(restored),json(capture("previewFix.resultAgain"+i,"GET",publicPath+"/snapshot",null).data()));
                capture("previewFix.close"+i,"POST",publicPath+"/preview/close",Map.of("requestId",UUID.randomUUID().toString(),"flowId",flowId));assertFalse(playerFlow(map(c.call("GET",publicPath+"/snapshot",c.b,null)),c.hero).containsKey("result"));
                assertEquals(ownTurn,n(map(c.view().get("engineState")),"personalTurnNo"));previousCheck=n(point,"checkId");oldFlow=flowId;
            }
            assertEquals(0,n(c.own(),"currentSocialPoints"));var records=list(map(c.call("GET",publicPath+"?limit=100",c.b,null)).get("operations"));assertEquals(2,records.stream().filter(o->"CHECK_PREPARED".equals(s(o,"operationType"))).count());assertEquals(2,records.stream().filter(o->"CHECK_RESOLVED".equals(s(o,"operationType"))).count());
            var directory=evidenceDirectory();Files.createDirectories(directory);var output=directory.resolve("preview-fix-"+databaseKind+"-"+UUID.randomUUID()+".json");Files.writeString(output,json(Map.of("databaseKind",databaseKind,"heartbeats",c.heartbeats,"samples",samples)),StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);System.out.println("PREVIEW_FIX_HTTP_EVIDENCE="+output.toAbsolutePath());
        }finally{if(c.context!=null)c.context.close();}
    }
    @Override HttpExchange capture(String key,String method,String path,Object body)throws Exception{
        c.heartbeat();String publicPath="/api/v1/games/"+c.game+"/public-operations";
        var before=map(c.call("GET",publicPath+"/snapshot",c.b,null));String firstFlow=null;
        if("firstActions.WORK".equals(key)){
            var openBody=Map.of("requestId",UUID.randomUUID().toString(),"actionType","WORK","attributeType","MAGIC");
            var unknown=new LinkedHashMap<String,Object>(openBody);unknown.put("dice",6);var refused=c.exchange("POST",publicPath+"/preview/open",c.a,unknown);assertEquals("PARAM_INVALID",s(refused,"errorCode"));assertEquals(n(before,"operationSeq"),n(map(c.call("GET",publicPath+"/snapshot",c.b,null)),"operationSeq"));
            publicEvidence.add(Map.of("trigger","unknownOpenRejected","request",unknown,"response",refused));
            var opened=c.exchange("POST",publicPath+"/preview/open",c.a,openBody);assertEquals(1,n(opened,"code"));
            var flowId=s(map(opened.get("data")),"flowId");firstFlow=flowId;var closeBody=Map.of("requestId",UUID.randomUUID().toString(),"flowId",flowId);
            saveSnapshot("firstOpenSnapshot",publicPath);
            var invalidClose=new LinkedHashMap<String,Object>(closeBody);invalidClose.put("success",true);assertEquals("PARAM_INVALID",s(c.exchange("POST",publicPath+"/preview/close",c.a,invalidClose),"errorCode"));
            var closed=c.exchange("POST",publicPath+"/preview/close",c.a,closeBody);assertEquals(1,n(closed,"code"));
            publicEvidence.add(Map.of("trigger","previewOpen","method","POST","path",publicPath+"/preview/open","request",openBody,"response",opened));
            publicEvidence.add(Map.of("trigger","previewClose","method","POST","path",publicPath+"/preview/close","request",closeBody,"response",closed));

        }
        if(key!=null && key.startsWith("firstActions.") && !"firstActions.WORK".equals(key)){
            var action=object(body);var payload=object(action.get("payload"));var opening=new LinkedHashMap<String,Object>();opening.put("requestId",UUID.randomUUID().toString());opening.put("actionType",action.get("actionType"));
            for(String field:List.of("attributeType","questId","playerQuestId","targetCellId"))if(payload.get(field)!=null)opening.put(field,payload.get(field));
            long version=n(c.view(),"stateVersion");var response=c.exchange("POST",publicPath+"/preview/open",c.a,opening);assertEquals(1,n(response,"code"));assertEquals(version,n(c.view(),"stateVersion"));
            publicEvidence.add(Map.of("trigger","preview."+key,"method","POST","path",publicPath+"/preview/open","request",opening,"response",response));
        }
        {
            var result=super.capture(key,method,path,body);
            if("firstActions.WORK".equals(key)){
                var original=map(result.data().get("pendingCheck"));var reopenBody=Map.of("requestId",UUID.randomUUID().toString(),"actionType","WORK","attributeType","MAGIC");var reopened=c.exchange("POST",publicPath+"/preview/open",c.a,reopenBody);assertEquals(1,n(reopened,"code"));
                var restored=map(map(map(map(c.call("GET",publicPath+"/snapshot",c.b,null)).get("view")).get("flows")).get(Long.toString(c.hero)));assertEquals(n(original,"checkId"),n(restored,"checkId"));assertEquals(n(map(original.get("currentRoll")),"effectiveDice"),n(map(map(restored.get("check")).get("currentRoll")),"effectiveDice"));
                var refreshed=map(c.call("GET","/api/v1/games/"+c.game+"/checks/pending",c.a,null));assertEquals(json(original),json(refreshed));
                saveSnapshot("beforeLateCloseSnapshot",publicPath);
                var lateBody=Map.of("requestId",UUID.randomUUID().toString(),"flowId",firstFlow);var late=c.exchange("POST",publicPath+"/preview/close",c.a,lateBody);assertEquals(false,map(late.get("data")).get("changed"));
                publicEvidence.add(Map.of("trigger","pendingReopened","method","POST","path",publicPath+"/preview/open","request",reopenBody,"response",reopened));publicEvidence.add(Map.of("trigger","lateCloseIgnored","method","POST","path",publicPath+"/preview/close","request",lateBody,"response",late));
                saveSnapshot("pendingReopenedSnapshot",publicPath);String currentId=s(map(reopened.get("data")),"flowId");
                var currentBody=Map.of("requestId",UUID.randomUUID().toString(),"flowId",currentId);var currentClosed=c.exchange("POST",publicPath+"/preview/close",c.a,currentBody);assertEquals(true,map(currentClosed.get("data")).get("changed"));
                publicEvidence.add(Map.of("trigger","currentClose","method","POST","path",publicPath+"/preview/close","request",currentBody,"response",currentClosed));
                var hidden=saveSnapshot("currentClosedSnapshot",publicPath);assertEquals(false,playerFlow(hidden,c.hero).get("displayOpen"));assertFalse(playerFlow(hidden,c.hero).containsKey("check"));
                var visible=c.exchange("POST",publicPath+"/preview/open",c.a,Map.of("requestId",UUID.randomUUID().toString(),"actionType","WORK","attributeType","MAGIC"));assertEquals(1,n(visible,"code"));
                publicEvidence.add(Map.of("trigger","pendingReopenedAgain","method","POST","path",publicPath+"/preview/open","response",visible));saveSnapshot("pendingReopenedAgainSnapshot",publicPath);
            }
            var snapshotResponse=c.exchange("GET",publicPath+"/snapshot",c.b,null);assertEquals(1,n(snapshotResponse,"code"));var after=map(snapshotResponse.get("data"));
            if(method.equals("GET") || key==null)assertEquals(n(before,"operationSeq"),n(after,"operationSeq"));
            var pagePath=publicPath+"?cursor="+s(before,"cursor")+"&limit=100";var pageResponse=c.exchange("GET",pagePath,c.b,null);assertEquals(1,n(pageResponse,"code"));var page=map(pageResponse.get("data"));
            var events=list(page.get("operations"));assertFalse(page.containsKey("snapshot"));assertFalse(json(events).contains("viewAfter"));
            if(key!=null && (key.equals("forestRerollAuthorized") || key.equals("forestPaidRerollAuthorized"))){
                var event=events.stream().filter(o->"REROLL_AUTHORIZED".equals(s(o,"operationType"))).findFirst().orElseThrow();var payload=map(event.get("payload"));
                assertEquals(Map.of("skill_effect_id",EngineAdmission.SWEETIE_REROLL,"skill_name","帮助"),map(payload.get("skill")));assertEquals(key.equals("forestRerollAuthorized")?0:1,n(payload,"socialSpent"));assertFalse(map(payload.get("check")).containsKey("currentRoll"));
            }
            if(key!=null){var sample=new LinkedHashMap<String,Object>();sample.put("trigger",key);sample.put("snapshot",after);sample.put("page",page);sample.put("snapshotPath",publicPath+"/snapshot");sample.put("snapshotResponse",snapshotResponse);sample.put("pagePath",pagePath);sample.put("pageResponse",pageResponse);publicEvidence.add(sample);}
            var view=map(c.call("GET","/api/v1/games/"+c.game+"/player-view",c.b,null));var marker=map(map(view.get("engineState")).get("publicOperation"));assertEquals(s(after,"cursor"),s(marker,"cursor"));assertFalse(marker.containsKey("view"));
            if("confirm.WORK".equals(key)){
                var actual=map(map(map(after.get("view")).get("flows")).get(Long.toString(c.hero)));var summary=map(actual.get("result"));long gained=n(map(result.data().get("workResult")),"rewardCoins");
                assertEquals(gained,n(map(summary.get("workResult")),"rewardCoins"));if(gained>0)assertEquals(gained,n(list(summary.get("actualGains")).get(0),"quantity"));assertFalse(json(summary).contains("coinsAfter"));
            }
            if("confirm.PARTNER_RECRUIT".equals(key)){
                var queue=list(map(map(map(after.get("view")).get("flows")).get(Long.toString(c.hero))).get("rewards"));if(!queue.isEmpty()){
                    var head=queue.get(0);var card=list(head.get("candidates")).get(0);var unauthorized=new LinkedHashMap<String,Object>(c.body("RECRUIT_PARTNER_FROM_OFFER",Map.of("rewardId",n(head,"rewardId"),"cardId",n(card,"cardId"),"conditionIndex",0)));unauthorized.put("playerId",c.players.get(c.b.user()));
                    var denied=c.exchange("POST","/api/v1/games/"+c.game+"/actions",c.b,unauthorized);assertEquals("GAME_PHASE_BLOCKED",s(denied,"errorCode"));assertEquals(n(after,"operationSeq"),n(map(c.call("GET",publicPath+"/snapshot",c.b,null)),"operationSeq"));publicEvidence.add(Map.of("trigger","publicCardCannotRecruitForOthers","request",unauthorized,"response",denied));
                }
            }
            if(key!=null && (key.startsWith("firstActions.") || key.equals("forestRerollAuthorized") || key.equals("forestDrawGenerated") || key.equals("hongAfterPointSkill"))){
                var source=key.startsWith("firstActions.")?map(result.data().get("pendingCheck")):key.equals("hongAfterPointSkill")?map(map(result.data().get("playerViewState")).get("engineState")):result.data();
                if(key.equals("hongAfterPointSkill"))source=map(source.get("pendingCheck"));
                var publicCheck=map(map(map(map(after.get("view")).get("flows")).get(Long.toString(c.hero))).get("check"));assertEquals(n(source,"checkId"),n(publicCheck,"checkId"));
                if(source.get("currentRoll") instanceof Map<?,?> point)assertEquals(n(map(point),"effectiveDice"),n(map(publicCheck.get("currentRoll")),"effectiveDice"));else assertFalse(publicCheck.containsKey("currentRoll"));
                assertFalse(publicCheck.containsKey("pendingFixedDice"));assertFalse(publicCheck.containsKey("preparation_json"));
            }
            if("confirm.FOREST_MOVE".equals(key)){
                var archive=new ArrayList<Map<String,Object>>();String cursor=c.game+":0";long count=0;
                for(int batch=0;batch<1000;batch++){
                    String readPath=publicPath+"?cursor="+cursor+"&limit=1";var response=c.exchange("GET",readPath,c.b,null);assertEquals(1,n(response,"code"));archive.add(Map.of("method","GET","path",readPath,"response",response));var data=map(response.get("data"));var records=list(data.get("operations"));assertTrue(records.size()<=1);count+=records.size();cursor=s(data,"nextCursor");assertFalse(data.containsKey("snapshot"));if(!records.isEmpty())assertEquals(cursor,s(records.get(records.size()-1),"cursor"));if(!Boolean.TRUE.equals(data.get("hasMore")))break;
                }
                assertTrue(archive.size()>1);assertEquals(s(after,"cursor"),cursor);assertEquals(n(after,"operationSeq"),count);publicEvidence.add(Map.of("trigger","pollingCatchupArchive","pages",archive));
                String emptyPath=publicPath+"?cursor="+cursor+"&limit=1";var empty=c.exchange("GET",emptyPath,c.b,null);assertEquals(1,n(empty,"code"));assertTrue(list(map(empty.get("data")).get("operations")).isEmpty());assertEquals(false,map(empty.get("data")).get("hasMore"));assertEquals(cursor,map(empty.get("data")).get("nextCursor"));publicEvidence.add(Map.of("trigger","pollingEmptyAtTail","method","GET","path",emptyPath,"response",empty));
                var all=archive.stream().flatMap(p->list(map(map(p.get("response")).get("data")).get("operations")).stream()).toList();
                for(var revealed:all.stream().filter(o->"CANDIDATES_REVEALED".equals(s(o,"operationType"))).toList()){
                    long reward=n(map(map(revealed.get("payload")).get("reward")),"rewardId");var settlement=all.stream().filter(o->Set.of("CHECK_RESOLVED","SYSTEM_TERMINAL","QUEST_REWARD_SETTLED").contains(s(o,"operationType"))).filter(o->list(map(o.get("payload")).getOrDefault("pendingRewardsCreated",List.of())).stream().anyMatch(r->n(r,"rewardId")==reward)).findFirst().orElseThrow();
                    assertTrue(n(revealed,"operationSeq")<n(settlement,"operationSeq"));assertEquals(revealed.get("flowId"),settlement.get("flowId"));
                }
            }
            return result;
        }
    }
    Map<String,Object> saveSnapshot(String trigger,String path)throws Exception{
        var response=c.exchange("GET",path+"/snapshot",c.b,null);assertEquals(1,n(response,"code"));publicEvidence.add(Map.of("trigger",trigger,"method","GET","path",path+"/snapshot","response",response));return map(response.get("data"));
    }
    @AfterEach void savePublicEvidence()throws Exception{
        String database;try(var connection=Database.source.getConnection()){database=connection.getMetaData().getURL().startsWith("jdbc:mysql:")?"mysql":"h2";}
        var path=evidenceDirectory().resolve("public-"+database+"-"+UUID.randomUUID()+".json");Files.createDirectories(path.getParent());Files.writeString(path,json(publicEvidence),StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);System.out.println("PUBLIC_HTTP_EVIDENCE="+path.toAbsolutePath());
    }
}
