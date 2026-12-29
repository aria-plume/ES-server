package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.partner.*;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 不登记扩展、不改招募副本；仅用隔离持有和牌序前置走正式建局及支付。
@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class PartnerSpecialMethodsTest {
    @TestConfiguration static class Database {
        @Bean @Primary DataSource isolated()throws Exception{
            if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null && !System.getenv("ES_ENGINE_V2_MYSQL_URL").isBlank())throw new IllegalStateException("本批只使用隔离H2");
            var ds=EngineTestDatabase.create();try(var c=ds.getConnection()){assertTrue(c.getMetaData().getURL().startsWith("jdbc:h2:mem:"));}return ds;
        }
    }
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired ApplicationContext context;
    @MockitoBean CurrentUserProvider users;
    final EnginePartnerRecruitmentIntegrationTest h=new EnginePartnerRecruitmentIntegrationTest();
    EngineQuests038042IntegrationTest f;EngineStore store;
    static final Path SAMPLES=Path.of("target/partner-special-methods-samples",UUID.randomUUID().toString());
    @BeforeEach void start(){assertTrue(context.getBeansOfType(PartnerExtensions.class).isEmpty());beans.autowireBean(h);h.users=users;h.setup();f=h.f;store=h.store;}
    void sample(String name,Object data)throws Exception{Files.createDirectories(SAMPLES);Files.writeString(SAMPLES.resolve(name+".json"),json(Map.of("evidenceType","ISOLATED_H2_SERVICE_NOT_HTTP","data",data)),StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);}
    void rejectWithoutChange(Map<String,Object> payload){String before=h.recruitFingerprint();assertThrows(BusinessException.class,()->f.act("RECRUIT_PARTNER_FROM_OFFER",payload));assertEquals(before,h.recruitFingerprint());}

    @Test void storybookOwnershipAcceptsEquipmentWithoutPaymentAndKeepsExistingWays()throws Exception{
        h.funds(3,5,10);store.changed("UPDATE game_player SET prestige=3 WHERE game_id=? AND id=?",f.game,f.second);
        h.draw("LYRA","BIG_MAC","PRINCESS_LUNA");
        assertEquals(8,n(store.player(f.game,f.first),"current_social_points"));
        var absent=h.option("LYRA",2);assertEquals("NO_ELIGIBLE_ITEM",s(absent,"unavailableReasonCode"));rejectWithoutChange(h.payment("LYRA",2));
        assertEquals(3,n(object(h.option("BIG_MAC",1).get("cost")),"prestige"));assertEquals(5,n(object(h.option("BIG_MAC",2).get("cost")),"coins"));
        assertEquals(6,n(object(h.option("PRINCESS_LUNA",1).get("cost")),"prestige"));assertTrue(h.flag(h.option("PRINCESS_LUNA",2),"canExecute"));assertEquals(3,n(object(h.option("PRINCESS_LUNA",2).get("cost")),"prestige"));
        long book=f.give(1010,f.first);assertTrue(h.flag(h.option("LYRA",2),"canExecute"));
        f.act("EQUIP_ITEM",Map.of("playerItemId",book));var owned=h.option("LYRA",2);assertTrue(h.flag(owned,"canExecute"));
        var invalid=h.payment("LYRA",2);invalid.put("playerItemId",book);rejectWithoutChange(invalid);
        var rule=new LinkedHashMap<>(store.configs(f.game,ResourceKind.PARTNER_RECRUIT,true).stream().filter(r->n(r,"partner_id")==h.partnerId("LYRA") && n(r,"sort_order")==2).findFirst().orElseThrow());
        assertTrue(PartnerAdmissionRules.approvedItemMethod("LYRA",rule));rule.put("required_item_id",1008);assertFalse(PartnerAdmissionRules.approvedItemMethod("LYRA",rule));assertFalse(PartnerAdmissionRules.approvedItemMethod("BON_BON",rule));
        long prestige=n(h.player(),"prestige"),social=n(h.player(),"current_social_points");
        var request=f.request("RECRUIT_PARTNER_FROM_OFFER",h.payment("LYRA",2));var receipt=f.games.submitAction(f.game,request,"first");
        assertEquals("PENDING_ACTIVE",receipt.getPartnerRecruit().getStatus());assertEquals(0,receipt.getPartnerRecruit().getPayment().cost().prestige());assertNull(receipt.getPartnerRecruit().getPayment().playerItemId());
        assertEquals("EQUIPPED",h.itemLocation(book));assertEquals(prestige,n(h.player(),"prestige"));assertEquals(social,n(h.player(),"current_social_points"));
        assertEquals(json(receipt),json(f.games.submitAction(f.game,request,"first")));assertEquals(1,f.count("PARTNER_RECRUITED"));
        sample("lyra-owned",Map.of("missing",absent,"equipped",owned,"request",request,"response",receipt));
    }

    @ParameterizedTest @CsvSource({"SCOOTALOO,1014","SWEETIE_BELLE,1028"})
    void exactHandPaymentAfterManualUnequipDoesNotSubstituteOrDoubleCharge(String code,long item)throws Exception{
        h.funds(0,5,10);h.draw(code,"CHEESE_SANDWICH");
        assertEquals(3,n(object(h.option("CHEESE_SANDWICH",1).get("cost")),"prestige"));assertEquals(1,n(object(h.option("CHEESE_SANDWICH",2).get("cost")),"itemQuantity"));
        assertEquals("NO_ELIGIBLE_ITEM",s(h.option(code,2),"unavailableReasonCode"));rejectWithoutChange(h.payment(code,2));
        long selected=f.give(item,f.first);f.act("EQUIP_ITEM",Map.of("playerItemId",selected));
        var equipped=h.option(code,2);assertFalse(h.flag(equipped,"canExecute"));assertTrue(h.itemIds(equipped,"eligibleItems").isEmpty());
        assertEquals(List.of(selected),h.itemIds(equipped,"ineligibleItems"));assertEquals("ITEM_EQUIPPED",s(h.views(equipped.get("ineligibleItems")).get(0),"unavailableReasonCode"));
        var params=h.payment(code,2);params.put("playerItemId",selected);rejectWithoutChange(params);
        f.act("UNEQUIP_ITEM",Map.of("playerItemId",selected));assertEquals("HAND",h.itemLocation(selected));
        long other=f.give(item,f.first),wrong=f.give(1003,f.second);var payable=h.option(code,2);assertEquals(List.of(selected,other),h.itemIds(payable,"eligibleItems"));
        params.put("playerItemId",wrong);rejectWithoutChange(params);params.put("playerItemId",selected);
        long social=n(h.player(),"current_social_points"),prestige=n(h.player(),"prestige");var request=f.request("RECRUIT_PARTNER_FROM_OFFER",params);var receipt=f.games.submitAction(f.game,request,"first");
        assertEquals(selected,receipt.getPartnerRecruit().getPayment().playerItemId());assertEquals(0,receipt.getPartnerRecruit().getPayment().cost().prestige());assertEquals(1,receipt.getPartnerRecruit().getPayment().cost().itemQuantity());
        assertEquals("DISCARD",h.itemLocation(selected));assertEquals("DISCARD",s(h.itemCard(selected),"card_status"));assertEquals("HAND",h.itemLocation(other));assertEquals("HAND",h.itemLocation(wrong));
        assertEquals("PENDING_ACTIVE",receipt.getPartnerRecruit().getStatus());assertEquals(social,n(h.player(),"current_social_points"));assertEquals(prestige,n(h.player(),"prestige"));assertEquals(0,f.count("QUEST_ITEM_SUBMITTED"));
        String after=h.recruitFingerprint();assertEquals(json(receipt),json(f.games.submitAction(f.game,request,"first")));assertEquals(after,h.recruitFingerprint());assertEquals(1,f.count("ITEM_DISCARDED"));
        sample(code.toLowerCase(Locale.ROOT)+"-payment",Map.of("equipped",equipped,"payable",payable,"request",request,"response",receipt));
    }
}
