package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.action.EngineItemActions;
import com.ariaplume.es.game.engine.check.EngineChecks;
import com.ariaplume.es.game.engine.check.EngineServerDice;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.review.trials.TrialQuests;
import com.ariaplume.es.rule.check.vo.PendingCheckVO;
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

// UNREVIEWED_LOCAL：只替换认证及服务端随机源，复用实卡接取、原行动与最终确认。
@SpringBootTest(properties={"spring.config.name=trial-pack-isolated","spring.sql.init.mode=never",
        "app.security.token-secret=${random.uuid}","mybatis.mapper-locations=classpath:/mapper/**/*.xml",
        "mybatis.configuration.map-underscore-to-camel-case=true","es.engine.map-id=1","es.engine.batch=CORE_9_PUBLIC_SHOP",
        "es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000",
        "es.room.character-selection.initial-delay-ms=3600000"})
class TrialPackTest {
    @TestConfiguration static class Fixture {
        @Bean @Primary DataSource trialsH2() throws Exception {
            if(!Objects.toString(System.getenv("ES_ENGINE_V2_MYSQL_URL"),"").isBlank())
                throw new IllegalStateException("判定任务仅允许隔离 H2");
            var ds=EngineTestDatabase.create();
            if(!(ds instanceof org.h2.jdbcx.JdbcDataSource h2) || !h2.getURL().startsWith("jdbc:h2:mem:"))
                throw new IllegalStateException("拒绝非内存 H2 数据源");
            return ds;
        }
    }

    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineStore store;
    @Autowired EngineChecks checks;
    @Autowired EngineItemActions items;
    @Autowired TrialQuests trials;
    @MockitoBean CurrentUserProvider users;
    final Core9HongFangIntegrationTest h=new Core9HongFangIntegrationTest();
    final EngineQuests038042IntegrationTest f=h.f;
    long game,player;

    @BeforeEach void start(){
        beans.autowireBean(h);
        h.users=users;
        h.start();
        h.randomPoint.set(6);
        game=f.game;
        player=f.first;
    }

    long accept(String number){
        long quest=f.id("OFFICIAL_QUEST_"+number);
        f.accept(quest);
        return quest;
    }

    long social(){return n(store.player(game,player),"current_social_points");}

    PendingCheckVO roll(long quest,String attribute,boolean full){
        return f.act(full?"QUEST_FULL_SOCIAL_CHECK":"QUEST_SOCIAL_CHECK",
                Map.of("playerQuestId",f.instance(quest),"questId",quest,"attributeType",attribute,
                        "diceProtocol",EngineServerDice.PROTOCOL)).getPendingCheck();
    }

    void arrive(String tag){
        long cell=n(store.configs(game,ResourceKind.CELL,true).stream().filter(c->tag(c,tag)).findFirst().orElseThrow(),"id");
        f.scoped("ISOLATED_MOVE",()->assertTrue(f.facts.position(game,player,cell,"ISOLATED_MOVE",Map.of())));
    }

    @Test void failedAttemptConsumesAttributeButContinuationIsFree(){
        long quest=accept("003");
        f.at("SWEET_APPLE_ACRES");
        assertThrows(BusinessException.class,()->roll(quest,"SPEED",true));
        f.cycle();
        long full=social();
        assertTrue(full>0);
        h.randomPoint.set(1);
        var first=roll(quest,"SPEED",true);
        assertEquals(full,first.getSocialCost().longValue());
        assertFalse(h.confirm(first).getCheckResult().getSuccess());
        assertEquals(0,social());
        assertEquals(1,f.view(quest).getProgress());
        assertTrue(trials.continuing(game,player));
        assertThrows(BusinessException.class,()->roll(quest,"SPEED",true));
        var preview=checks.preview(game,player,"QUEST_FULL_SOCIAL_CHECK",quest,f.instance(quest),null,"STRENGTH");
        assertEquals(0,n(preview,"socialCost"));
        h.randomPoint.set(6);
        var second=roll(quest,"STRENGTH",true);
        assertEquals(0,second.getSocialCost());
        h.confirm(second);
        assertFalse(trials.continuing(game,player));
        var paid=f.claim(quest).getQuestSettlement();
        assertEquals(1,paid.coinsGranted());
        assertEquals(1,paid.prestigeGranted());
    }

