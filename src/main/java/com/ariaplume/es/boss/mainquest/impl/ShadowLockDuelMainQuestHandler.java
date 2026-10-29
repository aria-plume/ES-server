package com.ariaplume.es.boss.mainquest.impl;

import com.ariaplume.es.boss.mainquest.BossMainQuestContext;
import com.ariaplume.es.boss.mainquest.BossMainQuestHandler;
import com.ariaplume.es.boss.mainquest.BossMainQuestRule;
import com.ariaplume.es.boss.spatial.BossSpatialService;
import org.springframework.stereotype.Component;

@Component
public class ShadowLockDuelMainQuestHandler implements BossMainQuestHandler {

    private static final String MAIN_QUEST_TYPE = "SHADOW_LOCK_DUEL";
    private static final int DUEL_DIFFICULTY = 7;
    private static final int REQUIRED_DUEL_WINS = 3;
    private static final int SHADOW_LOCK_DEFAULT_ATTRIBUTE = 4;
    private static final int PRESTIGE_TRANSFER_AMOUNT = 2;

    private final BossSpatialService bossSpatialService;

    public ShadowLockDuelMainQuestHandler(BossSpatialService bossSpatialService) {
        this.bossSpatialService = bossSpatialService;
    }

    @Override
    public String mainQuestType() {
        return MAIN_QUEST_TYPE;
    }

    @Override
    public BossMainQuestRule resolveRule(BossMainQuestContext context, BossMainQuestRule defaultRule) {
        if (context.getGameBoss() != null) {
            bossSpatialService.requireBossSameCell(
                    context.getGameSession(),
                    context.getGamePlayer(),
                    context.getGameBoss()
            );
        }
        context.addLog("冥影主线生效：需要赢得" + REQUIRED_DUEL_WINS + "次对抗判定");
        return new BossMainQuestRule(
                DUEL_DIFFICULTY,
                REQUIRED_DUEL_WINS,
                true,
                SHADOW_LOCK_DEFAULT_ATTRIBUTE,
                PRESTIGE_TRANSFER_AMOUNT
        );
    }
}
