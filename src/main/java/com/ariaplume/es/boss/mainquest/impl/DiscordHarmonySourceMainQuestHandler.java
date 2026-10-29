package com.ariaplume.es.boss.mainquest.impl;

import com.ariaplume.es.boss.mainquest.BossMainQuestContext;
import com.ariaplume.es.boss.mainquest.BossMainQuestHandler;
import com.ariaplume.es.boss.mainquest.BossMainQuestRule;
import org.springframework.stereotype.Component;

@Component
public class DiscordHarmonySourceMainQuestHandler implements BossMainQuestHandler {

    private static final String MAIN_QUEST_TYPE = "DISCORD_HARMONY_SOURCE";
    private static final String HARMONY_SOURCE_EFFECT_ID = "HARMONY_SOURCE_DEFEAT_VILLAIN_GAIN_PRESTIGE_10";

    @Override
    public String mainQuestType() {
        return MAIN_QUEST_TYPE;
    }

    @Override
    public BossMainQuestRule resolveRule(BossMainQuestContext context, BossMainQuestRule defaultRule) {
        context.addLog("无序主线生效：需要打出谐律之源");
        return new BossMainQuestRule(
                0,
                1,
                false,
                0,
                0,
                null,
                null,
                HARMONY_SOURCE_EFFECT_ID,
                true,
                false,
                false
        );
    }
}
