package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.resource.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 仅隔离H2小专项：正常装备、转换和卸装都走原事务；不操作运行库或批量改旧局。
@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class Core9DanQingTrailerCorrectionTest {
    @TestConfiguration static class Database {@Bean @Primary DataSource correctedCardData()throws Exception{return EngineTestDatabase.create();}}
    @Autowired AutowireCapableBeanFactory beans;@Autowired EngineStore store;@Autowired EngineAttributes attributes;@Autowired EngineItemState items;@Autowired EngineQueries queries;
    @MockitoBean CurrentUserProvider users;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    @BeforeEach void start(){beans.autowireBean(f);f.users=users;f.start();store.changed("UPDATE game_player SET initial_character_id=110 WHERE id=?",f.first);}
    Map<String,Object> equipment(long id){var row=queries.inventory(f.game,f.first).getItems().stream().filter(i->i.getPlayerItemId()==id).findFirst().orElseThrow();return row.getEquipmentState();}
    @Test void 丹青真实模板和本局副本力量负重均一且其他字段不变(){
        var template=store.one("SELECT * FROM character_config WHERE id=110");var copy=store.admitted(f.game,ResourceKind.CHARACTER,110);assertEquals(1,n(template,"attr_strength"));assertEquals(1,n(copy,"attr_strength"));assertEquals(1,attributes.calculate(f.game,f.first).highest().get("strength"));assertEquals(1,items.capacity(f.game,f.first));
        for(var e:Map.of("speed",2,"social",4,"charm",2,"magic",2,"mind",3).entrySet())assertEquals(e.getValue().longValue(),n(copy,"attr_"+e.getKey()));assertEquals("CHARACTER_DAN_QING_WIN_TARGET_22_PRESTIGE",s(copy,"skill_effect_id"));assertEquals(10,EngineAdmission.CHARACTERS.size());
    }
    @Test void 手牌拖车无加成装备后容量三且回执二不补余额(){long trailer=f.give(1015,f.first);assertEquals(1,items.capacity(f.game,f.first));assertEquals(0,n(equipment(trailer),"baseLoadBonus"));long speed=n(store.player(f.game,f.first),"current_speed_points"),social=n(store.player(f.game,f.first),"current_social_points");f.act("EQUIP_ITEM",Map.of("playerItemId",trailer));assertEquals(3,items.capacity(f.game,f.first));assertEquals(2,n(equipment(trailer),"baseLoadBonus"));assertEquals(0,n(equipment(trailer),"state"));assertEquals(speed,n(store.player(f.game,f.first),"current_speed_points"));assertEquals(social,n(store.player(f.game,f.first),"current_social_points"));}
    @Test void 二点兑换仍一比一并按新容量校验卸装不回算已发点(){
        long trailer=f.give(1015,f.first);f.act("EQUIP_ITEM",Map.of("playerItemId",trailer));f.cycle();var head=f.rewards.head(f.game);var options=objects(head.get("candidates_json"));
        // 拖车自身仍占1负重，因此容量3时最多兑换2，不能改变既有持有量规则。
        assertTrue(options.stream().anyMatch(o->n(o,"speedDelta")==2));assertTrue(options.stream().noneMatch(o->n(o,"speedDelta")>2));var option=options.stream().filter(o->n(o,"speedDelta")==2).findFirst().orElseThrow();long balance=n(store.player(f.game,f.first),"current_speed_points");f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",n(option,"cardId")));assertEquals(4,attributes.calculate(f.game,f.first).highest().get("speed"));assertEquals(1,items.capacity(f.game,f.first));assertEquals(-2,n(equipment(trailer),"loadDelta"));assertEquals(balance,n(store.player(f.game,f.first),"current_speed_points"));f.scoped("ISOLATED_MOVE",()->f.facts.resource(f.game,f.first,"SPEED",-1,"MOVE",Map.of()));f.act("UNEQUIP_ITEM",Map.of("playerItemId",trailer));assertEquals(2,attributes.calculate(f.game,f.first).highest().get("speed"));assertEquals(balance-1,n(store.player(f.game,f.first),"current_speed_points"));assertEquals(0,n(equipment(trailer),"baseLoadBonus"));assertEquals(0,items.trailerSpeed(f.game,f.first,trailer));
    }
    @Test void 超载卸装整体拒绝整理后仍可正常卸装(){long t=f.give(1015,f.first);f.act("EQUIP_ITEM",Map.of("playerItemId",t));long a=f.give(1003,f.first),b=f.give(1005,f.first);String before=f.fingerprint();assertThrows(BusinessException.class,()->f.act("UNEQUIP_ITEM",Map.of("playerItemId",t)));assertEquals(before,f.fingerprint());assertEquals("EQUIPPED",s(store.one("SELECT location FROM player_item WHERE id=?",t),"location"));f.act("DISCARD_ITEM",Map.of("playerItemId",a));f.act("DISCARD_ITEM",Map.of("playerItemId",b));f.act("UNEQUIP_ITEM",Map.of("playerItemId",t));assertEquals(1,items.capacity(f.game,f.first));}
    @Test void 两辆拖车各加二且本局角色副本不随模板变化(){long a=f.give(1015,f.first);f.act("EQUIP_ITEM",Map.of("playerItemId",a));long b=f.give(1015,f.first);f.act("EQUIP_ITEM",Map.of("playerItemId",b));assertEquals(5,items.capacity(f.game,f.first));assertEquals(2,n(equipment(a),"baseLoadBonus"));assertEquals(2,n(equipment(b),"baseLoadBonus"));store.changed("UPDATE character_config SET attr_strength=2 WHERE id=110");try{assertEquals(1,n(store.admitted(f.game,ResourceKind.CHARACTER,110),"attr_strength"));assertEquals(5,items.capacity(f.game,f.first));}finally{store.changed("UPDATE character_config SET attr_strength=1 WHERE id=110");}}
    @Test void 种子和准入保留效果身份只修正数值文案()throws Exception{String character=new org.springframework.core.io.ClassPathResource("db/character_test_seed.sql").getContentAsString(StandardCharsets.UTF_8),item=new org.springframework.core.io.ClassPathResource("db/official_item_deck_seed.sql").getContentAsString(StandardCharsets.UTF_8);assertTrue(character.contains("'丹青', 'INITIAL', '东方小马', 1, 2, 4, 2, 2, 3"));assertTrue(item.contains("装备后负重+2，如果你没有伙伴"));assertTrue(item.contains("LOAD:+2;NO_PARTNER_TURN_START_SWAP_SPEED_LOAD"));var copy=store.admitted(f.game,ResourceKind.ITEM,1015);EngineItemRules.verifyNext(copy);assertEquals("TRAILER_LOAD_PLUS_1_NO_PARTNER_SWAP",s(copy,"special_effect_id"));assertNull(copy.get("effect_value"));assertTrue(s(copy,"description").contains("负重+2"));}
}
