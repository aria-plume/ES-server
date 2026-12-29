package com.ariaplume.es.game.engine.partner;

import com.ariaplume.es.game.engine.skill.*;
import java.util.Set;

// 登记仅提供执行机制；实际来源仍必须通过本局副本、生效身份和羁绊校验。
public interface PartnerPassiveEffect {
    enum Category { NUMERIC, ELIGIBILITY, EVENT }
    String effectId();
    Category category();
    Set<SkillContext.Timing> timings();
    int priority();
    SkillResult apply(SkillContext context,SkillEligibility.Source source);
}
