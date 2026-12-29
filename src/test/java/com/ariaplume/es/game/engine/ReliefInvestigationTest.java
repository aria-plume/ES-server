package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.map.EngineMapRules;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.review.ReviewSupport;
import com.ariaplume.es.game.engine.review.partnerquests.PartnerQuestReviewService;
import com.ariaplume.es.rule.check.dto.ServerDiceRequest;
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

// UNREVIEWED_LOCAL：只用内存隔离库，安排实卡/站位/随机源为测试前置，不冒充HTTP游玩。
@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class ReliefInvestigationTest {
    @TestConfiguration static class Database {
        @Bean @Primary DataSource reliefH2()throws Exception{
            if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null)throw new IllegalStateException("仅允许隔离H2");
            var ds=EngineTestDatabase.create();try(var c=ds.getConnection()){if(!c.getMetaData().getURL().startsWith("jdbc:h2:mem:"))throw new IllegalStateException("拒绝外部库");}return ds;
        }
    }
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineStore store;
    @Autowired EngineMapRules maps;
    @Autowired EngineQueries queries;
    @Autowired ReviewSupport support;
    @Autowired PartnerQuestReviewService treasure;
    @MockitoBean CurrentUserProvider users;
    final Core9HongFangIntegrationTest h=new Core9HongFangIntegrationTest();
    final EngineQuests038042IntegrationTest f=h.f;
    @BeforeEach void start(){beans.autowireBean(h);h.users=users;h.start();h.randomPoint.set(6);}
    long cell(String code){return n(store.configs(f.game,ResourceKind.CELL,true).stream().filter(c->code.equals(s(c,"cell_code"))).findFirst().orElseThrow(),"id");}
    void at(String code){store.changed("UPDATE game_player SET current_cell_id=?,coins=0,current_social_points=0,current_speed_points=5 WHERE id=?",cell(code),f.first);}
    long value(String key){return n(store.player(f.game,f.first),key);}
    void successfulInvestigation(){
        f.scoped("ISOLATED_MAGIC",()->store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'ISOLATED_PANEL',?,'PASSIVE',0,?,0,'ACTIVE')",f.game,f.first,UUID.randomUUID().toString(),json(Map.of("magic",6))));
        f.at("INVESTIGATION");
        var c=f.act("INVESTIGATE",Map.of("attributeType","MAGIC")).getPendingCheck();
        var request=new ServerDiceRequest(UUID.randomUUID().toString(),c.getStateVersion(),c.getAuthorizationRound());
        var response=f.checks.confirm(f.game,c.getCheckId(),request,"first");assertTrue(response.getCheckResult().getSuccess());
        assertEquals(json(response),json(f.checks.confirm(f.game,c.getCheckId(),request,"first")));
        assertEquals(0,n(store.one("SELECT investigation_available FROM game_cell_runtime WHERE game_id=? AND cell_id=?",f.game,value("current_cell_id")),"investigation_available"));
    }
    List<Map<String,Object>> candidates(){return objects(f.rewards.head(f.game).get("candidates_json"));}
    @Test void normalInvestigationDrawsThreeRealCardsAndReturnsOnlyUnselected(){
        store.jdbc().update("UPDATE game_investigation_card SET deck_position=deck_position+1000 WHERE game_id=? AND card_status='DECK'",f.game);
        int order=0;for(String code:List.of("INV_ITEM_BADGE","INV_ITEM_JUICER","INV_ITEM_RELIC")){
            long template=n(store.configs(f.game,ResourceKind.TREASURE,true).stream().filter(c->code.equals(s(c,"card_code"))).findFirst().orElseThrow(),"id");
            store.changed("UPDATE game_investigation_card SET deck_position=? WHERE game_id=? AND investigation_card_id=? AND card_status='DECK'",order++,f.game,template);
        }
        successfulInvestigation();var cards=candidates();assertEquals(3,cards.size());assertEquals(3,cards.stream().map(c->n(c,"cardId")).distinct().count());
        assertEquals(3,f.count("INVESTIGATION_CARD_DRAWN"));
        var selected=cards.stream().filter(c->"ITEM".equals(s(c,"cardType"))).findFirst().orElse(cards.get(0));
        var request=f.request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(f.rewards.head(f.game),"id"),"cardId",n(selected,"cardId")));
        var response=f.games.submitAction(f.game,request,"first");assertEquals(json(response),json(f.games.submitAction(f.game,request,"first")));
        assertEquals(1,f.count("INVESTIGATION_CARD_RESOLVED"));
        for(var c:cards){var real=store.one("SELECT card_status,owner_player_id,deck_position FROM game_investigation_card WHERE id=? AND game_id=?",n(c,"cardId"),f.game);
            if(n(c,"cardId")==n(selected,"cardId")){assertEquals("RESOLVED",s(real,"card_status"));assertEquals(f.first,n(real,"owner_player_id"));}
            else{assertEquals("DECK",s(real,"card_status"));assertNull(real.get("owner_player_id"));assertNotNull(real.get("deck_position"));}}
    }
    @Test void shortDeckAbandonAndAmbassadorExceptionKeepRealCounts(){
        var ids=store.rows("SELECT id FROM game_investigation_card WHERE game_id=? AND card_status='DECK' ORDER BY id LIMIT 2",f.game).stream().map(c->n(c,"id")).toList();
        store.jdbc().update("UPDATE game_investigation_card SET card_status='RESOLVED',owner_player_id=?,deck_position=NULL WHERE game_id=? AND id NOT IN(?,?)",f.second,f.game,ids.get(0),ids.get(1));
        successfulInvestigation();assertEquals(2,candidates().size());
        f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(f.rewards.head(f.game),"id"),"abandon",true));
        assertEquals(2,n(store.one("SELECT COUNT(*) c FROM game_investigation_card WHERE game_id=? AND card_status='DECK'",f.game),"c"));
        long q=n(store.configs(f.game,ResourceKind.QUEST,true).stream().filter(c->"OFFICIAL_QUEST_069".equals(s(c,"quest_code"))).findFirst().orElseThrow(),"id");
        f.scoped("ISOLATED_GRANT",()->treasure.grantTreasureQuest(f.game,f.first,q));f.cycle();
        long another=store.configs(f.game,ResourceKind.CELL,true).stream().filter(c->tag(c,"INVESTIGATION") && n(store.one("SELECT investigation_available FROM game_cell_runtime WHERE game_id=? AND cell_id=?",f.game,n(c,"id")),"investigation_available")==1).map(c->n(c,"id")).findFirst().orElseThrow();
        store.changed("UPDATE game_player SET current_cell_id=? WHERE id=?",another,f.first);
        var c=f.act("INVESTIGATE",Map.of("attributeType","MAGIC")).getPendingCheck();f.checks.confirm(f.game,c.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),c.getStateVersion(),c.getAuthorizationRound()),"first");
        assertNull(f.rewards.head(f.game));assertEquals(2,f.count("INVESTIGATION_CARD_DRAWN"));
    }
    @Test void reliefUsesRealRailwayOnceAndDoesNotBecomeCharacterSkill(){
        at("H4");assertEquals(0,maps.railwayCoinCost(f.game,f.first));
        var targets=queries.movable(f.game,f.first,"USE_RAILWAY");assertFalse(targets.isEmpty());assertEquals("POVERTY_RELIEF",targets.get(0).getRailwayFareSource());assertEquals(0,targets.get(0).getCostCoins());
        long before=value("current_speed_points"),skills=f.count("CHARACTER_PASSIVE_USED"),publicRows=f.count("ARRIVE_CELL");
        var request=f.request("USE_RAILWAY",Map.of("targetCellId",targets.get(0).getCellId()));var response=f.games.submitAction(f.game,request,"first");
        assertEquals("POVERTY_RELIEF",response.getMovement().getRailwayFareSource());assertEquals(0,response.getMovement().getCostCoins());assertEquals(before-1,value("current_speed_points"));assertEquals(0,value("coins"));
        assertEquals(json(response),json(f.games.submitAction(f.game,request,"first")));assertEquals(before-1,value("current_speed_points"));assertEquals(skills,f.count("CHARACTER_PASSIVE_USED"));assertEquals(publicRows+1,f.count("ARRIVE_CELL"));
        at("A15");assertEquals(1,maps.railwayCoinCost(f.game,f.first));assertTrue(maps.ordinaryRegion(f.game,f.first).stream().anyMatch(c->tag(c,"WORK")));
        long version=f.version();assertThrows(BusinessException.class,()->f.act("USE_RAILWAY",Map.of("targetCellId",cell("L8"))));assertEquals(version,f.version());assertEquals(0,value("coins"));
        at("H4");assertThrows(BusinessException.class,()->f.act("USE_RAILWAY",Map.of("targetCellId",cell("A2"))));
        store.changed("UPDATE game_player SET coins=1 WHERE id=?",f.first);assertEquals(1,maps.railwayCoinCost(f.game,f.first));
    }
    @Test void saleAndFrozenQuestPreventReliefAndEggRetainsItsOwnTwoUses(){
        at("F4");assertEquals(0,maps.railwayCoinCost(f.game,f.first));f.give(1018,f.first);assertEquals(1,maps.railwayCoinCost(f.game,f.first));
        at("H4");assertEquals(0,maps.railwayCoinCost(f.game,f.first));
        store.changed("UPDATE game_player SET current_social_points=3 WHERE id=?",f.first);f.accept(f.q42);long artifact=f.give(1017,f.first);f.at("TWILIGHT_CASTLE");
        f.act("SUBMIT_QUEST_ITEM",Map.of("questId",f.q42,"playerItemId",artifact));at("H4");assertEquals(1,maps.railwayCoinCost(f.game,f.first));
        f.act("SUBMIT_QUEST",Map.of("playerQuestId",f.instance(f.q42)));at("H4");assertEquals(0,maps.railwayCoinCost(f.game,f.first));
        long egg=n(store.configs(f.game,ResourceKind.CHARACTER,true).stream().filter(c->"CHARACTER_EGG_WHITE_FREE_RAILWAY_2".equals(s(c,"skill_effect_id"))).findFirst().orElseThrow(),"id");
        store.changed("UPDATE game_player SET initial_character_id=? WHERE id=?",egg,f.first);
        at("H4");for(int i=0;i<2;i++){var targets=queries.movable(f.game,f.first,"USE_RAILWAY");var r=f.act("USE_RAILWAY",Map.of("targetCellId",targets.get(0).getCellId()));assertEquals("CHARACTER_FREE_RAILWAY",r.getMovement().getRailwayFareSource());at("H4");}
        assertEquals(2,com.ariaplume.es.game.engine.skill.SkillUsageService.used(store,f.game,f.first));assertEquals("POVERTY_RELIEF",maps.railwayFare(f.game,f.first).source());
        var target=queries.movable(f.game,f.first,"USE_RAILWAY").get(0);f.act("USE_RAILWAY",Map.of("targetCellId",target.getCellId()));assertEquals(2,com.ariaplume.es.game.engine.skill.SkillUsageService.used(store,f.game,f.first));
    }
}
