package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.check.EngineChecks;
import com.ariaplume.es.game.engine.map.EngineMapRules;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.review.ReviewSupport;
import com.ariaplume.es.game.engine.review.performance.PerformanceReviewService;
import com.ariaplume.es.rule.check.vo.PendingCheckVO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.*;

import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 复用拒绝 MySQL 环境变量并校验 jdbc:h2:mem 的隔离数据源，固定服务端随机源，不替换技能和结算。
@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000",
        "es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
@Import(Core9CloudTokenTest.Database.class)
class PerformanceReviewIntegrationTest {
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineStore store;
    @Autowired ReviewSupport grants;
    @Autowired EngineAttributes attributes;
    @Autowired EngineMapRules maps;
    @Autowired EngineChecks checks;
    @Autowired PerformanceReviewService performance;
    @MockitoBean CurrentUserProvider users;
    final Core9HongFangIntegrationTest h=new Core9HongFangIntegrationTest();
    final EngineQuests038042IntegrationTest f=h.f;
    long game,player;

    @BeforeEach void setup(){
        beans.autowireBean(h);
        h.users=users;
        h.start();
        h.randomPoint.set(6);
        game=f.game;
        player=f.first;
    }

    long give(String code){
        long id=n(store.one("SELECT source_id FROM game_copy_partner WHERE game_id=? AND logical_code=?",game,code),"source_id");
        f.scoped("FIXTURE_PARTNER",()->grants.grantPartner(game,player,id,"FIXTURE_PARTNER"));
        return n(store.one("SELECT id FROM player_partner WHERE game_id=? AND player_id=? AND partner_id=? AND status='PENDING_ACTIVE'",game,player,id),"id");
    }

    void activate(){
        f.cycle();
        store.changed("UPDATE game_player SET current_speed_points=12,current_social_points=12,coins=6 WHERE game_id=? AND id=?",game,player);
    }

    long value(String key){return n(store.player(game,player),key);}
    int panel(String key){return attributes.calculate(game,player).highest().get(key);}
    Map<String,Object> use(long source,String id,Map<String,Object> parameters){
        return Map.of("playerPartnerId",source,"skillEffectId",id,"parameters",parameters);
    }
    PendingCheckVO skill(long source,String id,Map<String,Object> parameters){
        return f.act("USE_PARTNER_SKILL",use(source,id,parameters)).getPendingCheck();
    }

    @Test void performanceRequiresBuildingAndPaysOnlyOnFinalSuccess(){
        long dj=give("DJ_PON3"), octavia=give("OCTAVIA");
        String song="DJ_BUILDING_CHARM_CHECK_GAIN_COINS";
        f.at("FASHION_SHOP");
        assertThrows(BusinessException.class,()->skill(dj,song,Map.of()));
        activate();
        assertEquals(4,panel("social"));
        assertEquals(5,panel("mind"));
        f.at("STATION");
        assertThrows(BusinessException.class,()->skill(dj,song,Map.of()));
        assertEquals(12,value("current_social_points"));
        f.at("FASHION_SHOP");
        var check=skill(dj,song,Map.of());
        assertEquals(8,check.getDifficulty());
        assertEquals(6,value("coins"));
        var request=h.body(check);
        var paid=f.checks.confirm(game,check.getCheckId(),request,"first");
        assertEquals(8,value("coins"));
        assertEquals(json(paid),json(f.checks.confirm(game,check.getCheckId(),request,"first")));
        assertEquals(8,value("coins"));
        long prestige=value("prestige");
        var next=skill(octavia,"OCTAVIA_BUILDING_MIND_CHECK_GAIN_PRESTIGE",Map.of());
        assertEquals(10,next.getDifficulty());
        h.confirm(next);
        assertEquals(prestige+1,value("prestige"));
        h.randomPoint.set(1);
        assertFalse(h.confirm(skill(dj,song,Map.of())).getCheckResult().getSuccess());
        assertEquals(8,value("coins"));
        assertEquals(6,value("current_social_points"));
    }

