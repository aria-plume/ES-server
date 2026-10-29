package com.ariaplume.es.boss.effect.impl;

import com.ariaplume.es.boss.constant.TirekEffectIds;
import com.ariaplume.es.boss.effect.BossEffectContext;
import com.ariaplume.es.boss.effect.BossEffectHandler;
import com.ariaplume.es.boss.effect.BossEffectTrigger;
import org.springframework.stereotype.Component;

@Component
public class TirekPowerDrainEffectHandler implements BossEffectHandler {

    @Override
    public String effectId() {
        return TirekEffectIds.POWER_DRAIN;
    }

    @Override
    public boolean supports(BossEffectTrigger trigger) {
        return BossEffectTrigger.ON_RELEASE_SUPPRESSION.equals(trigger)
                || BossEffectTrigger.ON_DEFEAT.equals(trigger);
    }

    @Override
    public void execute(BossEffectContext context) {
        if (BossEffectTrigger.ON_DEFEAT.equals(context.getTrigger())) {
            context.addLog("提雷克力量汲取已解除：团队属性恢复正常");
            return;
        }
        context.addLog("提雷克力量汲取已生效：释放者按声望获得属性加值，其他玩家非心灵属性降低");
    }
}
