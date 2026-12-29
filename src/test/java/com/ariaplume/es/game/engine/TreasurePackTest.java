package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.review.ReviewSupport;
import com.ariaplume.es.game.engine.review.investigation.TreasureQuests;
import com.ariaplume.es.game.engine.review.partnerquests.PartnerQuestReviewService;
import com.ariaplume.es.game.engine.action.EngineResourceExchange;
import com.ariaplume.es.rule.check.vo.PendingCheckVO;
import com.ariaplume.es.rule.check.dto.ServerDiceRequest;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// UNREVIEWED_LOCAL：只交总成统一执行四个新增场景；位置、面板和牌序为隔离前置，不代写任务进度。
@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.map-id=1","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class TreasurePackTest {
    @TestConfiguration static class Database {@Bean @Primary DataSource treasureH2()throws Exception{if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null)throw new IllegalStateException("仅纯隔离H2");var data=EngineTestDatabase.create();try(var c=data.getConnection()){if(!c.getMetaData().getURL().startsWith("jdbc:h2:mem:"))throw new IllegalStateException("禁止外部数据源");}return data;}}
    @Autowired AutowireCapableBeanFactory beans;@Autowired EngineStore store;@Autowired ReviewSupport support;@Autowired PartnerQuestReviewService treasureGrants;@Autowired TreasureQuests treasure;@Autowired EngineResourceExchange exchange;
    @MockitoBean CurrentUserProvider users;
    final Core9HongFangIntegrationTest h=new Core9HongFangIntegrationTest();final EngineQuests038042IntegrationTest f=h.f;
    @BeforeEach void start(){beans.autowireBean(h);h.users=users;h.start();h.randomPoint.set(6);}
    long quest(String code){return n(store.one("SELECT source_id FROM game_copy_quest WHERE game_id=? AND logical_code=?",f.game,code),"source_id");}
    long instance(long quest){return n(store.one("SELECT id FROM player_quest WHERE game_id=? AND player_id=? AND quest_id=? AND status IN('IN_PROGRESS','READY_TO_SUBMIT')",f.game,f.first,quest),"id");}
    String status(long id){return s(store.one("SELECT status FROM player_quest WHERE game_id=? AND id=?",f.game,id),"status");}
    void grant(String code){f.scoped("ISOLATED_TREASURE_GRANT",()->treasureGrants.grantTreasureQuest(f.game,f.first,quest(code)));}
    void magicSix(){f.scoped("ISOLATED_PANEL",()->store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'ISOLATED_PANEL','TREASURE_MAGIC','PASSIVE',0,?,0,'ACTIVE')",f.game,f.first,json(Map.of("magic",4))));}
    void firstTreasure(String code){long id=n(store.configs(f.game,ResourceKind.TREASURE,true).stream().filter(c->code.equals(s(c,"card_code"))).findFirst().orElseThrow(),"id");store.jdbc().update("UPDATE game_investigation_card SET deck_position=deck_position+1000 WHERE game_id=? AND card_status='DECK'",f.game);store.changed("UPDATE game_investigation_card SET deck_position=0 WHERE game_id=? AND investigation_card_id=? AND card_status='DECK'",f.game,id);}
    void confirm(PendingCheckVO c){var body=new ServerDiceRequest(UUID.randomUUID().toString(),c.getStateVersion(),c.getAuthorizationRound());var result=f.checks.confirm(f.game,c.getCheckId(),body,"first");assertEquals(json(result),json(f.checks.confirm(f.game,c.getCheckId(),body,"first")));}
    void pick(long card){var head=f.rewards.head(f.game);var body=f.request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",card));var result=f.games.submitAction(f.game,body,"first");assertEquals(json(result),json(f.games.submitAction(f.game,body,"first")));}
    void submit(long id){f.act("SUBMIT_QUEST",Map.of("playerQuestId",id));}

    @Test void allTwentyOneAndSpecialItemFullBagUsesSameRealCard(){
        assertEquals(68,store.configs(f.game,ResourceKind.QUEST,true).size());
        assertEquals(68,n(store.one("SELECT COUNT(*) c FROM game_quest_deck WHERE game_id=?",f.game),"c"));
        assertEquals(60,store.configs(f.game,ResourceKind.QUEST,true).stream().filter(q->"PUBLIC".equals(s(q,"quest_pool_type"))).count());
        assertEquals(8,n(store.one("SELECT COUNT(*) c FROM game_quest_deck WHERE game_id=? AND status='SPECIAL'",f.game),"c"));
        assertEquals(3,store.rows("SELECT id FROM player_quest_offer WHERE game_id=? AND player_id=0",f.game).size());
        assertEquals(3,store.rows("SELECT id FROM shop_shelf WHERE game_id=?",f.game).size());
        assertEquals(7,n(store.one("SELECT COUNT(*) c FROM game_item_card WHERE game_id=? AND item_id BETWEEN 1033 AND 1039 AND card_status='SPECIAL_AVAILABLE'",f.game),"c"));
        assertEquals(21,store.configs(f.game,ResourceKind.TREASURE,true).size());assertEquals(21,n(store.one("SELECT COUNT(*) c FROM game_investigation_card WHERE game_id=?",f.game),"c"));assertEquals(0,n(store.one("SELECT COUNT(*) c FROM game_item_card WHERE game_id=? AND item_id BETWEEN 1033 AND 1039 AND card_status='DECK'",f.game),"c"));
        magicSix();long one=f.give(1003,f.first);f.give(1004,f.first);f.give(1005,f.first);long real=n(store.one("SELECT id FROM game_item_card WHERE game_id=? AND item_id=1033 AND card_status='SPECIAL_AVAILABLE'",f.game),"id");firstTreasure("INV_ITEM_BADGE");f.at("INVESTIGATION");confirm(f.act("INVESTIGATE",Map.of("attributeType","MAGIC")).getPendingCheck());var card=objects(f.rewards.head(f.game).get("candidates_json")).get(0);assertEquals("INV_ITEM_BADGE",s(card,"cardCode"));pick(n(card,"cardId"));assertEquals("ITEM",s(f.rewards.head(f.game),"kind"));assertEquals(real,n(objects(f.rewards.head(f.game).get("candidates_json")).get(0),"cardId"));assertEquals("PENDING",s(store.one("SELECT card_status FROM game_item_card WHERE id=?",real),"card_status"));f.act("DISCARD_ITEM",Map.of("playerItemId",one));pick(real);assertEquals(1,n(store.one("SELECT COUNT(*) c FROM player_item WHERE game_id=? AND item_id=1033 AND item_card_id=? AND location='HAND'",f.game,real),"c"));
    }
    @Test void threeInvestigationsNoTreasureThenMoneyLocksAndExchangeUsesOneQuote(){
        magicSix();grant(TreasureQuests.AMBASSADOR);long ambassador=instance(quest(TreasureQuests.AMBASSADOR));var cells=store.configs(f.game,ResourceKind.CELL,true).stream().filter(c->tag(c,"INVESTIGATION")).limit(3).toList();assertEquals(3,cells.size());
        for(int i=0;i<3;i++){if(i>0)f.cycle();store.changed("UPDATE game_player SET current_cell_id=? WHERE id=?",n(cells.get(i),"id"),f.first);confirm(f.act("INVESTIGATE",Map.of("attributeType","MAGIC")).getPendingCheck());assertNull(f.rewards.head(f.game));assertEquals(0,n(store.one("SELECT investigation_available FROM game_cell_runtime WHERE game_id=? AND cell_id=?",f.game,n(cells.get(i),"id")),"investigation_available"));assertEquals(i+1,n(store.one("SELECT progress FROM player_quest WHERE id=?",ambassador),"progress"));}
        assertEquals(0,f.count("INVESTIGATION_CARD_DRAWN"));assertEquals("READY_TO_SUBMIT",status(ambassador));long before=n(store.player(f.game,f.first),"prestige");submit(ambassador);assertEquals(before+15,n(store.player(f.game,f.first),"prestige"));
        store.changed("UPDATE game_player SET coins=9 WHERE id=?",f.first);grant(TreasureQuests.MONEY);long money=instance(quest(TreasureQuests.MONEY));assertEquals("IN_PROGRESS",status(money));f.cycle();f.at("EXCHANGE");var one=f.request("RESOURCE_EXCHANGE",Map.of("direction","PRESTIGE_TO_COINS","groups",1));var result=f.games.submitAction(f.game,one,"first");assertEquals(json(result),json(f.games.submitAction(f.game,one,"first")));assertEquals("READY_TO_SUBMIT",status(money));f.cycle();f.at("EXCHANGE");f.act("RESOURCE_EXCHANGE",Map.of("direction","COINS_TO_PRESTIGE","groups",1));assertEquals(9,n(store.player(f.game,f.first),"coins"));assertEquals("READY_TO_SUBMIT",status(money));submit(money);assertEquals(2,n(exchange.quote(f.game,f.first),"coinsToPrestigeCoinsPerGroup"));f.cycle();f.at("EXCHANGE");f.act("RESOURCE_EXCHANGE",Map.of("direction","COINS_TO_PRESTIGE","groups",1));assertEquals(7,n(store.player(f.game,f.first),"coins"));assertEquals(3,f.count("RESOURCE_EXCHANGED"));
    }
    @Test void fourOrdinaryCompletionsSuppressedIncludingFourthAndSoloCannotRestore(){
        grant("OFFICIAL_QUEST_071");grant(TreasureQuests.HERO);long hero=instance(quest(TreasureQuests.HERO));long coins=n(store.player(f.game,f.first),"coins"),prestige=n(store.player(f.game,f.first),"prestige");int index=0;
        for(String code:List.of("OFFICIAL_QUEST_006","OFFICIAL_QUEST_017","OFFICIAL_QUEST_047","OFFICIAL_QUEST_051")){long q=quest(code);f.accept(q);long owned=f.give(List.of(1003L,1004L,1005L,1016L).get(index++),f.first);var config=store.admitted(f.game,ResourceKind.QUEST,q);String tag=s(config,"required_cell_tag");if(code.endsWith("017")){var cell=store.configs(f.game,ResourceKind.CELL,true).stream().filter(c->tag(c,"PONYVILLE_BUILDING") && !tag(c,"CITY_HALL") && !tag(c,"SHOP")).findFirst().orElseThrow();store.changed("UPDATE game_player SET current_cell_id=? WHERE id=?",n(cell,"id"),f.first);}else f.at(tag);f.act("SUBMIT_QUEST_ITEM",Map.of("questId",q,"playerItemId",owned));long id=instance(q);submit(id);assertEquals(coins,n(store.player(f.game,f.first),"coins"));assertEquals(prestige,n(store.player(f.game,f.first),"prestige"));assertTrue(Boolean.TRUE.equals(object(store.one("SELECT settlement_json FROM game_quest_runtime WHERE player_quest_id=?",id).get("settlement_json")).get("rewardSuppressed")));assertNull(f.rewards.head(f.game));}
        assertEquals("READY_TO_SUBMIT",status(hero));assertFalse(treasure.suppress(f.game,f.first,quest("OFFICIAL_QUEST_006")));submit(hero);assertEquals(prestige+15,n(store.player(f.game,f.first),"prestige"));
    }
    @Test void continuousConfirmationFifoRewardKeepThenInsufficientEndsWithoutPenalty(){
        grant(TreasureQuests.CONTINUOUS);long quest=quest(TreasureQuests.CONTINUOUS),instance=instance(quest);f.at("CRYSTAL_CASTLE");var prepared=f.act("QUEST_FULL_SOCIAL_CHECK",Map.of("questId",quest,"playerQuestId",instance,"attributeType","CHARM","diceProtocol","SERVER_DICE_V1")).getPendingCheck();confirm(prepared);assertEquals("TREASURE_CONTINUE",s(f.rewards.head(f.game),"source_type"));long before=n(store.player(f.game,f.first),"prestige");pick(1);assertEquals(before+2,n(store.player(f.game,f.first),"prestige"));assertEquals("IN_PROGRESS",status(instance));assertEquals(0,f.count("QUEST_COMPLETED"));
        f.cycle();h.randomPoint.set(1);f.at("CRYSTAL_CASTLE");confirm(f.act("QUEST_FULL_SOCIAL_CHECK",Map.of("questId",quest,"playerQuestId",instance,"attributeType","CHARM","diceProtocol","SERVER_DICE_V1")).getPendingCheck());long coins=n(store.player(f.game,f.first),"coins");pick(1);assertEquals(coins-2,n(store.player(f.game,f.first),"coins"));assertEquals("IN_PROGRESS",status(instance));
        f.cycle();f.at("CRYSTAL_CASTLE");confirm(f.act("QUEST_FULL_SOCIAL_CHECK",Map.of("questId",quest,"playerQuestId",instance,"attributeType","CHARM","diceProtocol","SERVER_DICE_V1")).getPendingCheck());long insufficient=n(store.player(f.game,f.first),"coins");assertTrue(insufficient<2);pick(1);assertEquals(insufficient,n(store.player(f.game,f.first),"coins"));assertEquals(before+2,n(store.player(f.game,f.first),"prestige"));assertEquals("FAILED",status(instance));assertEquals(0,f.count("QUEST_COMPLETED"));assertNull(f.rewards.head(f.game));
    }
}
