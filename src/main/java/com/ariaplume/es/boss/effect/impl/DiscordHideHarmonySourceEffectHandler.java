package com.ariaplume.es.boss.effect.impl;

import com.ariaplume.es.boss.effect.BossEffectContext;
import com.ariaplume.es.boss.effect.BossEffectHandler;
import com.ariaplume.es.boss.effect.BossEffectTrigger;
import com.ariaplume.es.boss.service.DiscordHarmonySourceService;
import org.springframework.stereotype.Component;

@Component
public class DiscordHideHarmonySourceEffectHandler implements BossEffectHandler {

    private static final String EFFECT_ID = "DISCORD_HIDE_HARMONY_SOURCE";

    private final DiscordHarmonySourceService discordHarmonySourceService;

    public DiscordHideHarmonySourceEffectHandler(DiscordHarmonySourceService discordHarmonySourceService) {
        this.discordHarmonySourceService = discordHarmonySourceService;
    }

    @Override
    public String effectId() {
        return EFFECT_ID;
    }

    @Override
    public boolean supports(BossEffectTrigger trigger) {
        return BossEffectTrigger.ON_RELEASE_BENEFIT.equals(trigger);
    }

    @Override
    public void execute(BossEffectContext context) {
        discordHarmonySourceService.createHideHarmonySourcePendingEffect(
                context.getGameSession(),
                context.getGamePlayer(),
                context.getBoss(),
                context.getLogs()
        );
    }
}
