package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.action.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.rule.check.dto.ServerDiceRequest;
import com.ariaplume.es.rule.check.vo.PendingCheckVO;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.time.LocalDateTime;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 单套隔离H2小专项，真实原事务/牌堆/判定；实例和牌序前置不冒充HTTP游玩。
@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class Core9CloudTokenTest {
    @TestConfiguration static class Database {
        @Bean @Primary DataSource isolated()throws Exception {
            if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null && !System.getenv("ES_ENGINE_V2_MYSQL_URL").isBlank())throw new IllegalStateException("本批仅单套隔离H2");
            var ds=EngineTestDatabase.create();try(var c=ds.getConnection()){assertTrue(c.getMetaData().getURL().startsWith("jdbc:h2:mem:"));}return ds;
        }
    }
    @Autowired AutowireCapableBeanFactory beans;@Autowired EngineStore store;
    @Autowired EngineThunderclouds clouds;@Autowired EnginePartnerToken token;@Autowired EngineItemUseEligibility uses;
    @MockitoBean CurrentUserProvider users;
    final Core9HongFangIntegrationTest h=new Core9HongFangIntegrationTest();EngineQuests038042IntegrationTest f;
    static final Path SAMPLES=Path.of("target/cloud-token-samples",UUID.randomUUID().toString());
    @BeforeEach void init(){
        beans.autowireBean(h);h.users=users;h.start();f=h.f;
        // 只在隔离副本增加负重，方便合并多道具验证，不改正式模板和卡量。
        for(var row:store.rows("SELECT id,config_json FROM game_copy_character WHERE game_id=?",f.game)){var c=new LinkedHashMap<>(object(row.get("config_json")));c.put("attr_strength",20);store.changed("UPDATE game_copy_character SET config_json=? WHERE id=?",json(c),n(row,"id"));}
        for(long player:List.of(f.first,f.second))store.changed("UPDATE game_player SET prestige=10,coins=10 WHERE game_id=? AND id=?",f.game,player);
    }
    GameActionResponse act(long player,String action,Map<String,Object> payload){var req=f.request(action,payload);req.setPlayerId(player);return f.games.submitAction(f.game,req,player==f.first?"first":"second");}
    Object confirm(long player){String auth=player==f.first?"first":"second";var c=f.checks.get(f.game,auth);return f.checks.confirm(f.game,c.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),c.getStateVersion(),c.getAuthorizationRound()),auth);}
    long cloud(long center){long item=f.give(1024,f.first);f.act("USE_ITEM",Map.of("playerItemId",item,"targetCellId",center));return item;}
    Map<String,Object> batch(boolean abandon){
        f.at("PARTNER_SUMMON");h.randomPoint.set(6);var c=f.act("DRAW_PARTNER_OFFER",Map.of("diceProtocol","SERVER_DICE_V1")).getPendingCheck();h.confirm(c);
        var head=f.rewards.head(f.game);assertEquals("PARTNER_RECRUIT",s(head,"source_type"));var all=objects(head.get("candidates_json"));
        if(abandon)f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"abandon",true));
        else{var chosen=all.stream().filter(i->!"PRINCESS_LUNA".equals(s(store.admitted(f.game,ResourceKind.PARTNER,n(i,"partnerId")),"partner_code"))).findFirst().orElseThrow();f.act("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",n(chosen,"cardId"),"conditionIndex",1));}
        return head;
    }
    GameActionResponse choose(long player,boolean abandon){var head=f.rewards.head(f.game);return act(player,"RESOLVE_TURN_START_EFFECT",abandon?Map.of("rewardId",n(head,"id"),"abandon",true):Map.of("rewardId",n(head,"id"),"cardId",n(objects(head.get("candidates_json")).get(0),"cardId")));}
    String snapshot(){return h.snap()+json(store.rows("SELECT * FROM game_map_effect_state WHERE game_id=? ORDER BY id",f.game));}
    void sample(String name,Object value)throws Exception{Files.createDirectories(SAMPLES);Files.writeString(SAMPLES.resolve(name+"-"+f.game+".json"),json(Map.of("evidenceType","ISOLATED_H2_SERVICE_NOT_HTTP","data",value)),StandardCharsets.UTF_8,StandardOpenOption.CREATE_NEW);}

    @Test void 三十种六十张与逐实卡资格不被PLAY别名绕过()throws Exception {
        assertEquals(30,EngineAdmission.ITEMS.size());assertEquals(60,n(store.one("SELECT COUNT(*) c FROM game_item_card WHERE game_id=?",f.game),"c"));
        assertEquals(java.util.stream.LongStream.rangeClosed(1001,1031).filter(id->id!=1026).boxed().collect(java.util.stream.Collectors.toSet()),EngineAdmission.ITEMS);assertFalse(EngineAdmission.ITEMS.contains(1032L));assertFalse(EngineAdmission.ITEMS.contains(1033L));
        long normal=f.give(1003,f.second),gear=f.give(1008,f.second),tokenItem=f.give(1029,f.second),cloud=f.give(1024,f.first);
        assertEquals("NOT_YOUR_TURN",uses.reason(f.game,f.second,uses.owned(f.game,f.second,normal)));assertEquals("TOKEN_NO_ELIGIBLE_PARTNER",uses.reason(f.game,f.second,uses.owned(f.game,f.second,tokenItem)));
        String before=snapshot();assertThrows(BusinessException.class,()->act(f.second,"PLAY_ITEM",Map.of("playerItemId",normal)));assertThrows(BusinessException.class,()->act(f.second,"PLAY_ITEM",Map.of("playerItemId",gear)));assertThrows(BusinessException.class,()->act(f.second,"USE_ITEM",Map.of("playerItemId",tokenItem)));assertEquals(before,snapshot());
        assertNull(uses.reason(f.game,f.first,uses.owned(f.game,f.first,cloud)));assertTrue(h.queries.actions(f.game,f.first).stream().filter(a->"USE_ITEM".equals(a.getActionType())).findFirst().orElseThrow().getAvailable());
        assertThrows(BusinessException.class,()->f.act("USE_ITEM",Map.of("playerItemId",cloud,"targetCellId",-1)));assertEquals(before,snapshot());
        f.at("WEATHER_FACTORY");f.act("USE_ITEM",Map.of("playerItemId",cloud,"targetCellId",n(store.player(f.game,f.first),"current_cell_id")));h.randomPoint.set(6);var pending=f.act("WORK",Map.of("attributeType","MAGIC","diceProtocol","SERVER_DICE_V1")).getPendingCheck();
        assertEquals(1,clouds.markers(f.game).size());store.changed("UPDATE pending_game_check SET attribute_value=NULL WHERE game_id=? AND id=?",f.game,pending.getCheckId());f.checks.maintain(pending.getCheckId(),true);assertEquals("CANCELLED",s(store.one("SELECT status FROM pending_game_check WHERE id=?",pending.getCheckId()),"status"));assertEquals(1,clouds.markers(f.game).size());assertEquals(0,f.count("THUNDERCLOUD_REMOVED"));
        sample("item-eligibility",f.games.getPlayerInventory(f.game,f.second,"second"));
    }

    @Test void 云覆盖本人动态进出叠加眼镜与最终一解除所有但冻结难度不变()throws Exception {
        f.at("WEATHER_FACTORY");long cell=n(store.player(f.game,f.first),"current_cell_id");cloud(cell);cloud(cell);
        store.changed("UPDATE game_player SET current_cell_id=? WHERE id=?",cell,f.second);assertEquals(4,clouds.modifier(f.game,f.first,7));assertEquals(4,clouds.modifier(f.game,f.second,7));
        long outside=clouds.targets(f.game).stream().filter(c->!clouds.area(f.game,f.first,cell).contains(c)).findFirst().orElseThrow();store.changed("UPDATE game_player SET current_cell_id=? WHERE id=?",outside,f.second);assertEquals(0,clouds.modifier(f.game,f.second,7));assertEquals(2,clouds.markers(f.game).size());
        long glasses=f.give(1025,f.first);f.act("EQUIP_ITEM",Map.of("playerItemId",glasses));
        store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'FIXTURE','CHARM','PASSIVE',0,?,?,'ACTIVE')",f.game,f.first,json(Map.of("charm",5)),n(store.clock(f.game,f.first),"personal_turn_no"));
        var preview=f.checks.preview(f.game,"WORK",null,null,null,"MAGIC","first");assertEquals(4,n(preview,"cloudDifficultyModifier"));assertEquals(1,n(preview,"difficultyReduction"));int expected=Math.toIntExact(n(preview,"baseDifficulty"))-1+4;assertEquals(expected,n(preview,"difficulty"));
        h.randomPoint.set(1);var c=f.act("WORK",Map.of("attributeType","MAGIC","diceProtocol","SERVER_DICE_V1")).getPendingCheck();assertEquals(expected,c.getDifficulty());String before=snapshot();h.queries.view(f.game,f.first);assertEquals(before,snapshot());var response=h.confirm(c);assertEquals(expected,response.getCheckResult().getDifficulty());assertEquals(0,clouds.markers(f.game).size());assertEquals(2,f.count("THUNDERCLOUD_REMOVED"));sample("cloud-confirmed",response);
    }

    @Test void 森林方向加值不是骰面且红方六仅清除出发范围云(){
        long origin=n(store.one("SELECT id FROM map_cell WHERE map_id=1 AND cell_code='B19'"),"id");cloud(origin);
        long far=clouds.targets(f.game).stream().filter(c->!clouds.area(f.game,f.first,c).contains(origin)).findFirst().orElseThrow();cloud(far);
        store.changed("UPDATE game_player SET initial_character_id=101 WHERE id=?",f.first);h.randomPoint.set(2);var c=h.prepare("FOREST_MOVE");assertNull(c.getDifficulty());f.act("USE_CHARACTER_SKILL",Map.of());assertEquals(4,n(h.current().getCurrentRoll(),"skillBonus"));h.confirm(h.current());assertEquals(2,clouds.markers(f.game).size());
        store.changed("UPDATE game_player SET initial_character_id=105 WHERE id=?",f.first);store.changed("UPDATE game_player_runtime SET skill_used=0 WHERE game_id=? AND player_id=?",f.game,f.first);c=h.prepare("FOREST_MOVE");f.act("USE_CHARACTER_SKILL",Map.of());h.confirm(h.current());assertEquals(1,clouds.markers(f.game).size());assertEquals(far,n(clouds.markers(f.game).get(0),"centerCellId"));
        // 同一夹具覆盖无固定难度的双方确认：被偷方最终1也可解除，不改双方比值。
        for(long player:List.of(f.first,f.second))store.changed("UPDATE game_player SET current_cell_id=? WHERE id=?",far,player);
        store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'FIXTURE','THEFT_MIND','PASSIVE',0,?,?,'ACTIVE')",f.game,f.first,json(Map.of("mind",-6)),n(store.clock(f.game,f.first),"personal_turn_no"));
        f.act("STEAL",Map.of("targetType","PLAYER_COINS","targetPlayerId",f.second,"attributeType","MAGIC"));
        var defender=f.checks.get(f.game,"second");assertNull(defender.getDifficulty());h.randomPoint.set(1);f.checks.draw(f.game,defender.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),defender.getStateVersion(),defender.getAuthorizationRound()),"second");
        var attacker=h.current();h.randomPoint.set(2);f.checks.draw(f.game,attacker.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),attacker.getStateVersion(),attacker.getAuthorizationRound()),"first");confirm(f.second);assertEquals(1,clouds.markers(f.game).size());confirm(f.first);assertTrue(clouds.markers(f.game).isEmpty());
    }

    @Test void 只查最近真实结案批次并排除已选和不在牌堆的实卡(){
        var first=batch(true);var before=token.candidates(f.game);assertEquals(objects(first.get("candidates_json")).size(),before.size());
        var latest=batch(false);var choices=objects(latest.get("candidates_json"));var after=token.candidates(f.game);assertEquals(choices.size()-1,after.size());assertTrue(after.stream().allMatch(c->n(c,"sourceRewardId")==n(latest,"id")));
        assertTrue(after.stream().noneMatch(c->store.optional("SELECT id FROM game_partner_card WHERE game_id=? AND id=? AND card_status='DECK'",f.game,n(c,"cardId"))==null));
    }

    @Test void 信物跨回合独占主动放弃及超时均耗卡但不结束原行动者回合()throws Exception {
        batch(true);long a=f.give(1029,f.second),b=f.give(1029,f.second);long turn=n(store.clock(f.game,f.first),"personal_turn_no"),ended=f.count("TURN_ENDED");
        var request=f.request("PLAY_ITEM",Map.of("playerItemId",a));request.setPlayerId(f.second);var response=f.games.submitAction(f.game,request,"second");assertEquals(json(response),json(f.games.submitAction(f.game,request,"second")));assertEquals("TOKEN_CHOICE",s(f.rewards.head(f.game),"kind"));assertEquals("DISCARD",s(store.one("SELECT location FROM player_item WHERE id=?",a),"location"));
        String before=snapshot();h.queries.view(f.game,f.second);assertEquals(before,snapshot());assertThrows(BusinessException.class,()->f.act("END_TURN",Map.of()));assertThrows(BusinessException.class,()->act(f.second,"USE_ITEM",Map.of("playerItemId",b)));assertEquals(before,snapshot());sample("token-waiting",response);
        choose(f.second,true);assertEquals(f.first,n(store.state(f.game),"current_player_id"));assertEquals(turn,n(store.clock(f.game,f.first),"personal_turn_no"));assertEquals(ended,f.count("TURN_ENDED"));
        act(f.second,"USE_ITEM",Map.of("playerItemId",b));store.changed("UPDATE game_player SET is_connected=0,disconnected_at=? WHERE game_id=? AND id=?",LocalDateTime.now().minusSeconds(20),f.game,f.second);h.maintenance.advance(f.game);assertNotNull(f.rewards.head(f.game));
        var head=f.rewards.head(f.game);var expired=objects(head.get("candidates_json")).stream().map(c->{var d=new LinkedHashMap<>(c);d.put("expiresAt",LocalDateTime.now().minusSeconds(1).toString());return d;}).toList();store.changed("UPDATE game_pending_reward SET candidates_json=? WHERE id=?",json(expired),n(head,"id"));h.maintenance.advance(f.game);assertNull(f.rewards.head(f.game));assertEquals("DISCARD",s(store.one("SELECT location FROM player_item WHERE id=?",b),"location"));assertEquals(f.first,n(store.state(f.game),"current_player_id"));assertEquals(ended,f.count("TURN_ENDED"));h.maintenance.advance(f.game);assertEquals(ended,f.count("TURN_ENDED"));
    }

    @Test void 多信物实卡预留及普通牌堆空时仍追加并整批放弃归还()throws Exception {
        batch(true);for(int i=0;i<2;i++){long item=f.give(1029,f.second);act(f.second,"USE_ITEM",Map.of("playerItemId",item));var response=choose(f.second,false);if(i==1)sample("token-reserved",response);}
        var reserved=token.reservations(f.game,f.second);assertEquals(2,reserved.size());var ids=reserved.stream().map(r->n(object(r.get("payload_json")),"cardId")).collect(java.util.stream.Collectors.toSet());
        assertEquals(2,store.rows("SELECT id FROM game_partner_card WHERE game_id=? AND card_status='RESERVED' AND deck_position IS NULL",f.game).size());
        // 隔离有限牌堆：其余实卡退出普通可抽区，不授予玩家，不制造超员或被动技能。
        // 保留全部实卡及两张真实预留；SPECIAL_AVAILABLE只作本用例的隔离保留区。
        var rest=store.rows("SELECT * FROM game_partner_card WHERE game_id=? AND card_status='DECK' ORDER BY id",f.game);
        f.scoped("ISOLATED_FINITE_PARTNER_DECK",()->{for(var c:rest)f.decks.lifecycle().transition(f.game,DeckKind.PARTNER,n(c,"id"),"DECK","SPECIAL_AVAILABLE",Map.of());});
        f.act("END_TURN",Map.of());assertEquals(f.second,n(store.state(f.game),"current_player_id"));long summon=n(store.configs(f.game,ResourceKind.CELL,true).stream().filter(c->tag(c,"PARTNER_SUMMON")).findFirst().orElseThrow(),"id");store.changed("UPDATE game_player SET current_cell_id=?,current_social_points=10 WHERE id=?",summon,f.second);h.randomPoint.set(6);act(f.second,"DRAW_PARTNER_OFFER",Map.of("diceProtocol","SERVER_DICE_V1"));Object result=confirm(f.second);
        var head=f.rewards.head(f.game);assertEquals(ids,objects(head.get("candidates_json")).stream().map(c->n(c,"cardId")).collect(java.util.stream.Collectors.toSet()));assertTrue(objects(head.get("candidates_json")).stream().allMatch(c->"TOKEN_RESERVED".equals(s(c,"candidateSource"))));assertTrue(token.reservations(f.game,f.second).isEmpty());sample("token-appended-empty-deck",result);
        choose(f.second,true);assertEquals(2,store.rows("SELECT id FROM game_partner_card WHERE game_id=? AND card_status='DECK'",f.game).size());assertEquals(0,store.rows("SELECT id FROM game_partner_card WHERE game_id=? AND card_status='RESERVED'",f.game).size());
    }

    @Test void 信物选中事务故障回滚及并发原请求只预留一次()throws Exception {
        batch(true);long item=f.give(1029,f.second);act(f.second,"USE_ITEM",Map.of("playerItemId",item));var head=f.rewards.head(f.game);var req=f.request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",n(objects(head.get("candidates_json")).get(0),"cardId")));req.setPlayerId(f.second);
        String before=snapshot(),constraint="fail_token_"+f.game;store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+f.game+" OR event_type<>'TOKEN_PARTNER_RESERVED')");try{assertThrows(RuntimeException.class,()->f.games.submitAction(f.game,req,"second"));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}assertEquals(before,snapshot());
        var pool=Executors.newFixedThreadPool(2);try{var a=pool.submit(()->f.games.submitAction(f.game,req,"second"));var b=pool.submit(()->f.games.submitAction(f.game,req,"second"));assertEquals(json(a.get(20,TimeUnit.SECONDS)),json(b.get(20,TimeUnit.SECONDS)));}finally{pool.shutdownNow();}assertEquals(1,token.reservations(f.game,f.second).size());assertEquals(1,f.count("TOKEN_PARTNER_RESERVED"));
    }
}
