package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.attribute.AttributeCalculator;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.check.EngineServerDice;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.review.ReviewSupport;
import com.ariaplume.es.game.engine.review.relics.RelicEffects;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// UNREVIEWED_LOCAL：复用非空 MySQL 环境即拒绝且校验 jdbc:h2:mem 的夹具，只由总成执行。
@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000",
        "es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
@Import(Core9CloudTokenTest.Database.class)
class RelicPackTest {
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineStore store;
    @Autowired EngineAttributes attributes;
    @Autowired RelicEffects relics;
    @Autowired ReviewSupport grants;
    @MockitoBean CurrentUserProvider users;
    private final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    private long game,player;

    @BeforeEach void start() {
        beans.autowireBean(f);
        f.users=users;
        f.start();
        game=f.game;
        player=f.first;
    }

    private long value(String key){return n(store.player(game,player),key);}
    private long give(long id) {
        var card=store.one("SELECT * FROM game_item_card WHERE game_id=? AND item_id=?",game,id);
        assertEquals("SPECIAL_AVAILABLE",s(card,"card_status"));
        assertNull(card.get("deck_position"));
        f.scoped("RELIC_FIXTURE",()->grants.grantItem(game,player,id,"INVESTIGATION"));
        return n(store.one("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND item_card_id=? AND location='HAND'",
                game,player,n(card,"id")),"id");
    }

    private void replay(String action,Map<String,Object> payload) {
        var request=f.request(action,payload);
        var result=f.games.submitAction(game,request,"first");
        assertEquals(json(result),json(f.games.submitAction(game,request,"first")));
    }

