package com.ariaplume.es.game.engine.review.boss;

import com.ariaplume.es.game.engine.partner.PartnerPassiveEffect;
import com.ariaplume.es.game.engine.skill.*;
import org.springframework.stereotype.Service;
import java.util.*;

// 未审核：和煦扩展登记展示资格；实际招募与难度仍由唯一BossReviewService入口执行。
public final class BossPartnerEffects {
    private BossPartnerEffects(){}
    @Service public static class CozyFree implements PartnerPassiveEffect {
        private final BossReviewService boss;
        public CozyFree(@org.springframework.context.annotation.Lazy BossReviewService boss){this.boss=boss;}
        public String effectId(){return "COZY_FREE_HELL_RECRUIT_VILLAIN";}
        public Category category(){return Category.ELIGIBILITY;}
        public Set<SkillContext.Timing> timings(){return Set.of(SkillContext.Timing.ACTION_ELIGIBILITY);}
        public int priority(){return 0;}
        public SkillResult apply(SkillContext c,SkillEligibility.Source s){return new SkillResult(effectId(),s.instance(),Map.of("freeBossRelease",boss.cozyFreeAvailable(c.game(),c.player())));}
    }
    @Service public static class CozyBond implements PartnerPassiveEffect {
        private final BossReviewService boss;
        public CozyBond(@org.springframework.context.annotation.Lazy BossReviewService boss){this.boss=boss;}
        public String effectId(){return "BOND_COZY_ENDGAME_CHECK_DIFFICULTY_MINUS_1";}
        public Category category(){return Category.ELIGIBILITY;}
        public Set<SkillContext.Timing> timings(){return Set.of(SkillContext.Timing.ACTION_ELIGIBILITY);}
        public int priority(){return 0;}
        public SkillResult apply(SkillContext c,SkillEligibility.Source s){return new SkillResult(effectId(),s.instance(),Map.of("bossBondDifficultyModifier",boss.owns(c.game(),c.player(),"LORD_TIREK") || boss.owns(c.game(),c.player(),"QUEEN_CHRYSALIS")?-1:0));}
    }
}
