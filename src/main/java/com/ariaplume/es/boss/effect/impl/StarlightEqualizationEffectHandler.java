package com.ariaplume.es.boss.effect.impl;

import com.ariaplume.es.boss.constant.StarlightBossEffectIds;
import com.ariaplume.es.boss.effect.BossEffectContext;
import com.ariaplume.es.boss.effect.BossEffectHandler;
import com.ariaplume.es.boss.effect.BossEffectTrigger;
import com.ariaplume.es.boss.service.StarlightBossService;
import org.springframework.stereotype.Component;

@Component
public class StarlightEqualizationEffectHandler implements BossEffectHandler {

    private final StarlightBossService starlightBossService;

    public StarlightEqualizationEffectHandler(StarlightBossService starlightBossService) {
        this.starlightBossService = starlightBossService;
    }

    @Override
    public String effectId() {
        return StarlightBossEffectIds.EQUALIZATION_DISABLE_PARTNERS;
    }

    @Override
    public boolean supports(BossEffectTrigger trigger) {
        return BossEffectTrigger.ON_RELEASE_SUPPRESSION.equals(trigger)
                || BossEffectTrigger.ON_DEFEAT.equals(trigger);
    }

    @Override
    public void execute(BossEffectContext context) {
        if (BossEffectTrigger.ON_DEFEAT.equals(context.getTrigger())) {
            context.addLog("星光众生平等已解除：正派玩家的伙伴恢复正常");
            return;
        }
        starlightBossService.applyPartnerDisableOnRelease(
                context.getGameSession(),
                context.getGamePlayer(),
                context.getBoss(),
                context.getLogs()
        );
    }
}
