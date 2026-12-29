package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.game.dto.PlayerConnectionRequest;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.turn.EngineMaintenance;
import com.ariaplume.es.game.engine.turn.EngineSettlement;
import com.ariaplume.es.game.entity.GamePlayer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.util.*;

import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class EnginePartnerActivationIntegrationTest {
    @TestConfiguration static class Database {
        @Bean @Primary DataSource partnerActivationSource() throws Exception {return EngineTestDatabase.create();}
    }
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineAttributes attributes;
    @Autowired EngineMaintenance maintenance;
    @Autowired EngineSettlement settlement;
    @MockitoBean CurrentUserProvider users;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    EngineStore store;

    @BeforeEach void setup(){beans.autowireBean(f);f.users=users;f.start();store=f.store;}

    @Test void actualRecruitKeepsAttributesAndBigMacBonusDormantButCountsFor010And018(){
        long q10=f.id("OFFICIAL_QUEST_010"),q18=f.id("OFFICIAL_QUEST_018");
        f.accept(q10);f.accept(q18);
        var before=attributes.calculate(f.game,f.first);
        long partner=recruit("BIG_MAC");
        assertEquals("PENDING_ACTIVE",status(partner));
        assertEquals("PENDING_ACTIVE",f.games.getPlayerPartners(f.game,f.first,"first").getPartners().get(0).getStatus());
        assertEquals(before,attributes.calculate(f.game,f.first));
        assertEquals(1,f.inventory.partnerCount(f.game,f.first));
        assertFalse(f.quests.hasActivePartner(f.game,f.first,"BIG_MAC"));
        assertEquals("READY_TO_SUBMIT",f.view(q10).getStatus());
        assertEquals(0,f.view(q10).getSubmission().rewardPreview().partnerCoins());
        f.scoped("ISOLATED_MOVE",()->f.facts.position(f.game,f.first,cell("TREE_OF_HARMONY"),"ISOLATED_MOVE",Map.of()));
        assertEquals("READY_TO_SUBMIT",f.view(q18).getStatus());
        assertEquals(0,f.view(q18).getSubmission().rewardPreview().partnerCoins());
        long speed=n(store.player(f.game,f.first),"current_speed_points");
        f.act("END_TURN",Map.of());
        assertEquals("ACTIVE",status(partner));assertEquals(1,f.count("PARTNER_ACTIVATED"));
        assertEquals(speed,n(store.player(f.game,f.first),"current_speed_points"));
        assertTrue(f.quests.hasActivePartner(f.game,f.first,"BIG_MAC"));
        assertEquals(0,f.view(q18).getSubmission().rewardPreview().partnerCoins());
        assertEquals(1,f.view(q10).getProgress());assertEquals(1,f.count("PARTNER_RECRUITED"));
        var next=f.request("END_TURN",Map.of());next.setPlayerId(f.second);
        f.games.submitAction(f.game,next,"second");
        int effectiveSpeed=attributes.calculate(f.game,f.first).highest().get("speed");
        assertTrue(effectiveSpeed>before.highest().get("speed"));
        assertEquals(effectiveSpeed,n(store.player(f.game,f.first),"current_speed_points"));
    }

    @Test void evenAnOverduePendingPartnerCannotContributeStatsRerollsOrSkills(){
        var before=attributes.calculate(f.game,f.first);
        long partner=pending("SWEETIE_BELLE",f.first,turn(f.first));
        assertEquals(before,attributes.calculate(f.game,f.first));
        assertFalse(f.quests.hasActivePartner(f.game,f.first,"SWEETIE_BELLE"));
        f.at("WEATHER_FACTORY");
        var check=f.act("WORK",Map.of("attributeType","MAGIC")).getPendingCheck();
        assertFalse(check.getCanReroll());assertEquals("NO_ACTIVE_SWEETIE_BELLE",check.getRerollUnavailableReason());
        f.finish(check,6);f.cycle();
        assertEquals("ACTIVE",status(partner));
        assertTrue(f.act("WORK",Map.of("attributeType","MAGIC")).getPendingCheck().getCanReroll());
    }

    @ParameterizedTest @ValueSource(booleans={false,true})
    void endWaitsForRewardAndOnlyThenActivatesOnceWithoutSideEffects(boolean win){
        long partner=pending("PRINCESS_LUNA",f.first,turn(f.first)+1);
        long other=pending("BIG_MAC",f.second,turn(f.second)+1);
        effect("END","END_CHOICE",Map.of("category","OPTIONAL","resource","PRESTIGE","amount",win?20:1));
        effect("EVENT","ACTIVATION_MUST_NOT_REACT",Map.of("onEvent","PARTNER_ACTIVATED","resource","COINS","amount",99,"drawItems",1));
        effect("PASSIVE","EXPIRING_TEST",Map.of("magic",1));
        store.changed("UPDATE game_runtime_effect SET expires_personal_turn=? WHERE game_id=? AND source_code='EXPIRING_TEST'",turn(f.first),f.game);
        long endingTurn=turn(f.first);
        long seq=n(session(),"current_turn_seq");
        var end=f.request("END_TURN",Map.of());
        var blocked=f.games.submitAction(f.game,end,"first");
        assertEquals("END",s(store.state(f.game),"phase"));assertEquals(seq,n(session(),"current_turn_seq"));
        assertEquals("PENDING_ACTIVE",status(partner));assertEquals(0,f.count("PARTNER_ACTIVATED"));
        assertEquals(0,activationExecutions());
        var head=f.rewards.head(f.game);
        var settle=f.request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",n(objects(head.get("candidates_json")).get(0),"cardId")));
        var result=f.games.submitAction(f.game,settle,"first");
        assertEquals("ACTIVE",status(partner));assertEquals("PENDING_ACTIVE",status(other));assertEquals(1,f.count("PARTNER_ACTIVATED"));
        assertNull(f.rewards.head(f.game));assertEquals(3,n(store.player(f.game,f.first),"coins"));
        assertEquals(endingTurn,turn(f.first));assertEquals(1,activationExecutions());
        long activated=eventId("PARTNER_ACTIVATED");
        assertTrue(eventId("TURN_ENDED")<activated);assertTrue(eventId("PRESTIGE_GAINED")<activated);
        assertTrue(eventId("EFFECT_EXPIRED")>0 && eventId("EFFECT_EXPIRED")<activated);
        assertTrue(eventId("TURN_COMPLETED")>0 && eventId("TURN_COMPLETED")<activated);
        if(win){
            assertTrue(eventId("GAME_FINISHED")<activated);
            assertEquals("FINISHED",s(session(),"status"));assertEquals(seq,n(session(),"current_turn_seq"));
            var ranking=objects(store.one("SELECT ranking_json FROM game_final_result WHERE game_id=?",f.game).get("ranking_json"));
            assertEquals(20,n(ranking.get(0),"rawPrestige"));
        }else{
            assertEquals("RUNNING",s(session(),"status"));
            assertEquals(seq+1,n(session(),"current_turn_seq"));
            assertTrue(activated<eventId("TURN_ENTERED"));
        }
        assertEquals(json(blocked),json(f.games.submitAction(f.game,end,"first")));
        assertEquals(json(result),json(f.games.submitAction(f.game,settle,"first")));
        maintenance.advance(f.game);assertEquals(1,f.count("PARTNER_ACTIVATED"));
    }

    @Test void activationEventFailureAlsoRollsBackVictoryAndAllowsIdenticalRetry(){
        long partner=pending("BIG_MAC",f.first,turn(f.first)+1);
        store.jdbc().update("UPDATE game_player SET prestige=20 WHERE id=?",f.first);
        var end=f.request("END_TURN",Map.of());String before=f.fingerprint();String rule="activation_fail_"+f.game;
        store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+rule+" CHECK(game_id<>"+f.game+" OR event_type<>'PARTNER_ACTIVATED')");
        try{assertThrows(RuntimeException.class,()->f.games.submitAction(f.game,end,"first"));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+rule);}
        assertEquals(before,f.fingerprint());assertEquals("PENDING_ACTIVE",status(partner));assertEquals(0,activationExecutions());
        assertTrue(store.rows("SELECT game_id FROM game_final_result WHERE game_id=?",f.game).isEmpty());assertEquals("MIDDLE",s(store.state(f.game),"phase"));
        f.games.submitAction(f.game,end,"first");
        assertEquals("FINISHED",s(session(),"status"));assertEquals("ACTIVE",status(partner));assertEquals(1,f.count("GAME_FINISHED"));assertEquals(1,f.count("PARTNER_ACTIVATED"));
    }

    @ParameterizedTest @ValueSource(booleans={false,true})
    void offlineEndAndPausedHandoffResumeDoNotDuplicateActivation(boolean alreadyAtLegacyHandoff){
        long partner=pending("BIG_MAC",f.first,turn(f.first)+1);
        long seq=n(session(),"current_turn_seq");
        store.jdbc().update("UPDATE game_player SET is_connected=0,disconnected_at=? WHERE game_id=?",LocalDateTime.now().minusSeconds(11),f.game);
        if(alreadyAtLegacyHandoff){
            store.jdbc().update("UPDATE game_engine_state SET phase='END',phase_cursor=5,paused_reason='ALL_OFFLINE' WHERE game_id=?",f.game);
            maintenance.advance(f.game);assertEquals("PENDING_ACTIVE",status(partner));
        }else{
            maintenance.advance(f.game);
            assertEquals("ACTIVE",status(partner));assertEquals("ALL_OFFLINE",s(store.state(f.game),"paused_reason"));
            assertEquals(seq,n(session(),"current_turn_seq"));assertEquals(1,f.count("PARTNER_ACTIVATED"));
        }
        var request=new PlayerConnectionRequest();request.setClientInstanceId(UUID.randomUUID().toString());
        f.games.updatePlayerConnection(f.game,f.first,true,request,"first");
        maintenance.advance(f.game);maintenance.advance(f.game);
        assertEquals("ACTIVE",status(partner));assertEquals(1,f.count("PARTNER_ACTIVATED"));
        assertEquals(1,activationExecutions());assertNull(s(store.state(f.game),"paused_reason"));
    }

    @Test void extraTurnRefreshIncludesNewPartnerAndKeepsStartEffectsInStart(){
        long partner=pending("PRINCESS_LUNA",f.first,turn(f.first)+1);
        long turn=turn(f.first);
        effect("START","PARTNER_START_TEST",Map.of("category","PARTNER","resource","COINS","amount",1));
        store.insert("INSERT INTO game_extra_turn_qualification(game_id,player_id,source_code,source_key,priority,status) VALUES(?,?,'ISOLATED','PARTNER_EXTRA',0,'QUEUED')",f.game,f.first);
        f.act("END_TURN",Map.of());
        assertEquals("ACTIVE",status(partner));assertEquals(turn+1,turn(f.first));assertEquals(1,n(store.state(f.game),"is_extra"));
        assertTrue(eventId("PARTNER_ACTIVATED")<eventId("COINS_GAINED"));
        var p=store.player(f.game,f.first);var stats=attributes.calculate(f.game,f.first).highest();
        assertEquals(stats.get("speed").longValue(),n(p,"current_speed_points"));assertEquals(stats.get("social").longValue(),n(p,"current_social_points"));
        assertEquals(4,n(p,"coins"));assertEquals(1,f.count("PARTNER_ACTIVATED"));
    }

    @ParameterizedTest @ValueSource(booleans={false,true})
    void abortAndDirectVictoryDoNotForceAnEnd(boolean directWin){
        long partner=pending("BIG_MAC",f.first,turn(f.first)+1);
        long user=n(store.player(f.game,f.first),"user_id");
        if(directWin){
            var actor=new GamePlayer();actor.setId(f.first);actor.setUserId(user);
            f.scoped("ISOLATED_DIRECT_WIN",()->settlement.finishGameImmediately(f.game,actor,null,"隔离直胜"));
        } else settlement.abort(f.game,user);
        assertEquals("FINISHED",s(session(),"status"));assertEquals("PENDING_ACTIVE",status(partner));
        assertEquals("MIDDLE",s(store.state(f.game),"phase"));assertEquals(0,activationExecutions());assertEquals(0,f.count("PARTNER_ACTIVATED"));
    }

    long recruit(String code){
        store.jdbc().update("UPDATE game_player SET prestige=6 WHERE id=?",f.first);
        EngineTestDatabase.orderPartners(store,f.game,code);
        f.at("PARTNER_SUMMON");
        f.finish(f.act("DRAW_PARTNER_OFFER",Map.of()).getPendingCheck(),6);
        var head=f.rewards.head(f.game);
        var card=objects(head.get("candidates_json")).stream().filter(c->n(c,"partnerId")==partnerId(code)).findFirst().orElseThrow();
        return f.act("RECRUIT_PARTNER_FROM_OFFER",Map.of("rewardId",n(head,"id"),"cardId",n(card,"cardId"),"conditionIndex",1)).getPartnerRecruit().getPlayerPartnerId();
    }
    long pending(String code,long player,long effective){
        long id=store.insert("INSERT INTO player_partner(game_id,player_id,partner_id,status) VALUES(?,?,?,'PENDING_ACTIVE')",f.game,player,partnerId(code));
        store.changed("INSERT INTO game_partner_activation(player_partner_id,game_id,player_id,effective_personal_turn) VALUES(?,?,?,?)",id,f.game,player,effective);return id;
    }
    void effect(String phase,String code,Map<String,Object> payload){
        store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,?,?,?,0,?,?,'ACTIVE')",f.game,f.first,code,code,phase,json(payload),turn(f.first));
    }
    long activationExecutions(){return n(store.one("SELECT COUNT(*) c FROM game_phase_execution WHERE game_id=? AND player_id=? AND phase='END' AND effect_code='PARTNER_ACTIVATION'",f.game,f.first),"c");}
    long eventId(String type){return n(store.one("SELECT MAX(id) id FROM game_event_log WHERE game_id=? AND event_type=?",f.game,type),"id");}
    long cell(String tag){return n(store.configs(f.game,ResourceKind.CELL,true).stream().filter(c->tag(c,tag)).findFirst().orElseThrow(),"id");}
    long turn(long player){return n(store.clock(f.game,player),"personal_turn_no");}
    long partnerId(String code){return n(store.one("SELECT source_id FROM game_copy_partner WHERE game_id=? AND logical_code=?",f.game,code),"source_id");}
    String status(long instance){return s(store.one("SELECT status FROM player_partner WHERE id=?",instance),"status");}
    Map<String,Object> session(){return store.one("SELECT * FROM game_session WHERE id=?",f.game);}
}
