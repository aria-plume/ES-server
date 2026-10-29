package com.ariaplume.es.boss.effect.impl;

import com.ariaplume.es.boss.constant.NightmareMoonEffectIds;
import com.ariaplume.es.boss.effect.BossEffectContext;
import com.ariaplume.es.boss.effect.BossEffectHandler;
import com.ariaplume.es.boss.effect.BossEffectTrigger;
import org.springframework.stereotype.Component;

@Component
public class NightmareFearEffectHandler implements BossEffectHandler {

    @Override
    public String effectId() {
        return NightmareMoonEffectIds.FEAR_SKIP_TURN_CHECK;
    }

    @Override
    public boolean supports(BossEffectTrigger trigger) {
        return BossEffectTrigger.ON_RELEASE_SUPPRESSION.equals(trigger)
                || BossEffectTrigger.ON_DEFEAT.equals(trigger);
    }

    @Override
    public void execute(BossEffectContext context) {
        if (BossEffectTrigger.ON_DEFEAT.equals(context.getTrigger())) {
            context.addLog("梦魇恐惧已解除：其他玩家回合开始前不再进行恐惧判定");
            return;
        }
        context.addLog("梦魇恐惧已登记：其他玩家回合开始前需要进行恐惧判定");
    }
}
