package com.ariaplume.es.game.engine;
import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.game.engine.pending.PendingRepository;
import com.ariaplume.es.game.engine.reward.*;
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

// 同一套隔离H2覆盖待办拆分代表性路径，不运行历史全量。
@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class PendingFoundationTest {
    @TestConfiguration static class Database {
        @Bean @Primary DataSource isolated()throws Exception{if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null && !System.getenv("ES_ENGINE_V2_MYSQL_URL").isBlank())throw new IllegalStateException("仅单套H2");var ds=EngineTestDatabase.create();try(var c=ds.getConnection()){assertTrue(c.getMetaData().getURL().startsWith("jdbc:h2:mem:"));}return ds;}
        @Bean SkillDispatchV1Test.FixtureSkills fixtureSkills(EngineStore s,com.ariaplume.es.game.engine.skill.BondResolver b){return new SkillDispatchV1Test.FixtureSkills(s,b);}
    }
    @Autowired AutowireCapableBeanFactory beans;@Autowired EngineStore store;@Autowired PendingRepository rows;@Autowired RewardSettlementService settlement;
    @MockitoBean CurrentUserProvider users;
    final Core9CloudTokenTest h=new Core9CloudTokenTest();EngineQuests038042IntegrationTest f;
    @BeforeEach void init(){beans.autowireBean(h);h.users=users;h.init();f=h.f;}
    @Test void 多条卡奖励实际入原FIFO及未开放兑现明确拒绝(){
        assertEquals(com.ariaplume.es.common.enums.ErrorCode.GAME_RESOURCE_NOT_ADMITTED,assertThrows(com.ariaplume.es.common.exception.BusinessException.class,()->beans.getBean(com.ariaplume.es.game.engine.pending.PendingDispatcher.class).handler(Map.of("kind","NOT_ADMITTED","source_type","TEST"))).getErrorCode());
        var a=new CardReward(CardReward.Kind.ITEM,1,2,CardReward.Delivery.CHOICE,null,"QUEST_REWARD",1L,null);var b=new CardReward(CardReward.Kind.ITEM,1,1,CardReward.Delivery.RANDOM,null,"GEM_SALE_REWARD",2L,null);
        var plan=new RewardPlan(Map.of(),List.of(),Map.of(),List.of(a,b),List.of(),List.of(a,b));f.scoped("CARD_PLAN",()->settlement.pay(f.game,f.first,"QUEST_REWARD",plan,Map.of("sourceId",1)));var head=f.rewards.head(f.game);long first=n(head,"id");assertEquals(2,objects(head.get("candidates_json")).size());assertEquals(2,store.rows("SELECT id FROM game_pending_reward WHERE game_id=? AND status='PENDING'",f.game).size());f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",first,"abandon",true));assertNotEquals(first,n(f.rewards.head(f.game),"id"));assertEquals(1,objects(f.rewards.head(f.game).get("candidates_json")).size());
        for(var kind:List.of(CardReward.Kind.PARTNER,CardReward.Kind.QUEST,CardReward.Kind.INVESTIGATION)){var closed=new CardReward(kind,1,2,CardReward.Delivery.CHOICE,null,"QUEST_REWARD",1L,null);String before=h.snapshot();assertThrows(IllegalArgumentException.class,()->f.scoped("CLOSED_REWARD",()->settlement.pay(f.game,f.first,"QUEST_REWARD",new RewardPlan(Map.of("COINS",1),List.of(),Map.of("COINS",1),List.of(closed),List.of(),List.of(closed)),Map.of("sourceId",1))));assertEquals(before,h.snapshot());}
    }
    @Test void 强制待办刷新保留ID失败不推进且终结只能一次(){
        long[] id=new long[1];f.scoped("PENDING_FIXTURE",()->id[0]=f.rewards.enqueue(f.game,f.first,"FORCED_ORGANIZE","BRIAN_END",1L,List.of(Map.of("cardId",1L))));assertThrows(IllegalStateException.class,()->rows.finish(f.game,id[0],"CLAIMED",true,null));
        f.scoped("REFRESH",()->rows.refresh(f.game,id[0],List.of(Map.of("cardId",2L)),true,"LOAD_CAPACITY_EXCEEDED"));assertEquals(id[0],n(f.rewards.head(f.game),"id"));assertEquals(2,n(objects(f.rewards.head(f.game).get("candidates_json")).get(0),"cardId"));String before=h.snapshot();assertThrows(IllegalStateException.class,()->f.scoped("FAIL_AFTER_CLOSE",()->{rows.finish(f.game,id[0],"CLAIMED",true,null);throw new IllegalStateException("隔离故障");}));assertEquals(before,h.snapshot());f.scoped("CLOSE",()->rows.finish(f.game,id[0],"CLAIMED",true,null));assertNull(f.rewards.head(f.game));assertThrows(RuntimeException.class,()->f.scoped("CLOSE_AGAIN",()->rows.finish(f.game,id[0],"CLAIMED",true,null)));
    }
    @Test void 信物超时不结束原行动者回合()throws Exception{h.信物跨回合独占主动放弃及超时均耗卡但不结束原行动者回合();}
    @Test void 保留真实倍率分发达标冻结八金币及重放()throws Exception{var old=new SkillDispatchV1Test();beans.autowireBean(old);old.users=users;old.init();old.真实任务经过非伙伴倍率分发加大麦冻结兑现八金币反序也一致();}
    @Test void 真实强制整理同ID继续共享策略拒绝与失败回滚原单重放(){
        var role=store.one("SELECT id,config_json FROM game_copy_character WHERE game_id=? AND source_id=?",f.game,n(store.player(f.game,f.first),"initial_character_id"));
        var config=new LinkedHashMap<>(object(role.get("config_json")));
        var held=new ArrayList<Long>();for(long item:List.of(1003L,1005L,1013L,1017L))held.add(f.give(item,f.first));
        config.put("attr_strength",2);store.changed("UPDATE game_copy_character SET config_json=? WHERE id=?",json(config),n(role,"id"));
        f.scoped("ORGANIZE_FIXTURE",()->f.rewards.enqueue(f.game,f.first,"FORCED_ORGANIZE","MACHINE_PASSIVE_LOSS",1L,f.inventory.organizeTargets(f.game,f.first)));
        long id=n(f.rewards.head(f.game),"id");assertFalse((boolean)h.h.queries.rewardView(f.game,f.first).get("canAbandon"));
        assertFalse(h.h.queries.actions(f.game,f.first).stream().filter(a->"END_TURN".equals(a.getActionType())).findFirst().orElseThrow().getAvailable());
        String before=h.snapshot();assertThrows(RuntimeException.class,()->f.act("END_TURN",Map.of()));assertEquals(before,h.snapshot());
        f.scoped("TRAILING",()->settlement.itemChoice(f.game,f.first,1,"TEST_FOLLOWING",1L));
        long next=n(store.one("SELECT id FROM game_pending_reward WHERE game_id=? AND id<>? AND status='PENDING'",f.game,id),"id");
        var request=f.request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",id,"cardId",held.get(0)));String constraint="pending_discard_"+f.game;before=h.snapshot();
        store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+f.game+" OR event_type<>'ITEM_DISCARDED')");
        try{assertThrows(RuntimeException.class,()->f.games.submitAction(f.game,request,"first"));assertEquals(before,h.snapshot());}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}
        var response=f.games.submitAction(f.game,request,"first");assertEquals(id,n(f.rewards.head(f.game),"id"));assertEquals(3,f.inventory.itemCount(f.game,f.first));
        assertEquals(json(response),json(f.games.submitAction(f.game,request,"first")));assertEquals(3,f.inventory.itemCount(f.game,f.first));
        f.scoped("SYSTEM_ORGANIZE_ONCE",()->f.rewards.resolveOfflineHead(f.game,f.first));assertEquals(next,n(f.rewards.head(f.game),"id"));assertEquals(2,f.inventory.itemCount(f.game,f.first));assertEquals("PENDING",s(store.one("SELECT status FROM game_pending_reward WHERE id=?",next),"status"));
    }
    @Test void 独立判定交接阻塞其他待办且面具到期写回后仅结束一次(){
        var check=h.h.prepare("STORYBOOK");assertNotNull(check);assertNull(f.rewards.head(f.game));
        f.scoped("FOLLOWING_CHECK",()->settlement.itemChoice(f.game,f.first,1,"TEST_FOLLOWING",1L));var head=f.rewards.head(f.game);long id=n(head,"id");String before=h.snapshot();
        assertFalse((boolean)h.h.queries.rewardView(f.game,f.first).get("canExecute"));assertThrows(RuntimeException.class,()->f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",id,"abandon",true)));assertEquals(before,h.snapshot());
        h.h.confirm(check);assertEquals(id,n(f.rewards.head(f.game),"id"));
        var mask=new Core9TheftItemsTest();beans.autowireBean(mask);mask.users=users;mask.init();mask.面具超时只按持久化三十秒处理离线不提前消费且重复维护不再结束();
    }
}