    @Test void cocoFreezesOnceAndFashionRemainsFaceDownUntilSale(){
        long coco=give("COCO_POMMEL"), rarity=give("RARITY");
        give("SWEETIE_BELLE");
        activate();
        assertEquals(5,panel("strength"));
        String change="COCO_NEXT_CHECK_CHARM_OR_MIND",design="RARITY_FASHION_DESIGN_DRAW_FASHION";
        f.at("FASHION_SHOP");
        assertThrows(BusinessException.class,()->skill(coco,change,Map.of()));
        assertNull(skill(coco,change,Map.of("attributeType","MIND")));
        assertThrows(BusinessException.class,()->skill(coco,change,Map.of("attributeType","CHARM")));
        assertEquals(5,value("coins"));
        var preview=checks.preview(game,player,"WORK",null,null,null,"CHARM");
        assertEquals("MIND",preview.get("effectiveAttributeType"));
        var check=skill(rarity,design,Map.of());
        assertEquals(8,check.getDifficulty());
        assertEquals(panel("mind"),check.getAttributeValue());
        assertEquals(10,value("current_social_points"));
        assertFalse(performance.view(game,player).containsKey("nextCheck"));
        var again=h.draw(h.reroll(check));
        assertEquals(check.getAttributeValue(),again.getAttributeValue());
        var outcome=h.confirm(again).getPartnerResult();
        assertTrue((boolean)outcome.get("fashionCreated"));
        long fashion=n(outcome,"fashionId");
        assertFalse(outcome.containsKey("itemId"));
        assertEquals(List.of(fashion),performance.view(game,player).get("fashionIds"));
        assertEquals(List.of(),performance.view(game,f.second).get("fashionIds"));
        var physical=store.one("SELECT id,card_status FROM game_item_card WHERE game_id=? AND owner_player_id=? AND player_item_id=?",game,player,fashion);
        assertEquals("FASHION",s(physical,"card_status"));
        f.at("SHOP");
        assertThrows(BusinessException.class,()->f.act("SHOP_SELL_ITEM",Map.of("playerItemId",fashion)));
        var sale=Map.<String,Object>of("fashionId",fashion,"reward","COINS");
        f.act("SELL_FASHION",sale);
        assertThrows(BusinessException.class,()->f.act("SELL_FASHION",sale));
        assertEquals(9,value("coins"));
        assertEquals(9,value("current_social_points"));
        assertEquals("DISCARD",s(store.one("SELECT card_status FROM game_item_card WHERE game_id=? AND id=?",game,n(physical,"id")),"card_status"));
        f.at("FASHION_SHOP");
        var second=skill(rarity,design,Map.of());
        assertEquals(panel("charm"),second.getAttributeValue());
        long another=n(h.confirm(second).getPartnerResult(),"fashionId");
        f.at("SHOP");
        long prestige=value("prestige");
        f.act("SELL_FASHION",Map.of("fashionId",another,"reward","PRESTIGE"));
        assertEquals(prestige+2,value("prestige"));
        assertEquals(2,f.count("FASHION_SOLD"));
        assertEquals(0,f.count("ITEM_SOLD"));
        assertNull(skill(coco,change,Map.of("attributeType","CHARM")));
        f.act("DISMISS_PARTNER",Map.of("playerPartnerId",coco));
        assertFalse(performance.view(game,player).containsKey("nextCheck"));
        assertEquals(3,panel("strength"));
        assertEquals("EXPIRED",s(store.one("SELECT status FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code=? ORDER BY id DESC LIMIT 1",game,player,change),"status"));
    }

    // 直接设置隔离局反派运行态，测试本组的进入/购买边界，不代替反派组的招募测试。
    void storm(long owner,long cell,long card){
        var row=store.one("SELECT id,payload_json FROM game_runtime_effect WHERE game_id=? AND source_code='REVIEW_BOSS' AND source_key='STATE'",game);
        var data=object(row.get("payload_json"));
        data.put("active",Map.of("code","KING_SOMBRA","owner",owner,"blockCell",cell,"heartCard",card));
        store.changed("UPDATE game_runtime_effect SET payload_json=? WHERE game_id=? AND id=?",json(data),game,n(row,"id"));
    }

