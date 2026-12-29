package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.theft.EngineTheft;
import com.ariaplume.es.rule.check.dto.ServerDiceRequest;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import javax.sql.DataSource;
import java.util.*;
import java.security.SecureRandom;
import java.util.concurrent.atomic.AtomicInteger;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class Core9ThreeItemsIntegrationTest {
    @TestConfiguration static class Database {@Bean @Primary DataSource threeItemsSource()throws Exception{if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null)throw new IllegalStateException("本批仅隔离H2");return EngineTestDatabase.create();}}
    @Autowired AutowireCapableBeanFactory beans;@Autowired EngineStore store;@Autowired EngineItemState states;@Autowired EngineAttributes attributes;@Autowired EngineTheft theft;
    @Autowired com.ariaplume.es.game.engine.check.EngineServerDice dice;
    @MockitoBean CurrentUserProvider users;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();final AtomicInteger point=new AtomicInteger(6);
    @BeforeEach void start(){beans.autowireBean(f);f.users=users;f.start();ReflectionTestUtils.setField(dice,"random",new SecureRandom(){@Override public int nextInt(int bound){return point.get()-1;}});}
    long give(long item){return f.give(item,f.first);}
    void equip(long instance){f.act("EQUIP_ITEM",Map.of("playerItemId",instance));}
    Map<String,Object> owned(long instance){return store.one("SELECT * FROM player_item WHERE game_id=? AND id=?",f.game,instance);}
    long number(String key){return n(store.player(f.game,f.first),key);}
    int attr(String key){return attributes.calculate(f.game,f.first).highest().get(key);}
    String snap(){var extra=new TreeMap<String,Object>();for(String table:List.of("game_runtime_effect","game_player_runtime","player_partner","game_partner_card","game_partner_activation","game_public_operation"))extra.put(table,store.rows("SELECT * FROM "+table+" WHERE game_id=?",f.game).stream().map(row->{var normalized=new TreeMap<String,Object>();row.forEach((key,value)->normalized.put(key,value instanceof java.sql.Clob?text(value):value));return normalized;}).toList());return f.fingerprint()+json(extra);}
    com.ariaplume.es.game.vo.GameActionResponse other(String action,Map<String,Object> payload){var request=f.request(action,payload);request.setPlayerId(f.second);return f.games.submitAction(f.game,request,"second");}
    void choose(){var head=f.rewards.head(f.game);f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",n(objects(head.get("candidates_json")).get(0),"cardId")));}
    long machineWithTrailer(){long machine=give(1006);give(1015);equip(machine);return machine;}
    @Test void machineHandEquipmentCompleteNumbersCapacityAndReplay(){
        assertEquals(38,EngineAdmission.ITEMS.size());assertEquals(68,store.rows("SELECT id FROM game_item_card WHERE game_id=?",f.game).size());
        long machine=machineWithTrailer(),earphones=give(1027),glasses=give(1025),second=give(1006);int before=attr("charm");var request=f.request("EQUIP_ITEM",Map.of("playerItemId",second));var response=f.games.submitAction(f.game,request,"first");String after=snap();assertEquals(json(response),json(f.games.submitAction(f.game,request,"first")));assertEquals(after,snap());
        assertEquals(before,attr("charm"));assertEquals(5,states.capacity(f.game,f.first));assertEquals(1,states.glassesReduction(f.game,f.first,attr("charm")));assertEquals("HAND",s(owned(glasses),"location"));assertEquals("HAND",s(owned(earphones),"location"));assertEquals(2,store.rows("SELECT id FROM player_item WHERE game_id=? AND location='EQUIPPED'",f.game).size());
        assertEquals("MACHINE",states.equipmentPresentation(f.game,f.first,owned(glasses)).get("effectActivationSource"));assertEquals(2,((List<?>)states.equipmentPresentation(f.game,f.first,owned(glasses)).get("machinePlayerItemIds")).size());assertEquals(20,number("current_speed_points"));
    }
    @Test void machineActiveLossRejectsWholeRequestAndBothPartnerStatesDisable(){
        long machine=machineWithTrailer();give(1025);give(1011);String before=snap();assertEquals(ErrorCode.GAME_REWARD_CAPACITY,assertThrows(BusinessException.class,()->f.act("UNEQUIP_ITEM",Map.of("playerItemId",machine))).getErrorCode());assertEquals(before,snap());
        f.partner("BIG_MAC");long partner=n(store.one("SELECT id FROM player_partner WHERE game_id=? AND player_id=?",f.game,f.first),"id");
        for(String status:List.of("ACTIVE","PENDING_ACTIVE")){store.jdbc().update("UPDATE player_partner SET status=? WHERE id=?",status,partner);assertEquals(3,states.capacity(f.game,f.first));assertEquals(1,states.equipped(f.game,f.first).size());assertEquals(false,states.equipmentPresentation(f.game,f.first,owned(machine)).get("effectActive"));}
    }
    @Test void machineHandPetOccupiesPartnerSlotAndNormalEquippingDoesNotDuplicate(){
        machineWithTrailer();int base=attr("magic");long pet=give(1007);assertEquals("HAND",s(owned(pet),"location"));assertEquals(1,states.partnerSlotsUsed(f.game,f.first));assertEquals(0,states.realPartners(f.game,f.first));assertEquals(base+1,attr("magic"));equip(pet);assertEquals(base+1,attr("magic"));assertEquals(1,states.partnerSlotsUsed(f.game,f.first));assertEquals(0,f.count("PARTNER_RECRUITED"));
    }
    @Test void machineStagesUseHandStaffTrailerAndBookLocksAtSubmission(){
        machineWithTrailer();long staff=give(1011),book=give(1010);f.cycle();assertEquals("STAFF_START",s(f.rewards.head(f.game),"kind"));choose();assertTrue(states.staffReady(f.game,f.first));assertEquals(attr("magic"),number("current_speed_points"));assertEquals("TRAILER_START",s(f.rewards.head(f.game),"kind"));f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(f.rewards.head(f.game),"id"),"abandon",true));
        assertEquals("HAND",s(owned(staff),"location"));f.accept(f.q42);long potion=give(1017);f.at("TWILIGHT_CASTLE");f.act("SUBMIT_QUEST_ITEM",Map.of("questId",f.q42,"playerItemId",potion));assertTrue(store.rows("SELECT id FROM game_runtime_effect WHERE game_id=? AND source_code='STORYBOOK_OPPORTUNITY'",f.game).isEmpty());f.claim(f.q42);
        assertTrue(store.rows("SELECT payload_json FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code='STORYBOOK_OPPORTUNITY'",f.game,f.first).stream().anyMatch(row->n(object(row.get("payload_json")),"playerItemId")==book));assertEquals("HAND",s(owned(book),"location"));
    }
    @Test void physicalTrailerUnequipClearsConversionButMachineHandEffectRemains(){
        long machine=give(1006),trailer=give(1015);equip(machine);equip(trailer);f.cycle();var head=f.rewards.head(f.game);var option=objects(head.get("candidates_json")).stream().filter(value->n(value,"speedDelta")==-1).findFirst().orElseThrow();f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",n(option,"cardId")));assertEquals(-1,states.trailerSpeed(f.game,f.first,trailer));long points=number("current_speed_points");f.act("UNEQUIP_ITEM",Map.of("playerItemId",trailer));assertEquals("HAND",s(owned(trailer),"location"));assertEquals(0,states.trailerSpeed(f.game,f.first,trailer));assertEquals(5,states.capacity(f.game,f.first));assertEquals(points,number("current_speed_points"));assertEquals("MACHINE",states.equipmentPresentation(f.game,f.first,owned(trailer)).get("effectActivationSource"));
    }
    @Test void appleSelfOnlyCurrentTurnAndNoResourceRefill(){long pie=give(1019);int strength=attr("strength"),speed=attr("speed"),social=attr("social");long points=number("current_speed_points"),socialPoints=number("current_social_points");var request=f.request("USE_ITEM",Map.of("playerItemId",pie,"useMode","SELF"));var response=f.games.submitAction(f.game,request,"first");assertEquals(strength+2,attr("strength"));assertEquals(speed+2,attr("speed"));assertEquals(social+2,attr("social"));assertEquals(points,number("current_speed_points"));assertEquals(socialPoints,number("current_social_points"));String before=snap();assertEquals(json(response),json(f.games.submitAction(f.game,request,"first")));assertEquals(before,snap());f.cycle();assertEquals(strength,attr("strength"));}
    @Test void activeRecruitmentLosingHandTrailerCapacityRollsBackRewardAndPayment(){
        machineWithTrailer();give(1025);give(1011);store.jdbc().update("UPDATE game_player SET coins=100,prestige=10 WHERE id=?",f.first);f.at("PARTNER_SUMMON");
        var check=f.act("DRAW_PARTNER_OFFER",Map.of("diceProtocol","SERVER_DICE_V1")).getPendingCheck();f.checks.confirm(f.game,check.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),check.getStateVersion(),check.getAuthorizationRound()),"first");
        var head=f.rewards.head(f.game);var candidate=objects(head.get("candidates_json")).get(0);String before=snap();
        assertEquals(ErrorCode.GAME_REWARD_CAPACITY,assertThrows(BusinessException.class,()->f.act("RECRUIT_PARTNER_FROM_OFFER",Map.of("rewardId",n(head,"id"),"cardId",n(candidate,"cardId"),"conditionIndex",1))).getErrorCode());assertEquals(before,snap());assertEquals(0,states.realPartners(f.game,f.first));
    }
    @Test void appleRepeatedHitsSkipOnlyOneTurnThenClear(){long first=give(1019),second=give(1019);store.jdbc().update("UPDATE game_player SET current_cell_id=? WHERE id=?",number("current_cell_id"),f.second);int strength=attr("strength");var request=f.request("USE_ITEM",Map.of("playerItemId",first,"useMode","THROW","targetPlayerId",f.second));var response=f.games.submitAction(f.game,request,"first");assertEquals(json(response),json(f.games.submitAction(f.game,request,"first")));f.act("USE_ITEM",Map.of("playerItemId",second,"useMode","THROW","targetPlayerId",f.second));assertEquals(strength,attr("strength"));assertEquals(1,store.rows("SELECT id FROM game_runtime_effect WHERE game_id=? AND source_code='APPLE_PIE_SKIP_NEXT' AND status='ACTIVE'",f.game).size());assertEquals(0,n(store.clock(f.game,f.second),"skip_turns"));f.act("END_TURN",Map.of());assertEquals(f.first,n(store.state(f.game),"current_player_id"));assertEquals(1,f.count("APPLE_PIE_SKIP_CONSUMED"));assertEquals(0,((List<?>)f.games.getPlayerView(f.game,"first").getEngineState().get("applePieStates")).size());f.act("END_TURN",Map.of());assertEquals(f.second,n(store.state(f.game),"current_player_id"));}
    @Test void appleQueryAndSubmissionRejectPassableGapAndRailway(){
        long pie=give(1019);var rules=beans.getBean(com.ariaplume.es.game.engine.action.EngineApplePie.class);
        for(String type:List.of("GAP","STATION_ROUTE")) {
            Map<String,Object> selected=null;
            for(var edge:store.configs(f.game,ResourceKind.EDGE,true))if(type.equals(s(edge,"edge_type"))) {
                store.jdbc().update("UPDATE game_player SET current_cell_id=? WHERE id=?",n(edge,"from_cell_id"),f.first);
                if(!rules.cells(f.game,f.first).contains(n(edge,"to_cell_id"))){selected=edge;break;}
            }
            assertNotNull(selected);long edgeId=n(selected,"id"),target=n(selected,"to_cell_id"),passable=n(selected,"passable");
            store.jdbc().update("UPDATE game_player SET current_cell_id=? WHERE id=?",target,f.second);
            store.jdbc().update("UPDATE map_edge SET passable=1 WHERE id=?",edgeId);
            try {assertTrue(((List<?>)f.games.getPlayerView(f.game,"first").getEngineState().get("applePieTargets")).isEmpty());String before=snap();assertThrows(BusinessException.class,()->f.act("USE_ITEM",Map.of("playerItemId",pie,"useMode","THROW","targetPlayerId",f.second)));assertEquals(before,snap());}
            finally {store.jdbc().update("UPDATE map_edge SET passable=? WHERE id=?",passable,edgeId);}
        }
    }
    long readyTask(){f.accept(f.q42);long potion=give(1017);f.at("TWILIGHT_CASTLE");f.act("SUBMIT_QUEST_ITEM",Map.of("questId",f.q42,"playerItemId",potion));assertEquals("READY_TO_SUBMIT",f.view(f.q42).getStatus());return f.instance(f.q42);}
    long paperForOther(){f.act("END_TURN",Map.of());store.jdbc().update("UPDATE game_player SET current_cell_id=?,current_social_points=20 WHERE id=?",n(store.player(f.game,f.first),"current_cell_id"),f.second);return f.give(1022,f.second);}
    @Test void paperReadyTransferNewInstanceClearsEveryRuntimeAndReplays(){long old=readyTask(),card=n(store.one("SELECT id FROM game_quest_deck WHERE game_id=? AND player_quest_id=?",f.game,old),"id");String oldRuntime=json(store.one("SELECT * FROM game_quest_runtime WHERE player_quest_id=?",old));long paper=paperForOther(),social=n(store.player(f.game,f.second),"current_social_points");var request=f.request("USE_ITEM",Map.of("playerItemId",paper,"targetPlayerId",f.first,"playerQuestId",old));request.setPlayerId(f.second);var response=f.games.submitAction(f.game,request,"second");assertEquals("TRANSFERRED",s(store.one("SELECT status FROM player_quest WHERE id=?",old),"status"));assertEquals(oldRuntime,json(store.one("SELECT * FROM game_quest_runtime WHERE player_quest_id=?",old)));assertEquals(card,n(objects(f.rewards.head(f.game).get("candidates_json")).get(0),"cardId"));String before=snap();assertEquals(json(response),json(f.games.submitAction(f.game,request,"second")));assertEquals(before,snap());var head=f.rewards.head(f.game);
        var pending=beans.getBean(com.ariaplume.es.game.engine.pending.PendingViews.class).view(f.game,f.second);
        var choice=object(((List<?>)pending.get("candidates")).get(0));
        var face=object(choice.get("card"));
        assertEquals("QUEST",s(face,"kind"));assertEquals(f.q42,n(face,"configId"));
        assertEquals(card,n(face,"gameCardId"));assertEquals(card,n(choice,"cardId"));
        assertEquals("OFFICIAL_QUEST_042",s(face,"code"));assertFalse(s(face,"description").isBlank());
        JourneyPackTest.evidence("paper-head",pending);
        var claim=other("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",card));
        var granted=claim.getRewardSettlement();
        assertEquals(card,n(object(((List<?>)granted.get("acquiredCards")).get(0)),"gameCardId"));
        JourneyPackTest.evidence("paper-claim",granted);
        var received=store.one("SELECT * FROM player_quest WHERE game_id=? AND player_id=? AND quest_id=?",f.game,f.second,f.q42);long fresh=n(received,"id");assertNotEquals(old,fresh);assertEquals(0,n(received,"progress"));assertEquals("IN_PROGRESS",s(received,"status"));assertNull(store.one("SELECT * FROM game_quest_runtime WHERE player_quest_id=?",fresh).get("settlement_json"));assertEquals(0,store.rows("SELECT * FROM player_quest_objective_progress WHERE player_quest_id=?",fresh).size());assertEquals(social,n(store.player(f.game,f.second),"current_social_points"));assertEquals(card,n(store.one("SELECT id FROM game_quest_deck WHERE game_id=? AND player_quest_id=?",f.game,fresh),"id"));assertThrows(BusinessException.class,()->f.quests.held(f.game,f.first,old));}
    @Test void paperFullOnlyAbandonsPendingCardWithoutReturningOrPenalty(){long old=readyTask(),paper=paperForOther();for(String code:List.of("OFFICIAL_QUEST_013","OFFICIAL_QUEST_016")){long quest=f.id(code);f.scoped("ISOLATED_OFFER",()->EngineTestDatabase.offerFixture(store,f.decks,f.game,quest));store.jdbc().update("UPDATE game_player SET current_cell_id=? WHERE id=?",n(store.configs(f.game,ResourceKind.CELL,true).stream().filter(cell->tag(cell,"CITY_HALL")).findFirst().orElseThrow(),"id"),f.second);other("ACCEPT_QUEST",Map.of("questId",quest));}store.jdbc().update("UPDATE game_player SET current_cell_id=? WHERE id=?",n(store.player(f.game,f.first),"current_cell_id"),f.second);other("USE_ITEM",Map.of("playerItemId",paper,"targetPlayerId",f.first,"playerQuestId",old));var head=f.rewards.head(f.game);long card=n(objects(head.get("candidates_json")).get(0),"cardId"),coins=n(store.player(f.game,f.second),"coins"),social=n(store.player(f.game,f.second),"current_social_points");String before=snap();assertThrows(BusinessException.class,()->other("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",card)));assertEquals(before,snap());assertThrows(BusinessException.class,()->other("ABANDON_QUEST",Map.of("questId",f.id("OFFICIAL_QUEST_013"))));assertEquals(before,snap());var request=f.request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"abandon",true));request.setPlayerId(f.second);var response=f.games.submitAction(f.game,request,"second");assertEquals(json(response),json(f.games.submitAction(f.game,request,"second")));assertEquals("DISCARD",s(store.one("SELECT status FROM game_quest_deck WHERE id=?",card),"status"));assertEquals("TRANSFERRED",s(store.one("SELECT status FROM player_quest WHERE id=?",old),"status"));assertEquals(coins,n(store.player(f.game,f.second),"coins"));assertEquals(social,n(store.player(f.game,f.second),"current_social_points"));}
    @Test void paperFailureRollsBackCardTaskItemVersionAndOriginalRequestRetries(){long old=readyTask(),paper=paperForOther();var request=f.request("USE_ITEM",Map.of("playerItemId",paper,"targetPlayerId",f.first,"playerQuestId",old));request.setPlayerId(f.second);String before=snap(),constraint="fail_paper_"+f.game;store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+f.game+" OR event_type<>'QUEST_TRANSFERRED')");try{assertThrows(RuntimeException.class,()->f.games.submitAction(f.game,request,"second"));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}assertEquals(before,snap());f.games.submitAction(f.game,request,"second");assertEquals(1,f.count("QUEST_TRANSFERRED"));}
    @Test void passiveStolenHandTrailerUsesVictimsFreeFifoNotAttackers(){
        store.jdbc().update("UPDATE game_player SET initial_character_id=105 WHERE id=?",f.second);f.act("END_TURN",Map.of());long machine=f.give(1006,f.second),trailer=f.give(1015,f.second);other("EQUIP_ITEM",Map.of("playerItemId",machine));f.give(1025,f.second);f.give(1011,f.second);f.give(1010,f.second);other("END_TURN",Map.of());
        store.jdbc().update("UPDATE game_player SET current_cell_id=?,current_social_points=0 WHERE id=?",number("current_cell_id"),f.second);f.scoped("ISOLATED_LOW_MIND",()->f.facts.event(f.game,f.first,"FIXTURE","PLAYER",f.first,"PLAYER",f.first,"SUCCESS",null,null,Map.of()));store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'ISOLATED_LOW_MIND','LOW','PASSIVE',0,?,0,'ACTIVE')",f.game,f.first,json(Map.of("mind",-4)));
        f.act("STEAL",Map.of("targetType","PLAYER_ITEM","targetPlayerId",f.second,"attributeType","MAGIC"));for(String user:List.of("second","first")){point.set(user.equals("second")?1:6);var check=f.checks.get(f.game,user);f.checks.draw(f.game,check.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),check.getStateVersion(),check.getAuthorizationRound()),user);}for(String user:List.of("second","first")){var check=f.checks.get(f.game,user);f.checks.confirm(f.game,check.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),check.getStateVersion(),check.getAuthorizationRound()),user);}
        var selection=f.rewards.head(f.game);var chosen=objects(selection.get("candidates_json")).stream().filter(candidate->n(candidate,"playerItemId")==trailer).findFirst().orElseThrow();var request=f.request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(selection,"id"),"cardId",n(chosen,"cardId")));var response=f.games.submitAction(f.game,request,"first");assertEquals(json(response),json(f.games.submitAction(f.game,request,"first")));assertEquals("STOLEN",s(owned(trailer),"location"));choose();var forced=f.rewards.head(f.game);assertEquals("MACHINE_PASSIVE_LOSS",s(forced,"source_type"));assertEquals(f.second,n(forced,"player_id"));assertEquals(f.first,n(store.state(f.game),"current_player_id"));assertTrue((boolean)f.games.getPlayerView(f.game,"second").getEngineState().containsKey("pendingReward"));assertThrows(BusinessException.class,()->f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(forced,"id"),"cardId",n(objects(forced.get("candidates_json")).get(0),"cardId"))));
        long discard=n(objects(forced.get("candidates_json")).stream().filter(candidate->n(candidate,"playerItemId")!=machine).findFirst().orElseThrow(),"cardId");other("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(forced,"id"),"cardId",discard));assertNull(f.rewards.head(f.game));assertEquals(0,n(store.player(f.game,f.second),"current_social_points"));assertEquals(f.first,n(store.state(f.game),"current_player_id"));
    }
}
