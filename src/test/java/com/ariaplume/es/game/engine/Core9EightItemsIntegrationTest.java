package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.attribute.*;
import com.ariaplume.es.game.engine.resource.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.util.*;
import java.util.concurrent.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 仅隔离真实数据库；持有准备是夹具，业务动作、事件及失败回滚走正式事务。
@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class Core9EightItemsIntegrationTest {
    @TestConfiguration static class Database {@Bean @Primary DataSource eightItemSource()throws Exception{return EngineTestDatabase.create();}}
    @Autowired AutowireCapableBeanFactory beans;@Autowired EngineStore store;@Autowired EngineAttributes attributes;@Autowired EngineQueries queries;@Autowired EngineEffectReactions reactions;
    @MockitoBean CurrentUserProvider users;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    static final Set<Long> EXPECTED=Set.of(1003L,1004L,1005L,1007L,1008L,1009L,1010L,1011L,1012L,1013L,1014L,1015L,1016L,1017L,1018L,1020L,1023L,1025L,1027L,1030L,1031L);
    @BeforeEach void start(){beans.autowireBean(f);f.users=users;f.start();}
    Map<String,Integer> attrs(){return attributes.calculate(f.game,f.first).highest();}
    long number(String column){return n(store.player(f.game,f.first),column);}
    @Test void 新局严格道具清单公共货架三张且核定伙伴替代条件开放(){
        assertEquals(EXPECTED,EngineAdmission.ITEMS);assertEquals(EXPECTED,new HashSet<>(store.configs(f.game,ResourceKind.ITEM,true).stream().map(i->n(i,"id")).toList()));
        assertEquals(42,store.rows("SELECT id FROM game_item_card WHERE game_id=?",f.game).size());assertEquals(3,store.rows("SELECT id FROM shop_shelf WHERE game_id=?",f.game).size());
        for(long id:EXPECTED)assertEquals(2,n(store.one("SELECT COUNT(*) c FROM game_item_card WHERE game_id=? AND item_id=?",f.game,id),"c"));
        for(long id:List.of(1006L,1019L,1021L,1022L,1024L,1026L,1028L,1029L))assertEquals(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,assertThrows(BusinessException.class,()->store.admitted(f.game,ResourceKind.ITEM,id)).getErrorCode());
        var alternatives=store.configs(f.game,ResourceKind.PARTNER_RECRUIT,true).stream().filter(r->r.get("required_item_id")!=null && Set.of(1010L,1014L).contains(n(r,"required_item_id"))).toList();assertEquals(2,alternatives.size());assertTrue(alternatives.stream().allMatch(r->Boolean.TRUE.equals(r.get("runtime_enabled"))));
    }
    @ParameterizedTest @ValueSource(longs={1008,1009,1014,1020})
    void 新装备仅穿戴时增加指定值不补剩余资源(long item){
        long owned=f.give(item,f.first),speed=number("current_speed_points"),social=number("current_social_points");var before=attrs();
        String key=switch((int)item){case 1008->"mind";case 1009->"social";case 1014->"speed";default->"charm";};int plus=Set.of(1009L,1014L).contains(item)?1:2;
        assertEquals(before,attrs());f.act("EQUIP_ITEM",Map.of("playerItemId",owned));for(String k:AttributeCalculator.KEYS)assertEquals(before.get(k)+(k.equals(key)?plus:0),attrs().get(k));
        assertEquals(speed,number("current_speed_points"));assertEquals(social,number("current_social_points"));f.act("UNEQUIP_ITEM",Map.of("playerItemId",owned));assertEquals(before,attrs());
    }
    @ParameterizedTest @ValueSource(longs={1004,1016})
    void 新消耗品逐实例叠加当个人回合结束失效不补点且重放不重复(long item){
        long one=f.give(item,f.first),two=f.give(item,f.first),speed=number("current_speed_points"),social=number("current_social_points");var before=attrs();var request=f.request("USE_ITEM",Map.of("playerItemId",one));
        var response=f.games.submitAction(f.game,request,"first");assertEquals(json(response),json(f.games.submitAction(f.game,request,"first")));f.act("PLAY_ITEM",Map.of("playerItemId",two));
        for(String k:AttributeCalculator.KEYS)assertEquals(before.get(k)+(item==1016 || k.equals("social")?4:0),attrs().get(k));
        var effects=store.rows("SELECT * FROM game_runtime_effect WHERE game_id=? AND source_code='ITEM_ATTRIBUTE'",f.game);assertEquals(2,effects.size());assertEquals(2,effects.stream().map(e->n(e,"id")).distinct().count());assertTrue(effects.stream().allMatch(e->n(e,"starts_personal_turn")==n(e,"expires_personal_turn")));
        assertEquals(speed,number("current_speed_points"));assertEquals(social,number("current_social_points"));assertThrows(BusinessException.class,()->f.act("USE_ITEM",Map.of("playerItemId",one)));
        f.cycle();assertEquals(before,attrs());assertEquals(2,f.count("EFFECT_EXPIRED"));assertEquals(json(response),json(f.games.submitAction(f.game,request,"first")));
    }
    @Test void 耳机只加倍装备换装卸装与最低心灵正确(){
        f.partner("SWEETIE_BELLE");var base=attrs();int low=attributes.calculate(f.game,f.first).lowestMind();long violin=f.give(1008,f.first),phones=f.give(1027,f.first);
        f.act("EQUIP_ITEM",Map.of("playerItemId",violin));assertEquals(base.get("mind")+2,attrs().get("mind"));f.act("EQUIP_ITEM",Map.of("playerItemId",phones));assertEquals(base.get("mind")+4,attrs().get("mind"));assertEquals(low+4,attributes.calculate(f.game,f.first).lowestMind());
        long cake=f.give(1016,f.first);f.act("USE_ITEM",Map.of("playerItemId",cake));assertEquals(base.get("mind")+6,attrs().get("mind"));assertEquals(base.get("social")+2,attrs().get("social"));
        long clothes=f.give(1020,f.first);f.act("EQUIP_ITEM",Map.of("playerItemId",clothes,"replacePlayerItemId",violin));assertEquals(base.get("mind")+2,attrs().get("mind"));assertEquals(base.get("charm")+6,attrs().get("charm"));
        f.cycle();f.act("UNEQUIP_ITEM",Map.of("playerItemId",phones));assertEquals(base.get("charm")+2,attrs().get("charm"));assertEquals(low,attributes.calculate(f.game,f.first).lowestMind());
    }
    @Test void 两件耳机本身零增量且普通回合资源刷新来自当前装备(){
        long a=f.give(1027,f.first),b=f.give(1027,f.first);var base=attrs();f.act("EQUIP_ITEM",Map.of("playerItemId",a));f.act("EQUIP_ITEM",Map.of("playerItemId",b));assertEquals(base,attrs());
        f.cycle();long cannon=f.give(1009,f.first);f.act("EQUIP_ITEM",Map.of("playerItemId",cannon,"replacePlayerItemId",b));long remaining=number("current_social_points");assertEquals(base.get("social")+2,attrs().get("social"));assertEquals(remaining,number("current_social_points"));f.cycle();assertEquals(base.get("social")+2,number("current_social_points"));
    }
    @Test void 冻结判定期间不能换装备也不随新数值重算快照(){
        long violin=f.give(1008,f.first),phones=f.give(1027,f.first);f.act("EQUIP_ITEM",Map.of("playerItemId",violin));f.act("EQUIP_ITEM",Map.of("playerItemId",phones));f.at("WEATHER_FACTORY");
        var c=f.act("WORK",Map.of("attributeType","MIND")).getPendingCheck();int snap=c.getAttributeValue();String before=fingerprint();assertEquals(ErrorCode.CHECK_ROLL_PENDING,assertThrows(BusinessException.class,()->f.act("UNEQUIP_ITEM",Map.of("playerItemId",phones))).getErrorCode());assertEquals(before,fingerprint());assertEquals(snap,f.checks.get(f.game,"first").getAttributeValue());
    }
    @Test void 奖杯只有出售发两声望回执资源准确并等到END胜利(){
        long owned=f.give(1023,f.first);assertFalse(actionAvailable("USE_ITEM"));assertFalse(actionAvailable("PLAY_ITEM"));String before=fingerprint();assertEquals(ErrorCode.ACTION_NOT_AVAILABLE,assertThrows(BusinessException.class,()->f.act("USE_ITEM",Map.of("playerItemId",owned))).getErrorCode());assertEquals(before,fingerprint());
        f.at("SHOP");store.changed("UPDATE game_player SET prestige=18 WHERE id=?",f.first);long social=number("current_social_points"),coins=number("coins");var r=f.act("SHOP_SELL_ITEM",Map.of("playerItemId",owned));
        assertEquals(2,r.getItemSell().getPrestigeGranted());assertEquals(20,r.getItemSell().getPrestigeAfter());assertEquals(social-1,number("current_social_points"));assertEquals(coins,number("coins"));assertEquals(1,f.count("ITEM_SOLD"));assertEquals(1,f.count("PRESTIGE_GAINED"));assertEquals("RUNNING",s(store.one("SELECT status FROM game_session WHERE id=?",f.game),"status"));f.act("END_TURN",Map.of());assertEquals("FINISHED",s(store.one("SELECT status FROM game_session WHERE id=?",f.game),"status"));
    }
    @Test void 奖杯同ID并发出售事件重放与不同请求重售不会重复领奖()throws Exception{
        long owned=f.give(1023,f.first);f.at("SHOP");var request=f.request("SHOP_SELL_ITEM",Map.of("playerItemId",owned));var pool=Executors.newFixedThreadPool(2);String original;
        try{var a=pool.submit(()->f.games.submitAction(f.game,request,"first"));var b=pool.submit(()->f.games.submitAction(f.game,request,"first"));original=json(a.get(20,TimeUnit.SECONDS));assertEquals(original,json(b.get(20,TimeUnit.SECONDS)));}finally{pool.shutdownNow();}
        var e=f.event("ITEM_SOLD");var row=store.one("SELECT * FROM game_event_log WHERE id=?",e.getId());e.setTargetType(s(row,"target_type"));e.setTargetId(n(row,"target_id"));e.setActorUserId(n(row,"actor_user_id"));e.setOperationId(s(row,"operation_id"));f.cycle();f.scoped("REPLAY_SOLD",()->reactions.consume(e));assertEquals(2,number("prestige"));assertEquals(original,json(f.games.submitAction(f.game,request,"first")));assertThrows(BusinessException.class,()->f.act("SHOP_SELL_ITEM",Map.of("playerItemId",owned)));assertEquals(1,f.count("PRESTIGE_GAINED"));
    }
    @ParameterizedTest @ValueSource(strings={"DISCARD","QUEST","RECRUIT","REFRESH","OTHER_SOLD"})
    void 非奖杯出售路径不发声望(String kind){
        long owned=f.give(1023,f.first);long prestige=number("prestige");
        switch(kind){
            case "DISCARD"->f.act("DISCARD_ITEM",Map.of("playerItemId",owned));
            case "QUEST"->{long quest=f.id("OFFICIAL_QUEST_017");f.accept(quest);f.at("PONYVILLE_BUILDING");f.act("SUBMIT_QUEST_ITEM",Map.of("questId",quest,"playerItemId",owned));}
            case "OTHER_SOLD"->{long other=f.give(1013,f.first);f.at("SHOP");assertEquals(0,f.act("SHOP_SELL_ITEM",Map.of("playerItemId",other)).getItemSell().getPrestigeGranted());}
            case "REFRESH"->{f.scoped("INITIALIZE",()->EngineTestDatabase.shopFixture(store,f.game,List.of(1023L)));f.at("SHOP");f.act("SHOP_REFRESH",Map.of());assertEquals(0,f.count("ITEM_SOLD"));}
            default->{f.scoped("ISOLATED_ORDER",()->EngineTestDatabase.orderPartners(store,f.game,"CHEESE_SANDWICH"));f.at("PARTNER_SUMMON");f.finish(f.act("DRAW_PARTNER_OFFER",Map.of()).getPendingCheck(),6);var head=f.rewards.head(f.game);var candidate=objects(head.get("candidates_json")).stream().filter(c->n(c,"partnerId")==n(store.one("SELECT source_id FROM game_copy_partner WHERE game_id=? AND logical_code='CHEESE_SANDWICH'",f.game),"source_id")).findFirst().orElseThrow();f.act("RECRUIT_PARTNER_FROM_OFFER",Map.of("rewardId",n(head,"id"),"cardId",n(candidate,"cardId"),"conditionIndex",2,"playerItemId",owned));}
        }
        assertEquals(prestige,number("prestige"));assertEquals(0,f.count("PRESTIGE_GAINED"));
    }
    @ParameterizedTest @ValueSource(longs={1004,1016,1023,1027})
    void 后续事件失败全部回滚解除后原请求可重试(long item){
        long owned=f.give(item,f.first);f.at("SHOP");String action=item==1023?"SHOP_SELL_ITEM":item==1027?"EQUIP_ITEM":"USE_ITEM";
        var request=f.request(action,Map.of("playerItemId",owned));String before=fingerprint(),event=item==1023?"PRESTIGE_GAINED":item==1027?"ITEM_EQUIPPED":"ITEM_USED",key="fail_eight_"+f.game;
        store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+key+" CHECK(game_id<>"+f.game+" OR event_type<>'"+event+"')");try{assertThrows(RuntimeException.class,()->f.games.submitAction(f.game,request,"first"));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+key);}
        assertEquals(before,fingerprint());f.games.submitAction(f.game,request,"first");assertEquals(item==1023?2:0,number("prestige"));
    }
    @Test void 新配置缺失损坏拒绝建局且不影响已有冻结副本(){
        long violin=f.give(1008,f.first);var old=store.one("SELECT * FROM item_config WHERE id=1008");
        store.changed("UPDATE item_config SET attr_mind_delta=9 WHERE id=1008");try{long room=f.room();assertEquals(ErrorCode.GAME_RULE_DEPENDENCY_MISSING,assertThrows(BusinessException.class,()->f.initializer.expiredRoom(room)).getErrorCode());f.act("EQUIP_ITEM",Map.of("playerItemId",violin));assertEquals(4,attrs().get("mind"));}finally{store.changed("UPDATE item_config SET attr_mind_delta=? WHERE id=1008",old.get("attr_mind_delta"));}
        store.changed("UPDATE item_config SET enabled=0 WHERE id=1027");try{assertThrows(BusinessException.class,()->f.initializer.expiredRoom(f.room()));}finally{store.changed("UPDATE item_config SET enabled=1 WHERE id=1027");}
    }
    @Test void 错标为奖杯的其他实物出售不能领奖且旧回执不补造奖励字段(){
        long other=f.give(1013,f.first);f.at("SHOP");f.act("SHOP_SELL_ITEM",Map.of("playerItemId",other));var e=f.event("ITEM_SOLD");e.setObjectId(1023L);e.setTargetType("PLAYER_ITEM");e.setTargetId(other);e.setActorUserId(n(store.player(f.game,f.first),"user_id"));
        String before=fingerprint();assertEquals(ErrorCode.GAME_SNAPSHOT_MISSING,assertThrows(BusinessException.class,()->f.scoped("INVALID_SOLD_REPLAY",()->reactions.consume(e))).getErrorCode());assertEquals(before,fingerprint());
        var historical=new com.ariaplume.es.shop.vo.ItemSellResultVO(other,1013L,"魔法书","EQUIPMENT","DISCARD",1,1,0);assertFalse(json(historical).contains("prestigeGranted"));
    }
    boolean actionAvailable(String type){return queries.actions(f.game,f.first).stream().filter(a->type.equals(a.getActionType())).findFirst().orElseThrow().getAvailable();}
    String fingerprint(){return f.fingerprint()+json(store.rows("SELECT * FROM game_runtime_effect WHERE game_id=? ORDER BY id",f.game))+json(store.rows("SELECT * FROM game_phase_execution WHERE game_id=? ORDER BY id",f.game));}
}
