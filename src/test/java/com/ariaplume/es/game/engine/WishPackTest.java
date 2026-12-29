package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.review.ReviewSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import javax.sql.DataSource;
import java.util.*;

import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 未审核 UNREVIEWED_LOCAL：沿用偷窃专项的原入口及确定性服务器骰源，只允许内存 H2。
@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000",
        "es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class WishPackTest {
    @TestConfiguration static class Database {
        @Bean @Primary DataSource isolated() throws Exception {
            if(!Objects.toString(System.getenv("ES_ENGINE_V2_MYSQL_URL"),"").isBlank())
                throw new IllegalStateException("心想事成之书专项仅允许隔离 H2");
            var ds=EngineTestDatabase.create();
            if(!(ds instanceof org.h2.jdbcx.JdbcDataSource h2) || !h2.getURL().startsWith("jdbc:h2:mem:"))
                throw new IllegalStateException("拒绝非内存 H2");
            return ds;
        }
    }

    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineStore store;
    @Autowired ReviewSupport support;
    @MockitoBean CurrentUserProvider users;
    private final Core9TheftTest t=new Core9TheftTest();
    private EngineQuests038042IntegrationTest f;

    @BeforeEach void init(){
        beans.autowireBean(t);
        t.users=users;
        t.init();
        f=t.f;
    }

    private long grant(long item){
        f.scoped("FIXTURE_GRANT",()->support.grantItem(f.game,f.first,item,"WISH_FIXTURE"));
        return n(store.one("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND item_id=? AND location='HAND'",
                f.game,f.first,item),"id");
    }
    private Map<String,Object> target(String type){
        return ((List<?>)t.theft.availability(f.game,f.first).get("targets")).stream().map(EngineStore::object)
                .filter(row->type.equals(s(row,"targetType"))).findFirst().orElseThrow();
    }
    private void abandonSelection(){
        var head=f.rewards.head(f.game);
        assertEquals("THEFT_SELECTION",s(head,"kind"));
        f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"abandon",true));
    }
    private List<Map<String,Object>> usages(){
        return store.rows("SELECT result_json FROM game_phase_execution WHERE game_id=? AND phase='EVENT' "+
                "AND effect_code LIKE 'WISH_BOOK:%' AND status='DONE'",f.game);
    }

    @Test void firstSuccessIsFreeThenPhysicalBookPaysExactlyOnce(){
        t.givePartner("ACTIVE");
        long book=grant(1037);
        long card=n(store.one("SELECT item_card_id FROM player_item WHERE id=?",book),"item_card_id");
        int mind=t.attributes.calculate(f.game,f.first).lowestMind();
        f.act("EQUIP_ITEM",Map.of("playerItemId",book));
        assertEquals(mind-2,t.attributes.calculate(f.game,f.first).lowestMind());
        t.duel("PLAYER_PARTNER");
        assertEquals(n(t.active(),"id"),n(object(f.event("THEFT_STARTED").getMetadata()),"theftId"));
        assertTrue(usages().isEmpty());
        abandonSelection();
        f.cycle();
        assertEquals("TARGET_COOLDOWN",target("PLAYER_PARTNER").get("unavailableReasonCode"));
        f.cycle();
        f.act("UNEQUIP_ITEM",Map.of("playerItemId",book));
        assertEquals("PARTNER_THEFT_SUCCESS_LIMIT",target("PLAYER_PARTNER").get("unavailableReasonCode"));
        assertThrows(BusinessException.class,()->t.start("PLAYER_PARTNER"));
        f.act("EQUIP_ITEM",Map.of("playerItemId",book));
        assertEquals(true,target("PLAYER_PARTNER").get("canExecute"));
        t.start("PLAYER_PARTNER");
        long theft=n(t.active(),"id");
        t.draw("second",1);
        t.draw("first",6);
        t.confirm("first");
        assertTrue(usages().isEmpty());
        var defense=t.current("second");
        var body=t.body(defense);
        var receipt=f.checks.confirm(f.game,defense.getCheckId(),body,"second");
        assertEquals(json(receipt),json(f.checks.confirm(f.game,defense.getCheckId(),body,"second")));
        assertEquals(1,usages().size());
        var proof=object(usages().get(0).get("result_json"));
        assertEquals(card,n(proof,"gameItemCardId"));
        assertEquals(theft,n(proof,"theftId"));
        abandonSelection();
        f.cycle();
        f.cycle();
        f.act("UNEQUIP_ITEM",Map.of("playerItemId",book));
        f.act("EQUIP_ITEM",Map.of("playerItemId",book));
        assertEquals("PARTNER_THEFT_SUCCESS_LIMIT",target("PLAYER_PARTNER").get("unavailableReasonCode"));
        assertThrows(BusinessException.class,()->t.start("PLAYER_PARTNER"));
        assertEquals(true,target("PLAYER_COINS").get("canExecute"));
        assertEquals(2,f.count("THEFT_STARTED"));
    }

    @Test void effectiveHandBookSurvivesFailureWithoutSpending(){
        t.givePartner("ACTIVE");
        long book=grant(1037);
        t.duel("PLAYER_PARTNER");
        abandonSelection();
        f.cycle();
        f.cycle();
        long machine=f.give(1006,f.first);
        f.act("EQUIP_ITEM",Map.of("playerItemId",machine));
        assertEquals(true,target("PLAYER_PARTNER").get("canExecute"));
        f.act("UNEQUIP_ITEM",Map.of("playerItemId",machine));
        assertEquals("PARTNER_THEFT_SUCCESS_LIMIT",target("PLAYER_PARTNER").get("unavailableReasonCode"));
        t.firstPartner("DOCTOR_HOOVES");
        assertEquals(true,target("PLAYER_PARTNER").get("canExecute"));
        t.start("PLAYER_PARTNER");
        t.draw("second",6);
        t.draw("first",1);
        t.confirm("second");
        var receipt=t.confirm("first");
        assertEquals(false,object(receipt.getTheft().get("result")).get("success"));
        assertTrue(usages().isEmpty());
        assertEquals("HAND",s(store.one("SELECT location FROM player_item WHERE id=?",book),"location"));
    }

    @Test void locationUsesFrozenQuestAndScepterDeltaButDuelHasNoDifficulty(){
        f.accept(f.id("OFFICIAL_QUEST_005"));
        f.accept(f.id("OFFICIAL_QUEST_063"));
        f.cycle();
        f.at("SHOP");
        assertEquals(2,n(target("SHOP"),"reviewDifficultyModifier"));
        assertEquals(10,n(target("SHOP"),"difficulty"));
        f.act("EQUIP_ITEM",Map.of("playerItemId",grant(1034)));
        f.at("WEATHER_FACTORY");
        assertEquals(0,n(target("PLAYER_COINS"),"reviewDifficultyModifier"));
        assertNull(target("PLAYER_COINS").get("difficulty"));
        var work=target("WORK");
        assertEquals(1,n(work,"reviewDifficultyModifier"));
        assertEquals(8,n(work,"difficulty"));
        t.h.randomPoint.set(6);
        var check=t.start("WORK");
        assertEquals(1,n(check.getPreparation(),"reviewDifficultyModifier"));
        assertEquals(8,check.getDifficulty());
        assertEquals(true,object(t.confirm("first").getTheft().get("result")).get("success"));
        assertTrue(usages().isEmpty());
    }
}