    @Test void selectionIsAuthoritativeAndPreparesExactlyOneSecondRoll(){
        long quest=accept("041"), instance=f.instance(quest);
        f.at("RAINBOW_DASH_HOUSE");
        long before=social();
        assertThrows(BusinessException.class,()->roll(quest,"STRENGTH",false));
        assertThrows(BusinessException.class,()->f.act("QUEST_041_ROLL_ATTRIBUTE",Map.of("playerQuestId",instance,"attributeType","SPEED")));
        h.randomPoint.set(1);
        var first=f.act("QUEST_041_ROLL_ATTRIBUTE",Map.of("playerQuestId",instance,"diceProtocol",EngineServerDice.PROTOCOL)).getPendingCheck();
        assertEquals("TRIAL_ATTRIBUTE",first.getBusinessType());
        assertEquals(before-2,social());
        h.randomPoint.set(6);
        var body=h.body(first);
        f.checks.confirm(game,first.getCheckId(),body,"first");
        var second=h.current();
        assertNotEquals(first.getCheckId(),second.getCheckId());
        assertEquals("QUEST",second.getBusinessType());
        assertEquals("STRENGTH",second.getAttributeType());
        assertEquals(first.getCheckId().longValue(),n(second.getPreparation(),"selectorCheckId"));
        assertEquals(0,second.getSocialCost());
        assertEquals(0,f.view(quest).getProgress());
        f.checks.confirm(game,first.getCheckId(),body,"first");
        assertEquals(second.getCheckId(),h.current().getCheckId());
        assertEquals(2,f.count("CHECK_DICE_GENERATED"));
        h.confirm(second);
        assertEquals(before-2,social());
        assertEquals("READY_TO_SUBMIT",f.view(quest).getStatus());
        assertEquals(1,f.count("QUEST_PACK_PROGRESS"));
    }

    @Test void fashionShopIsOneHomeAndOnlySubmissionCreatesTheFaceDownCard(){
        long fashion=accept("037"),homes=accept("040");
        f.at("FASHION_SHOP");
        h.confirm(roll(homes,"MIND",false));
        assertEquals(1,f.view(homes).getProgress());
        assertThrows(BusinessException.class,()->roll(homes,"MIND",false));
        h.confirm(roll(fashion,"CHARM",false));
        assertEquals("READY_TO_SUBMIT",f.view(fashion).getStatus());
        assertTrue(items.fashionIds(game,player).isEmpty());
        var request=f.request("SUBMIT_QUEST",Map.of("playerQuestId",f.instance(fashion)));
        var receipt=f.games.submitAction(game,request,"first");
        assertEquals(json(receipt),json(f.games.submitAction(game,request,"first")));
        var paid=receipt.getRewardSettlement();
        assertEquals(List.of(Map.of("type","FASHION_PLACED","text","获得制衣卡 ×1")),paid.get("specialRewards"));
        assertEquals(List.of(),paid.get("acquiredCards"));
        JourneyPackTest.evidence("fashion",paid);
        assertEquals(1,f.count("FASHION_PLACED"));
        var ids=items.fashionIds(game,player);
        assertEquals(1,ids.size());
        f.at("SHOP");
        long before=n(store.player(game,player),"coins");
        f.act("SELL_FASHION",Map.of("fashionId",ids.get(0),"reward","COINS"));
        assertEquals(before+4,n(store.player(game,player),"coins"));
        assertTrue(items.fashionIds(game,player).isEmpty());
    }

