package com.ariaplume.es.boss.effect.impl;

import com.ariaplume.es.boss.constant.NightmareMoonEffectIds;
import com.ariaplume.es.boss.effect.BossEffectContext;
import com.ariaplume.es.boss.effect.BossEffectHandler;
import com.ariaplume.es.boss.effect.BossEffectTrigger;
import org.springframework.stereotype.Component;

@Component
public class NightmareEternalNightEffectHandler implements BossEffectHandler {

    @Override
    public String effectId() {
        return NightmareMoonEffectIds.ETERNAL_NIGHT_EXTRA_TURN;
    }

    @Override
    public boolean supports(BossEffectTrigger trigger) {
        return BossEffectTrigger.ON_RELEASE_BENEFIT.equals(trigger)
                || BossEffectTrigger.ON_DEFEAT.equals(trigger);
    }

    @Override
    public void execute(BossEffectContext context) {
        if (BossEffectTrigger.ON_DEFEAT.equals(context.getTrigger())) {
            context.addLog("永夜已解除：梦魇之月释放者不再获得永夜判定");
            return;
        }
        context.addLog("永夜已登记：梦魇之月释放者回合开始前可选择判定获得额外回合");
    }
}
