package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.game.engine.review.boss.BossReviewService;
import com.ariaplume.es.game.engine.resource.EngineDecks;
import com.ariaplume.es.rule.check.dto.ServerDiceRequest;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import javax.sql.DataSource;
import java.security.SecureRandom;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 未审核：仅一条反派入口至真实消耗/关闭链，固定骰源用于绕过恐惧随机，不伪造胜败。
@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.map-id=1","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class BossReviewLifecycleTest {
    @TestConfiguration static class Database {@Bean @Primary DataSource bossOnly()throws Exception{if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null)throw new IllegalStateException("仅隔离H2");return EngineTestDatabase.create();}}
    @Autowired AutowireCapableBeanFactory beans;@Autowired EngineStore store;@Autowired BossReviewService boss;
    @Autowired EngineDecks decks;
    @Autowired com.ariaplume.es.game.engine.turn.EnginePhases phases;
    @Autowired com.ariaplume.es.game.engine.check.EngineServerDice dice;
    @Autowired com.ariaplume.es.game.engine.review.ReviewSupport support;
    @MockitoBean CurrentUserProvider users;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    final PartnerDecouplingTest partners=new PartnerDecouplingTest();
    @BeforeEach void start(){beans.autowireBean(f);f.users=users;f.start();ReflectionTestUtils.setField(dice,"random",new SecureRandom(){@Override public int nextInt(int bound){return 5;}});}
    @Test void realStartKeyThreeChoicesReplayHarmonyAndClosedState(){
        assertEquals("RUNNING",s(store.one("SELECT status FROM game_session WHERE id=?",f.game),"status"));
        assertFalse(boss.hasVillain(f.game,f.first));assertFalse(boss.owns(f.game,f.first,"SHADOW_LOCK"));
        assertEquals(39,store.configs(f.game,com.ariaplume.es.game.engine.resource.ResourceKind.PARTNER,true).size());
        assertEquals(34,n(store.one("SELECT COUNT(*) AS total FROM game_partner_card WHERE game_id=? AND card_status='DECK'",f.game),"total"));
        assertEquals(5,n(store.one("SELECT COUNT(*) AS total FROM game_partner_card WHERE game_id=? AND card_status='SPECIAL_AVAILABLE'",f.game),"total"));
        f.at("HELL");
        // 真实实卡的隔离前置：第二位持有基础招募价6+5的伙伴，折合声望11，实际声望仍0。
        f.scoped("BOSS_WEALTH_FIXTURE",()->{for(String code:List.of("PRINCESS_CELESTIA","TWILIGHT_SPARKLE")){long partner=n(store.one("SELECT source_id FROM game_copy_partner WHERE game_id=? AND logical_code=?",f.game,code),"source_id");support.grantPartner(f.game,f.second,partner,"BOSS_WEALTH_FIXTURE");}});
        assertNotNull(boss.reason(f.game,f.first,"BOSS_OPEN"));
        long key=f.give(1032,f.first);
        f.scoped("ISOLATED_HARMONY",()->support.grantItem(f.game,f.second,1036,"ISOLATED_FIXTURE"));
        long harmony=n(store.one("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND item_id=1036 AND location='HAND'",f.game,f.second),"id");
        var open=f.request("BOSS_OPEN",Map.of("playerItemId",key));var opened=f.games.submitAction(f.game,open,"first");
        assertEquals("DISCARD",s(store.one("SELECT location FROM player_item WHERE id=?",key),"location"));
        String after=json(boss.view(f.game,f.first));assertEquals(json(opened),json(f.games.submitAction(f.game,open,"first")));assertEquals(after,json(boss.view(f.game,f.first)));
        var offer=object(boss.view(f.game,f.first).get("offer"));assertEquals(3,((List<?>)offer.get("bossCodes")).size());assertEquals(json(offer),json(boss.view(f.game,f.second).get("offer")));
        f.scoped("ISOLATED_PENDING",()->f.rewards.enqueue(f.game,f.first,"OPTIONAL","ISOLATED_BOSS_PENDING",null,List.of(Map.of("cardId",1L,"effectPayload",Map.of()))));
        assertNull(boss.actionBlock(f.game,f.first,"RESOLVE_TURN_START_EFFECT"));
        assertNotNull(boss.actionBlock(f.game,f.first,"WORK"));
        f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(f.rewards.head(f.game),"id"),"abandon",true));
        assertThrows(com.ariaplume.es.common.exception.BusinessException.class,()->f.act("BOSS_RECRUIT",Map.of("bossCode","SHADOW_LOCK")));
        assertEquals(after,json(boss.view(f.game,f.first)));
        String chosen=((List<?>)offer.get("bossCodes")).stream().map(Object::toString).filter(code->!code.equals("NIGHTMARE_MOON")).findFirst().orElseThrow();f.act("BOSS_RECRUIT",Map.of("bossCode",chosen));assertTrue(boss.owns(f.game,f.first,chosen));
        assertFalse(object(boss.view(f.game,f.second).get("active")).containsKey("infiltration"));
        assertThrows(com.ariaplume.es.common.exception.BusinessException.class,()->f.act("BOSS_OPEN",Map.of()));
        store.changed("UPDATE game_player SET current_cell_id=? WHERE game_id=? AND id=?",n(store.player(f.game,f.first),"current_cell_id"),f.game,f.second);
        f.act("END_TURN",Map.of());
        var check=f.checks.get(f.game,"second");if(check!=null){if(Boolean.TRUE.equals(check.getCanDraw()))f.checks.draw(f.game,check.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),check.getStateVersion(),check.getAuthorizationRound()),"second");check=f.checks.get(f.game,"second");f.checks.confirm(f.game,check.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),check.getStateVersion(),check.getAuthorizationRound()),"second");}
        long prestigeBefore=n(store.player(f.game,f.second),"prestige"),coinsBefore=n(store.player(f.game,f.second),"coins"),ownerCoins=n(store.player(f.game,f.first),"coins");
        var use=f.request("BOSS_USE_HARMONY",Map.of("playerItemId",harmony));use.setPlayerId(f.second);var closed=f.games.submitAction(f.game,use,"second");
        assertFalse(boss.owns(f.game,f.first,chosen));assertEquals("DISCARD",s(store.one("SELECT location FROM player_item WHERE id=?",harmony),"location"));
        long prestige=n(store.player(f.game,f.second),"prestige");assertEquals(prestigeBefore+10+(chosen.equals("KING_SOMBRA")?0:chosen.equals("QUEEN_CHRYSALIS")?2:3),prestige);if(chosen.equals("KING_SOMBRA")){assertEquals(coinsBefore+ownerCoins,n(store.player(f.game,f.second),"coins"));assertEquals(0,n(store.player(f.game,f.first),"coins"));}assertEquals(json(closed),json(f.games.submitAction(f.game,use,"second")));assertEquals(prestige,n(store.player(f.game,f.second),"prestige"));assertEquals(chosen.equals("KING_SOMBRA")?coinsBefore+ownerCoins:coinsBefore,n(store.player(f.game,f.second),"coins"));
        var end=f.request("END_TURN",Map.of());end.setPlayerId(f.second);f.games.submitAction(f.game,end,"second");
        // 隔离前置通过真实牌堆耗尽回收唯一钥匙，不补造第二张实卡。
        f.scoped("ISOLATED_RECYCLE_KEY",()->{
            var cards=decks.lifecycle().draw(f.game,com.ariaplume.es.game.engine.resource.DeckKind.ITEM,100,f.first,"ISOLATED_FIXTURE");
            var recycled=cards.stream().filter(c->n(c,"item_id")==1032).findFirst().orElseThrow();
            f.inventory.acquireItem(f.game,f.first,n(recycled,"id"),1032,"PENDING","ISOLATED_FIXTURE");
            decks.lifecycle().returnCandidates(f.game,com.ariaplume.es.game.engine.resource.DeckKind.ITEM,cards.stream().filter(c->n(c,"item_id")!=1032).map(c->n(c,"id")).toList(),"PENDING",f.first,"ISOLATED_FIXTURE");
        });
        long secondKey=n(store.one("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND item_id=1032 AND location='HAND'",f.game,f.first),"id");
        f.act("BOSS_OPEN",Map.of("playerItemId",secondKey));var next=object(boss.view(f.game,f.first).get("offer"));assertFalse(((List<?>)next.get("bossCodes")).contains(chosen));
        f.act("BOSS_CANCEL",Map.of());assertFalse(boss.view(f.game,f.first).containsKey("offer"));
    }

    // 仅隔离前置选择反派状态；START、原权威确认和双人权限都经生产入口。
    private void villain(String code){
        var row=store.one("SELECT * FROM game_runtime_effect WHERE game_id=? AND source_code='REVIEW_BOSS' AND source_key='STATE'",f.game);
        var state=object(row.get("payload_json"));
        state.put("active",Map.of("code",code,"owner",f.second,"configuration",object(state.get("definitions")).get(code),"progress",Map.of()));
        store.changed("UPDATE game_runtime_effect SET payload_json=? WHERE id=?",json(state),n(row,"id"));
    }
    private void confirm(String auth){var c=f.checks.get(f.game,auth);assertNotNull(c);f.checks.confirm(f.game,c.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),c.getStateVersion(),c.getAuthorizationRound()),auth);}
    @Test void startFearResumesAndDuelKeepsOwnerPermissions(){
        f.scoped("ISOLATED_NIGHT",()->{villain("NIGHTMARE_MOON");phases.begin(f.game,f.first,false,null);});
        assertEquals("START",s(store.state(f.game),"phase"));
        var fear=f.checks.get(f.game,"first");assertNotNull(fear);assertEquals("PARTNER_SKILL",fear.getBusinessType());
        confirm("first");assertEquals("MIDDLE",s(store.state(f.game),"phase"));
        f.scoped("ISOLATED_SHADOW",()->villain("SHADOW_LOCK"));
        beans.autowireBean(partners);partners.f=f;partners.add("SWEETIE_BELLE","ACTIVE",f.first);
        store.changed("UPDATE game_player SET current_cell_id=? WHERE game_id=? AND id=?",n(store.player(f.game,f.first),"current_cell_id"),f.game,f.second);
        f.act("BOSS_DUEL",Map.of("attributeType","MAGIC"));
        var defended=f.checks.get(f.game,"second");var attacked=f.checks.get(f.game,"first");
        assertNotNull(defended);assertNotNull(attacked);
        var rerolled=f.checks.reroll(f.game,attacked.getCheckId(),new com.ariaplume.es.rule.check.dto.RequestCheckReroll(UUID.randomUUID().toString(),attacked.getStateVersion(),attacked.getAuthorizationRound()),"first");
        assertEquals("WAITING_DRAW",rerolled.getDiceState());
        f.checks.draw(f.game,rerolled.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),rerolled.getStateVersion(),rerolled.getAuthorizationRound()),"first");
        assertEquals(f.checks.get(f.game,"first").getStateVersion(),f.checks.get(f.game,"second").getStateVersion());
        var refreshedDefender=f.checks.get(f.game,"second");
        assertThrows(com.ariaplume.es.common.exception.BusinessException.class,()->f.checks.confirm(f.game,refreshedDefender.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),refreshedDefender.getStateVersion(),refreshedDefender.getAuthorizationRound()),"first"));
        confirm("first");
        assertThrows(com.ariaplume.es.common.exception.BusinessException.class,()->f.act("END_TURN",Map.of()));
        confirm("second");assertNull(f.checks.get(f.game,"first"));assertNull(f.checks.get(f.game,"second"));
        assertEquals(f.first,n(store.state(f.game),"current_player_id"));
    }
}
