package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.check.EngineSocialCosts;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.rule.check.dto.ServerDiceRequest;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.util.*;
import java.util.concurrent.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 本类只创建隔离数据源；服务级布置不冒充正常HTTP游玩。
@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class Core9CardErrataIntegrationTest {
    @TestConfiguration static class Database {@Bean @Primary DataSource errataSource() throws Exception{return EngineTestDatabase.create();}}
    @DynamicPropertySource static void formalMap(DynamicPropertyRegistry p){p.add("es.engine.map-id",()->"1");}
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineStore store;
    @Autowired EngineQueries queries;
    @Autowired EngineAttributes attributes;
    @MockitoBean CurrentUserProvider users;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    @BeforeEach void start(){beans.autowireBean(f);f.users=users;f.start();}
    long cell(String code){return n(store.one("SELECT id FROM map_cell WHERE map_id=1 AND cell_code=?",code),"id");}
    void at(String code){store.changed("UPDATE game_player SET current_cell_id=? WHERE id=?",cell(code),f.first);}
    Map<String,Object> preview(long quest,String attribute){return f.checks.preview(f.game,"QUEST_FULL_SOCIAL_CHECK",quest,f.instance(quest),null,attribute,"first");}
    boolean available(){return queries.actions(f.game,f.first).stream().filter(a->"QUEST_FULL_SOCIAL_CHECK".equals(a.getActionType())).findFirst().orElseThrow().getAvailable();}
    void olderQuest(String code){f.accept(f.id(code));f.partner("LYRA");f.cycle();}

    @ParameterizedTest @ValueSource(strings={"A2","A4","A6","A7","A13","A16","A18"})
    void 暖炉夜七处建筑标签查询及真实提交一致(String code){
        long q=f.id("OFFICIAL_QUEST_017");f.accept(q);long item=f.give(1013,f.first);at(code);
        assertTrue(tag(store.config(f.game,ResourceKind.CELL,cell(code)),"PONYVILLE_BUILDING"));
        assertTrue(f.view(q).getConditions().get(0).satisfied());
        f.act("SUBMIT_QUEST_ITEM",Map.of("questId",q,"playerItemId",item));assertEquals("READY_TO_SUBMIT",f.view(q).getStatus());
        assertEquals("DISCARD",s(store.one("SELECT location FROM player_item WHERE id=?",item),"location"));
        assertEquals(0,f.count("QUEST_COMPLETED"));assertEquals(1,f.claim(q).getQuestSettlement().prestigeGranted());
        assertEquals(7,store.rows("SELECT * FROM map_cell WHERE map_id=1").stream().filter(c->tag(c,"PONYVILLE_BUILDING")).count());
    }
    @ParameterizedTest @ValueSource(strings={"A9","A10","A1"})
    void 暖炉夜集市市政厅普通格拒绝且不丢物(String code){
        long q=f.id("OFFICIAL_QUEST_017");f.accept(q);long item=f.give(1013,f.first);at(code);
        assertFalse(f.view(q).getConditions().get(0).satisfied());String before=f.fingerprint();
        assertEquals(ErrorCode.ACTION_NOT_AVAILABLE,assertThrows(BusinessException.class,()->f.act("SUBMIT_QUEST_ITEM",Map.of("questId",q,"playerItemId",item))).getErrorCode());assertEquals(before,f.fingerprint());
    }
    @Test void 共度难关文案与树的位置和达标规则一致(){
        long q=f.id("OFFICIAL_QUEST_018");f.scoped("ISOLATED_OFFER",()->EngineTestDatabase.offerFixture(store,f.decks,f.game,q));
        var offer=queries.offers(f.game,f.first).getOffers().stream().filter(o->o.getQuestId()==q).findFirst().orElseThrow();
        assertEquals("共度难关",offer.getQuestName());assertEquals("韵律之树（B22）",offer.getLocationText());assertTrue(offer.getDescription().contains("谐律之树"));
        f.act("ACCEPT_QUEST",Map.of("questId",q));f.partner("PRINCESS_LUNA");at("B16");
        var personal=queries.playerQuests(f.game,f.first).getQuests().get(0);assertEquals("共度难关",personal.getQuestName());assertEquals("韵律之树（B22）",personal.getLocationText());
        assertFalse(f.view(q).getConditions().get(0).satisfied());assertEquals(0,f.view(q).getProgress());
        f.scoped("ISOLATED_MOVEMENT",()->f.facts.position(f.game,f.first,cell("B22"),"TEST_FORCED_MOVE",Map.of()));
        assertEquals("READY_TO_SUBMIT",f.view(q).getStatus());assertEquals("共度难关",f.view(q).getQuestName());assertTrue(f.view(q).getConditions().get(0).satisfied());
        assertEquals("韵律之树",s(store.config(f.game,ResourceKind.CELL,cell("B22")),"cell_name"));
    }
    @Test void 马蹄铁只改名称且装备仍加两力量(){
        long item=f.give(1018,f.first);var config=store.admitted(f.game,ResourceKind.ITEM,1018);
        assertEquals("马蹄铁",s(config,"item_name"));assertEquals(2,n(config,"buy_price"));assertEquals(1,n(config,"sell_price"));assertEquals(2,n(config,"deck_copy_count"));
        int before=attributes.calculate(f.game,f.first).highest().get("strength");f.act("EQUIP_ITEM",Map.of("playerItemId",item));
        assertEquals(before+2,attributes.calculate(f.game,f.first).highest().get("strength"));
        assertEquals("马蹄铁",queries.inventory(f.game,f.first).getItems().get(0).getItemName());
    }
    @ParameterizedTest @ValueSource(strings={"021","022"})
    void 未支出喝药三点对四面板仍允许且准备确认重放只扣三点(String number)throws Exception{
        olderQuest("OFFICIAL_QUEST_"+number);long q=f.id("OFFICIAL_QUEST_"+number);at(number.equals("021")?"A7":"A2");
        assertEquals(3,n(store.player(f.game,f.first),"current_social_points"));long potion=f.give(1017,f.first);
        f.act("USE_ITEM",Map.of("playerItemId",potion));assertEquals(4,attributes.calculate(f.game,f.first).highest().get("social"));assertEquals(3,n(store.player(f.game,f.first),"current_social_points"));
        String type=number.equals("021")?"MIND":"MAGIC";var p=preview(q,type);var selectedPreview=new LinkedHashMap<>(p);assertEquals(true,p.get("canStart"));assertEquals(3,n(p,"socialCost"));assertTrue(available());
        if(number.equals("022")){p=preview(q,null);assertEquals("ATTRIBUTE_REQUIRED",p.get("unavailableReasonCode"));assertEquals(3,n(p,"socialCost"));}
        var request=f.request("QUEST_FULL_SOCIAL_CHECK",Map.of("questId",q,"playerQuestId",f.instance(q),"attributeType",type,"diceProtocol","SERVER_DICE_V1"));
        var pool=Executors.newFixedThreadPool(2);com.ariaplume.es.game.vo.GameActionResponse prepared;
        try{var a=pool.submit(()->f.games.submitAction(f.game,request,"first"));var b=pool.submit(()->f.games.submitAction(f.game,request,"first"));prepared=a.get(20,TimeUnit.SECONDS);assertEquals(json(prepared),json(b.get(20,TimeUnit.SECONDS)));}finally{pool.shutdownNow();}
        var check=prepared.getPendingCheck();assertEquals(3,check.getSocialCost());assertEquals(0,n(store.player(f.game,f.first),"current_social_points"));
        String kind;try(var connection=store.jdbc().getDataSource().getConnection()){kind=connection.getMetaData().getURL().startsWith("jdbc:mysql:")?"mysql":"h2";}
        Path dir=Path.of("target/core9-card-errata-service");Files.createDirectories(dir);Files.writeString(dir.resolve("quest"+number+"-"+kind+".json"),json(Map.of("verification","ISOLATED_SERVICE_PROJECTION","preview",selectedPreview,"preparedAction",prepared,"socialBefore",3,"effectiveSocial",4)),StandardCharsets.UTF_8);
        var confirm=new ServerDiceRequest(UUID.randomUUID().toString(),check.getStateVersion(),0);var result=f.checks.confirm(f.game,check.getCheckId(),confirm,"first");
        assertEquals(json(result),json(f.checks.confirm(f.game,check.getCheckId(),confirm,"first")));assertEquals(json(prepared),json(f.games.submitAction(f.game,request,"first")));
        assertEquals(0,n(store.player(f.game,f.first),"current_social_points"));assertEquals(1,f.count("CHECK_RESOLVED"));assertEquals(0,f.count("QUEST_COMPLETED"));
    }
    @ParameterizedTest @ValueSource(strings={"021","022"})
    void 本回合接取及花过再补满均拒绝(String number){
        long q=f.id("OFFICIAL_QUEST_"+number);f.accept(q);at(number.equals("021")?"A7":"A2");reject(q,number);
        f.cycle();assertTrue(available());
        f.scoped("TEST_SPEND_AND_REFILL",()->{f.facts.resource(f.game,f.first,"SOCIAL",-1,"SHOP_BUY_COST",Map.of());f.facts.resource(f.game,f.first,"SOCIAL",1,"TEST_REFILL",Map.of());});
        assertEquals(attributes.calculate(f.game,f.first).highest().get("social").longValue(),n(store.player(f.game,f.first),"current_social_points"));reject(q,number);
    }
    void reject(long q,String number){
        String type=number.equals("021")?"MIND":"MAGIC",before=f.fingerprint();var p=preview(q,type);assertEquals(false,p.get("canStart"));assertEquals("RESOURCE_NOT_ENOUGH",p.get("unavailableReasonCode"));assertFalse(available());
        assertEquals(ErrorCode.RESOURCE_NOT_ENOUGH,assertThrows(BusinessException.class,()->f.act("QUEST_FULL_SOCIAL_CHECK",Map.of("questId",q,"attributeType",type,"diceProtocol","SERVER_DICE_V1"))).getErrorCode());assertEquals(before,f.fingerprint());
    }
    @Test void 刷新负差零费用他人上回合及额外回合不污染(){
        olderQuest("OFFICIAL_QUEST_022");long q=f.id("OFFICIAL_QUEST_022");at("A2");
        f.scoped("ISOLATED_REFRESH",()->{f.facts.resource(f.game,f.first,"SOCIAL",-1,"TURN_REFRESH",Map.of());f.facts.resource(f.game,f.first,"SOCIAL",0,"ZERO_COST",Map.of());f.facts.resource(f.game,f.second,"SOCIAL",-1,"OTHER_PLAYER",Map.of());});
        assertEquals(2,EngineSocialCosts.fullCheckCost(store,f.game,f.first));assertEquals(true,preview(q,"MAGIC").get("canStart"));
        f.scoped("TEST_SPENT",()->f.facts.resource(f.game,f.first,"SOCIAL",-1,"TEST_COST",Map.of()));reject(q,"022");
        store.changed("UPDATE game_player SET initial_character_id=109 WHERE id=?",f.first);long turn=n(store.clock(f.game,f.first),"personal_turn_no");
        f.act("USE_CHARACTER_SKILL",Map.of());f.act("END_TURN",Map.of());assertEquals(f.first,n(store.state(f.game),"current_player_id"));assertEquals(turn+1,n(store.clock(f.game,f.first),"personal_turn_no"));assertTrue(available());assertEquals(true,preview(q,"MAGIC").get("canStart"));
    }
    @Test void 失败回滚不留下支出固定效果或准备记录(){
        olderQuest("OFFICIAL_QUEST_021");long q=f.id("OFFICIAL_QUEST_021");at("A7");assertThrows(BusinessException.class,()->f.act("USE_CHARACTER_SKILL",Map.of()));String before=f.fingerprint(),effects=json(store.rows("SELECT * FROM game_runtime_effect WHERE game_id=?",f.game));
        String constraint="errata_cost_"+f.game;store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+f.game+" OR event_type<>'SOCIAL_SPENT' OR action_type<>'QUEST_FULL_SOCIAL_CHECK')");
        var request=f.request("QUEST_FULL_SOCIAL_CHECK",Map.of("questId",q,"attributeType","MIND","diceProtocol","SERVER_DICE_V1"));
        try{assertThrows(RuntimeException.class,()->f.games.submitAction(f.game,request,"first"));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}
        assertEquals(before,f.fingerprint());assertEquals(effects,json(store.rows("SELECT * FROM game_runtime_effect WHERE game_id=?",f.game)));assertTrue(available());var prepared=f.games.submitAction(f.game,request,"first").getPendingCheck();assertNotNull(prepared.getCurrentRoll());f.act("USE_CHARACTER_SKILL",Map.of());assertEquals(6,n(f.checks.get(f.game,"first").getCurrentRoll(),"effectiveDice"));
    }
    @Test void 药剂不补移动与社交点而下回合正常刷新(){
        store.changed("UPDATE game_player SET initial_character_id=109,current_speed_points=3,current_social_points=2 WHERE id=?",f.first);at("A10");
        f.act("MOVE_ONE_STEP",Map.of("targetCellId",cell("A11")));assertEquals(2,n(store.player(f.game,f.first),"current_speed_points"));
        long potion=f.give(1017,f.first);f.act("USE_ITEM",Map.of("playerItemId",potion));assertEquals(4,attributes.calculate(f.game,f.first).highest().get("speed"));assertEquals(2,n(store.player(f.game,f.first),"current_speed_points"));assertEquals(2,n(store.player(f.game,f.first),"current_social_points"));
        f.cycle();assertEquals(4,n(store.player(f.game,f.first),"current_speed_points"));assertEquals(3,n(store.player(f.game,f.first),"current_social_points"));
    }
}
