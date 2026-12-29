package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.action.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.theft.*;
import com.ariaplume.es.rule.check.dto.RequestCheckReroll;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 仅新增分支最小专项：复用一个隔离H2、原事务/权威骰/维护，不mock结算或数据库失败。
@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class Core9TheftItemsTest {
    private static final Path SAMPLES=Path.of("target/core9-theft-items/samples",UUID.randomUUID().toString());
    @TestConfiguration static class Database {
        @Bean @Primary DataSource isolated()throws Exception {
            if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null && !System.getenv("ES_ENGINE_V2_MYSQL_URL").isBlank())throw new IllegalStateException("本批只用单套隔离H2");
            DataSource ds=EngineTestDatabase.create();try(var c=ds.getConnection()){assertTrue(c.getMetaData().getURL().startsWith("jdbc:h2:mem:"));}return ds;
        }
    }
    @Autowired AutowireCapableBeanFactory beans;@Autowired EngineStore store;
    @Autowired EngineItemState items;@Autowired EngineOpponentTargets targets;@Autowired EngineApplePie pie;
    @Autowired EnginePaperPen paper;@Autowired EngineTheftEquipment suppression;@Autowired EngineTheftPenalty penalties;
    @MockitoBean CurrentUserProvider users;
    final Core9TheftTest t=new Core9TheftTest();EngineQuests038042IntegrationTest f;
    @BeforeEach void init(){
        beans.autowireBean(t);t.users=users;t.init();f=t.f;
        // 仅隔离前置提升负重以合并验证多实例；不改正式模板、卡量、费用或判定属性。
        for(var copy:store.rows("SELECT id,config_json FROM game_copy_character WHERE game_id=?",f.game)){
            var data=new LinkedHashMap<>(object(copy.get("config_json")));data.put("attr_strength",20);store.changed("UPDATE game_copy_character SET config_json=? WHERE id=?",json(data),n(copy,"id"));
        }
    }
    long equip(long item,long player){long instance=f.give(item,player);f.scoped("FIXTURE_EQUIP",()->{
        store.changed("UPDATE player_item SET location='EQUIPPED' WHERE id=? AND game_id=? AND location='HAND'",instance,f.game);
        store.changed("UPDATE game_item_card SET card_status='EQUIPPED' WHERE game_id=? AND player_item_id=? AND card_status='HAND'",f.game,instance);
    });return instance;}
    Map<String,Object> choice(String type,long id){return Map.of("instanceType",type,"instanceId",id);}
    Map<String,Object> penalty(){return object(object(t.active().get("result_json")).get("penalty"));}
    Map<String,Object> result(long id){return object(t.theft.row(f.game,id).get("result_json"));}
    String snapshot(){return t.h.snap()+json(store.rows("SELECT * FROM game_theft WHERE game_id=? ORDER BY id",f.game));}
    void sample(String name,Object data)throws Exception {
        Path dir=SAMPLES;Files.createDirectories(dir);
        Files.writeString(dir.resolve(name+"-"+f.game+".json"),json(Map.of("evidenceType","ISOLATED_H2_SERVICE_RESPONSE_NOT_HTTP","data",data)),StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);
    }
    void expirePenalty(){var row=t.active();var value=new LinkedHashMap<>(object(row.get("result_json")));var p=new LinkedHashMap<>(object(value.get("penalty")));p.put("expiresAt",LocalDateTime.now().minusSeconds(1).toString());value.put("penalty",p);store.changed("UPDATE game_theft SET result_json=? WHERE game_id=? AND id=?",json(value),f.game,n(row,"id"));}

    @Test void 四卡入池护身符攻方叠加不改骰且重投不叠加()throws Exception {
        assertEquals(30,store.rows("SELECT DISTINCT item_id FROM game_item_card WHERE game_id=?",f.game).size());
        assertEquals(60,n(store.one("SELECT COUNT(*) c FROM game_item_card WHERE game_id=?",f.game),"c"));assertTrue(f.decks.shopRows(f.game,null).size()<=3);
        int mind=t.attributes.calculate(f.game,f.first).highest().get("mind");equip(1001,f.first);equip(1001,f.first);
        assertEquals(mind-2,t.attributes.calculate(f.game,f.first).highest().get("mind"));
        var calculator=new com.ariaplume.es.game.engine.attribute.AttributeCalculator();var config=store.admitted(f.game,ResourceKind.ITEM,1001);var headphones=store.admitted(f.game,ResourceKind.ITEM,1027);
        assertEquals(-2,calculator.calculate(Map.of("attr_mind",0),List.of(),List.of(config,config,headphones),List.of()).highest().get("mind"));
        f.partner("SWEETIE_BELLE");t.h.randomPoint.set(2);var check=t.start("WORK");assertEquals(4,check.getModifier());assertEquals(2,n(check.getCurrentRoll(),"rawDice"));
        var reroll=f.checks.reroll(f.game,check.getCheckId(),new RequestCheckReroll(UUID.randomUUID().toString(),check.getStateVersion(),0),"first");assertEquals(4,reroll.getModifier());t.draw("first",1);var response=t.confirm("first");assertEquals(4,response.getCheckResult().getModifier());sample("talisman",response);
    }

    @Test void 蝴蝶结保护同源置灰并拒绝偷窃苹果派纸笔绕过() {
        long bow=equip(1028,f.second);var turn=n(store.clock(f.game,f.second),"personal_turn_no");
        store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'FIXTURE','BOW_THRESHOLD','PASSIVE',0,?,?,'ACTIVE')",f.game,f.second,json(Map.of("mind",4)),turn);
        assertEquals(EngineOpponentTargets.PROTECTED,targets.reason(f.game,f.first,f.second));equip(1002,f.first);
        var choice=((List<?>)t.theft.availability(f.game,f.first).get("targets")).stream().map(EngineStore::object).filter(c->"PLAYER_COINS".equals(s(c,"targetType"))).findFirst().orElseThrow();assertFalse((boolean)choice.get("canExecute"));assertEquals(EngineOpponentTargets.PROTECTED,choice.get("unavailableReasonCode"));assertEquals(List.of(),choice.get("disableCandidates"));
        long apple=f.give(1019,f.first),pen=f.give(1022,f.first);String before=snapshot();
        assertThrows(BusinessException.class,()->f.act("STEAL",Map.of("targetType","PLAYER_COINS","targetPlayerId",f.second,"attributeType","SPEED","disabledTargets",List.of(choice("ITEM",bow)))));assertEquals(before,snapshot());
        assertFalse((boolean)pie.targets(f.game,f.first).get(0).get("canExecute"));
        assertThrows(BusinessException.class,()->f.act("USE_ITEM",Map.of("playerItemId",apple,"useMode","THROW","targetPlayerId",f.second)));assertEquals(before,snapshot());
        assertThrows(BusinessException.class,()->f.act("USE_ITEM",Map.of("playerItemId",pen,"targetPlayerId",f.second,"playerQuestId",1)));assertEquals(before,snapshot());
        assertNull(targets.reason(f.game,f.second,f.second));
        store.changed("UPDATE game_runtime_effect SET status='REMOVED' WHERE game_id=? AND source_key='BOW_THRESHOLD'",f.game);assertNull(targets.reason(f.game,f.first,f.second));
    }

    @Test void 碎片双实例冻结且禁唯一机器重算手牌不真实卸装()throws Exception {
        equip(1002,f.first);equip(1002,f.first);long machine=equip(1006,f.second),violin=f.give(1008,f.second);equip(1001,f.second);
        var selected=List.of(choice("ITEM",machine),choice("ITEM",violin));String before=snapshot();
        assertThrows(BusinessException.class,()->f.act("STEAL",Map.of("targetType","PLAYER_COINS","targetPlayerId",f.second,"attributeType","MIND","disabledTargets",List.of(choice("ITEM",machine),choice("ITEM",machine)))));assertEquals(before,snapshot());
        int actual=t.attributes.calculate(f.game,f.second).highest().get("mind");var request=f.request("STEAL",Map.of("targetType","PLAYER_COINS","targetPlayerId",f.second,"attributeType","MIND","disabledTargets",selected));var prepared=f.games.submitAction(f.game,request,"first");assertEquals(json(prepared),json(f.games.submitAction(f.game,request,"first")));
        var defense=t.current("second");assertEquals(0,defense.getModifier());assertEquals(actual-2,defense.getAttributeValue());assertEquals(2,((List<?>)defense.getPreparation().get("disabledTargets")).size());assertEquals(actual,t.attributes.calculate(f.game,f.second).highest().get("mind"));assertEquals("HAND",s(store.one("SELECT location FROM player_item WHERE id=?",violin),"location"));
        t.draw("second",1);t.draw("first",6);t.confirm("second");var response=t.confirm("first");assertEquals(actual,t.attributes.calculate(f.game,f.second).highest().get("mind"));assertTrue(items.effectActive(f.game,f.second,violin));sample("suppression",response);
    }

    @Test void 碎片禁伙伴不等于离队并且另有机器保留手牌效果(){
        long machine=equip(1006,f.second);equip(1006,f.second);f.give(1008,f.second);
        int all=t.attributes.calculate(f.game,f.second).highest().get("mind");assertEquals(all,t.attributes.calculate(f.game,f.second,Set.of(machine),Set.of()).highest().get("mind"));
        long partner=t.givePartner("ACTIVE");assertTrue(items.realPartners(f.game,f.second)>0);assertTrue(suppression.candidates(f.game,f.second).stream().anyMatch(c->"PARTNER".equals(s(c,"instanceType")) && n(c,"instanceId")==partner));assertTrue(suppression.candidates(f.game,f.second).stream().noneMatch(c->n(c,"itemId")==1006));
        var disabled=t.attributes.calculate(f.game,f.second,Set.of(),Set.of(partner));assertEquals(items.realPartners(f.game,f.second),1);assertEquals("ACTIVE",s(store.one("SELECT status FROM player_partner WHERE id=?",partner),"status"));assertTrue(disabled.highest().get("mind")<=t.attributes.calculate(f.game,f.second).highest().get("mind"));
    }

    @Test void 面具等待可恢复使用指定手牌免罚且原请求并发重放()throws Exception {
        long mask=f.give(1021,f.first);t.h.randomPoint.set(1);t.start("WORK");var response=t.confirm("first");long id=n(t.active(),"id"),cell=n(store.player(f.game,f.first),"current_cell_id");assertFalse((boolean)object(response.getTheft().get("result")).get("success"));assertEquals("PENALTY_CHOICE",response.getTheft().get("stage"));assertEquals("WAITING_CHOICE",penalty().get("status"));assertEquals(0,f.count("TURN_ENDED"));
        sample("mask-waiting",response);
        String expires=s(penalty(),"expiresAt"),before=snapshot();t.h.queries.view(f.game,f.first);assertEquals(before,snapshot());assertEquals(expires,penalty().get("expiresAt"));assertThrows(BusinessException.class,()->f.act("END_TURN",Map.of()));assertEquals(before,snapshot());
        var request=f.request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(f.rewards.head(f.game),"id"),"cardId",mask));var pool=Executors.newFixedThreadPool(2);
        Object receipt;try{var a=pool.submit(()->f.games.submitAction(f.game,request,"first"));var b=pool.submit(()->f.games.submitAction(f.game,request,"first"));receipt=a.get(20,TimeUnit.SECONDS);assertEquals(json(receipt),json(b.get(20,TimeUnit.SECONDS)));}finally{pool.shutdownNow();}
        assertEquals("EXEMPTED",object(result(id).get("penalty")).get("status"));assertEquals("DISCARD",s(store.one("SELECT location FROM player_item WHERE id=?",mask),"location"));assertEquals(1,f.count("THEFT_PENALTY_RESOLVED"));assertEquals(0,f.count("TURN_ENDED"));assertEquals(cell,n(store.player(f.game,f.first),"current_cell_id"));assertEquals("MIDDLE",s(store.state(f.game),"phase"));assertNull(t.active());assertFalse(json(receipt).contains("outcomeRecorded"));sample("mask-used",receipt);
    }

    @Test void 面具拒绝与无资格都原地正常结束且防守方末次确认不处罚防守方(){
        long mask=f.give(1021,f.first);long cell=n(store.player(f.game,f.first),"current_cell_id"),arrivals=f.count("ARRIVE_CELL");t.h.randomPoint.set(1);t.start("PLAYER_COINS");t.draw("second",6);t.draw("first",1);t.confirm("first");var response=t.confirm("second");assertEquals("PENALTY_CHOICE",response.getTheft().get("stage"));assertEquals(f.first,n(f.rewards.head(f.game),"player_id"));
        long id=n(t.active(),"id");f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(f.rewards.head(f.game),"id"),"abandon",true));assertEquals("EXEMPTION_DECLINED",object(result(id).get("penalty")).get("reasonCode"));assertEquals("HAND",s(store.one("SELECT location FROM player_item WHERE id=?",mask),"location"));assertEquals(1,f.count("TURN_ENDED"));assertEquals(arrivals,f.count("ARRIVE_CELL"));assertEquals(cell,n(store.player(f.game,f.first),"current_cell_id"));assertEquals(0,n(store.clock(f.game,f.first),"skip_turns"));
    }

    @Test void 面具超时只按持久化三十秒处理离线不提前消费且重复维护不再结束() {
        long mask=f.give(1021,f.first);t.h.randomPoint.set(1);t.start("WORK");t.confirm("first");long id=n(t.active(),"id");store.changed("UPDATE game_player SET is_connected=0,disconnected_at=? WHERE game_id=? AND id=?",LocalDateTime.now().minusSeconds(20),f.game,f.first);
        t.h.maintenance.advance(f.game);assertEquals("WAITING_CHOICE",penalty().get("status"));assertEquals(0,f.count("TURN_ENDED"));
        expirePenalty();t.h.maintenance.advance(f.game);assertEquals("EXEMPTION_TIMEOUT",object(result(id).get("penalty")).get("reasonCode"));assertEquals("HAND",s(store.one("SELECT location FROM player_item WHERE id=?",mask),"location"));assertEquals(1,f.count("TURN_ENDED"));long version=f.version();t.h.maintenance.advance(f.game);assertEquals(version,f.version());assertEquals(1,f.count("TURN_ENDED"));
    }

    @Test void 无面具系统代结算原地处罚且完整进入正常结束() {
        t.h.randomPoint.set(1);var prepared=t.start("WORK");long cell=n(store.player(f.game,f.first),"current_cell_id");store.changed("UPDATE pending_game_check SET expires_at=? WHERE game_id=?",LocalDateTime.now().minusSeconds(1),f.game);f.checks.maintain(prepared.getCheckId(),false);assertEquals(1,f.count("TURN_ENDED"));assertEquals(cell,n(store.player(f.game,f.first),"current_cell_id"));var row=store.one("SELECT * FROM game_theft WHERE game_id=?",f.game);assertEquals("NO_PENALTY_EXEMPTION",object(object(row.get("result_json")).get("penalty")).get("reasonCode"));
    }

    @Test void 面具消费后公共记录故障回滚原请求可重试() {
        long mask=f.give(1021,f.first);t.h.randomPoint.set(1);t.start("WORK");t.confirm("first");var request=f.request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(f.rewards.head(f.game),"id"),"cardId",mask));String before=snapshot(),constraint="fail_penalty_"+f.game;
        store.jdbc().execute("ALTER TABLE game_public_operation ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+f.game+" OR operation_type<>'THEFT_PENALTY_RESOLVED')");
        try{assertThrows(RuntimeException.class,()->f.games.submitAction(f.game,request,"first"));}finally{store.jdbc().execute("ALTER TABLE game_public_operation DROP CONSTRAINT "+constraint);}
        assertEquals(before,snapshot());f.games.submitAction(f.game,request,"first");assertEquals(1,f.count("THEFT_PENALTY_RESOLVED"));assertEquals(0,f.count("TURN_ENDED"));
    }
}
