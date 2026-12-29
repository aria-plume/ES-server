package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.check.EngineSocialCosts;
import com.ariaplume.es.game.engine.quest.EngineQuests;
import com.ariaplume.es.game.engine.resource.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.util.*;
import java.util.concurrent.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 只使用显式隔离数据源；资金、位置及待办布置属于服务级夹具，不冒充HTTP游玩。
@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class Core9EconomyIntegrationTest {
    @TestConfiguration static class Database {@Bean @Primary DataSource economySource()throws Exception{return EngineTestDatabase.create();}}
    @DynamicPropertySource static void formalMap(DynamicPropertyRegistry p){p.add("es.engine.map-id",()->"1");}
    @Autowired AutowireCapableBeanFactory beans;@Autowired EngineStore store;@Autowired EngineQueries queries;@Autowired EngineQuests quests;
    @MockitoBean CurrentUserProvider users;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    @BeforeEach void start(){beans.autowireBean(f);f.users=users;f.start();}
    void at(String code){store.changed("UPDATE game_player SET current_cell_id=(SELECT id FROM map_cell WHERE map_id=1 AND cell_code=?) WHERE id=?",code,f.first);}
    void funds(int coins,int prestige,int social){store.changed("UPDATE game_player SET coins=?,prestige=?,current_social_points=? WHERE id=?",coins,prestige,social,f.first);}
    boolean available(String action){return queries.actions(f.game,f.first).stream().filter(a->action.equals(a.getActionType())).findFirst().orElseThrow().getAvailable();}
    long value(String column){return n(store.player(f.game,f.first),column);}
    Map<String,Object> exchange(String direction,Object groups){return Map.of("direction",direction,"groups",groups);}
    void denied(ErrorCode error,Map<String,Object> payload){String before=f.fingerprint();assertEquals(error,assertThrows(BusinessException.class,()->f.act("RESOURCE_EXCHANGE",payload)).getErrorCode());assertEquals(before,f.fingerprint());}
    @Test void 所有玩家各三金币查询轮转重连不会重复发初始金币(){
        assertTrue(store.rows("SELECT coins FROM game_player WHERE game_id=?",f.game).stream().allMatch(p->n(p,"coins")==3));assertEquals(0,f.count("COINS_GAINED"));
        String before=f.fingerprint();for(int i=0;i<3;i++){f.games.getPlayerView(f.game,"first");queries.actions(f.game,f.first);}assertEquals(before,f.fingerprint());
        f.cycle();assertEquals(3,value("coins"));assertEquals(3,n(store.player(f.game,f.second),"coins"));assertEquals(0,f.count("COINS_GAINED"));
        long room=f.room(),game=f.initializer.expiredRoom(room);assertNull(f.initializer.expiredRoom(room));assertEquals(2,store.rows("SELECT id FROM game_player WHERE game_id=? AND coins=3",game).size());
    }
    @Test void 第二任务可接第三拒绝READY占栏提交放弃均释放且公共板仍三张(){
        f.accept(f.q38);long q49=f.id("OFFICIAL_QUEST_049");f.accept(q49);assertEquals(2,EngineQuests.MAX_HELD_QUESTS);assertFalse(quests.hasCapacity(f.game,f.first));
        for(int i=0;i<3;i++){f.at("SUGARCUBE_CORNER");f.finish(f.prepare(f.q38,"STRENGTH"),6);}assertEquals("READY_TO_SUBMIT",f.view(f.q38).getStatus());assertFalse(quests.hasCapacity(f.game,f.first));
        f.at("START");f.scoped("ISOLATED_OFFER",()->EngineTestDatabase.offerFixture(store,f.decks,f.game,f.q42));assertFalse(available("ACCEPT_QUEST"));String before=f.fingerprint();assertThrows(BusinessException.class,()->f.act("ACCEPT_QUEST",Map.of("questId",f.q42)));assertEquals(before,f.fingerprint());
        assertEquals(3,store.rows("SELECT id FROM player_quest_offer WHERE game_id=? AND player_id=0",f.game).size());f.claim(f.q38);assertTrue(quests.hasCapacity(f.game,f.first));f.accept(f.q42);assertFalse(quests.hasCapacity(f.game,f.first));f.act("ABANDON_QUEST",Map.of("questId",f.q42));assertTrue(quests.hasCapacity(f.game,f.first));
    }
    @Test void 故事书队首与普通接取共用二格满栏可整理后免费接受(){
        f.accept(f.q38);f.accept(f.id("OFFICIAL_QUEST_049"));long[] head={0},card={0};
        f.scoped("ISOLATED_STORYBOOK",()->{var drawn=f.decks.lifecycle().draw(f.game,DeckKind.QUEST,1,f.first,"STORYBOOK");var c=drawn.get(0);card[0]=n(c,"id");head[0]=f.rewards.enqueue(f.game,f.first,"QUEST","STORYBOOK",1L,List.of(Map.of("cardId",card[0],"questId",n(c,"quest_id"),"configuration",store.admitted(f.game,ResourceKind.QUEST,n(c,"quest_id")))));});
        assertFalse(Boolean.TRUE.equals(queries.rewardView(f.game,f.first).get("canExecute")));String before=f.fingerprint();assertThrows(BusinessException.class,()->f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",head[0],"cardId",card[0])));assertEquals(before,f.fingerprint());
        funds(3,1,10);f.act("ABANDON_QUEST",Map.of("questId",f.q38));assertEquals(head[0],n(f.rewards.head(f.game),"id"));assertTrue(Boolean.TRUE.equals(queries.rewardView(f.game,f.first).get("canExecute")));long social=value("current_social_points");at("E2");f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",head[0],"cardId",card[0]));assertEquals(social,value("current_social_points"));assertFalse(quests.hasCapacity(f.game,f.first));assertNull(f.rewards.head(f.game));
    }
    @Test void 连弃两个不同实例原单重放不重复且不占次数(){long a=f.give(1003,f.first),b=f.give(1005,f.first);var request=f.request("DISCARD_ITEM",Map.of("playerItemId",a));var result=f.games.submitAction(f.game,request,"first");assertTrue(available("DISCARD_ITEM"));f.act("DISCARD_ITEM",Map.of("playerItemId",b));assertEquals(2,f.count("ITEM_DISCARDED"));String before=f.fingerprint();assertEquals(json(result),json(f.games.submitAction(f.game,request,"first")));assertEquals(before,f.fingerprint());assertEquals(0,store.rows("SELECT id FROM game_phase_execution WHERE game_id=? AND effect_code='DISCARD_MANUAL'",f.game).size());}
    @Test void 既有弃牌次数记录不再禁止弃牌但卸装仍限一次(){long a=f.give(1013,f.first),b=f.give(1018,f.first);f.act("EQUIP_ITEM",Map.of("playerItemId",a));f.act("EQUIP_ITEM",Map.of("playerItemId",b));store.insert("INSERT INTO game_phase_execution(game_id,player_id,personal_turn_no,phase,effect_code,priority,status) VALUES(?,?,?,'MIDDLE','DISCARD_MANUAL',0,'DONE')",f.game,f.first,n(store.clock(f.game,f.first),"personal_turn_no"));assertTrue(available("DISCARD_ITEM"));f.act("UNEQUIP_ITEM",Map.of("playerItemId",a));assertFalse(available("UNEQUIP_ITEM"));String before=f.fingerprint();assertThrows(BusinessException.class,()->f.act("UNEQUIP_ITEM",Map.of("playerItemId",b)));assertEquals(before,f.fingerprint());f.act("DISCARD_ITEM",Map.of("playerItemId",a));f.act("DISCARD_ITEM",Map.of("playerItemId",b));assertEquals(2,f.count("ITEM_DISCARDED"));}
    @ParameterizedTest @CsvSource({"E2,COINS_TO_PRESTIGE,1,-3,1,-2","L2,COINS_TO_PRESTIGE,2,-6,2,-4","E2,PRESTIGE_TO_COINS,1,3,-1,-2","L2,PRESTIGE_TO_COINS,2,6,-2,-4"})
    void 两方向逐组扣费且返回真实变化和最终余额(String cell,String direction,int groups,int coins,int prestige,int social){at(cell);funds(12,6,10);assertTrue(available("RESOURCE_EXCHANGE"));var r=f.act("RESOURCE_EXCHANGE",exchange(direction,groups));var result=r.getResourceExchange();assertEquals(direction,result.direction());assertEquals(groups,result.groups());assertEquals(coins,result.coinsChange());assertEquals(prestige,result.prestigeChange());assertEquals(social,result.socialChange());assertEquals(12+coins,result.coinsAfter());assertEquals(6+prestige,result.prestigeAfter());assertEquals(10+social,result.socialAfter());assertEquals(10+social,value("current_social_points"));assertEquals(0,n(store.one("SELECT COUNT(*) c FROM game_public_operation WHERE game_id=?",f.game),"c"));var event=f.event("SOCIAL_SPENT");assertEquals("RESOURCE_EXCHANGE",s(object(event.getMetadata()),"source"));assertEquals(groups,n(object(event.getMetadata()),"groups"));}
    @Test void 非法参数和溢出不留下版本费用或事件(){at("E2");funds(20,5,20);for(Object count:List.of(0,-1,1.5,"1",Long.MAX_VALUE))denied(ErrorCode.PARAM_INVALID,exchange("COINS_TO_PRESTIGE",count));denied(ErrorCode.PARAM_INVALID,exchange("UNKNOWN",1));denied(ErrorCode.PARAM_INVALID,Map.of("direction","COINS_TO_PRESTIGE","groups",1,"coinsCost",0));funds(20,Integer.MAX_VALUE,20);denied(ErrorCode.PARAM_INVALID,exchange("COINS_TO_PRESTIGE",1));}
    @ParameterizedTest @CsvSource({"COINS_TO_PRESTIGE,2,5,0,20","COINS_TO_PRESTIGE,2,10,0,3","PRESTIGE_TO_COINS,2,0,1,20","PRESTIGE_TO_COINS,2,0,5,3"})
    void 不足整笔拒绝不静默少换(String direction,int groups,int coins,int prestige,int social){at("E2");funds(coins,prestige,social);denied(ErrorCode.RESOURCE_NOT_ENOUGH,exchange(direction,groups));}
    @Test void 地点阶段暂停及FIFO与待骰均不可交换(){funds(20,5,20);f.at("START");assertFalse(available("RESOURCE_EXCHANGE"));denied(ErrorCode.ACTION_NOT_AVAILABLE,exchange("COINS_TO_PRESTIGE",1));at("E2");store.changed("UPDATE game_engine_state SET phase='START' WHERE game_id=?",f.game);assertFalse(available("RESOURCE_EXCHANGE"));denied(ErrorCode.GAME_PHASE_BLOCKED,exchange("COINS_TO_PRESTIGE",1));store.changed("UPDATE game_engine_state SET phase='MIDDLE',paused_reason='ALL_OFFLINE' WHERE game_id=?",f.game);denied(ErrorCode.GAME_PHASE_BLOCKED,exchange("COINS_TO_PRESTIGE",1));store.changed("UPDATE game_engine_state SET paused_reason=NULL WHERE game_id=?",f.game);f.scoped("ISOLATED_REWARD",()->f.rewardSettlement.itemChoice(f.game,f.first,1,"ISOLATED",1L));assertFalse(available("RESOURCE_EXCHANGE"));denied(ErrorCode.GAME_PHASE_BLOCKED,exchange("COINS_TO_PRESTIGE",1));}
    @Test void 待判定与他人回合拒绝交换(){f.at("WEATHER_FACTORY");f.act("WORK",Map.of("attributeType","STRENGTH"));at("E2");denied(ErrorCode.CHECK_ROLL_PENDING,exchange("COINS_TO_PRESTIGE",1));}
    @Test void 非本人回合不得交换(){at("E2");funds(12,2,10);f.act("END_TURN",Map.of());assertFalse(available("RESOURCE_EXCHANGE"));denied(ErrorCode.GAME_PHASE_BLOCKED,exchange("COINS_TO_PRESTIGE",1));}
    @Test void 本人奖励队首下可连续弃两件而不推进队首(){long a=f.give(1003,f.first),b=f.give(1005,f.first);f.scoped("ISOLATED_PENDING",()->f.rewardSettlement.itemChoice(f.game,f.first,1,"ISOLATED",1L));long head=n(f.rewards.head(f.game),"id");f.act("DISCARD_ITEM",Map.of("playerItemId",a));assertTrue(available("DISCARD_ITEM"));f.act("DISCARD_ITEM",Map.of("playerItemId",b));assertEquals(head,n(f.rewards.head(f.game),"id"));assertEquals(2,f.count("ITEM_DISCARDED"));}
    @Test void 旧待结算状态仍占位不删除已有任务(){f.accept(f.q38);long other=f.id("OFFICIAL_QUEST_049");f.accept(other);store.changed("UPDATE player_quest SET status='READY_TO_SETTLE' WHERE id=?",f.instance(other));assertFalse(quests.hasCapacity(f.game,f.first));assertEquals(2,store.rows("SELECT id FROM player_quest WHERE game_id=? AND player_id=?",f.game,f.first).size());}
    @Test void 社交支出破坏满社交资格052不累计且声望不提前胜利(){long q52=f.id("OFFICIAL_QUEST_052");f.accept(q52);f.cycle();at("E2");funds(6,19,4);assertEquals(4,EngineSocialCosts.fullCheckCost(store,f.game,f.first));f.act("RESOURCE_EXCHANGE",exchange("COINS_TO_PRESTIGE",1));assertEquals("RUNNING",s(store.one("SELECT status FROM game_session WHERE id=?",f.game),"status"));assertEquals(0,f.view(q52).getProgress());store.changed("UPDATE game_player SET current_social_points=4 WHERE id=?",f.first);assertEquals(ErrorCode.RESOURCE_NOT_ENOUGH,assertThrows(BusinessException.class,()->EngineSocialCosts.fullCheckCost(store,f.game,f.first)).getErrorCode());f.act("END_TURN",Map.of());assertEquals("FINISHED",s(store.one("SELECT status FROM game_session WHERE id=?",f.game),"status"));}
    @Test void 原单并发重放只结算一次同ID异内容拒绝()throws Exception{at("E2");funds(12,2,10);var request=f.request("RESOURCE_EXCHANGE",exchange("COINS_TO_PRESTIGE",2));var pool=Executors.newFixedThreadPool(2);try{var gate=new CountDownLatch(1);Callable<String> job=()->{gate.await();return json(f.games.submitAction(f.game,request,"first"));};var a=pool.submit(job);var b=pool.submit(job);gate.countDown();assertEquals(a.get(20,TimeUnit.SECONDS),b.get(20,TimeUnit.SECONDS));}finally{pool.shutdownNow();}assertEquals(6,value("coins"));assertEquals(4,value("prestige"));assertEquals(6,value("current_social_points"));String before=f.fingerprint();request.setPayload(exchange("COINS_TO_PRESTIGE",1));assertEquals(ErrorCode.REQUEST_ID_CONFLICT,assertThrows(BusinessException.class,()->f.games.submitAction(f.game,request,"first")).getErrorCode());assertEquals(before,f.fingerprint());}
    @Test void 后续事件存储失败全部回滚解除后原单可重试(){at("L2");funds(12,2,10);var request=f.request("RESOURCE_EXCHANGE",exchange("COINS_TO_PRESTIGE",2));String before=f.fingerprint(),key="economy_fault_"+f.game;store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+key+" CHECK(game_id<>"+f.game+" OR event_type<>'PRESTIGE_GAINED')");try{assertThrows(RuntimeException.class,()->f.games.submitAction(f.game,request,"first"));assertEquals(before,f.fingerprint());}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+key);}assertEquals(2,f.games.submitAction(f.game,request,"first").getResourceExchange().groups());assertEquals(6,value("coins"));}
    @Test void 不同请求同版本并发只有一次执行()throws Exception{at("E2");funds(12,2,10);var a=f.request("RESOURCE_EXCHANGE",exchange("COINS_TO_PRESTIGE",2));var b=f.request("RESOURCE_EXCHANGE",exchange("COINS_TO_PRESTIGE",2));var pool=Executors.newFixedThreadPool(2);try{var gate=new CountDownLatch(1);var results=new ArrayList<Future<String>>();for(var request:List.of(a,b))results.add(pool.submit(()->{gate.await();try{f.games.submitAction(f.game,request,"first");return "SUCCESS";}catch(BusinessException denied){return denied.getErrorCode().name();}}));gate.countDown();var values=new ArrayList<String>();for(var result:results)values.add(result.get(20,TimeUnit.SECONDS));assertEquals(1,Collections.frequency(values,"SUCCESS"));assertEquals(1,Collections.frequency(values,"GAME_STATE_VERSION_EXPIRED"));}finally{pool.shutdownNow();}assertEquals(6,value("coins"));assertEquals(6,value("current_social_points"));}
}
