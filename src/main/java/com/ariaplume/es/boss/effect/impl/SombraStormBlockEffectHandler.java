package com.ariaplume.es.boss.effect.impl;

import com.ariaplume.es.boss.constant.SombraEffectIds;
import com.ariaplume.es.boss.effect.BossEffectContext;
import com.ariaplume.es.boss.effect.BossEffectHandler;
import com.ariaplume.es.boss.effect.BossEffectTrigger;
import org.springframework.stereotype.Component;

@Component
public class SombraStormBlockEffectHandler implements BossEffectHandler {

    @Override
    public String effectId() {
        return SombraEffectIds.STORM_BLOCK_CELL;
    }

    @Override
    public boolean supports(BossEffectTrigger trigger) {
        return BossEffectTrigger.ON_RELEASE_BENEFIT.equals(trigger)
                || BossEffectTrigger.ON_DEFEAT.equals(trigger);
    }

    @Override
    public void execute(BossEffectContext context) {
        if (BossEffectTrigger.ON_DEFEAT.equals(context.getTrigger())) {
            context.addLog("风暴封锁已解除：黑晶王释放者不再能封锁格子");
            return;
        }
        context.addLog("风暴封锁已登记：黑晶王释放者每回合可花费4金币封锁一个格子");
    }
}