    @Test void fashionWithoutDrawableCardDoesNotReportPlacement(){
        long quest=accept("037");
        f.at("FASHION_SHOP");
        h.confirm(roll(quest,"CHARM",false));
        store.jdbc().update("UPDATE game_item_card SET card_status='PENDING',owner_player_id=?,deck_position=NULL WHERE game_id=? AND card_status IN('DECK','DISCARD')",f.second,game);
        var paid=f.claim(quest).getRewardSettlement();
        assertEquals(List.of(),paid.get("specialRewards"));
        assertTrue(items.fashionIds(game,player).isEmpty());
        assertEquals(0,f.count("FASHION_PLACED"));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings={"failure","drawn","empty"})
    void storybookMessageUsesThisDrawOnly(String scenario){
        boolean failed="failure".equals(scenario),empty="empty".equals(scenario);
        h.randomPoint.set(failed?1:6);
        var check=h.prepare("STORYBOOK");
        // 只在隔离夹具暂占余牌和可回收实卡，保留全部实卡数量及正常抽取代码。
        if(empty)store.jdbc().update("UPDATE game_quest_deck SET status='PENDING',owner_player_id=?,deck_position=NULL WHERE game_id=? AND status IN('DECK','DISCARD')",f.second,game);
        var body=h.body(check);
        var response=f.checks.confirm(game,check.getCheckId(),body,"first");
        assertEquals(json(response),json(f.checks.confirm(game,check.getCheckId(),body,"first")));
        String message=failed?"故事书判定失败，本次未获得新任务。":empty?"判定成功，但任务牌堆不足。":"获得新的任务选择机会，可接受或免费放弃。";
        assertEquals(!failed,response.getCheckResult().getSuccess());
        assertEquals(message,response.getPlayerFacingMessage());
        assertTrue(response.getLogs().stream().noneMatch(log->log.contains(message)||log.contains("原费用")||log.contains("任务牌库不足")));
        int count=failed||empty?0:1;
        assertEquals(count,response.getPendingRewardsCreated().size());
        assertEquals(0,n(store.one("SELECT COUNT(*) c FROM player_quest WHERE game_id=? AND player_id=? AND status='IN_PROGRESS'",game,player),"c"));
        if(count==1){
            assertEquals("QUEST",s(f.rewards.head(game),"kind"));
            assertEquals("STORYBOOK",s(f.rewards.head(game),"source_type"));
            assertEquals(1,n(response.getRewardSettlement(),"pendingClaimCount"));
            assertEquals(List.of(),response.getRewardSettlement().get("acquiredCards"));
        }else{
            assertNull(f.rewards.head(game));
            assertNull(response.getRewardSettlement());
        }
        JourneyPackTest.evidence("storybook-"+scenario,Map.of("playerFacingMessage",response.getPlayerFacingMessage(),
                "logs",response.getLogs(),"pendingRewardsCreated",response.getPendingRewardsCreated(),"checkResult",response.getCheckResult()));
    }

    @Test void inventoryQuotesMatchActualSalesAndReplay(){
        f.at("SHOP");
        long trophy=f.give(1023,player),gem=f.give(1030,player);
        var inventory=f.games.getPlayerInventory(game,player,"first");
        assertThrows(BusinessException.class,()->f.games.getPlayerInventory(game,player,"second"));
        var quotes=new TreeMap<Long,Object>();
        inventory.getItems().forEach(i->quotes.put(i.getItemId(),i.getSalePreview()));
        assertEquals(new com.ariaplume.es.game.engine.resource.EngineItemRules.SalePreview(0,1,2,0),quotes.get(1023L));
        assertEquals(new com.ariaplume.es.game.engine.resource.EngineItemRules.SalePreview(0,1,0,2),quotes.get(1030L));
        assertEquals(new com.ariaplume.es.game.engine.resource.EngineItemRules.SalePreview(1,1,0,0),
                com.ariaplume.es.game.engine.resource.EngineItemRules.sale(store.admitted(game,ResourceKind.ITEM,1013)));
        assertNull(com.ariaplume.es.game.engine.resource.EngineItemRules.sale(store.admitted(game,ResourceKind.ITEM,1039)));
        long before=social(),prestige=n(store.player(game,player),"prestige");
        var sale=f.request("SHOP_SELL_ITEM",Map.of("playerItemId",trophy));
        var receipt=f.games.submitAction(game,sale,"first");
        assertEquals(1,n(receipt.getItemOperation(),"socialSpent"));
        assertEquals(before-1,n(receipt.getItemOperation(),"socialAfter"));
        assertEquals(2,receipt.getItemSell().getPrestigeGranted());
        assertEquals(2,n(object(receipt.getRewardSettlement().get("prestige")),"systemGranted"));
        var trophyReplay=f.games.submitAction(game,sale,"first");
        assertEquals(1,n(trophyReplay.getItemOperation(),"socialSpent"));
        assertEquals(json(receipt),json(trophyReplay));
        assertEquals(prestige+2,n(store.player(game,player),"prestige"));
        assertEquals(before-1,social());
        var next=f.request("SHOP_SELL_ITEM",Map.of("playerItemId",gem));
        var sold=f.games.submitAction(game,next,"first");
        assertEquals(1,n(sold.getItemOperation(),"socialSpent"));
        assertEquals(before-2,n(sold.getItemOperation(),"socialAfter"));
        assertEquals(2,n(sold.getRewardSettlement(),"pendingClaimCount"));
        assertEquals(2,((List<?>)sold.getItemOperation().get("pendingRewardsCreated")).size());
        assertEquals(0,f.inventory.itemCount(game,player));
        assertEquals(json(sold.getNextAvailableActions()),json(sold.getPlayerViewState().getEngineState().get("availableActions")));
        var gemReplay=f.games.submitAction(game,next,"first");
        assertEquals(1,n(gemReplay.getItemOperation(),"socialSpent"));
        assertEquals(json(sold),json(gemReplay));
        assertEquals(before-2,social());
        assertEquals(2,store.rows("SELECT id FROM game_pending_reward WHERE game_id=? AND player_id=? AND source_type='GEM_SALE_REWARD' AND source_id=?",game,player,gem).size());
        if(Boolean.getBoolean("es.sale.audit"))System.out.println("SALE_EVIDENCE="+json(Map.of(
                "quotes",quotes,"trophy",receipt.getItemSell(),"gem",sold.getRewardSettlement(),
                "trophyItemOperation",receipt.getItemOperation(),"gemItemOperation",sold.getItemOperation(),
                "trophyReplaySocialSpent",trophyReplay.getItemOperation().get("socialSpent"),
                "gemReplaySocialSpent",gemReplay.getItemOperation().get("socialSpent"))));
    }

