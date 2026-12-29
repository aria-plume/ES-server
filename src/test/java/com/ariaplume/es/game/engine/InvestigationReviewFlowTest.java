package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.check.EngineServerDice;
import com.ariaplume.es.game.engine.partner.PartnerTeam;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.review.ReviewSupport;
import com.ariaplume.es.game.engine.review.boss.BossReviewService;
import com.ariaplume.es.game.engine.review.investigation.InvestigationReviewService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 复用仅内存 H2 的入口，控制局内实卡顺序和服务端随机源，不改模板或模拟判定结果。
@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000",
        "es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
@Import(Core9CloudTokenTest.Database.class)
class InvestigationReviewFlowTest {
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineStore store;
    @Autowired ReviewSupport grants;
    @Autowired InvestigationReviewService investigation;
    @Autowired BossReviewService bosses;
    @Autowired PartnerTeam team;
    @Autowired EngineAttributes attributes;
    @MockitoBean CurrentUserProvider users;
    private final Core9HongFangIntegrationTest h=new Core9HongFangIntegrationTest();
    private final EngineQuests038042IntegrationTest f=h.f;
    private long game,player;

    @BeforeEach void start() {
        beans.autowireBean(h);
        h.users=users;
        h.start();
        h.randomPoint.set(6);
        game=f.game;
        player=f.first;
    }

