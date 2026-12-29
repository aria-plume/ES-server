package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.action.EngineOpponentTargets;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.review.ReviewSupport;
import com.ariaplume.es.game.engine.review.boss.BossReviewService;
import com.ariaplume.es.game.engine.review.steal.StealReviewService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 未审核：只用内存库、真实本局牌堆和权威骰；沿用原偷窃专项的确定性随机源。
@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000",
        "es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class StealReviewFlowTest {
    @TestConfiguration static class Database {
        @Bean @Primary DataSource isolated() throws Exception {
            if(!Objects.toString(System.getenv("ES_ENGINE_V2_MYSQL_URL"),"").isBlank())
                throw new IllegalStateException("偷窃专项仅允许隔离内存库");
            DataSource ds=EngineTestDatabase.create();
            try(var connection=ds.getConnection()){assertTrue(connection.getMetaData().getURL().startsWith("jdbc:h2:mem:"));}
            return ds;
        }
    }
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineStore store;
    @Autowired ReviewSupport support;
    @Autowired BossReviewService boss;
    @Autowired EngineOpponentTargets targets;
    @MockitoBean CurrentUserProvider users;
    final Core9TheftTest t=new Core9TheftTest();
    EngineQuests038042IntegrationTest f;
    @BeforeEach void init(){beans.autowireBean(t);t.users=users;t.init();f=t.f;}

    private long grant(long player,String code,boolean active){
        long partner=n(store.configs(f.game,ResourceKind.PARTNER,true).stream()
                .filter(c->code.equals(s(c,"partner_code"))).findFirst().orElseThrow(),"id");
        f.scoped("FIXTURE_GRANT",()->support.grantPartner(f.game,player,partner,"STEAL_FIXTURE"));
        long instance=n(store.one("SELECT id FROM player_partner WHERE game_id=? AND player_id=? AND partner_id=? AND status='PENDING_ACTIVE'",f.game,player,partner),"id");
        if(active)activate(player,instance);
        return instance;
    }
    private void activate(long player,long instance){
        store.changed("UPDATE player_partner SET status='ACTIVE' WHERE id=? AND status='PENDING_ACTIVE'",instance);
        store.changed("UPDATE game_partner_activation SET effective_personal_turn=? WHERE player_partner_id=?",n(store.clock(f.game,player),"personal_turn_no"),instance);
    }
    private Map<String,Object> target(String type){
        return ((List<?>)t.theft.availability(f.game,f.first).get("targets")).stream().map(EngineStore::object)
                .filter(row->type.equals(s(row,"targetType"))).findFirst().orElseThrow();
    }
    private long balance(long player,String name){return n(store.player(f.game,player),name);}
    private String location(long mask){return s(store.one("SELECT location FROM player_item WHERE id=?",mask),"location");}
    private Map<String,Object> result(long id){return object(t.theft.row(f.game,id).get("result_json"));}
    private Map<String,Object> candidate(){return objects(f.rewards.head(f.game).get("candidates_json")).get(0);}

    private void transformedShadow(){
        // 这里只固定已变身的隔离前置；三次真实偷窃后的变身由边界专项验证。
        var row=store.one("SELECT id,payload_json FROM game_runtime_effect WHERE game_id=? AND source_code='REVIEW_BOSS'",f.game);var state=object(row.get("payload_json"));
        var form=new LinkedHashMap<>(object(state.get("shadowForm")));form.put("stage","TRANSFORMED");form.put("thefts",3);state.put("shadowForm",form);
        state.put("active",Map.of("code","SHADOW_LOCK","owner",f.first,"configuration",object(state.get("definitions")).get("SHADOW_LOCK"),"progress",Map.of()));
        store.changed("UPDATE game_runtime_effect SET payload_json=? WHERE id=?",json(state),n(row,"id"));
    }

    @Test void sunsetAndAlliancePayOnceWithRealCost(){
        grant(f.first,"SUNSET_SHIMMER",true);
        long trixie=grant(f.first,"TRIXIE",false);
        long social=balance(f.first,"current_social_points"),before=balance(f.first,"prestige");
        assertEquals(social,n(t.theft.availability(f.game,f.first),"socialCost"));
        activate(f.first,trixie);
        assertEquals(2,n(t.theft.availability(f.game,f.first),"socialCost"));
        t.h.randomPoint.set(6);
        t.start("WORK");
        assertEquals(social-2,balance(f.first,"current_social_points"));
        var check=t.current("first");
        var body=t.body(check);
        var receipt=f.checks.confirm(f.game,check.getCheckId(),body,"first");
        assertEquals(json(receipt),json(f.checks.confirm(f.game,check.getCheckId(),body,"first")));
        assertEquals(before+2,balance(f.first,"prestige"));
        assertEquals(1,f.count("THEFT_RESOLVED"));
    }

    @ParameterizedTest @ValueSource(ints={1,6})
    void authorizedEscapeBeforeMask(int point){
        long instance=grant(f.first,"TRIXIE",true),mask=f.give(1021,f.first);
        assertThrows(BusinessException.class,()->f.act("USE_PARTNER_SKILL",Map.of("playerPartnerId",instance,
                "skillEffectId",StealReviewService.ESCAPE,"parameters",Map.of())));
        t.h.randomPoint.set(1);
        t.start("WORK");
        t.confirm("first");
        long id=n(t.active(),"id"),reward=n(f.rewards.head(f.game),"id");
        assertEquals(StealReviewService.ESCAPE,s(candidate(),"effectId"));
        assertEquals(instance,n(candidate(),"playerPartnerId"));
        t.h.randomPoint.set(point);
        var request=f.request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",reward,"cardId",instance));
        var response=f.games.submitAction(f.game,request,"first");
        assertEquals(json(response),json(f.games.submitAction(f.game,request,"first")));
        var check=response.getPendingCheck();
        assertNotNull(check);
        assertEquals("PARTNER_SKILL",check.getBusinessType());
        assertEquals("SPEED",check.getAttributeType());
        assertEquals(6,check.getDifficulty());
        assertEquals(check.getCheckId(),t.current("first").getCheckId());
        assertEquals("HAND",location(mask));
        assertNull(f.rewards.head(f.game));
        t.confirm("first");
        if(point==1){
            assertEquals("FAILURE",s(object(result(id).get("escape")),"status"));
            assertNotEquals(reward,n(f.rewards.head(f.game),"id"));
            assertEquals(mask,n(candidate(),"playerItemId"));
            assertEquals("HAND",location(mask));
            t.choose();
            assertEquals("DISCARD",location(mask));
        }else{
            assertEquals("SUCCESS",s(object(result(id).get("escape")),"status"));
            assertEquals("HAND",location(mask));
        }
        assertEquals("EXEMPTED",s(object(result(id).get("penalty")),"status"));
        assertNull(t.active());
        assertEquals(1,f.count("THEFT_PENALTY_RESOLVED"));
        assertEquals(0,f.count("TURN_ENDED"));
    }

    @Test void abortDuringEscapeCancelsCheckWithoutOfferingMaskOrEndingTurn(){
        grant(f.first,"TRIXIE",true);
        long mask=f.give(1021,f.first);
        t.h.randomPoint.set(1);
        t.start("WORK");
        t.confirm("first");
        long id=n(t.active(),"id");
        var check=t.choose().getPendingCheck();
        t.settlement.abort(f.game,balance(f.first,"user_id"));
        assertNull(t.active());
        assertNull(f.rewards.head(f.game));
        assertEquals("CANCELLED",s(object(result(id).get("escape")),"status"));
        assertEquals("CANCELLED",s(store.one("SELECT status FROM pending_game_check WHERE id=?",check.getCheckId()),"status"));
        assertEquals("CANCELLED",s(store.one("SELECT status FROM game_runtime_effect WHERE id=?",check.getBusinessSourceId()),"status"));
        assertEquals("HAND",location(mask));
        assertEquals(0,f.count("TURN_ENDED"));
    }

    @Test void diamondSelectsOriginalQuestAndClaimsNewProgress(){
        store.changed("UPDATE game_runtime_effect SET status='REMOVED' WHERE game_id=? AND source_code='THEFT_FIXTURE'",f.game);
        grant(f.first,"DIAMOND_TIARA_SILVER_SPOON",true);
        assertEquals(1,t.attributes.calculate(f.game,f.first).lowestMind());
        grant(f.first,"SWEETIE_BELLE",true);
        assertEquals(0,t.attributes.calculate(f.game,f.first).lowestMind());
        f.at("START");
        store.changed("UPDATE game_player SET current_cell_id=?,current_social_points=3 WHERE id=?",balance(f.first,"current_cell_id"),f.second);
        f.scoped("FIXTURE_QUEST",()->{
            EngineTestDatabase.offerFixture(store,f.decks,f.game,f.q38);
            f.quests.accept(f.game,f.second,f.q38);
        });
        var card=store.one("SELECT id,player_quest_id FROM game_quest_deck WHERE game_id=? AND owner_player_id=? AND quest_id=? AND status='HELD'",f.game,f.second,f.q38);
        long original=n(card,"player_quest_id"),real=n(card,"id");
        store.changed("UPDATE player_quest SET progress=1 WHERE id=?",original);
        assertEquals(true,target("PLAYER_QUEST").get("canExecute"));
        t.duel("PLAYER_QUEST");
        assertEquals(original,n(candidate(),"playerQuestId"));
        assertEquals(real,n(candidate(),"gameQuestCardId"));
        t.choose();
        assertEquals("TRANSFERRED",s(store.one("SELECT status FROM player_quest WHERE id=?",original),"status"));
        assertEquals("THEFT_TRANSFER",s(f.rewards.head(f.game),"source_type"));
        assertEquals(real,n(candidate(),"cardId"));
        t.choose();
        long held=f.instance(f.q38);
        assertNotEquals(original,held);
        assertEquals(0,n(store.one("SELECT progress FROM player_quest WHERE id=?",held),"progress"));
        assertEquals(real,n(store.one("SELECT id FROM game_quest_deck WHERE owner_player_id=? AND player_quest_id=? AND status='HELD'",f.first,held),"id"));
        assertNull(t.active());
    }

    @Test void shadowBypassesBowButGuardStillStopsTheft(){
        store.changed("UPDATE game_runtime_effect SET status='REMOVED' WHERE game_id=? AND source_code='THEFT_FIXTURE'",f.game);
        long bow=f.give(1028,f.second);
        store.changed("UPDATE player_item SET location='EQUIPPED' WHERE id=?",bow);
        store.changed("UPDATE game_item_card SET card_status='EQUIPPED' WHERE player_item_id=?",bow);
        store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'FIXTURE','PROTECTION','PASSIVE',0,?,0,'ACTIVE')",f.game,f.second,json(Map.of("mind",4)));
        assertEquals(EngineOpponentTargets.PROTECTED,targets.reason(f.game,f.first,f.second));
        f.scoped("FIXTURE_SHADOW",()->boss.grantShadow(f.game,f.first));
        assertEquals(EngineOpponentTargets.PROTECTED,targets.reason(f.game,f.first,f.second));
        transformedShadow();
        assertNull(targets.reason(f.game,f.first,f.second));
        long guard=grant(f.second,"FLASH_SENTRY",false);
        store.changed("UPDATE game_player SET prestige=3 WHERE id=?",f.second);
        long before=balance(f.first,"prestige");
        t.duel("PLAYER_PRESTIGE");
        assertEquals(before+2,balance(f.first,"prestige"));
        assertEquals(1,balance(f.second,"prestige"));
        activate(f.second,guard);
        assertEquals("FLASH_SENTRY_PROTECTED",s(target("PLAYER_COINS"),"unavailableReasonCode"));
        assertNull(targets.reason(f.game,f.first,f.second));
    }

    @Test void crystalHeartIsNotStealableByItsOwner(){
        f.at("SHOP");
        var shelf=f.decks.shopRows(f.game,null).get(0);
        long real=n(shelf,"item_card_id"),slot=n(shelf,"id");
        // 只固定隔离局已在场的反派与封存实卡，货架和技能配置仍来自原局。
        var row=store.one("SELECT id,payload_json FROM game_runtime_effect WHERE game_id=? AND source_code='REVIEW_BOSS' AND source_key='STATE'",f.game);
        var data=object(row.get("payload_json"));
        data.put("active",Map.of("owner",f.first,"code","KING_SOMBRA","heartCard",real,
                "configuration",object(data.get("definitions")).get("KING_SOMBRA"),"progress",Map.of()));
        store.changed("UPDATE game_runtime_effect SET payload_json=? WHERE id=?",json(data),n(row,"id"));
        assertTrue(boss.forbiddenShopCard(f.game,f.first,real));
        assertFalse(boss.forbiddenShopCard(f.game,f.second,real));
        assertTrue(t.theft.selectable(f.game,"SHOP",null).stream().noneMatch(c->n(c,"gameItemCardId")==real));
        assertEquals(true,target("SHOP").get("canExecute"));
        t.h.randomPoint.set(6);
        t.start("SHOP");
        t.confirm("first");
        var head=f.rewards.head(f.game);
        assertTrue(objects(head.get("candidates_json")).stream().noneMatch(c->n(c,"gameItemCardId")==real));
        assertThrows(BusinessException.class,()->f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",slot)));
        t.choose();
        assertEquals(real,n(store.one("SELECT item_card_id FROM shop_shelf WHERE game_id=? AND id=?",f.game,slot),"item_card_id"));
    }

    @Test void shadowFailureExemptsWithoutMaskOrSecondFailure(){
        long firstMask=f.give(1021,f.first);
        grant(f.first,"TRIXIE",true);
        f.scoped("FIXTURE_SHADOW",()->boss.grantShadow(f.game,f.first));
        t.h.randomPoint.set(1);
        t.start("WORK");var normal=t.confirm("first");
        assertEquals("WAITING_CHOICE",s(object(object(normal.getTheft().get("result")).get("penalty")),"status"));
        assertFalse(boss.owns(f.game,f.first,"SHADOW_LOCK"));
        f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(f.rewards.head(f.game),"id"),"abandon",true));
        f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(f.rewards.head(f.game),"id"),"cardId",firstMask));
        assertEquals("DISCARD",location(firstMask));assertNull(t.active());
        f.cycle();f.at("SWEET_APPLE_ACRES");transformedShadow();long mask=f.give(1021,f.first);long ended=f.count("TURN_ENDED");
        t.start("WORK");
        var c=t.current("first");
        var body=t.body(c);
        var response=f.checks.confirm(f.game,c.getCheckId(),body,"first");
        assertEquals(json(response),json(f.checks.confirm(f.game,c.getCheckId(),body,"first")));
        assertEquals("SHADOW_LOCK",s(object(object(response.getTheft().get("result")).get("penalty")),"reasonCode"));
        assertEquals(1,n(object(boss.view(f.game,f.first).get("active")),"failures"));
        assertNull(f.rewards.head(f.game));
        assertEquals("HAND",location(mask));
        assertEquals(ended,f.count("TURN_ENDED"));
    }
}
