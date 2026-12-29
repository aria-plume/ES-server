package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.game.engine.review.boss.BossReviewService;
import com.ariaplume.es.game.engine.review.ReviewRuntime;
import com.ariaplume.es.common.exception.BusinessException;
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

// 只构造隔离状态，取消/确认/恢复均走原生产入口。
@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class EngineBoundaryArchitectureTest {
    private void sample(String name,Object value){try{var path=java.nio.file.Path.of("target/engine-boundary-samples",name+".json");java.nio.file.Files.createDirectories(path.getParent());java.nio.file.Files.writeString(path,json(value),java.nio.charset.StandardCharsets.UTF_8);}catch(java.io.IOException e){throw new IllegalStateException(e);}}
    @TestConfiguration static class Database {@Bean @Primary DataSource architectureH2()throws Exception{if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null)throw new IllegalStateException("仅H2");return EngineTestDatabase.create();}}
    @Autowired AutowireCapableBeanFactory beans;@Autowired EngineStore store;@Autowired BossReviewService boss;@Autowired ReviewRuntime modules;@Autowired EngineQueries queries;
    @Autowired EngineGameFacade actions;
    @Autowired com.ariaplume.es.game.engine.turn.EngineMaintenance maintenance;
    @MockitoBean CurrentUserProvider users;
    final BossReviewLifecycleTest h=new BossReviewLifecycleTest();final EngineQuests038042IntegrationTest f=h.f;
    @BeforeEach void start(){beans.autowireBean(h);h.users=users;h.start();}
    @Test void cancelledPairDoesNotPoisonNextDuel(){
        ReflectionTestUtils.invokeMethod(h,"villain","SHADOW_LOCK");f.act("BOSS_DUEL",Map.of("attributeType","MAGIC"));
        var old=f.checks.get(f.game,"first");var other=f.checks.get(f.game,"second");
        store.changed("UPDATE pending_game_check SET preparation_json='{}' WHERE id=?",old.getCheckId());f.checks.maintain(old.getCheckId(),true);
        assertEquals("CANCELLED",s(store.one("SELECT status FROM pending_game_check WHERE id=?",other.getCheckId()),"status"));
        assertFalse(modules.foreignCheck(f.game,f.first));
        f.cycle();f.act("BOSS_DUEL",Map.of("attributeType","MAGIC"));
        ReflectionTestUtils.invokeMethod(h,"confirm","first");assertThrows(BusinessException.class,()->f.act("END_TURN",Map.of()));ReflectionTestUtils.invokeMethod(h,"confirm","second");
        assertEquals("RESOLVED",s(object(boss.view(f.game,f.first).get("shadowDuel")),"stage"));
    }
    @Test void offerBlocksItemDetailAndSummaryWhileLegacyManifestDoesNotStartModules(){
        long item=f.give(1004,f.first);var row=store.one("SELECT * FROM game_runtime_effect WHERE game_id=? AND source_code='REVIEW_BOSS'",f.game);var d=object(row.get("payload_json"));d.put("offer",Map.of("player",f.first,"bossCodes",List.of("DISCORD")));store.changed("UPDATE game_runtime_effect SET payload_json=? WHERE id=?",json(d),n(row,"id"));
        assertTrue(queries.actions(f.game,f.first).stream().filter(a->a.getActionType().equals("USE_ITEM")).noneMatch(a->Boolean.TRUE.equals(a.getAvailable())));
        assertThrows(BusinessException.class,()->f.act("USE_ITEM",Map.of("playerItemId",item)));
        var admission=new LinkedHashMap<>(object(store.state(f.game).get("admission_json")));admission.remove("reviewStatus");admission.remove("reviewModules");var actions=new TreeSet<String>();for(Object a:(Collection<?>)admission.get("actions"))if(!modules.actions().contains(a.toString()))actions.add(a.toString());admission.put("actions",actions);
        store.changed("UPDATE game_engine_state SET admission_json=?,phase='END',phase_cursor=5,paused_reason='ALL_OFFLINE' WHERE game_id=?",json(admission),f.game);store.jdbc().update("DELETE FROM game_runtime_effect WHERE game_id=? AND source_code='REVIEW_BOSS'",f.game);
        String before=json(store.state(f.game));modules.view(f.game,f.first);f.games.getPlayerView(f.game,"first");assertEquals(before,json(store.state(f.game)));assertFalse(modules.view(f.game,f.first).containsKey("boss"));assertTrue(queries.actions(f.game,f.first).stream().noneMatch(a->a.getActionType().equals("BOSS_OPEN")));
        f.scoped("OLD_RESTORE",()->modules.initialize(f.game));assertNull(store.optional("SELECT id FROM game_runtime_effect WHERE game_id=? AND source_code='REVIEW_BOSS'",f.game));
        store.jdbc().update("UPDATE game_player SET is_connected=0 WHERE game_id=?",f.game);String frozen=s(store.state(f.game),"admission_json");long copies=n(store.one("SELECT COUNT(*) c FROM game_item_card WHERE game_id=?",f.game),"c");
        maintenance.advance(f.game);assertEquals("ALL_OFFLINE",s(store.state(f.game),"paused_reason"));
        var request=new com.ariaplume.es.game.dto.PlayerConnectionRequest();request.setClientInstanceId("old_restore_fixture");this.actions.connection(f.game,f.first,true,request,"first");maintenance.advance(f.game);assertEquals(frozen,s(store.state(f.game),"admission_json"));assertEquals(copies,n(store.one("SELECT COUNT(*) c FROM game_item_card WHERE game_id=?",f.game),"c"));assertNull(store.optional("SELECT id FROM game_runtime_effect WHERE game_id=? AND source_code='REVIEW_BOSS'",f.game));
    }
    @Test void attributeFloorDoesNotRaiseAndChaosRewardUsesChoice(){
        ReflectionTestUtils.invokeMethod(h,"villain","LORD_TIREK");assertEquals(1,boss.adjustAttribute(f.game,f.first,"strength",1));
        f.scoped("CHOICE_FIXTURE",()->f.rewards.enqueue(f.game,f.first,"OPTIONAL","REVIEW_BOSS_CHOICE",null,List.of(Map.of("cardId",1,"choice","CHAOS_PRESTIGE"),Map.of("cardId",2,"choice","CHAOS_COINS"))));
        long before=n(store.player(f.game,f.first),"coins");f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(f.rewards.head(f.game),"id"),"cardId",2));assertEquals(before+5,n(store.player(f.game,f.first),"coins"));
        f.scoped("EXTRA_REWARD_FIXTURE",()->f.rewards.enqueue(f.game,f.first,"OPTIONAL","REVIEW_BOSS_DEFEAT",null,List.of(Map.of("cardId",1,"choice","PARTNER"))));
        f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(f.rewards.head(f.game),"id"),"cardId",1));assertEquals(1,f.count("CARD_REWARD_PLAN_SETTLED"));
    }
    @Test void captivityUsesInstanceNotTemplateAndDoesNotDisableNewRecruit(){
        var fixture=new PartnerDecouplingTest();beans.autowireBean(fixture);fixture.f=f;
        long old=fixture.add("DJ_PON3","ACTIVE",f.first);long fresh=fixture.add("LYRA","ACTIVE",f.first);
        assertNotEquals(old,n(store.one("SELECT partner_id FROM player_partner WHERE id=?",old),"partner_id"));
        var row=store.one("SELECT * FROM game_runtime_effect WHERE game_id=? AND source_code='REVIEW_BOSS'",f.game);var d=object(row.get("payload_json"));d.put("active",Map.of("code","STARLIGHT_GLIMMER_BOSS","owner",f.second,"captives",List.of(f.first),"captiveInstances",List.of(old),"freed",List.of()));store.changed("UPDATE game_runtime_effect SET payload_json=? WHERE id=?",json(d),n(row,"id"));
        assertEquals(2,fixture.team.current(f.game,f.first).partners());
        var view=queries.partners(f.game,f.first);var disabled=view.getPartners().stream().filter(p->p.getPlayerPartnerId()==old).findFirst().orElseThrow();var enabled=view.getPartners().stream().filter(p->p.getPlayerPartnerId()==fresh).findFirst().orElseThrow();
        assertEquals(false,disabled.getIdentity().get("skills"));assertEquals(true,enabled.getIdentity().get("skills"));assertFalse(disabled.getDismissal().canExecute());assertTrue(enabled.getDismissal().canExecute());
    }
    @Test void harmonyRecoveryKeepsRealCardAndSacrificeOverloadRollsBack(){
        store.changed("UPDATE game_player SET initial_character_id=106 WHERE id=?",f.first);
        f.scoped("HARMONY_FIXTURE",()->h.support.grantItem(f.game,f.first,1036,"ISOLATED"));var item=store.one("SELECT * FROM player_item WHERE game_id=? AND player_id=? AND item_id=1036 AND location='HAND'",f.game,f.first);long card=n(item,"item_card_id");
        var inv=store.one("SELECT g.* FROM game_investigation_card g JOIN game_copy_treasure t ON t.game_id=g.game_id AND t.source_id=g.investigation_card_id WHERE g.game_id=? AND t.logical_code='INV_ITEM_HARMONY_SOURCE'",f.game);store.changed("UPDATE game_investigation_card SET card_status='RESOLVED',owner_player_id=?,deck_position=NULL WHERE id=?",f.first,n(inv,"id"));
        f.act("DISCARD_ITEM",Map.of("playerItemId",n(item,"id")));assertEquals("SPECIAL_DISCARD",s(store.one("SELECT card_status FROM game_item_card WHERE id=?",card),"card_status"));
        ReflectionTestUtils.invokeMethod(h,"villain","DISCORD");var row=store.one("SELECT * FROM game_runtime_effect WHERE game_id=? AND source_code='REVIEW_BOSS'",f.game);var d=object(row.get("payload_json"));var a=new LinkedHashMap<>(object(d.get("active")));a.put("owner",f.first);d.put("active",a);store.changed("UPDATE game_runtime_effect SET payload_json=? WHERE id=?",json(d),n(row,"id"));
        long target=n(store.configs(f.game,com.ariaplume.es.game.engine.resource.ResourceKind.CELL,true).stream().filter(c->tag(c,"TWILIGHT_CASTLE")).findFirst().orElseThrow(),"id");var hide=f.request("BOSS_HIDE",Map.of("cellId",target));var hidden=f.games.submitAction(f.game,hide,"first");assertEquals(json(hidden),json(f.games.submitAction(f.game,hide,"first")));assertEquals("BOSS_HIDDEN",s(store.one("SELECT card_status FROM game_item_card WHERE id=?",card),"card_status"));
        f.scoped("REAL_RECOVERY_ARRIVAL",()->f.facts.position(f.game,f.first,target,"ISOLATED_MOVE",Map.of()));assertEquals("HAND",s(store.one("SELECT card_status FROM game_item_card WHERE id=?",card),"card_status"));assertEquals("RESOLVED",s(store.one("SELECT card_status FROM game_investigation_card WHERE id=?",n(inv,"id")),"card_status"));
        long firstRecovery=n(store.one("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND item_id=1036 AND location='HAND'",f.game,f.first),"id");f.act("DISCARD_ITEM",Map.of("playerItemId",firstRecovery));assertEquals("BOSS_HIDDEN",s(store.one("SELECT card_status FROM game_item_card WHERE id=?",card),"card_status"));f.at("START");f.scoped("SECOND_RECOVERY_ARRIVAL",()->f.facts.position(f.game,f.first,target,"ISOLATED_MOVE",Map.of()));assertEquals(1,n(store.one("SELECT COUNT(*) c FROM player_item WHERE game_id=? AND item_card_id=? AND location='HAND'",f.game,card),"c"));
        ReflectionTestUtils.invokeMethod(h,"villain","LORD_TIREK");long recovered=n(store.one("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND item_id=1036 AND location='HAND'",f.game,f.first),"id");f.act("DISCARD_ITEM",Map.of("playerItemId",recovered));long trailer=f.give(1015,f.first);f.act("EQUIP_ITEM",Map.of("playerItemId",trailer));f.give(1003,f.first);f.give(1004,f.first);f.give(1017,f.first);f.at("TREE_OF_HARMONY");long version=f.version();assertThrows(BusinessException.class,()->f.act("BOSS_SUBMIT_ITEM",Map.of("playerItemId",trailer)));assertEquals(version,f.version());assertEquals("EQUIPPED",s(store.one("SELECT location FROM player_item WHERE id=?",trailer),"location"));
    }
    @Test void nightmareStartChoiceCreatesOneRollAfterClosingHead(){
        var bosses=store.configs(f.game,com.ariaplume.es.game.engine.resource.ResourceKind.BOSS,true);assertEquals(7,bosses.size());for(var definition:bosses){String code=s(definition,"boss_code");assertEquals(code.equals("KING_SOMBRA")?0:code.equals("QUEEN_CHRYSALIS")?2:3,n(definition,"defeat_reward_prestige"));assertFalse(s(definition,"reward_description").contains("正派玩家获得4声望"));}assertEquals(4,n(store.one("SELECT defeat_reward_prestige FROM boss_config WHERE boss_code='NIGHTMARE_MOON'"),"defeat_reward_prestige"));
        ReflectionTestUtils.invokeMethod(h,"villain","NIGHTMARE_MOON");var row=store.one("SELECT * FROM game_runtime_effect WHERE game_id=? AND source_code='REVIEW_BOSS'",f.game);var d=object(row.get("payload_json"));var a=new LinkedHashMap<>(object(d.get("active")));a.put("owner",f.first);d.put("active",a);store.changed("UPDATE game_runtime_effect SET payload_json=? WHERE id=?",json(d),n(row,"id"));
        var configuration=object(object(boss.view(f.game,f.first).get("active")).get("configuration"));assertTrue(s(configuration,"benefit_skill").contains("需要4点"));assertTrue(s(configuration,"reward_description").contains("正派玩家获得3声望"));
        f.act("END_TURN",Map.of());ReflectionTestUtils.invokeMethod(h,"confirm","second");var end=f.request("END_TURN",Map.of());end.setPlayerId(f.second);f.games.submitAction(f.game,end,"second");
        var head=f.rewards.head(f.game);assertEquals("REVIEW_BOSS_CHOICE",s(head,"source_type"));assertNull(f.checks.get(f.game,"first"));sample("nightmare-start-player-view-service-dto",f.games.getPlayerView(f.game,"first"));var request=f.request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",1));var response=f.games.submitAction(f.game,request,"first");sample("nightmare-choice-action-service-dto",response);assertEquals(json(response),json(f.games.submitAction(f.game,request,"first")));assertNull(f.rewards.head(f.game));assertNotNull(f.checks.get(f.game,"first"));ReflectionTestUtils.invokeMethod(h,"confirm","first");assertEquals(1,n(store.one("SELECT COUNT(*) c FROM game_extra_turn_qualification WHERE game_id=? AND source_code='REVIEW_NIGHTMARE'",f.game),"c"));
    }
    @Test void normalShadowTransformsOnlyAfterThreeActualTheftsSettle(){
        f.scoped("SHADOW_FIXTURE",()->boss.grantShadow(f.game,f.first));assertFalse(boss.owns(f.game,f.first,"SHADOW_LOCK"));
        long item=f.give(1001,f.first);f.act("EQUIP_ITEM",Map.of("playerItemId",item));
        int count=0;for(String tag:List.of("TWILIGHT_CASTLE","SWEET_APPLE_ACRES","RAINBOW_DASH_HOUSE")){
            if(count>0)f.cycle();f.at(tag);var check=f.act("STEAL",Map.of("targetType","WORK","attributeType","STRENGTH")).getPendingCheck();assertNotNull(check);assertFalse(boss.owns(f.game,f.first,"SHADOW_LOCK"));ReflectionTestUtils.invokeMethod(h,"confirm","first");count++;assertEquals(count==3,boss.owns(f.game,f.first,"SHADOW_LOCK"));
        }
    }
}