    private long template(ResourceKind kind,String field,String code) {
        return n(store.configs(game,kind,true).stream().filter(c->code.equals(s(c,field))).findFirst().orElseThrow(),"id");
    }
    private void give(String code) {
        long id=template(ResourceKind.PARTNER,"partner_code",code);
        f.scoped("FIXTURE_PARTNER",()->grants.grantPartner(game,player,id,"FIXTURE_PARTNER"));
    }
    private void first(DeckKind kind,String code) {
        long id=template(kind.resource,kind==DeckKind.TREASURE?"card_code":"partner_code",code);
        store.jdbc().update("UPDATE "+kind.table+" SET deck_position=deck_position+1000 WHERE game_id=? AND card_status='DECK'",game);
        store.changed("UPDATE "+kind.table+" SET deck_position=0 WHERE game_id=? AND "+kind.configColumn+"=? AND card_status='DECK'",game,id);
    }
    private long value(String key) {return n(store.player(game,player),key);}
    private List<Map<String,Object>> choices(String source) {
        var head=f.rewards.head(game);
        assertNotNull(head);
        assertEquals(source,s(head,"source_type"));
        return objects(head.get("candidates_json"));
    }
    private void select(long id) {
        var request=f.request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(f.rewards.head(game),"id"),"cardId",id));
        var result=f.games.submitAction(game,request,"first");
        assertEquals(json(result),json(f.games.submitAction(game,request,"first")));
    }

    @Test void investigationSettlesOnlyAfterServerConfirmationAndBindsOneRealCard() {
        give("TWILIGHT_SPARKLE");
        give("SHINING_ARMOR");
        f.cycle();
        first(DeckKind.TREASURE,"INV_PARTNER_AUTUMN_BLAZE");
        f.at("ROYAL_CITY");
        long before=value("prestige"), cost=value("current_social_points");
        assertThrows(BusinessException.class,()->f.act("INVESTIGATE",Map.of("attributeType","STRENGTH","success",true)));
        var check=f.act("INVESTIGATE",Map.of("attributeType","STRENGTH","diceProtocol",EngineServerDice.PROTOCOL)).getPendingCheck();
        assertEquals("ROLLED",check.getDiceState());
        assertEquals(10,check.getDifficulty());
        assertEquals(cost,check.getSocialCost().longValue());
        assertEquals(0,value("current_social_points"));
        assertEquals(0,f.count("INVESTIGATION_SUCCESS"));
        assertNull(f.rewards.head(game));
        var confirm=h.body(check);
        var response=f.checks.confirm(game,check.getCheckId(),confirm,"first");
        assertTrue(response.getCheckResult().getSuccess());
        assertEquals(json(response),json(f.checks.confirm(game,check.getCheckId(),confirm,"first")));
        assertEquals(1,f.count("INVESTIGATION_SUCCESS"));
        assertEquals(before+2,value("prestige"));
        var card=choices("INVESTIGATION").get(0);
        assertEquals("INV_PARTNER_AUTUMN_BLAZE",s(card,"cardCode"));
        assertFalse(json(investigation.view(game,f.second)).contains("AUTUMN_BLAZE"));
        assertThrows(BusinessException.class,()->f.act("RESOLVE_TURN_START_EFFECT",Map.of(
                "rewardId",n(f.rewards.head(game),"id"),"cardId",n(card,"cardId"),"starswirlReward","COINS")));
        select(n(card,"cardId"));
        assertEquals(1,f.count("INVESTIGATION_CARD_RESOLVED"));
        assertEquals("RESOLVED",s(store.one("SELECT card_status FROM game_investigation_card WHERE game_id=? "+
                "AND owner_player_id=? AND id=?",game,player,n(card,"cardId")),"card_status"));
        assertEquals(3,team.current(game,player).capacity());
        f.cycle();
        assertEquals(5,team.current(game,player).capacity());
        assertTrue(attributes.calculate(game,player).highest().get("social")>=6);
        assertNotNull(investigation.reason(game,player,"INVESTIGATE"));
    }

    @Test void cadanceReturnsTwoAndFamilyRequiresThreeDistinctMembersOnce() {
        give("PRINCESS_CADANCE");
        give("FLURRY_HEART");
        first(DeckKind.TREASURE,"INV_ITEM_HARMONY_SOURCE");
        store.changed("UPDATE game_player SET prestige=9 WHERE game_id=? AND id=?",game,f.second);
        long before=value("prestige");
        f.cycle();
        var cards=choices("CADANCE_TREASURE");
        assertEquals(3,cards.size());
        select(n(cards.get(0),"cardId"));
        assertNull(f.rewards.head(game));
        assertEquals(before,value("prestige"));
        assertEquals(1,f.count("QUEST_ACCEPTED"));
        for (var card:cards.subList(1,3))
            assertNotNull(store.optional("SELECT id FROM game_investigation_card WHERE game_id=? AND id=? "+
                    "AND owner_player_id IS NULL AND card_status='DECK' AND deck_position IS NOT NULL",game,n(card,"cardId")));
        give("SHINING_ARMOR");
        f.cycle();
        assertEquals(9,value("prestige"));
        store.changed("UPDATE game_player SET prestige=12 WHERE game_id=? AND id=?",game,f.second);
        f.cycle();
        assertEquals(9,value("prestige"));
        assertEquals(1,store.rows("SELECT id FROM game_phase_execution WHERE game_id=? AND player_id=? "+
                "AND effect_code='SKILL_ONCE:BOND:ROYAL_FAMILY_MATCH_HIGHEST_PRESTIGE'",game,player).size());
        assertNull(f.rewards.head(game));
    }

    @Test void separateLyraBonBonAwardsAndRoyalSubstituteCannotTurnFailureIntoTreasure() {
        give("LYRA");
        give("BON_BON");
        give("FLASH_SENTRY");
        give("PRINCESS_CELESTIA");
        long coins=value("coins"), prestige=value("prestige");
        f.cycle();
        assertEquals(coins+3,value("coins"));
        assertEquals(prestige+2,value("prestige"));
        f.at("ROYAL_CITY");
        long cell=value("current_cell_id");
        store.changed("UPDATE game_cell_runtime SET investigation_available=0 WHERE game_id=? AND cell_id=?",game,cell);
        assertEquals(2,n(investigation.view(game,player),"socialCost"));
        long before=value("current_social_points");
        h.randomPoint.set(1);
        var check=f.act("INVESTIGATE",Map.of("attributeType","STRENGTH")).getPendingCheck();
        assertEquals(11,check.getDifficulty());
        assertEquals(before-2,value("current_social_points"));
        assertFalse(h.confirm(check).getCheckResult().getSuccess());
        assertEquals(1,f.count("INVESTIGATION_FAILED"));
        assertNull(f.rewards.head(game));
        f.cycle();
        assertEquals(coins+3,value("coins"));
        assertEquals(prestige+2,value("prestige"));
    }

    @Test void thoraxExtraDrawReturnsOnlyUnselectedCardsAndReplacesItsOwnInstance() {
        give("THORAX");
        first(DeckKind.PARTNER,"COZY_GLOW");
        first(DeckKind.PARTNER,"STARLIGHT_GLIMMER");
        f.cycle();
        var cards=choices("THORAX_REPLACE");
        assertEquals(4,cards.size());
        assertEquals("COZY_GLOW",s(cards.get(1),"partnerCode"));
        select(n(cards.get(0),"cardId"));
        assertEquals(1,store.rows("SELECT id FROM player_partner WHERE game_id=? AND player_id=? AND status='DISMISSED'",game,player).size());
        assertNotNull(store.optional("SELECT id FROM player_partner WHERE game_id=? AND player_id=? AND partner_card_id=? "+
                "AND status='PENDING_ACTIVE'",game,player,n(cards.get(0),"cardId")));
        for (var card:cards.subList(1,4))
            assertNotNull(store.optional("SELECT id FROM game_partner_card WHERE game_id=? AND id=? AND card_status='DECK' "+
                    "AND owner_player_id IS NULL",game,n(card,"cardId")));
    }

    @Test void starswirlReturnsOriginalShadowCardAndOnlyActualClaimActivatesBoss() {
        give("STARSWIRL");
        give("SHINING_ARMOR");
        give("FLASH_SENTRY");
        f.cycle();
        store.changed("UPDATE game_player SET current_social_points=4 WHERE game_id=? AND id=?",game,player);
        long coins=value("coins");
        first(DeckKind.TREASURE,"INV_BOSS_SHADOW_LOCK");
        f.at("ROYAL_CITY");
        var check=f.act("INVESTIGATE",Map.of("attributeType","MAGIC")).getPendingCheck();
        assertEquals(8,check.getAttributeValue());
        assertTrue(h.confirm(check).getCheckResult().getSuccess());
        var card=choices("INVESTIGATION").get(0);
        f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(f.rewards.head(game),"id"),
                "cardId",n(card,"cardId"),"starswirlReward","COINS"));
        assertEquals(coins+10,value("coins"));
        assertFalse(bosses.owns(game,player,"SHADOW_LOCK"));
        assertEquals(0,f.count("INVESTIGATION_CARD_RESOLVED"));
        first(DeckKind.TREASURE,"INV_BOSS_SHADOW_LOCK");
        f.at("OLD_CASTLE");
        assertTrue(h.confirm(f.act("INVESTIGATE",Map.of("attributeType","MAGIC")).getPendingCheck()).getCheckResult().getSuccess());
        assertEquals(n(card,"cardId"),n(choices("INVESTIGATION").get(0),"cardId"));
        select(n(card,"cardId"));
        assertFalse(bosses.owns(game,player,"SHADOW_LOCK"));
        var normal=object(bosses.view(game,player).get("shadowForm"));assertEquals("NORMAL",s(normal,"stage"));assertEquals(0,n(normal,"thefts"));
        assertEquals(0,f.count("BOSS_RELEASED"));
        assertEquals(1,f.count("INVESTIGATION_CARD_RESOLVED"));
    }

    @Test void rockhoofKeepsBothSlotsAndSwapsExactlyOnceWithStarswirl() {
        give("ROCKHOOF");
        give("STARSWIRL");
        f.cycle();
        assertEquals(2,team.current(game,player).used());
        assertEquals(0,team.current(game,player).partners());
        long old=f.give(1017,player), retained=f.give(1010,player);
        long physical=n(store.one("SELECT item_card_id FROM player_item WHERE game_id=? AND id=?",game,old),"item_card_id");
        f.act("DISCARD_ITEM",Map.of("playerItemId",old));
        var choice=choices("ROCKHOOF_SWAP").stream().filter(c->n(c,"payPlayerItemId")==retained).findFirst().orElseThrow();
        select(n(choice,"cardId"));
        assertNull(f.rewards.head(game));
        assertNotNull(store.optional("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND item_card_id=? "+
                "AND location='HAND'",game,player,physical));
        assertEquals("DISCARD",s(store.one("SELECT location FROM player_item WHERE game_id=? AND id=?",game,retained),"location"));
    }
}
