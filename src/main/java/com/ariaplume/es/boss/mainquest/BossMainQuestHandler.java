package com.ariaplume.es.boss.mainquest;

public interface BossMainQuestHandler {

    String mainQuestType();

    BossMainQuestRule resolveRule(BossMainQuestContext context, BossMainQuestRule defaultRule);
}
