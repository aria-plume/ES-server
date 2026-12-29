package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.review.boss.BossReviewService;
import com.ariaplume.es.game.engine.review.team.TeamDecisions;
import com.ariaplume.es.partner.vo.PlayerPartnerListResponse;
import com.ariaplume.es.rule.check.dto.ServerDiceRequest;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 未审核：只验证复制/借技资格与原执行链同源，实卡和俘获是隔离前置。
@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class DynamicPartnerSkillViewTest {
    @TestConfiguration static class Database {
        @Bean @Primary DataSource dynamicH2()throws Exception{
            if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null)throw new IllegalStateException("只允许隔离H2");
            var ds=EngineTestDatabase.create();try(var c=ds.getConnection()){if(!c.getMetaData().getURL().startsWith("jdbc:h2:mem:"))throw new IllegalStateException("拒绝外部库");}return ds;
        }
    }
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineStore store;
    @Autowired EngineQueries queries;
    @Autowired BossReviewService boss;
    @MockitoBean CurrentUserProvider users;
    final Core9HongFangIntegrationTest h=new Core9HongFangIntegrationTest();
    final EngineQuests038042IntegrationTest f=h.f;
    final PartnerDecouplingTest roster=new PartnerDecouplingTest();
    static final String DJ="DJ_BUILDING_CHARM_CHECK_GAIN_COINS";
    @BeforeEach void start(){beans.autowireBean(h);h.users=users;h.start();h.randomPoint.set(6);beans.autowireBean(roster);roster.f=f;}
    PlayerPartnerListResponse view(){return queries.partners(f.game,f.first);}
    Map<String,Object> skill(long instance,String effect){return view().getPartners().stream().filter(p->p.getPlayerPartnerId()==instance).findFirst().orElseThrow().getSkills().stream().filter(s->effect.equals(s(s,"skillEffectId"))).findFirst().orElseThrow();}
    void captured(String name,Object dto)throws Exception{var path=Path.of("target/dynamic-partner-skill-samples",name+".json");Files.createDirectories(path.getParent());Files.writeString(path,json(dto),StandardCharsets.UTF_8);}
    void useAndConfirm(long source,String effect){
        var request=f.request("USE_PARTNER_SKILL",Map.of("playerPartnerId",source,"skillEffectId",effect,"parameters",Map.of()));
        var response=f.games.submitAction(f.game,request,"first");assertEquals(json(response),json(f.games.submitAction(f.game,request,"first")));
        var check=response.getPendingCheck();assertNotNull(check);var result=f.checks.confirm(f.game,check.getCheckId(),new ServerDiceRequest(UUID.randomUUID().toString(),check.getStateVersion(),check.getAuthorizationRound()),"first");
        assertEquals(source,n(result.getPartnerResult(),"playerPartnerId"));
    }
    @Test void copiedDjAppearsUnderActualLearnerAndUsesSameParameters()throws Exception{
        long bloom=roster.add("APPLE_BLOOM","PENDING_ACTIVE",f.first),dj=roster.add("DJ_PON3","ACTIVE",f.second);
        assertEquals("PARTNER_PENDING_ACTIVE",s(skill(bloom,TeamDecisions.COPY),"unavailableReasonCode"));
        store.changed("UPDATE player_partner SET status='ACTIVE' WHERE id=?",bloom);
        store.changed("UPDATE game_partner_activation SET effective_personal_turn=? WHERE player_partner_id=?",n(store.clock(f.game,f.first),"personal_turn_no"),bloom);
        var options=((Collection<?>)object(skill(bloom,TeamDecisions.COPY).get("parameters")).get("choices")).stream().map(EngineStore::object).toList();
        var chosen=options.stream().filter(o->n(o,"sourcePlayerPartnerId")==dj && DJ.equals(s(o,"borrowedEffectId"))).findFirst().orElseThrow();
        var copy=f.request("USE_PARTNER_SKILL",Map.of("playerPartnerId",bloom,"skillEffectId",TeamDecisions.COPY,"parameters",chosen));
        var receipt=f.games.submitAction(f.game,copy,"first");assertEquals(json(receipt),json(f.games.submitAction(f.game,copy,"first")));
        f.at("SHOP");String before=json(view());var copied=skill(bloom,DJ);assertEquals(before,json(view()));
        assertEquals(true,copied.get("canExecute"));assertEquals(bloom,n(copied,"playerPartnerId"));assertEquals(Map.of("SOCIAL",2),copied.get("cost"));assertNotNull(copied.get("parameters"));
        var provenance=object(copied.get("skillSource"));assertEquals("COPIED",s(provenance,"mode"));assertEquals(f.first,n(provenance,"actorPlayerId"));assertEquals(f.second,n(provenance,"sourcePlayerId"));assertEquals(dj,n(provenance,"sourcePlayerPartnerId"));
        assertEquals(1,view().getPartners().stream().filter(p->p.getPlayerPartnerId()==bloom).findFirst().orElseThrow().getSkills().stream().filter(s->DJ.equals(s(s,"skillEffectId"))).count());assertTrue(view().getBorrowedSkills().isEmpty());
        captured("copied-dj-partners-service-dto",view());useAndConfirm(bloom,DJ);
        store.changed("UPDATE game_player SET current_social_points=0 WHERE id=?",f.first);assertEquals(false,skill(bloom,DJ).get("canExecute"));assertEquals("RESOURCE_NOT_ENOUGH",s(skill(bloom,DJ),"unavailableReasonCode"));
        assertThrows(BusinessException.class,()->f.act("USE_PARTNER_SKILL",Map.of("playerPartnerId",bloom,"skillEffectId",DJ,"parameters",Map.of())));
    }
    @Test void bossLoanHasActorQualificationWithoutFakeOwnershipAndExpires()throws Exception{
        long lyra=roster.add("LYRA","ACTIVE",f.second),dj=roster.add("DJ_PON3","ACTIVE",f.second);
        var state=object(store.one("SELECT payload_json FROM game_runtime_effect WHERE game_id=? AND source_code='REVIEW_BOSS' AND source_key='STATE'",f.game).get("payload_json"));
        state.put("active",Map.of("code","STARLIGHT_GLIMMER_BOSS","owner",f.first,"captives",List.of(f.second),"freed",List.of()));
        store.changed("UPDATE game_runtime_effect SET payload_json=? WHERE game_id=? AND source_code='REVIEW_BOSS' AND source_key='STATE'",json(state),f.game);
        f.act("BOSS_BORROW",Map.of("playerPartnerIds",List.of(lyra,dj)));f.at("SHOP");
        var borrowed=view().getBorrowedSkills().stream().filter(s->DJ.equals(s(s,"skillEffectId"))).findFirst().orElseThrow();assertEquals(true,borrowed.get("canExecute"));assertEquals(dj,n(borrowed,"playerPartnerId"));assertTrue(view().getPartners().isEmpty());
        assertEquals("BORROWED",s(object(borrowed.get("skillSource")),"mode"));assertEquals(f.first,n(object(borrowed.get("skillSource")),"actorPlayerId"));assertEquals(f.second,n(object(borrowed.get("skillSource")),"sourcePlayerId"));
        assertTrue(queries.partners(f.game,f.second).getBorrowedSkills().isEmpty());
        var ownerDj=queries.partners(f.game,f.second).getPartners().stream().filter(p->p.getPlayerPartnerId()==dj).findFirst().orElseThrow().getSkills().stream().filter(s->DJ.equals(s(s,"skillEffectId"))).findFirst().orElseThrow();assertEquals(false,ownerDj.get("canExecute"));
        captured("borrowed-dj-partners-service-dto",view());long ownerSocial=n(store.player(f.game,f.second),"current_social_points");useAndConfirm(dj,DJ);assertEquals(ownerSocial,n(store.player(f.game,f.second),"current_social_points"));
        f.scoped("ISOLATED_BORROW_END",()->boss.end(f.game,f.first));assertTrue(view().getBorrowedSkills().isEmpty());
        assertThrows(BusinessException.class,()->f.act("USE_PARTNER_SKILL",Map.of("playerPartnerId",dj,"skillEffectId",DJ,"parameters",Map.of())));
        assertEquals(f.second,n(store.one("SELECT player_id FROM player_partner WHERE id=?",dj),"player_id"));
    }
}
