package com.ariaplume.es.boss.mainquest.impl;

import com.ariaplume.es.boss.mainquest.BossMainQuestContext;
import com.ariaplume.es.boss.mainquest.BossMainQuestHandler;
import com.ariaplume.es.boss.mainquest.BossMainQuestRule;
import com.ariaplume.es.boss.service.ChrysalisService;
import org.springframework.stereotype.Component;

@Component
public class ChrysalisRoyalWeddingMainQuestHandler implements BossMainQuestHandler {

    private static final String MAIN_QUEST_TYPE = "CHRYSALIS_ROYAL_WEDDING";

    private final ChrysalisService chrysalisService;

    public ChrysalisRoyalWeddingMainQuestHandler(ChrysalisService chrysalisService) {
        this.chrysalisService = chrysalisService;
    }

    @Override
    public String mainQuestType() {
        return MAIN_QUEST_TYPE;
    }

    @Override
    public BossMainQuestRule resolveRule(BossMainQuestContext context, BossMainQuestRule defaultRule) {
        if (context.getGameBoss() != null) {
            chrysalisService.validateRoyalWeddingChallenge(
                    context.getGameSession(),
                    context.getGamePlayer(),
                    context.getGameBoss()
            );
        }
        context.addLog("虫茧主线生效：同一名正派玩家同时拥有银甲与音韵即可击败虫茧");
        return new BossMainQuestRule(
                0,
                1,
                false,
                0,
                0,
                null,
                null,
                null,
                false,
                false,
                false
        );
    }
}