    @Test void badgeConsumesCurrentSpeedOnceAndDecliningNextTurnPreservesIt() {
        long badge=give(1033), juicer=give(1038);
        f.act("EQUIP_ITEM",Map.of("playerItemId",badge));
        f.act("EQUIP_ITEM",Map.of("playerItemId",juicer));
        long coins=value("coins"),from=value("current_cell_id");
        long arrivals=f.count("ARRIVE_CELL"),departures=f.count("LEAVE_CELL");
        f.cycle();
        var head=f.rewards.head(game);
        assertEquals("RELIC_BADGE",s(head,"source_type"));
        assertEquals(badge,n(head,"source_id"));
        assertEquals(coins+2,value("coins"));
        long speed=value("current_speed_points"),reward=n(head,"id");
        assertTrue(speed>0);
        assertThrows(BusinessException.class,()->f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",reward,"cardId",from)));
        assertEquals(speed,value("current_speed_points"));
        var target=objects(head.get("candidates_json")).get(0);
        replay("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",reward,"cardId",n(target,"cardId")));
        assertEquals(n(target,"targetCellId"),value("current_cell_id"));
        assertEquals(0,value("current_speed_points"));
        assertEquals(coins+2,value("coins"));
        assertEquals(departures+1,f.count("LEAVE_CELL"));
        assertEquals(arrivals+1,f.count("ARRIVE_CELL"));
        f.cycle();
        long next=value("current_speed_points");
        f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(f.rewards.head(game),"id"),"abandon",true));
        assertEquals(next,value("current_speed_points"));
        assertEquals(coins+4,value("coins"));
        assertEquals(arrivals+1,f.count("ARRIVE_CELL"));
    }

    @Test void machineHandEquipmentUsesOneDeltaAndOriginalCheckSnapshot() {
        f.act("EQUIP_ITEM",Map.of("playerItemId",f.give(1006,player)));
        var before=attributes.calculate(game,player).highest();
        long staff=give(1034),book=give(1037);
        var after=attributes.calculate(game,player).highest();
        for (String key:AttributeCalculator.KEYS)
            assertEquals(before.get(key)+("mind".equals(key)?-1:1),after.get(key).intValue());
        assertEquals(before,attributes.calculate(game,player,Set.of(staff,book),Set.of()).highest());
        assertEquals(0,relics.difficultyDelta(game,player,Set.of(staff),Set.of()));
        assertEquals(-1,relics.difficultyDelta(game,player));
        f.at("WEATHER_FACTORY");
        var preview=f.checks.preview(game,"WORK",null,null,null,"MAGIC","first");
        assertEquals(n(preview,"baseDifficulty")-1,n(preview,"difficulty"));
        var check=f.act("WORK",Map.of("attributeType","MAGIC","diceProtocol",EngineServerDice.PROTOCOL)).getPendingCheck();
        assertEquals(n(preview,"difficulty"),check.getDifficulty().longValue());
        var request=new com.ariaplume.es.rule.check.dto.ServerDiceRequest(UUID.randomUUID().toString(),
                check.getStateVersion(),check.getAuthorizationRound());
        assertNotNull(f.checks.confirm(game,check.getCheckId(),request,"first").getCheckResult());
        assertEquals(1,f.count("CHECK_RESOLVED"));
    }

    @Test void soundSystemRejectsWrongPlaceAndOnlyQueuesRealPartnersOnce() {
        long item=give(1035);
        f.at("WEATHER_FACTORY");
        assertThrows(BusinessException.class,()->f.act("USE_SOUND_SYSTEM",Map.of("playerItemId",item)));
        for (String code:List.of("APPLEJACK","RAINBOW_DASH","TWILIGHT_SPARKLE")) {
            long id=n(store.configs(game,ResourceKind.PARTNER,true).stream()
                    .filter(c->code.equals(s(c,"partner_code"))).findFirst().orElseThrow(),"id");
            f.scoped("RELIC_FIXTURE",()->grants.grantPartner(game,player,id,"RELIC_FIXTURE"));
        }
        f.at("PARTNER_SUMMON");
        assertThrows(BusinessException.class,()->f.act("USE_ITEM",Map.of("playerItemId",item)));
        replay("USE_SOUND_SYSTEM",Map.of("playerItemId",item));
        for (String code:List.of("DJ_PON3","OCTAVIA")) {
            var head=f.rewards.head(game);
            assertEquals("REVIEW_PARTNER_GRANT",s(head,"source_type"));
            var card=objects(head.get("candidates_json")).get(0);
            assertEquals(code,s(store.admitted(game,ResourceKind.PARTNER,n(card,"partnerId")),"partner_code"));
            assertNotNull(store.optional("SELECT id FROM game_partner_card WHERE game_id=? AND id=? AND partner_id=? "+
                    "AND card_status='OFFER' AND owner_player_id=?",game,n(card,"cardId"),n(card,"partnerId"),player));
            f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"abandon",true));
        }
        assertNull(f.rewards.head(game));
        assertEquals(1,f.count("ITEM_USED"));
    }

    @Test void relicSaleRequiresShopChoiceAndConsumesOnePhysicalCard() {
        long item=give(1039);
        var choice=Map.<String,Object>of("playerItemId",item,"reward","COINS");
        f.at("PARTNER_SUMMON");
        assertThrows(BusinessException.class,()->f.act("SELL_RELIC",choice));
        f.at("SHOP");
        long social=value("current_social_points"),coins=value("coins"),prestige=value("prestige");
        assertThrows(BusinessException.class,()->f.act("SHOP_SELL_ITEM",Map.of("playerItemId",item)));
        assertThrows(BusinessException.class,()->f.act("SELL_RELIC",Map.of("playerItemId",item,"reward","BOTH")));
        replay("SELL_RELIC",choice);
        assertEquals(coins+15,value("coins"));
        assertEquals(prestige,value("prestige"));
        assertEquals(social-1,value("current_social_points"));
        assertEquals(1,f.count("ITEM_SOLD"));
        assertEquals("SPECIAL_DISCARD",s(store.one("SELECT card_status FROM game_item_card WHERE game_id=? AND item_id=1039",game),"card_status"));
        assertThrows(BusinessException.class,()->f.act("SELL_RELIC",choice));
    }
}
