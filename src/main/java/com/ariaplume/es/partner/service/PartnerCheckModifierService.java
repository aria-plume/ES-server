package com.ariaplume.es.partner.service;

import com.ariaplume.es.rule.check.dto.GameCheckCommand;

public interface PartnerCheckModifierService {

    int resolveDifficultyModifier(GameCheckCommand command);

    String resolveAndConsumeAttributeOverride(GameCheckCommand command);

    int resolveStealSocialCost(Long gameId, Long playerId, int defaultCost);

    boolean isProtectedFromSteal(Long gameId, Long playerId);
}
