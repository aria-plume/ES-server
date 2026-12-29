package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.check.EngineServerDice;
import com.ariaplume.es.game.engine.resource.EngineItemState;
import com.ariaplume.es.game.engine.review.duel.QuestDuel;
import com.ariaplume.es.rule.check.dto.ServerDiceRequest;
import com.ariaplume.es.rule.check.vo.PendingCheckVO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;

import javax.sql.DataSource;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// UNREVIEWED_LOCAL：仅隔离 H2。准备同格、面板和余额，不直接填写判定结果或任务进度。
@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.map-id=1","es.engine.initial-delay-ms=3600000",
        "es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class DuelPackTest {
    @TestConfiguration static class Database {
        @Bean @Primary DataSource duelOnly() throws Exception {
            if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null)throw new IllegalStateException("仅允许隔离 H2");
            var ds=EngineTestDatabase.create();
            try(var c=ds.getConnection()) {assertTrue(c.getMetaData().getURL().startsWith("jdbc:h2:mem:"));}
            return ds;
        }
    }
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineStore store;
    @Autowired QuestDuel duel;
    @Autowired EngineItemState effects;
    @Autowired EngineServerDice dice;
    @MockitoBean CurrentUserProvider users;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    long quest,instance;

    @BeforeEach void setup() {
        beans.autowireBean(f); f.users=users; f.start();
        quest=f.id("OFFICIAL_QUEST_062");
        f.accept(quest); instance=f.instance(quest);
        sameCell();
    }

    private void sameCell() {
        store.changed("UPDATE game_player SET current_cell_id=? WHERE game_id=? AND id=?",
                n(store.player(f.game,f.first),"current_cell_id"),f.game,f.second);
    }
    private Map<String,Object> startPayload() {
        return Map.of("questInstanceId",instance,"targetPlayerId",f.second,"attributeType","STRENGTH");
    }
    private void arrange(int attack,int defense) {
        f.cycle(); sameCell();
        effects.save(f.game,f.first,"DUEL_FIXTURE","A",Map.of("set_strength",attack,"reviewStatus","UNREVIEWED_LOCAL"),null);
        effects.save(f.game,f.second,"DUEL_FIXTURE","B",Map.of("set_magic",defense,"set_mind",defense,"reviewStatus","UNREVIEWED_LOCAL"),null);
        store.changed("UPDATE game_player SET prestige=4 WHERE game_id=? AND id=?",f.game,f.first);
        store.changed("UPDATE game_player SET prestige=1 WHERE game_id=? AND id=?",f.game,f.second);
    }
    private long prestige(long player){return n(store.player(f.game,player),"prestige");}
    private Map<String,Object> state(){return object(duel.view(f.game,f.first).get("duel"));}
    private ServerDiceRequest confirmBody(PendingCheckVO check) {
        return new ServerDiceRequest(UUID.randomUUID().toString(),check.getStateVersion(),check.getAuthorizationRound());
    }
    private void confirm(String auth) {
        var check=f.checks.get(f.game,auth);
        assertTrue(check.getCanConfirm());
        f.checks.confirm(f.game,check.getCheckId(),confirmBody(check),auth);
    }
    private void choose(boolean abandon) {
        long before=f.count("CHECK_DICE_GENERATED");
        var head=f.rewards.head(f.game);
        assertEquals(f.second,n(head,"player_id"));
        assertEquals("QUEST_DUEL_ATTRIBUTE",s(head,"source_type"));
        assertEquals(6,objects(head.get("candidates_json")).size());
        long card=n(objects(head.get("candidates_json")).stream().filter(c->"MIND".equals(s(c,"attributeType"))).findFirst().orElseThrow(),"cardId");
        Map<String,Object> payload=abandon?Map.of("rewardId",n(head,"id"),"abandon",true):Map.of("rewardId",n(head,"id"),"cardId",card);
        assertThrows(BusinessException.class,()->f.act("RESOLVE_TURN_START_EFFECT",payload));
        var request=f.request("RESOLVE_TURN_START_EFFECT",payload); request.setPlayerId(f.second);
        var response=f.games.submitAction(f.game,request,"second");
        assertEquals(json(response),json(f.games.submitAction(f.game,request,"second")));
        assertNull(f.rewards.head(f.game));
        assertEquals("STRENGTH",f.checks.get(f.game,"first").getAttributeType());
        assertEquals(abandon?"MAGIC":"MIND",f.checks.get(f.game,"second").getAttributeType());
        assertEquals(before+2,f.count("CHECK_DICE_GENERATED"));
    }

    @Test void challengerWinsOnceEvenWhenDefenderConfirmsLast() {
        // 接取已支出社交，不能在同一回合再以满社交发起。
        assertThrows(BusinessException.class,()->f.act("QUEST_DUEL",startPayload()));
        arrange(9,1);
        var forged=new HashMap<>(startPayload()); forged.put("defenderAttribute","MAGIC");
        assertThrows(BusinessException.class,()->f.act("QUEST_DUEL",forged));
        f.at("OLD_CASTLE");
        assertThrows(BusinessException.class,()->f.act("QUEST_DUEL",startPayload()));
        sameCell();
        long paid=n(store.player(f.game,f.first),"current_social_points"), before=f.count("SOCIAL_SPENT");
        assertTrue(paid>0);
        var start=f.request("QUEST_DUEL",startPayload());
        var response=f.games.submitAction(f.game,start,"first");
        assertEquals(json(response),json(f.games.submitAction(f.game,start,"first")));
        assertEquals(before+1,f.count("SOCIAL_SPENT"));
        assertEquals(0,n(store.player(f.game,f.first),"current_social_points"));
        assertEquals(paid,n(state(),"socialPaid"));
        assertNull(f.checks.get(f.game,"first"));
        assertFalse(object(duel.view(f.game,f.second).get("duel")).containsKey("attackerAttribute"));
        choose(false);
        var defense=f.checks.get(f.game,"second");
        assertEquals("SERVER_DICE_V1",defense.getDiceProtocol());
        assertThrows(BusinessException.class,()->f.checks.confirm(f.game,defense.getCheckId(),confirmBody(defense),"first"));
        confirm("first");
        assertEquals("IN_PROGRESS",f.view(quest).getStatus());
        assertEquals(4,prestige(f.first)); assertEquals(1,prestige(f.second));
        assertThrows(BusinessException.class,()->f.act("END_TURN",Map.of()));
        assertThrows(BusinessException.class,()->f.checks.confirm(f.game,defense.getCheckId(),confirmBody(defense),"second"));
        var current=f.checks.get(f.game,"second");
        var body=confirmBody(current);
        var result=f.checks.confirm(f.game,current.getCheckId(),body,"second");
        assertEquals(json(result),json(f.checks.confirm(f.game,current.getCheckId(),body,"second")));
        assertEquals("ATTACKER_WON",s(state(),"outcome"));
        assertEquals(1,n(state(),"prestigeTransferred"));
        assertEquals(5,prestige(f.first)); assertEquals(0,prestige(f.second));
        assertEquals(1,f.count("QUEST_DUEL_RESOLVED"));
        assertEquals("READY_TO_SUBMIT",f.view(quest).getStatus());
        f.claim(quest);
        assertEquals(5,prestige(f.first)); assertEquals(0,prestige(f.second));
        assertEquals("COMPLETED",f.view(quest).getStatus());
    }

    @Test void defaultDefenseWinsAfterServerTimeout() {
        arrange(1,9);
        f.act("QUEST_DUEL",startPayload()); choose(true);
        assertEquals(true,state().get("defaulted"));
        confirm("second");
        assertEquals(4,prestige(f.first)); assertEquals(1,prestige(f.second));
        long check=f.checks.get(f.game,"first").getCheckId();
        store.changed("UPDATE pending_game_check SET expires_at=? WHERE game_id=? AND id=?",LocalDateTime.now().minusSeconds(1),f.game,check);
        f.checks.maintain(check,false);
        assertEquals("DEFENDER_WON",s(state(),"outcome"));
        assertEquals(2,prestige(f.first)); assertEquals(3,prestige(f.second));
        assertEquals("FAILED",f.view(quest).getStatus());
        assertNull(f.checks.get(f.game,"first")); assertNull(f.checks.get(f.game,"second"));
        assertEquals(0,f.count("QUEST_PACK_PROGRESS"));
    }

    @Test void tieEndsWithoutTransfer() {
        arrange(4,4);
        var original=ReflectionTestUtils.getField(dice,"random");
        // 只在本例固定服务端随机源，仍由原接口出点和确认。
        try {
            ReflectionTestUtils.setField(dice,"random",new SecureRandom(){@Override public int nextInt(int bound){return 2;}});
            f.act("QUEST_DUEL",startPayload()); choose(false);
            confirm("second"); confirm("first");
        } finally {ReflectionTestUtils.setField(dice,"random",original);}
        assertEquals("TIE",s(state(),"outcome"));
        assertEquals("FAILED",f.view(quest).getStatus());
        assertEquals(4,prestige(f.first)); assertEquals(1,prestige(f.second));
        assertEquals(0,n(state(),"prestigeTransferred"));
        assertEquals(1,f.count("QUEST_DUEL_RESOLVED"));
        assertThrows(BusinessException.class,()->f.act("SUBMIT_QUEST",Map.of("playerQuestId",instance)));
    }

    @Test void damagedSnapshotCancelsOnlyItsBoundPair() {
        arrange(9,1);
        f.act("QUEST_DUEL",startPayload()); choose(false);
        long broken=f.checks.get(f.game,"second").getCheckId();
        store.changed("UPDATE pending_game_check SET preparation_json=NULL WHERE game_id=? AND id=?",f.game,broken);
        f.checks.maintain(broken,true);
        assertEquals("CANCELLED",s(state(),"stage"));
        assertEquals(2,f.count("CHECK_CANCELLED"));
        assertEquals(0,f.count("QUEST_DUEL_RESOLVED"));
        assertEquals("FAILED",f.view(quest).getStatus());
        assertNull(f.checks.get(f.game,"first")); assertNull(f.checks.get(f.game,"second"));
        assertEquals(4,prestige(f.first)); assertEquals(1,prestige(f.second));
    }
}
