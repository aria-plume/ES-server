package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.partner.vo.PartnerRecruitPaymentVO;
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

@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000",
        "es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class EconomyReviewIntegrationTest {
    @TestConfiguration static class Fixture {
        @Bean @Primary DataSource isolatedEconomy() throws Exception {
            if(!System.getenv().getOrDefault("ES_ENGINE_V2_MYSQL_URL","").isBlank())throw new IllegalStateException("经济组仅支持隔离 H2");
            var ds=EngineTestDatabase.create();
            try(var c=ds.getConnection()){assertTrue(c.getMetaData().getURL().startsWith("jdbc:h2:mem:"));}
            return ds;
        }
    }
    @Autowired AutowireCapableBeanFactory beans;
    @MockitoBean CurrentUserProvider users;
    final PartnerDecouplingTest h=new PartnerDecouplingTest();
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    @BeforeEach void init(){
        beans.autowireBean(f);f.users=users;f.start();
        beans.autowireBean(h);h.f=f;
        f.store.changed("UPDATE game_player SET coins=10,prestige=10 WHERE game_id=? AND id=?",f.game,f.first);
    }
    private long balance(String key){return n(f.store.player(f.game,f.first),key);}
    private void skill(long instance,String effect,Map<String,Object> params){
        f.act("USE_PARTNER_SKILL",Map.of("playerPartnerId",instance,"skillEffectId",effect,"parameters",params));
    }

    @Test void handDeliveryDismissalExchangeAndRemoteAcceptanceUseActualBalances(){
        long derpy=h.add("DERPY","ACTIVE",f.first);
        f.at("PONYVILLE_SHOP");
        var hand=f.give(1018,f.first);
        String delivery="DERPY_NOT_CONSIDERED_PARTNER_MARKET_SELL_IF_SOLO";
        assertThrows(BusinessException.class,()->skill(derpy,delivery,Map.of("playerItemId",hand)));
        long doctor=h.add("DOCTOR_HOOVES","ACTIVE",f.first);
        skill(derpy,delivery,Map.of("playerItemId",hand));
        assertEquals(11,balance("prestige"));
        assertEquals("DISCARD",s(f.store.one("SELECT location FROM player_item WHERE game_id=? AND id=?",f.game,hand),"location"));
        h.add("MAYOR_MARE","ACTIVE",f.first);
        long social=balance("current_social_points");
        f.act("DISMISS_PARTNER",Map.of("playerPartnerId",doctor));
        assertEquals(social,balance("current_social_points"));
        assertEquals(12,balance("prestige"));
        h.add("GRANNY_SMITH","ACTIVE",f.first);
        assertEquals(4,h.team.current(f.game,f.first).capacity());
        f.at("EXCHANGE");
        f.act("RESOURCE_EXCHANGE",Map.of("direction","COINS_TO_PRESTIGE","groups",2));
        assertEquals(social-2,balance("current_social_points"));
        assertEquals(4,balance("coins"));assertEquals(14,balance("prestige"));
        f.act("DISMISS_PARTNER",Map.of("playerPartnerId",derpy));
        long spike=h.add("SPIKE","ACTIVE",f.first);
        f.scoped("ISOLATED_OFFER",()->EngineTestDatabase.offerFixture(f.store,f.decks,f.game,f.q42));
        String letter="SPIKE_ACCEPT_QUEST_ANYWHERE_FULL_SOCIAL";
        assertThrows(BusinessException.class,()->skill(spike,letter,Map.of("questId",f.q42)));
        h.add("TWILIGHT_SPARKLE","ACTIVE",f.first);
        skill(spike,letter,Map.of("questId",f.q42));
        assertEquals(social-4,balance("current_social_points"));
        assertEquals("IN_PROGRESS",f.view(f.q42).getStatus());
    }

    @Test void partyDiscountAndExplicitMixedPaymentUseOneQuote(){
        h.add("CHEESE_SANDWICH","ACTIVE",f.first);
        h.add("APPLEJACK","ACTIVE",f.first);
        long pinkie=h.add("PINKIE_PIE","PENDING_ACTIVE",f.first);
        assertEquals(3,h.team.current(f.game,f.first).capacity());
        var head=h.offer("TWILIGHT_SPARKLE");
        assertEquals(4,((PartnerRecruitPaymentVO.Cost)h.option(head,1).get("cost")).prestige());
        f.store.changed("UPDATE player_partner SET status='ACTIVE' WHERE id=? AND game_id=?",pinkie,f.game);
        assertEquals(6,h.team.current(f.game,f.first).capacity());
        var option=h.option(head,1);
        assertEquals(3,((PartnerRecruitPaymentVO.Cost)option.get("cost")).prestige());
        assertEquals(3,((List<?>)option.get("coinSubstitutions")).size());
        var payload=h.body(head,1);
        payload.put("prestigeToCoins",4);
        assertThrows(BusinessException.class,()->f.act("RECRUIT_PARTNER_FROM_OFFER",payload));
        assertEquals(10,balance("coins"));assertEquals(10,balance("prestige"));
        payload.put("prestigeToCoins",2);
        var request=f.request("RECRUIT_PARTNER_FROM_OFFER",payload);
        var response=f.games.submitAction(f.game,request,"first");
        assertEquals(new PartnerRecruitPaymentVO.Cost(1,4,0,0),response.getPartnerRecruit().getPayment().cost());
        assertEquals(json(response),json(f.games.submitAction(f.game,request,"first")));
        assertEquals(6,balance("coins"));assertEquals(9,balance("prestige"));
        assertEquals(2,f.quests.questLimit(f.game,f.first));
    }

    @Test void soloQuestBonusesFreezeBeforeTheTeamChangesAndPayOnce(){
        h.add("LIMESTONE_PIE","ACTIVE",f.first);
        h.add("DARING_DO","ACTIVE",f.first);
        f.accept(f.q42);
        long potion=f.give(1017,f.first);
        f.at("TWILIGHT_CASTLE");
        long before=balance("prestige");
        f.act("SUBMIT_QUEST_ITEM",Map.of("questId",f.q42,"playerItemId",potion));
        assertEquals(before,balance("prestige"));
        assertNull(f.rewards.head(f.game));
        long instance=f.instance(f.q42);
        var frozen=object(f.store.one("SELECT settlement_json FROM game_quest_runtime WHERE player_quest_id=?",instance).get("settlement_json"));
        var base=object(object(frozen.get("rewardPlan")).get("original"));
        assertEquals(n(base,"PRESTIGE")+1,n(frozen,"prestige"));
        assertEquals(n(base,"ITEM_COUNT")+1,n(frozen,"itemCount"));
        assertTrue(((List<?>)object(frozen.get("rewardPlan")).get("cards")).stream().map(EngineStore::object)
                .anyMatch(c->"RANDOM".equals(s(c,"delivery")) && n(c,"candidateCount")==1));
        h.add("TWILIGHT_SPARKLE","ACTIVE",f.first);
        assertEquals(3,f.quests.questLimit(f.game,f.first));
        var request=f.request("SUBMIT_QUEST",Map.of("playerQuestId",instance));
        var response=f.games.submitAction(f.game,request,"first");
        assertEquals(json(response),json(f.games.submitAction(f.game,request,"first")));
        assertEquals(before+n(frozen,"prestige"),balance("prestige"));
        assertEquals(n(frozen,"itemCount"),f.store.rows("SELECT id FROM game_pending_reward WHERE game_id=? AND player_id=? AND source_type='QUEST_REWARD' AND source_id=? AND status='PENDING'",f.game,f.first,instance).size());
    }
}