    @Test void bossBlocksDestinationsNotOriginsAndRejectsOnlyBoundCard(){
        f.at("SHOP");
        long from=value("current_cell_id");
        var shelf=f.decks.shopRows(game,from).get(0);
        long card=n(shelf,"item_card_id");
        var first=maps.edges(game,player,false).get(0);
        long to=n(first,"from_cell_id")==from?n(first,"to_cell_id"):n(first,"from_cell_id");
        storm(f.second,to,card);
        assertFalse(maps.edges(game,player,false).contains(first));
        assertEquals("CELL_BLOCKED",maps.forestDestinationReason(game,player,from,to));
        assertThrows(BusinessException.class,()->f.act("MOVE_ONE_STEP",Map.of("targetCellId",to)));
        storm(f.second,from,card);
        assertTrue(maps.edges(game,player,false).contains(first));
        storm(player,to,card);
        assertFalse(maps.edges(game,player,false).contains(first));
        assertThrows(BusinessException.class,()->f.act("MOVE_ONE_STEP",Map.of("targetCellId",to)));
        storm(player,from,card);
        assertTrue(maps.edges(game,player,false).contains(first));
        long coins=value("coins"),social=value("current_social_points");
        var denied=assertThrows(BusinessException.class,()->f.act("SHOP_BUY_ITEM",Map.of("shelfSlotId",n(shelf,"id"))));
        assertTrue(denied.getMessage().contains("反派不能购买"));
        assertEquals(coins,value("coins"));
        assertEquals(social,value("current_social_points"));
        var gap=store.configs(game,ResourceKind.EDGE,true).stream().filter(e->"GAP".equals(s(e,"edge_type"))).findFirst().orElseThrow();
        store.changed("UPDATE game_player SET current_cell_id=? WHERE id=? AND game_id=?",n(gap,"from_cell_id"),player,game);
        long opposite=n(gap,"to_cell_id");
        assertTrue(maps.gapTargets(game,player).contains(opposite));
        storm(f.second,opposite,card);
        assertFalse(maps.gapTargets(game,player).contains(opposite));
        assertFalse(maps.staffTargets(game,player).contains(opposite));
    }

    @Test void zecoraSkipsDirectionAndRainbowUsesOnePaidJump(){
        give("ZECORA");
        f.at("ZECORA_HUT");
        assertTrue(maps.forest(game,player));
        activate();
        assertEquals(5,panel("social"));
        assertFalse(maps.forest(game,player));
        var edge=maps.edges(game,player,false).get(0);
        long target=n(edge,"from_cell_id")==value("current_cell_id")?n(edge,"to_cell_id"):n(edge,"from_cell_id");
        assertNull(f.act("MOVE_ONE_STEP",Map.of("targetCellId",target)).getPendingCheck());
        assertEquals(target,value("current_cell_id"));
        assertEquals(11,value("current_speed_points"));
        long rainbow=give("RAINBOW_DASH");
        long scootaloo=give("SCOOTALOO");
        activate();
        // 仅在计算时排除飞板璐上回合未用社交的增益，保留云宝解除独行条件。
        assertEquals(3,attributes.calculate(game,player,Set.of(),Set.of(scootaloo)).highest().get("social"));
        var gap=store.configs(game,ResourceKind.EDGE,true).stream().filter(e->"GAP".equals(s(e,"edge_type"))).findFirst().orElseThrow();
        long from=n(gap,"from_cell_id"),to=n(gap,"to_cell_id");
        store.changed("UPDATE game_player SET current_cell_id=? WHERE id=? AND game_id=?",from,player,game);
        String jump="RAINBOW_SONIC_RAINBOOM_GAP_JUMP";
        assertThrows(BusinessException.class,()->skill(rainbow,jump,Map.of("targetCellId",from)));
        assertNull(skill(rainbow,"BOND_RAINBOW_SCOOTALOO_SPEED_TO_SOCIAL",Map.of()));
        assertEquals(11,value("current_speed_points"));
        assertEquals(13,value("current_social_points"));
        var check=skill(rainbow,jump,Map.of("targetCellId",to));
        assertEquals(9,check.getDifficulty());
        assertEquals(from,value("current_cell_id"));
        assertEquals(8,value("current_speed_points"));
        h.confirm(check);
        assertEquals(to,value("current_cell_id"));
        assertEquals(8,value("current_speed_points"));
        assertEquals(0,f.count("FOREST_MOVE_PREPARED"));
    }
}