    @Test void routeUsesOnlyPostAcceptanceArrivalsAndExactCheckRejectsOvershoot(){
        // 先核验新副本，再仅在内存库模拟一局已经冻结旧文案的任务与目标。
        long id=f.id("OFFICIAL_QUEST_012");
        var copy=store.admitted(game,ResourceKind.QUEST,id);
        assertTrue(s(copy,"description").contains("最终值恰好为6"));
        var goal=object(store.one("SELECT config_json FROM game_copy_quest_objective WHERE game_id=? AND source_id=?",game,-id).get("config_json"));
        assertEquals(s(copy,"description"),s(goal,"text"));
        var template=store.one("SELECT description,location_text FROM quest_config WHERE id=?",id);
        copy.put("description",s(template,"description"));
        copy.put("location_text",s(template,"location_text"));
        goal.put("text",s(template,"description"));
        store.changed("UPDATE game_copy_quest SET config_json=? WHERE game_id=? AND source_id=?",json(copy),game,id);
        store.changed("UPDATE game_copy_quest_objective SET config_json=? WHERE game_id=? AND source_id=?",json(goal),game,-id);
        arrive("FLUTTERSHY_COTTAGE");
        long route=accept("004"), exact=accept("012");
        arrive("SWEET_APPLE_ACRES");
        assertThrows(BusinessException.class,()->roll(route,"MAGIC",false));
        arrive("FLUTTERSHY_COTTAGE");
        arrive("SWEET_APPLE_ACRES");
        h.confirm(roll(route,"MAGIC",false));
        assertEquals("READY_TO_SUBMIT",f.view(route).getStatus());
        f.at("ZECORA_HUT");
        var task=f.games.getPlayerQuests(game,player,"first").getQuests().stream().filter(q->q.getQuestId()==exact).findFirst().orElseThrow();
        assertEquals("无尽之森普通林地",task.getLocationText());
        assertTrue(task.getDescription().contains("最终值恰好为6"));
        assertTrue(task.getObjectives().get(0).text().contains("不含特殊地标"));
        assertTrue(task.getConditions().stream().anyMatch(c->"CURRENT_LOCATION".equals(c.conditionKey())&&!c.satisfied()));
        long before=social();
        assertThrows(BusinessException.class,()->roll(exact,"STRENGTH",false));
        assertEquals(before,social());
        store.changed("UPDATE game_player SET current_cell_id=(SELECT id FROM map_cell WHERE map_id=1 AND cell_code='B10') WHERE id=?",player);
        assertTrue(f.view(exact).getConditions().stream().anyMatch(c->"CURRENT_LOCATION".equals(c.conditionKey())&&c.satisfied()));
        var other=store.admitted(game,ResourceKind.QUEST,f.id("OFFICIAL_QUEST_043"));
        assertTrue(s(other,"description").contains("普通林地（不含特殊地标）"));
        assertTrue(s(other,"description").contains("≥8"));
        if(Boolean.getBoolean("es.sale.audit"))System.out.println("FOREST_EVIDENCE="+json(Map.of("description",task.getDescription(),"B19",task.getConditions(),"B10",f.view(exact).getConditions(),"043",s(other,"description"))));
        var high=h.confirm(roll(exact,"STRENGTH",false)).getCheckResult();
        assertTrue(high.getFinalValue()>6);
        assertFalse(high.getSuccess());
        assertEquals(0,f.view(exact).getProgress());
        h.randomPoint.set(3);
        assertEquals(6,h.confirm(roll(exact,"STRENGTH",false)).getCheckResult().getFinalValue());
        assertEquals("READY_TO_SUBMIT",f.view(exact).getStatus());
    }
}
