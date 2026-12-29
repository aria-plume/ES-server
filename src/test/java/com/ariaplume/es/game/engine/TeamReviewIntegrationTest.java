package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.partner.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.review.team.TeamReviewService;
import com.ariaplume.es.game.engine.skill.*;
import com.ariaplume.es.rule.check.dto.ServerDiceRequest;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.util.*;

import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.review.team.TeamDecisions.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000",
        "es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class TeamReviewIntegrationTest {
    @TestConfiguration static class Fixture {
        @Bean @Primary DataSource teamH2()throws Exception{
            if(!Objects.toString(System.getenv("ES_ENGINE_V2_MYSQL_URL"),"").isBlank())throw new IllegalStateException("仅隔离H2");
            var source=EngineTestDatabase.create();
            try(var connection=source.getConnection()){assertTrue(connection.getMetaData().getURL().startsWith("jdbc:h2:mem:"));}
            return source;
        }
    }
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineStore store;
    @Autowired SkillDispatcher skills;
    @Autowired BondLifecycleService lifecycle;
    @Autowired BondResolver bonds;
    @Autowired TeamReviewService team;
    @Autowired PartnerIdentity identities;
    @Autowired EngineEquipmentEligibility equipment;
    @Autowired com.ariaplume.es.game.engine.review.boss.BossReviewService boss;
    @MockitoBean CurrentUserProvider users;
    final PartnerDecouplingTest fixture=new PartnerDecouplingTest();
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    long game,player;
    @BeforeEach void setup(){
        beans.autowireBean(f);f.users=users;f.start();
        beans.autowireBean(fixture);fixture.f=f;
        game=f.game;player=f.first;
    }
    private long join(String code){return fixture.add(code,"ACTIVE",player);}
    private long prestige(){return n(store.player(game,player),"prestige");}
    private void use(long source,String effect,Map<String,Object> params){
        var request=f.request("USE_PARTNER_SKILL",Map.of("playerPartnerId",source,"skillEffectId",effect,"parameters",params));
        var response=f.games.submitAction(game,request,"first");
        assertEquals(json(response),json(f.games.submitAction(game,request,"first")));
    }
    private void start(){
        store.changed("UPDATE game_engine_state SET phase='START' WHERE game_id=?",game);
        f.scoped("TEAM_START",()->{lifecycle.start(game,player);lifecycle.start(game,player);});
    }
    @Test void starlightReformFreezesThreeTextsButPaysThreeOnce(){
        join("STARLIGHT_GLIMMER");join("TRIXIE");
        var partner=store.configs(game,ResourceKind.PARTNER,true).stream().filter(c->"STARLIGHT_GLIMMER".equals(s(c,"partner_code"))).findFirst().orElseThrow();
        var skill=store.configs(game,ResourceKind.PARTNER_SKILL,true).stream().filter(c->n(c,"partner_id")==n(partner,"id") && REFORM.equals(s(c,"effect_id"))).findFirst().orElseThrow();
        var original=store.one("SELECT description,bond_skill FROM "+ResourceKind.PARTNER.template+" WHERE id=?",n(partner,"id"));
        var originalSkill=store.one("SELECT skill_text,effect_id FROM "+ResourceKind.PARTNER_SKILL.template+" WHERE id=?",n(skill,"id"));
        for(String field:List.of("description","bond_skill")){assertTrue(s(original,field).contains("立即获得5声望"));assertEquals(s(original,field).replace("立即获得5声望","立即获得3声望"),s(partner,field));}
        assertTrue(s(originalSkill,"skill_text").contains("立即获得5声望"));assertEquals(s(originalSkill,"skill_text").replace("立即获得5声望","立即获得3声望"),s(skill,"skill_text"));assertEquals(REFORM,s(originalSkill,"effect_id"));
        long before=prestige();start();assertEquals(before+3,prestige());start();assertEquals(before+3,prestige());
        assertEquals(original,store.one("SELECT description,bond_skill FROM "+ResourceKind.PARTNER.template+" WHERE id=?",n(partner,"id")));assertEquals(originalSkill,store.one("SELECT skill_text,effect_id FROM "+ResourceKind.PARTNER_SKILL.template+" WHERE id=?",n(skill,"id")));
    }
    @Test void rewriteAndBorrowShareOriginalGatesAndOnceRewards(){
        long star=join("STARLIGHT_GLIMMER"),bloom=join("APPLE_BLOOM");
        join("SCOOTALOO");long trixie=join("TRIXIE");
        assertEquals(4,fixture.team.current(game,player).capacity());
        long lyra=fixture.add("LYRA","ACTIVE",f.second);
        String offer="LYRA_PARTNER_OFFER_CARD_PLUS_1";
        assertThrows(BusinessException.class,()->use(bloom,COPY,Map.of("sourcePlayerPartnerId",lyra,"borrowedEffectId",COPY)));
        use(bloom,COPY,Map.of("sourcePlayerPartnerId",lyra,"borrowedEffectId",offer));
        assertEquals(1,skills.sum(SkillContext.of(game,player,SkillContext.Timing.RECRUIT_COUNT,Map.of()),"count"));
        assertEquals(0,skills.sum(new SkillContext(game,player,SkillContext.Timing.RECRUIT_COUNT,Map.of(),Set.of(bloom)),"count"));
        long before=prestige();
        use(star,REWRITE,Map.of("targetPlayerPartnerId",bloom,"targetSkillEffectId",CMC,"asPartnerCode","SWEETIE_BELLE"));
        assertTrue(bonds.hasBond(game,player,"APPLE_BLOOM","SWEETIE_BELLE"));
        assertFalse(bonds.hasBond(game,player,"APPLE_BLOOM","SWEETIE_BELLE",Set.of(star)));
        assertFalse(bonds.hasBond(game,player,"TRIXIE","SWEETIE_BELLE"));
        assertEquals(before,prestige());
        var rows=Map.<Long,Map<String,Object>>of(trixie,new HashMap<>(Map.of("attr_mind",1)));
        PartnerSnapshot.load(store,identities,game,player,Set.of()).applyTeamAttributes(rows);
        assertEquals("-",rows.get(trixie).get("attr_mind"));
        start();
        assertEquals(before+3+8,prestige());
        assertEquals(2,n(store.one("SELECT COUNT(*) AS total FROM game_phase_execution WHERE game_id=? AND player_id=? "
                +"AND phase='EVENT' AND effect_code LIKE 'SKILL_ONCE:BOND:%'",game,player),"total"));
    }
    @Test void doctorAndAuraRetainSlotsAndTemporarilyLoseHandEffects(){
        long doctor=join("DOCTOR_HOOVES"),flutter=join("FLUTTERSHY");
        join("PRINCESS_CELESTIA");join("PRINCESS_LUNA");
        var state=fixture.team.current(game,player);
        assertEquals(3,state.used());assertEquals(0,state.partners());
        long trailer=f.give(1015,player);
        var item=store.one("SELECT * FROM player_item WHERE id=?",trailer);
        assertEquals("HAND",s(item,"location"));
        assertEquals("DOCTOR",equipment.presentation(game,player,item).get("effectActivationSource"));
        for(long excluded:List.of(doctor,flutter))
            assertTrue(equipment.effective(game,player,Set.of(),Set.of(excluded)).stream().noneMatch(row->n(row,"id")==trailer));
        assertTrue(equipment.active(game,player,trailer));
        assertEquals(2,identities.partnerCount(game,player,Set.of(flutter)));
        var rows=Map.<Long,Map<String,Object>>of(doctor,new HashMap<>(Map.of("attr_social","-")));
        PartnerSnapshot.load(store,identities,game,player,Set.of()).applyTeamAttributes(rows);
        assertEquals(4,rows.get(doctor).get("attr_social"));
        store.changed("UPDATE game_player SET prestige=9 WHERE game_id=? AND id=?",game,f.second);
        start();assertEquals(9,prestige());
        store.changed("UPDATE game_player SET prestige=12 WHERE game_id=? AND id=?",game,f.second);
        start();assertEquals(9,prestige());
    }
    @Test void masterDismissesOnlyRealTwilightAndDoesNotChargeSocial(){
        long sunset=join("SUNSET_SHIMMER"),twilight=join("TWILIGHT_SPARKLE");
        long before=prestige(),social=n(store.player(game,player),"current_social_points");
        assertThrows(BusinessException.class,()->use(sunset,MASTER,Map.of("choice","DISMISS_TWILIGHT","targetPlayerPartnerId",sunset)));
        use(sunset,MASTER,Map.of("choice","DISMISS_TWILIGHT","targetPlayerPartnerId",twilight));
        assertEquals(before+8,prestige());
        assertEquals(social,n(store.player(game,player),"current_social_points"));
        var row=store.one("SELECT p.status,c.card_status FROM player_partner p JOIN game_partner_card c ON c.id=p.partner_card_id WHERE p.game_id=? AND p.id=?",game,twilight);
        assertEquals("DISMISSED",s(row,"status"));assertEquals("DISCARD",s(row,"card_status"));
    }
    @Test void masterJoinsM6AndBorrowedActiveUsesOriginalCheck(){
        long sunset=join("SUNSET_SHIMMER");join("TWILIGHT_SPARKLE");long bloom=join("APPLE_BLOOM");
        for(String code:List.of("PINKIE_PIE","APPLEJACK","RARITY","RAINBOW_DASH"))fixture.add(code,"ACTIVE",f.second);
        assertFalse(team.m6Present(game));
        use(sunset,MASTER,Map.of("choice","JOIN_M6"));
        assertTrue(team.m6Present(game));
        long dj=fixture.add("DJ_PON3","ACTIVE",f.second);
        String effect="DJ_BUILDING_CHARM_CHECK_GAIN_COINS";
        use(bloom,COPY,Map.of("sourcePlayerPartnerId",dj,"borrowedEffectId",effect));
        f.at("SHOP");
        long social=n(store.player(game,player),"current_social_points");
        var check=f.act("USE_PARTNER_SKILL",Map.of("playerPartnerId",bloom,"skillEffectId",effect,"parameters",Map.of())).getPendingCheck();
        assertNotNull(check);assertEquals("PARTNER_SKILL",check.getBusinessType());
        assertEquals(social-2,n(store.player(game,player),"current_social_points"));
    }
    @Test void temporaryLoanKeepsOwnershipAndExpiresAtEnd(){
        long lyra=fixture.add("LYRA","ACTIVE",f.second),dj=fixture.add("DJ_PON3","ACTIVE",f.second);
        // 仅在隔离局构造俘获前置，借用、资格查询、结束释放使用真实模块。
        var state=object(store.one("SELECT payload_json FROM game_runtime_effect WHERE game_id=? AND source_code='REVIEW_BOSS' AND source_key='STATE'",game).get("payload_json"));
        state.put("active",Map.of("code","STARLIGHT_GLIMMER_BOSS","owner",player,"captives",List.of(f.second),"captiveInstances",List.of(lyra,dj),"freed",List.of()));
        store.changed("UPDATE game_runtime_effect SET payload_json=? WHERE game_id=? AND source_code='REVIEW_BOSS' AND source_key='STATE'",json(state),game);
        assertTrue(PartnerSnapshot.load(store,identities,game,f.second,Set.of()).members().stream().noneMatch(m->m.identity().skills() || m.identity().bonds()));
        assertEquals(2,fixture.team.current(game,f.second).used());
        var selection=Map.<String,Object>of("playerPartnerIds",List.of(lyra,dj));
        assertThrows(BusinessException.class,()->f.act("BOSS_BORROW",selection));
        f.cycle();var head=f.rewards.head(game);assertEquals("REVIEW_BOSS_CHOICE",s(head,"source_type"));
        var request=f.request("RESOLVE_TURN_START_EFFECT",Map.of("rewardId",n(head,"id"),"cardId",1,"playerPartnerIds",List.of(lyra,dj)));
        var borrowed=f.games.submitAction(game,request,"first");assertEquals(json(borrowed),json(f.games.submitAction(game,request,"first")));assertNull(f.rewards.head(game));
        assertThrows(BusinessException.class,()->f.act("BOSS_BORROW",selection));
        assertTrue(identities.held(game,player).isEmpty());
        var count=SkillContext.of(game,player,SkillContext.Timing.RECRUIT_COUNT,Map.of());
        assertEquals(1,skills.sum(count,"count"));
        assertEquals(0,skills.sum(new SkillContext(game,player,count.timing(),Map.of(),Set.of(lyra)),"count"));
        assertTrue(skills.partnerActions(game,player).stream().anyMatch(row->n(row,"playerPartnerId")==dj));
        f.at("SHOP");
        var active=Map.<String,Object>of("playerPartnerId",dj,"skillEffectId","DJ_BUILDING_CHARM_CHECK_GAIN_COINS","parameters",Map.of());
        long balance=n(store.player(game,player),"current_social_points");
        long ownerBalance=n(store.player(game,f.second),"current_social_points");
        var pending=f.act("USE_PARTNER_SKILL",active).getPendingCheck();
        assertNotNull(pending);
        var response=f.checks.confirm(game,pending.getCheckId(),
                new ServerDiceRequest(UUID.randomUUID().toString(),pending.getStateVersion(),pending.getAuthorizationRound()),"first");
        assertEquals(dj,n(response.getPartnerResult(),"playerPartnerId"));
        assertEquals(balance-2,n(store.player(game,player),"current_social_points"));
        assertEquals(ownerBalance,n(store.player(game,f.second),"current_social_points"));
        f.scoped("BOSS_END",()->boss.end(game,player));
        assertEquals(0,skills.sum(count,"count"));
        assertTrue(skills.partnerActions(game,player).stream().noneMatch(row->n(row,"playerPartnerId")==dj));
        assertThrows(BusinessException.class,()->f.act("USE_PARTNER_SKILL",active));
        assertEquals(2,identities.held(game,f.second).size());
    }
}
