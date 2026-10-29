package com.ariaplume.es.boss.effect.impl;

import com.ariaplume.es.boss.constant.ChrysalisEffectIds;
import com.ariaplume.es.boss.effect.BossEffectContext;
import com.ariaplume.es.boss.effect.BossEffectHandler;
import com.ariaplume.es.boss.effect.BossEffectTrigger;
import org.springframework.stereotype.Component;

@Component
public class ChrysalisInfiltrationEffectHandler implements BossEffectHandler {

    @Override
    public String effectId() {
        return ChrysalisEffectIds.PARTNER_INFILTRATION;
    }

    @Override
    public boolean supports(BossEffectTrigger trigger) {
        return BossEffectTrigger.ON_RELEASE_SUPPRESSION.equals(trigger)
                || BossEffectTrigger.ON_DEFEAT.equals(trigger);
    }

    @Override
    public void execute(BossEffectContext context) {
        if (BossEffectTrigger.ON_DEFEAT.equals(context.getTrigger())) {
            context.addLog("虫茧幻形渗透已解除：不再拦截伙伴招募");
            return;
        }
        context.addLog("虫茧幻形渗透已生效：虫茧玩家可使用 SET_CHRYSALIS_INFILTRATION 指定渗透伙伴");
    }
}
