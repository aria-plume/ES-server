package com.ariaplume.es.boss.mainquest.impl;

import com.ariaplume.es.boss.mainquest.BossMainQuestContext;
import com.ariaplume.es.boss.mainquest.BossMainQuestHandler;
import com.ariaplume.es.boss.mainquest.BossMainQuestRule;
import com.ariaplume.es.boss.service.StarlightBossService;
import org.springframework.stereotype.Component;

@Component
public class StarlightRegainIdentityMainQuestHandler implements BossMainQuestHandler {

    private static final String MAIN_QUEST_TYPE = "STARLIGHT_REGAIN_IDENTITY";
    private static final String PROGRESS_MARKER_TYPE_PLAYER = "PLAYER";
    private static final int DIFFICULTY = 6;
    private static final int SOCIAL_COST = 1;

    private final StarlightBossService starlightBossService;

    public StarlightRegainIdentityMainQuestHandler(StarlightBossService starlightBossService) {
        this.starlightBossService = starlightBossService;
    }

    @Override
    public String mainQuestType() {
        return MAIN_QUEST_TYPE;
    }

    @Override
    public BossMainQuestRule resolveRule(BossMainQuestContext context, BossMainQuestRule defaultRule) {
        if (context.getGameBoss() != null) {
            starlightBossService.validateRegainIdentityChallenge(context.getGameSession(), context.getGamePlayer());
        }
        int requiredPlayers = starlightBossService.resolveRequiredRecoveredPlayers(
                context.getGameSession(),
                context.getGamePlayer() == null ? null : context.getGamePlayer().getId()
        );
        context.addLog("星光主线生效：在平等镇通过判定找回个性，仍需" + requiredPlayers + "名受影响玩家完成");
        return new BossMainQuestRule(
                DIFFICULTY,
                requiredPlayers,
                false,
                0,
                0,
                PROGRESS_MARKER_TYPE_PLAYER,
                null,
                null,
                false,
                false,
                false,
                false,
                false,
                SOCIAL_COST
        );
    }
}
