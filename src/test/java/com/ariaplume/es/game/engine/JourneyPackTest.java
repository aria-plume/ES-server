package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.review.journey.JourneyQuests;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import javax.sql.DataSource;
import java.util.*;

import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 未审核 UNREVIEWED_LOCAL：复用原隔离建局、实卡和动作入口，不改公共模板。
@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000",
        "es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class JourneyPackTest {
    @TestConfiguration static class Fixture {
        @Bean @Primary DataSource journeyH2() throws Exception {
            if(!Objects.toString(System.getenv("ES_ENGINE_V2_MYSQL_URL"),"").isBlank())throw new IllegalStateException("仅隔离H2");
            var ds=EngineTestDatabase.create();
            try(var connection=ds.getConnection()){
                if(!connection.getMetaData().getURL().startsWith("jdbc:h2:mem:"))throw new IllegalStateException("非隔离H2");
            }
            return ds;
        }
    }
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineStore store;
    @Autowired JourneyQuests journeys;
    @MockitoBean CurrentUserProvider users;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    long game,player;

    @BeforeEach void setup(){
        beans.autowireBean(f);f.users=users;f.start();
        game=f.game;player=f.first;
    }
    long accept(String suffix){
        long quest=f.id("OFFICIAL_QUEST_"+suffix);
        f.accept(quest);
        return quest;
    }
    long cell(String tag){
        return n(store.configs(game,ResourceKind.CELL,true).stream().filter(row->tag(row,tag)).findFirst().orElseThrow(),"id");
    }
    long neighbor(long cell){
        var edge=store.configs(game,ResourceKind.EDGE,true).stream().filter(row->n(row,"passable")==1 && "NORMAL".equals(s(row,"edge_type"))
                && (n(row,"from_cell_id")==cell || n(row,"to_cell_id")==cell)).findFirst().orElseThrow();
        return n(edge,"from_cell_id")==cell?n(edge,"to_cell_id"):n(edge,"from_cell_id");
    }
    void walk(long target){f.act("MOVE_ONE_STEP",Map.of("targetCellId",target));}
    void speed(int value){store.changed("UPDATE game_player SET current_speed_points=? WHERE game_id=? AND id=?",value,game,player);}

    @Test void buildingInBWithInstrumentAndRoyalCityRewardOnSubmissionOnly(){
        long music=accept("002"),royal=accept("054");
        f.give(1012,player);
        long tree=cell("TREE_OF_HARMONY"),city=cell("ROYAL_CITY");
        assertFalse(tag(store.config(game,ResourceKind.CELL,tree),"EVERFREE"));
        // 非普通位移同样通过生产位置入口产生实际抵达事实，不直接调用行旅推进器。
        f.scoped("ISOLATED_POSITION",()->assertTrue(f.facts.position(game,player,tree,"ISOLATED_POSITION",Map.of())));
        assertEquals("READY_TO_SUBMIT",f.view(music).getStatus());
        f.claim(music);
        f.scoped("ISOLATED_POSITION",()->assertTrue(f.facts.position(game,player,neighbor(city),"ISOLATED_POSITION",Map.of())));
        walk(city);
        assertEquals(0,journeys.investigationDelta(game,player,city));
        var request=f.request("SUBMIT_QUEST",Map.of("playerQuestId",f.instance(royal)));
        var receipt=f.games.submitAction(game,request,"first");
        assertEquals(json(receipt),json(f.games.submitAction(game,request,"first")));
        var paid=receipt.getRewardSettlement();
        var specials=(List<?>)paid.get("specialRewards");
        assertEquals(1,specials.size());
        var effect=object(specials.get(0));
        assertEquals("INVESTIGATION_DIFFICULTY",effect.get("type"));
        assertEquals("皇城调查难度降低2点",effect.get("text"));
        assertEquals(city,n(effect,"targetCellId"));
        assertEquals(-2,n(effect,"value"));
        assertEquals(0,n(object(paid.get("coins")),"netChange"));
        assertEquals(0,n(object(paid.get("prestige")),"netChange"));
        evidence("royal",paid);
        assertEquals(-2,n(discounts("first"),Long.toString(city)));
        assertTrue(discounts("second").isEmpty());
        assertEquals(-2,journeys.investigationDelta(game,player,city));
        assertEquals(0,journeys.investigationDelta(game,f.second,city));
        assertEquals(0,journeys.investigationDelta(game,player,tree));
        // 模拟同张实卡已循环回堆，重新接取产生另一任务实例，同格不叠加。
        store.changed("UPDATE game_quest_deck SET status='DECK' WHERE game_id=? AND quest_id=? AND status='DISCARD'",game,royal);
        f.accept(royal);
        f.scoped("ISOLATED_POSITION",()->f.facts.position(game,player,city,"ISOLATED_POSITION",Map.of()));
        assertEquals(List.of(),f.claim(royal).getRewardSettlement().get("specialRewards"));
        assertEquals(-2,n(discounts("first"),Long.toString(city)));
        assertEquals(1,f.count("INVESTIGATION_DIFFICULTY"));
    }

    Map<String,Object> discounts(String user){
        var view=object(json(f.games.getPlayerView(game,user).getEngineState().get("partnerReview")));
        return object(object(view.get("journey")).get("investigationDeltas"));
    }

    @Test void suppressedJourneyGivesNoSpecialOrPersistentDiscount(){
        var grants=beans.getBean(com.ariaplume.es.game.engine.review.partnerquests.PartnerQuestReviewService.class);
        f.scoped("ISOLATED_TREASURE",()->grants.grantTreasureQuest(game,player,f.id("OFFICIAL_QUEST_072")));
        long royal=accept("054");
        f.scoped("ISOLATED_POSITION",()->f.facts.position(game,player,cell("ROYAL_CITY"),"ISOLATED_POSITION",Map.of()));
        var paid=f.claim(royal).getRewardSettlement();
        assertTrue(Boolean.TRUE.equals(object(((List<?>)paid.get("plans")).get(0)).get("rewardSuppressed")));
        assertEquals(List.of(),paid.get("specialRewards"));
        assertTrue(discounts("first").isEmpty());
        assertEquals(0,f.count("INVESTIGATION_DIFFICULTY"));
        evidence("suppressed",paid);
    }

    @Test void lowMindRaceCountsActualStepsThroughLastMoveAndShowsEightOfEight(){
        var partners=new PartnerDecouplingTest();
        beans.autowireBean(partners);partners.f=f;
        partners.add("TRIXIE","ACTIVE",player);
        long race=accept("030"),home=cell("START"),away=neighbor(home);
        walk(away);assertEquals(0,f.view(race).getProgress());
        f.cycle();speed(4);
        for(int i=0;i<4;i++)walk(i%2==0?home:away);
        assertEquals(4,f.view(race).getProgress());
        f.cycle();speed(4);
        for(int i=0;i<3;i++)walk(i%2==0?home:away);
        assertEquals("IN_PROGRESS",f.view(race).getStatus());
        var req=f.request("MOVE_ONE_STEP",Map.of("targetCellId",away));
        var response=f.games.submitAction(game,req,"first");
        assertEquals(json(response),json(f.games.submitAction(game,req,"first")));
        var snapshot=f.view(race);
        assertEquals("READY_TO_SUBMIT",snapshot.getStatus());
        assertEquals(8,snapshot.getProgress());assertEquals(8,snapshot.getTargetCount());
        var objective=snapshot.getObjectives().get(0);
        assertTrue(objective.completed());
        assertEquals(8,objective.currentValue());assertEquals(8,objective.requiredValue());
        f.claim(race);
        assertEquals(8,f.view(race).getProgress());
    }

    @Test void leavingAndReturningInvalidatesStayAndUnfinishedRaceExpiresAtSecondEnd(){
        long townQuest=accept("060"),race=accept("030"),town=cell("EQUALITY_TOWN"),next=neighbor(town);
        store.changed("UPDATE game_player SET current_cell_id=? WHERE game_id=? AND id=?",next,game,player);
        walk(town);f.cycle();
        assertEquals(0,f.view(townQuest).getProgress());
        speed(2);walk(next);walk(town);f.cycle();
        assertEquals(0,f.view(townQuest).getProgress());
        assertEquals("IN_PROGRESS",f.view(race).getStatus());
        f.cycle();assertEquals("FAILED",f.view(race).getStatus());
        assertEquals("READY_TO_SUBMIT",f.view(townQuest).getStatus());
        assertEquals(0,journeys.investigationDelta(game,player,town));
        f.claim(townQuest);assertEquals(-3,journeys.investigationDelta(game,player,town));
    }

    @Test void tiedLeaderPhotoTransfersOneRealPrestigeOnlyOnce(){
        long photo=accept("064"),target=neighbor(cell("START"));
        store.changed("UPDATE game_player SET current_cell_id=?,prestige=4 WHERE game_id=? AND id=?",target,game,f.second);
        store.changed("UPDATE game_player SET prestige=4 WHERE game_id=? AND id=?",game,player);
        walk(target);
        assertEquals("READY_TO_SUBMIT",f.view(photo).getStatus());
        assertEquals(4,n(store.player(game,f.second),"prestige"));
        var req=f.request("SUBMIT_QUEST",Map.of("playerQuestId",f.instance(photo)));
        var result=f.games.submitAction(game,req,"first");
        var display=result.getRewardSettlement();
        assertEquals(f.instance(photo),n(display,"playerQuestId"));
        assertEquals(Map.of("systemGranted",0L,"transferIn",1L,"transferOut",0L,"netChange",1L,"otherChange",0L,"balanceAfter",5L),display.get("prestige"));
        assertEquals(0,n(display,"pendingClaimCount"));
        var projected=beans.getBean(com.ariaplume.es.game.publicoperation.PublicOperationProjector.class).result(result);
        assertEquals(1,((List<?>)projected.get("actualGains")).size());
        evidence("photo",display);
        assertEquals(json(result),json(f.games.submitAction(game,req,"first")));
        assertEquals(5,n(store.player(game,player),"prestige"));
        assertEquals(3,n(store.player(game,f.second),"prestige"));
        assertEquals(1,n(object(journeys.view(game,player).get("lastPhoto")),"prestigeTransferred"));
    }
    @Test void photoWithoutTransferAndJourneyLocation() {
        long photo=accept("064"),target=neighbor(cell("START"));
        store.changed("UPDATE game_player SET current_cell_id=?,prestige=7 WHERE game_id=? AND id=?",target,game,f.second);
        store.changed("UPDATE game_player SET prestige=7 WHERE game_id=? AND id=?",game,player);
        walk(target);
        store.changed("UPDATE game_player SET prestige=0 WHERE game_id=? AND id=?",game,f.second);
        var result=f.claim(photo).getRewardSettlement();
        var value=object(result.get("prestige"));
        assertEquals(0,n(value,"transferIn"));assertEquals(0,n(value,"netChange"));assertEquals(7,n(value,"balanceAfter"));
        evidence("photo-zero",result);
        var quest=store.admitted(game,ResourceKind.QUEST,f.id("OFFICIAL_QUEST_057"));
        assertEquals("骏鹰王国（I7）",s(quest,"location_text"));
        assertEquals("HIPPOGRIFF_KINGDOM",s(quest,"required_cell_tag"));
        if(Boolean.getBoolean("es.display.audit")){
            var catalog=new java.util.LinkedHashMap<String,Object>();
            for(var kind:ResourceKind.values())if(kind!=ResourceKind.EDGE)catalog.put(kind.name(),store.configs(game,kind,true));
            evidence("catalog",catalog);
        }
    }
    static void evidence(String name,Object value){
        if(!Boolean.getBoolean("es.display.audit"))return;
        try{
            var dir=java.nio.file.Files.createDirectories(java.nio.file.Path.of("target","display-audit"));
            java.nio.file.Files.writeString(dir.resolve(name+".json"),json(value));
        }catch(java.io.IOException e){throw new java.io.UncheckedIOException(e);}
    }
}
