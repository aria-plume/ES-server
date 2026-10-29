package com.ariaplume.es.boss.mainquest.impl;

import com.ariaplume.es.boss.constant.SombraEffectIds;
import com.ariaplume.es.boss.mainquest.BossMainQuestContext;
import com.ariaplume.es.boss.mainquest.BossMainQuestHandler;
import com.ariaplume.es.boss.mainquest.BossMainQuestRule;
import com.ariaplume.es.boss.service.SombraService;
import org.springframework.stereotype.Component;

@Component
public class SombraCrystalHeartMainQuestHandler implements BossMainQuestHandler {

    private static final String MAIN_QUEST_TYPE = "SOMBRA_CRYSTAL_HEART";

    private final SombraService sombraService;

    public SombraCrystalHeartMainQuestHandler(SombraService sombraService) {
        this.sombraService = sombraService;
    }

    @Override
    public String mainQuestType() {
        return MAIN_QUEST_TYPE;
    }

    @Override
    public BossMainQuestRule resolveRule(BossMainQuestContext context, BossMainQuestRule defaultRule) {
        if (context.getGameBoss() != null) {
            sombraService.validateCrystalHeartChallenge(
                    context.getGameSession(),
                    context.getGamePlayer(),
                    context.getGameBoss()
            );
        }
        context.addLog("黑晶王主线生效：需要持有水晶爱心，并在黑晶王两格范围内使用");
        return new BossMainQuestRule(
                0,
                1,
                false,
                0,
                0,
                null,
                null,
                SombraEffectIds.CRYSTAL_HEART,
                true,
                false,
                false
        );
    }
}
