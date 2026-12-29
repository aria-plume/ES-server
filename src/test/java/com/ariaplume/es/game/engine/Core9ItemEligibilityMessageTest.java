package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.vo.GameActionResponse;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 仅本次资格及提示窄修，复用原事务和单套隔离H2；样例明确不是HTTP原包。
@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class Core9ItemEligibilityMessageTest {
    @TestConfiguration static class Database {
        @Bean @Primary DataSource isolated()throws Exception {
            if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null && !System.getenv("ES_ENGINE_V2_MYSQL_URL").isBlank())throw new IllegalStateException("仅允许本轮单套隔离H2");
            var ds=EngineTestDatabase.create();try(var c=ds.getConnection()){assertTrue(c.getMetaData().getURL().startsWith("jdbc:h2:mem:"));}return ds;
        }
    }
    @Autowired AutowireCapableBeanFactory beans;@Autowired EngineStore store;@Autowired EngineItemState items;
    @MockitoBean CurrentUserProvider users;
    final Core9CloudTokenTest helper=new Core9CloudTokenTest();EngineQuests038042IntegrationTest f;
    static final Path SAMPLES=Path.of("target/item-eligibility-message-samples",UUID.randomUUID().toString());
    @BeforeEach void init(){beans.autowireBean(helper);helper.users=users;helper.init();f=helper.f;}
    String snapshot(){return helper.snapshot()+json(store.rows("SELECT * FROM game_action_log WHERE game_id=? ORDER BY id",f.game))+json(store.rows("SELECT * FROM game_phase_execution WHERE game_id=? ORDER BY id",f.game));}
    Map<String,Object> eligibility(long instance){return helper.uses.view(f.game,f.first,helper.uses.owned(f.game,f.first,instance));}
    boolean action(String type){return helper.h.queries.actions(f.game,f.first).stream().filter(a->type.equals(a.getActionType())).findFirst().orElseThrow().getAvailable();}
    void strength(int value){for(var r:store.rows("SELECT id,config_json FROM game_copy_character WHERE game_id=?",f.game)){var c=new LinkedHashMap<>(object(r.get("config_json")));c.put("attr_strength",value);store.changed("UPDATE game_copy_character SET config_json=? WHERE id=?",json(c),n(r,"id"));}}
    void sample(String name,Object response)throws Exception{Files.createDirectories(SAMPLES);Files.writeString(SAMPLES.resolve(name+"-"+f.game+".json"),json(Map.of("evidenceType","ISOLATED_H2_SERVICE_NOT_HTTP","data",response)),StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);}
    void assertMessage(GameActionResponse response,String expected){assertTrue(response.getPlayerFacingMessage().contains(expected),response.getPlayerFacingMessage());assertTrue(response.getLogs().stream().anyMatch(s->s.contains(expected)));assertTrue(response.getPlayerFacingLogs().stream().anyMatch(s->s.contains(expected)));assertFalse(response.getPlayerFacingMessage().contains("回合开始效果"));assertEquals(response.getPlayerFacingMessage(),s(store.one("SELECT message FROM game_action_log WHERE game_id=? ORDER BY id DESC LIMIT 1",f.game),"message"));}
    void expireToken(){var head=f.rewards.head(f.game);var expired=objects(head.get("candidates_json")).stream().map(c->{var v=new LinkedHashMap<>(c);v.put("expiresAt",LocalDateTime.now().minusSeconds(1).toString());return v;}).toList();store.changed("UPDATE game_pending_reward SET candidates_json=? WHERE id=?",json(expired),n(head,"id"));}

    @Test void 三伙伴宠物无合法装备方案时查询与两种写入同拒且无副作用(){
        f.partner("BIG_MAC");f.partner("SWEETIE_BELLE");f.partner("PRINCESS_LUNA");long pet=f.give(1007,f.first);
        String before=snapshot();var view=eligibility(pet);assertFalse((boolean)view.get("canPlay"));assertEquals("PARTNER_CAPACITY_EXCEEDED",view.get("playUnavailableReasonCode"));assertFalse(action("PLAY_ITEM"));assertFalse(action("EQUIP_ITEM"));assertEquals(before,snapshot());
        for(String type:List.of("PLAY_ITEM","EQUIP_ITEM")){assertThrows(BusinessException.class,()->f.act(type,Map.of("playerItemId",pet)));assertEquals(before,snapshot());}
    }
    @Test void 替换组合分别检查合法方案可亮非法替换不占次数(){
        f.partner("BIG_MAC");f.partner("SWEETIE_BELLE");long old=f.give(1007,f.first),violin=f.give(1008,f.first),incoming=f.give(1007,f.first);
        f.act("EQUIP_ITEM",Map.of("playerItemId",old));f.act("EQUIP_ITEM",Map.of("playerItemId",violin));
        String before=snapshot();assertEquals("PARTNER_CAPACITY_EXCEEDED",items.equipReason(f.game,f.first,incoming,violin));assertNull(items.equipReason(f.game,f.first,incoming,old));assertTrue((boolean)eligibility(incoming).get("canPlay"));assertTrue(action("EQUIP_ITEM"));assertEquals(before,snapshot());
        assertThrows(BusinessException.class,()->f.act("PLAY_ITEM",Map.of("playerItemId",incoming,"replacePlayerItemId",violin)));assertEquals(before,snapshot());
        f.act("PLAY_ITEM",Map.of("playerItemId",incoming,"replacePlayerItemId",old));assertEquals(3,items.partnerSlotsUsed(f.game,f.first));assertEquals("HAND",s(store.one("SELECT location FROM player_item WHERE id=?",old),"location"));assertEquals("EQUIPPED",s(store.one("SELECT location FROM player_item WHERE id=?",incoming),"location"));
        assertEquals("UNEQUIP_LIMIT_USED",items.equipAvailability(f.game,f.first,old));
    }
    @Test void 机器手牌去重及拖车替换撤销兑换的只读容量预验(){
        long machine=f.give(1006,f.first),trailer=f.give(1015,f.first),violin=f.give(1008,f.first);f.give(1003,f.first);f.give(1005,f.first);
        f.act("EQUIP_ITEM",Map.of("playerItemId",machine));f.act("EQUIP_ITEM",Map.of("playerItemId",trailer));
        f.scoped("FIXTURE_CONVERSION",()->items.save(f.game,f.first,"TRAILER_CONVERSION","ITEM:"+trailer,Map.of("speedDelta",-1),null));strength(2);assertEquals(5,items.capacity(f.game,f.first));
        String before=snapshot();assertEquals("LOAD_CAPACITY_EXCEEDED",items.equipReason(f.game,f.first,violin,trailer));assertNull(items.equipReason(f.game,f.first,violin,machine));assertTrue((boolean)eligibility(violin).get("canPlay"));assertEquals(before,snapshot());
        assertThrows(BusinessException.class,()->f.act("EQUIP_ITEM",Map.of("playerItemId",violin,"replacePlayerItemId",trailer)));assertEquals(before,snapshot());
        long speed=n(store.player(f.game,f.first),"current_speed_points"),social=n(store.player(f.game,f.first),"current_social_points");f.act("EQUIP_ITEM",Map.of("playerItemId",violin,"replacePlayerItemId",machine));assertEquals(5,items.capacity(f.game,f.first));assertEquals(-1,items.trailerSpeed(f.game,f.first,trailer));assertEquals(speed,n(store.player(f.game,f.first),"current_speed_points"));assertEquals(social,n(store.player(f.game,f.first),"current_social_points"));
        // 同一单套库内另建局验证机器手牌宠物在装备前后都只算一个实例。
        helper.init();f=helper.f;long m=f.give(1006,f.first),pet=f.give(1007,f.first);f.act("EQUIP_ITEM",Map.of("playerItemId",m));assertEquals(1,items.partnerSlotsUsed(f.game,f.first));f.act("PLAY_ITEM",Map.of("playerItemId",pet));assertEquals(1,items.partnerSlotsUsed(f.game,f.first));
    }
    @Test void 信物实际预留与主动放弃提示正确重放不重复并且事件故障整体回滚()throws Exception {
        helper.batch(true);long a=f.give(1029,f.second),b=f.give(1029,f.second);helper.act(f.second,"USE_ITEM",Map.of("playerItemId",a));var head=f.rewards.head(f.game);
        var request=f.request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",n(objects(head.get("candidates_json")).get(0),"cardId")));request.setPlayerId(f.second);
        String before=snapshot(),constraint="fail_choice_message_"+f.game;store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+f.game+" OR event_type<>'TOKEN_PARTNER_RESERVED')");try{assertThrows(RuntimeException.class,()->f.games.submitAction(f.game,request,"second"));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}assertEquals(before,snapshot());
        var response=f.games.submitAction(f.game,request,"second");assertMessage(response,"已预留");assertTrue(response.getPlayerFacingMessage().contains("尚未入队"));sample("reserved",response);before=snapshot();assertEquals(json(response),json(f.games.submitAction(f.game,request,"second")));assertEquals(before,snapshot());assertEquals(1,f.count("TOKEN_PARTNER_RESERVED"));
        helper.act(f.second,"USE_ITEM",Map.of("playerItemId",b));response=helper.choose(f.second,true);assertMessage(response,"已主动放弃");sample("abandoned",response);assertEquals(0,f.count("TURN_ENDED"));assertEquals(f.first,n(store.state(f.game),"current_player_id"));assertNull(com.ariaplume.es.history.service.GameOperationEventScope.current());
    }
    @Test void 信物过期点击与维护均按超时文案且不结束原回合()throws Exception {
        helper.batch(true);long a=f.give(1029,f.second),b=f.give(1029,f.second);helper.act(f.second,"USE_ITEM",Map.of("playerItemId",a));expireToken();var response=helper.choose(f.second,false);assertMessage(response,"已超时");sample("expired-click",response);assertTrue(helper.token.reservations(f.game,f.second).isEmpty());
        helper.act(f.second,"USE_ITEM",Map.of("playerItemId",b));expireToken();helper.h.maintenance.advance(f.game);String message=s(store.one("SELECT message FROM game_action_log WHERE game_id=? ORDER BY id DESC LIMIT 1",f.game),"message");assertTrue(message.contains("已超时"));assertFalse(message.contains("回合开始效果"));assertNull(f.rewards.head(f.game));long version=f.version(),logs=n(store.one("SELECT COUNT(*) c FROM game_action_log WHERE game_id=?",f.game),"c");helper.h.maintenance.advance(f.game);assertEquals(version,f.version());assertEquals(logs,n(store.one("SELECT COUNT(*) c FROM game_action_log WHERE game_id=?",f.game),"c"));assertEquals(0,f.count("TURN_ENDED"));assertEquals(f.first,n(store.state(f.game),"current_player_id"));sample("timeout-log",store.rows("SELECT * FROM game_action_log WHERE game_id=? AND action_type='SYSTEM_ADVANCE'",f.game));
    }
    @Test void 同一提示出口的面具免罚按真实结果显示且普通队首不被改文案()throws Exception {
        helper.batch(true);String message=s(store.one("SELECT message FROM game_action_log WHERE game_id=? ORDER BY id DESC LIMIT 1",f.game),"message");assertEquals("你处理了回合开始效果。",message);
        var maskFixture=new Core9TheftItemsTest();beans.autowireBean(maskFixture);maskFixture.users=users;maskFixture.init();var g=maskFixture.f;long mask=g.give(1021,g.first);maskFixture.t.h.randomPoint.set(1);maskFixture.t.start("WORK");maskFixture.t.confirm("first");var result=g.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(g.rewards.head(g.game),"id"),"cardId",mask));assertTrue(result.getPlayerFacingMessage().contains("已消耗一张面具"));assertTrue(result.getPlayerFacingMessage().contains("可继续本回合"));assertEquals(0,g.count("TURN_ENDED"));sample("mask-exempted",result);
        for(boolean timeout:List.of(false,true)){
            maskFixture.init();g=maskFixture.f;mask=g.give(1021,g.first);maskFixture.t.h.randomPoint.set(1);maskFixture.t.start("WORK");maskFixture.t.confirm("first");
            if(timeout){maskFixture.expirePenalty();maskFixture.t.h.maintenance.advance(g.game);message=s(store.one("SELECT message FROM game_action_log WHERE game_id=? ORDER BY id DESC LIMIT 1",g.game),"message");assertTrue(message.contains("已超时"));}
            else{result=g.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(g.rewards.head(g.game),"id"),"abandon",true));message=result.getPlayerFacingMessage();assertTrue(message.contains("已放弃免罚"));}
            assertTrue(message.contains("原地受罚"));assertTrue(message.contains("未消耗面具"));assertEquals(1,g.count("TURN_ENDED"));assertEquals("HAND",s(store.one("SELECT location FROM player_item WHERE id=?",mask),"location"));
        }
    }
}
