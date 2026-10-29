package com.ariaplume.es.boss.effect.impl;

import com.ariaplume.es.boss.effect.BossEffectContext;
import com.ariaplume.es.boss.effect.BossEffectHandler;
import com.ariaplume.es.boss.effect.BossEffectTrigger;
import org.springframework.stereotype.Component;

@Component
public class DiscordChaosKingEffectHandler implements BossEffectHandler {

    private static final String EFFECT_ID = "DISCORD_CHAOS_KING_RANDOM_START";

    @Override
    public String effectId() {
        return EFFECT_ID;
    }

    @Override
    public boolean supports(BossEffectTrigger trigger) {
        return BossEffectTrigger.ON_RELEASE_SUPPRESSION.equals(trigger);
    }

    @Override
    public void execute(BossEffectContext context) {
        context.addLog("无序的混沌之王已登记，将在无序释放者的回合开始时触发");
    }
}
