package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.review.contracts.ContractQuests;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import javax.sql.DataSource;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 未审核 UNREVIEWED_LOCAL：仅隔离内存库，夹具安排手牌、位置和余额，实际行为走原操作入口。
@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000",
        "es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class ContractPackTest {
    @TestConfiguration static class Fixture {
        @Bean @Primary DataSource contractSource() throws Exception {
            if(!System.getenv().getOrDefault("ES_ENGINE_V2_MYSQL_URL","").isBlank())
                throw new IllegalStateException("规则组仅允许隔离 H2");
            var ds=EngineTestDatabase.create();
            try(var connection=ds.getConnection()){
                if(!connection.getMetaData().getURL().startsWith("jdbc:h2:mem:"))
                    throw new IllegalStateException("非隔离内存库");
            }
            return ds;
        }
    }
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineStore store;
    @Autowired ContractQuests contracts;
    @Autowired EngineAttributes attributes;
    @MockitoBean CurrentUserProvider users;
    private final Core9HongFangIntegrationTest dice=new Core9HongFangIntegrationTest();
    private final EngineQuests038042IntegrationTest f=dice.f;
    private Object originalRandom;

    @BeforeEach void init(){
        beans.autowireBean(dice);
        dice.users=users;
        originalRandom=ReflectionTestUtils.getField(dice.dice,"random");
        dice.start();
    }
    @AfterEach void restore(){
        if(originalRandom!=null)ReflectionTestUtils.setField(dice.dice,"random",originalRandom);
    }
    private long accept(String code){
        long id=f.id("OFFICIAL_QUEST_"+code);
        f.accept(id);
        return id;
    }
    private long balance(String name){return n(store.player(f.game,f.first),name);}
    private void assertMind(int highest,int lowest){
        var current=attributes.calculate(f.game,f.first);
        assertEquals(highest,current.highest().get("mind").intValue());
        assertEquals(lowest,current.lowestMind());
    }
    private void pay(long quest){f.act("PAY_QUEST_RESOURCE",Map.of("questId",quest));}
    private void exchange(String direction){f.act("RESOURCE_EXCHANGE",Map.of("direction",direction,"groups",1));}

    @Test void countOnlyConfirmedEffectiveDiceAndClearDifficultyOnRealArrival(){
        var roster=new PartnerDecouplingTest();
        beans.autowireBean(roster);roster.f=f;
        roster.add("SWEETIE_BELLE","ACTIVE",f.first);
        var original=attributes.calculate(f.game,f.first);
        long winter=accept("005"),anger=accept("063");
        assertEquals(2,contracts.difficultyDelta(f.game,f.first));
        assertEquals(0,contracts.difficultyDelta(f.game,f.second));
        assertMind(original.highest().get("mind")-2,original.lowestMind()-2);
        var check=dice.prepare("WORK");
        var frozen=object(dice.pending.selectById(check.getCheckId()).getPreparationJson());
        assertEquals(2,n(frozen,"reviewDifficultyModifier"));
        var waiting=dice.reroll(check);
        dice.randomPoint.set(3);
        dice.draw(waiting);
        var fixed=f.act("USE_CHARACTER_SKILL",Map.of()).getPendingCheck();
        assertEquals(0,f.view(winter).getProgress());
        var request=dice.body(fixed);
        var paid=f.checks.confirm(f.game,fixed.getCheckId(),request,"first");
        assertEquals(6,paid.getEffectiveDice());
        assertEquals(json(paid),json(f.checks.confirm(f.game,fixed.getCheckId(),request,"first")));
        assertEquals(6,f.view(winter).getProgress());
        long castle=n(store.configs(f.game,ResourceKind.CELL,true).stream().filter(c->tag(c,"TWILIGHT_CASTLE")).findFirst().orElseThrow(),"id");
        var edge=store.configs(f.game,ResourceKind.EDGE,true).stream().filter(e->n(e,"to_cell_id")==castle
                && "NORMAL".equals(s(e,"edge_type")) && n(e,"passable")==1).findFirst().orElseThrow();
        store.changed("UPDATE game_player SET current_cell_id=? WHERE game_id=? AND id=?",n(edge,"from_cell_id"),f.game,f.first);
        f.act("MOVE_ONE_STEP",Map.of("targetCellId",castle));
        assertEquals("READY_TO_SUBMIT",f.view(anger).getStatus());
        assertMind(original.highest().get("mind"),original.lowestMind());
        assertEquals(1,contracts.difficultyDelta(f.game,f.first));
        dice.randomPoint.set(6);
        dice.confirm(dice.prepare("WORK"));
        assertEquals(12,f.view(winter).getProgress());
        assertEquals("READY_TO_SUBMIT",f.view(winter).getStatus());
        assertEquals(0,contracts.difficultyDelta(f.game,f.first));
    }

    @Test void trainingRequiresRealPaymentAndFailedTheftCountsAtLaunch(){
        var original=attributes.calculate(f.game,f.first);
        int high=original.highest().get("mind"),low=original.lowestMind();
        long theft=accept("008"),training=accept("024");
        assertMind(high-2,low-2);
        f.at("PONYVILLE_SHOP");
        store.changed("UPDATE game_player SET coins=1 WHERE game_id=? AND id=?",f.game,f.first);
        assertThrows(BusinessException.class,()->pay(training));
        assertEquals(1,balance("coins"));assertEquals(0,f.view(training).getProgress());
        assertMind(high-2,low-2);
        store.changed("UPDATE game_player SET coins=2 WHERE game_id=? AND id=?",f.game,f.first);
        pay(training);
        assertEquals(0,balance("coins"));assertEquals("READY_TO_SUBMIT",f.view(training).getStatus());
        assertMind(high-1,low-1);
        f.cycle();
        f.at("WEATHER_FACTORY");
        dice.randomPoint.set(1);
        var check=f.act("STEAL",Map.of("targetType","WORK","attributeType","SPEED")).getPendingCheck();
        assertEquals("READY_TO_SUBMIT",f.view(theft).getStatus());
        assertMind(high,low);
        dice.confirm(check);
        assertEquals(0,n(store.one("SELECT success FROM game_theft WHERE game_id=? AND attacker_check_id=?",f.game,check.getCheckId()),"success"));
        assertEquals(1,f.view(theft).getProgress());
    }

    @Test void trainingLocationConditionRefreshesAfterRealMove(){
        long training=accept("024");
        store.changed("UPDATE game_player SET coins=5 WHERE game_id=? AND id=?",f.game,f.first);
        var before=f.games.getPlayerQuests(f.game,f.first,"first").getQuests().get(0);
        assertEquals("集市",before.getLocationText());
        var beforeLocation=before.getConditions().stream().filter(c->"CURRENT_LOCATION".equals(c.conditionKey())).findFirst().orElseThrow();
        assertEquals("当前位于任务指定地点",beforeLocation.text());
        assertFalse(beforeLocation.satisfied());
        var beforeAction=f.games.getAvailableActions(f.game,f.first,"first").stream().filter(a->"PAY_QUEST_RESOURCE".equals(a.getActionType())).findFirst().orElseThrow();
        assertFalse(beforeAction.getAvailable());
        assertEquals("未到达任务指定地点",beforeAction.getReason());

        long market=n(store.configs(f.game,ResourceKind.CELL,true).stream().filter(c->n(c,"id")==100009 && tag(c,"SHOP") && tag(c,"PONYVILLE_SHOP")).findFirst().orElseThrow(),"id");
        f.act("MOVE_ONE_STEP",Map.of("targetCellId",market));

        var queried=f.games.getPlayerQuests(f.game,f.first,"first").getQuests().get(0);
        var afterLocation=queried.getConditions().stream().filter(c->"CURRENT_LOCATION".equals(c.conditionKey())).findFirst().orElseThrow();
        assertEquals("当前位于任务指定地点",afterLocation.text());
        assertTrue(afterLocation.satisfied());
        var afterAction=f.games.getAvailableActions(f.game,f.first,"first").stream().filter(a->"PAY_QUEST_RESOURCE".equals(a.getActionType())).findFirst().orElseThrow();
        assertTrue(afterAction.getAvailable());
        assertNull(afterAction.getReason());
        pay(training);
        assertEquals(3,balance("coins"));
        assertEquals("READY_TO_SUBMIT",f.view(training).getStatus());
    }

    @Test void exchangeRequiresMatchingDirectionAndDoesNotPayTheExchangeTwice(){
        long vegas=accept("028"),highClass=accept("029");
        store.changed("UPDATE game_player SET coins=10,prestige=5 WHERE game_id=? AND id=?",f.game,f.first);
        f.at("LAS_PEGASUS");
        assertThrows(BusinessException.class,()->pay(vegas));
        exchange("COINS_TO_PRESTIGE");
        assertEquals(0,f.view(vegas).getProgress());assertEquals(0,f.view(highClass).getProgress());
        exchange("PRESTIGE_TO_COINS");
        assertEquals(10,balance("coins"));assertEquals(5,balance("prestige"));
        assertEquals("READY_TO_SUBMIT",f.view(vegas).getStatus());
        f.at("HIGH_CLASS_PLACE");
        assertThrows(BusinessException.class,()->pay(highClass));
        exchange("COINS_TO_PRESTIGE");
        assertEquals("READY_TO_SUBMIT",f.view(highClass).getStatus());
        assertEquals(7,balance("coins"));assertEquals(6,balance("prestige"));
        assertNull(f.rewards.head(f.game));
        for(long quest:List.of(vegas,highClass)){
            long before=balance("prestige");
            f.claim(quest);
            assertEquals(7,balance("coins"));assertEquals(before+2,balance("prestige"));
            var head=f.rewards.head(f.game);
            assertEquals("ITEM",s(head,"kind"));assertEquals(f.instance(quest),n(head,"source_id"));
            assertEquals(1,objects(head.get("candidates_json")).size());
            f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"abandon",true));
            assertNull(f.rewards.head(f.game));
        }
    }
}
