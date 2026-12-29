package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.publicoperation.PublicOperationProjector;
import com.ariaplume.es.rule.check.vo.CheckRollResponse;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={"spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
@DirtiesContext(classMode=DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class Core9ReviewFixesIntegrationTest {
    @TestConfiguration static class Database {@Bean @Primary DataSource reviewSource() throws Exception{return EngineTestDatabase.create();}}
    @DynamicPropertySource static void formalMap(DynamicPropertyRegistry properties){properties.add("es.engine.map-id",()->"1");}
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineStore store;
    @Autowired EngineQueries queries;
    @Autowired EngineAttributes attributes;
    @Autowired PublicOperationProjector projector;
    @MockitoBean CurrentUserProvider users;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    static final String FAMILY="APPLE_FAMILY_SWEET_APPLE_WORK_COINS_PLUS_1";
    @BeforeEach void start(){beans.autowireBean(f);f.users=users;f.start();assertEquals(1,n(store.one("SELECT map_config_id FROM game_session WHERE id=?",f.game),"map_config_id"));}

    @Test void 大麦同局本人及公开候选和待生效生效后实际打工收入一致() throws Exception {
        long mac=n(store.one("SELECT source_id FROM game_copy_partner WHERE game_id=? AND logical_code='BIG_MAC'",f.game),"source_id");
        var skill=store.configs(f.game,ResourceKind.PARTNER_SKILL,true).stream().filter(s->n(s,"partner_id")==mac && FAMILY.equals(s(s,"effect_id"))).findFirst().orElseThrow();
        assertEquals(Boolean.TRUE,skill.get("runtime_enabled"));assertEquals("BOND",s(skill,"skill_type"));
        for(var closed:store.configs(f.game,ResourceKind.PARTNER_SKILL,false))if("BOND".equals(s(closed,"skill_type")) && !FAMILY.equals(s(closed,"effect_id"))){
            assertEquals(Boolean.FALSE,closed.get("runtime_enabled"));assertTrue(store.configs(f.game,ResourceKind.PARTNER_SKILL,true).stream().noneMatch(s->n(s,"id")==n(closed,"id")));
        }
        f.scoped("ISOLATED_ORDER",()->EngineTestDatabase.orderPartners(store,f.game,"BIG_MAC","PRINCESS_LUNA","SWEETIE_BELLE"));
        f.at("PARTNER_SUMMON");f.finish(f.act("DRAW_PARTNER_OFFER",Map.of()).getPendingCheck(),6);
        var head=f.rewards.head(f.game);var own=queries.rewardView(f.game,f.first);var publicView=projector.reward(f.game,n(head,"id"));
        var candidate=objects(json(own.get("candidates"))).stream().filter(c->n(c,"partnerId")==mac).findFirst().orElseThrow();
        assertEquals(Boolean.TRUE,objects(json(candidate.get("skills"))).stream().filter(s->FAMILY.equals(s(s,"effect_id"))).findFirst().orElseThrow().get("runtime_enabled"));
        var publicMac=objects(json(publicView.get("candidates"))).stream().filter(c->n(c,"partnerId")==mac).findFirst().orElseThrow();
        assertTrue(objects(json(object(publicMac.get("face")).get("skills"))).stream().anyMatch(s->FAMILY.equals(s(s,"effect_id"))));
        for(var card:objects(json(publicView.get("candidates"))))for(var s:objects(json(object(card.get("face")).get("skills"))))assertFalse(Objects.toString(s.get("effect_id"),"").startsWith("BOND_"));
        store.changed("UPDATE game_player SET coins=5,current_social_points=20 WHERE id=?",f.first);
        long owned=f.act("RECRUIT_PARTNER_FROM_OFFER",Map.of("rewardId",n(head,"id"),"cardId",n(candidate,"cardId"),"conditionIndex",2)).getPartnerRecruit().getPlayerPartnerId();
        assertEquals("PENDING_ACTIVE",s(store.one("SELECT status FROM player_partner WHERE id=?",owned),"status"));
        var pending=work("SWEET_APPLE_ACRES","STRENGTH",6);assertEquals(baseReward("SWEET_APPLE_ACRES"),n(pending,"actualCoins"));
        var failed=work("SWEET_APPLE_ACRES","STRENGTH",1);assertEquals(0,n(failed,"actualCoins"));assertFalse(((CheckRollResponse)failed.get("response")).getCheckResult().getSuccess());
        f.cycle();assertEquals("ACTIVE",s(store.one("SELECT status FROM player_partner WHERE id=?",owned),"status"));
        var active=work("SWEET_APPLE_ACRES","STRENGTH",6);assertEquals(baseReward("SWEET_APPLE_ACRES")+1,n(active,"actualCoins"));
        var elsewhere=work("WEATHER_FACTORY","MAGIC",6);assertEquals(baseReward("WEATHER_FACTORY"),n(elsewhere,"actualCoins"));
        String kind;try(var connection=store.jdbc().getDataSource().getConnection()){kind=connection.getMetaData().getURL().startsWith("jdbc:mysql:")?"mysql":"h2";}
        var dir=Path.of("target/core9-review-fixes");Files.createDirectories(dir);
        Files.writeString(dir.resolve("big-mac-"+kind+".json"),json(Map.of("verificationLevel","ISOLATED_SERVICE","gameId",f.game,"ownerCandidates",own,"publicCandidates",publicView,"pendingActiveWork",pending,"activeWork",active,"failedWork",failed,"otherLocationWork",elsewhere)),StandardCharsets.UTF_8);
    }

    @Test void 缺少关闭的大公主配置仍可新建正式局且不补入牌池(){
        long closed=n(store.one("SELECT id FROM partner_config WHERE partner_code='PRINCESS_CELESTIA'"),"id");
        for(String table:List.of("partner_skill","partner_recruit_condition","partner_attribute"))store.jdbc().update("DELETE FROM "+table+" WHERE partner_id=?",closed);
        store.changed("DELETE FROM partner_config WHERE id=?",closed);
        long game=f.initializer.expiredRoom(f.room());assertEquals(EngineAdmission.BATCH,s(store.state(game),"batch_id"));
        assertEquals(6,store.rows("SELECT id FROM game_partner_card WHERE game_id=?",game).size());
        assertTrue(store.rows("SELECT id FROM game_copy_partner WHERE game_id=? AND logical_code='PRINCESS_CELESTIA'",game).isEmpty());
        assertEquals(EngineAdmission.PARTNERS,new HashSet<>(store.rows("SELECT logical_code FROM game_copy_partner WHERE game_id=? AND admitted=1",game).stream().map(p->s(p,"logical_code")).toList()));
    }

    @Test void 缺少任一正式伙伴仍拒绝且没有半局(){
        for(String code:new TreeSet<>(EngineAdmission.PARTNERS)){
            long room=f.room(),before=n(store.one("SELECT COUNT(*) c FROM game_session"),"c");store.changed("UPDATE partner_config SET enabled=0 WHERE partner_code=?",code);
            try{var error=assertThrows(BusinessException.class,()->f.initializer.expiredRoom(room));assertEquals(ErrorCode.GAME_RULE_DEPENDENCY_MISSING,error.getErrorCode());assertTrue(error.getMessage().contains(code));}
            finally{store.changed("UPDATE partner_config SET enabled=1 WHERE partner_code=?",code);}
            assertEquals(before,n(store.one("SELECT COUNT(*) c FROM game_session"),"c"));assertEquals("CHARACTER_SELECTING",s(store.one("SELECT status FROM room WHERE id=?",room),"status"));
        }
    }
    long baseReward(String locationTag){var cell=store.configs(f.game,ResourceKind.CELL,true).stream().filter(c->tag(c,locationTag)).findFirst().orElseThrow();return store.configs(f.game,ResourceKind.WORK,true).stream().filter(w->n(w,"cell_id")==n(cell,"id") || tag(cell,s(w,"required_cell_tag"))).sorted(Comparator.comparingLong(w->n(w,"id"))).mapToLong(w->n(w,"reward_coins")).findFirst().orElseThrow();}
    Map<String,Object> work(String tag,String attribute,int dice){
        f.at(tag);store.changed("UPDATE game_player SET current_social_points=20 WHERE id=?",f.first);long before=n(store.player(f.game,f.first),"coins");
        var response=f.finish(f.act("WORK",Map.of("attributeType",attribute)).getPendingCheck(),dice);long after=n(store.player(f.game,f.first),"coins");
        assertEquals(after-before,response.getWorkResult().getRewardCoins().longValue());return Map.of("coinsBefore",before,"coinsAfter",after,"actualCoins",after-before,"response",response);
    }
}
