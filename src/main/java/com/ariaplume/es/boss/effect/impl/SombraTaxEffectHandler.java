package com.ariaplume.es.boss.effect.impl;

import com.ariaplume.es.boss.constant.SombraEffectIds;
import com.ariaplume.es.boss.effect.BossEffectContext;
import com.ariaplume.es.boss.effect.BossEffectHandler;
import com.ariaplume.es.boss.effect.BossEffectTrigger;
import org.springframework.stereotype.Component;

@Component
public class SombraTaxEffectHandler implements BossEffectHandler {

    @Override
    public String effectId() {
        return SombraEffectIds.TAX_SHOP_AND_RAIL;
    }

    @Override
    public boolean supports(BossEffectTrigger trigger) {
        return BossEffectTrigger.ON_RELEASE_SUPPRESSION.equals(trigger)
                || BossEffectTrigger.ON_DEFEAT.equals(trigger);
    }

    @Override
    public void execute(BossEffectContext context) {
        if (BossEffectTrigger.ON_DEFEAT.equals(context.getTrigger())) {
            context.addLog("我的帝国已解除：黑晶王不再从商店购买或铁路花费中获得金币");
            return;
        }
        context.addLog("我的帝国已登记：其他玩家购买道具时，黑晶王释放者每回合最多获得5金币");
    }
}
