package com.ariaplume.es.boss.effect.impl;

import com.ariaplume.es.boss.constant.StarlightBossEffectIds;
import com.ariaplume.es.boss.effect.BossEffectContext;
import com.ariaplume.es.boss.effect.BossEffectHandler;
import com.ariaplume.es.boss.effect.BossEffectTrigger;
import com.ariaplume.es.boss.service.StarlightBossService;
import org.springframework.stereotype.Component;

@Component
public class StarlightBorrowDisabledSkillsEffectHandler implements BossEffectHandler {

    private final StarlightBossService starlightBossService;

    public StarlightBorrowDisabledSkillsEffectHandler(StarlightBossService starlightBossService) {
        this.starlightBossService = starlightBossService;
    }

    @Override
    public String effectId() {
        return StarlightBossEffectIds.BORROW_DISABLED_PARTNER_SKILLS;
    }

    @Override
    public boolean supports(BossEffectTrigger trigger) {
        return BossEffectTrigger.ON_RELEASE_BENEFIT.equals(trigger)
                || BossEffectTrigger.ON_DEFEAT.equals(trigger);
    }

    @Override
    public void execute(BossEffectContext context) {
        if (BossEffectTrigger.ON_DEFEAT.equals(context.getTrigger())) {
            starlightBossService.clearBorrowedPartnerSkills(context.getGameSession(), context.getGamePlayer());
            context.addLog("星光剥夺可爱标志已解除：不再借用失效伙伴技能");
            return;
        }
        context.addLog("星光剥夺可爱标志已登记：释放者可在自己的回合选择至多两个失效伙伴，并借用其技能直到本回合结束");
    }
}
