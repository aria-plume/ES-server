package com.ariaplume.es.character.service;

import com.ariaplume.es.character.service.result.CharacterCheckModifierResult;
import com.ariaplume.es.character.service.result.CharacterSkillUseResult;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;

import java.util.List;
import java.util.Map;
import java.util.Set;

public interface CharacterSkillService {

    boolean hasAvailableSkill(GameSession gameSession, GamePlayer gamePlayer);

    CharacterSkillUseResult prepareSkill(GameSession gameSession,
                                         GamePlayer gamePlayer,
                                         Map<String, Object> payload);

    void initializeStartGameSkill(GameSession gameSession, GamePlayer gamePlayer);

    CharacterCheckModifierResult resolveAndConsumeCheckModifier(GameCheckCommand command);

    boolean hasPendingExtraTurn(GameSession gameSession, GamePlayer currentPlayer);

    void consumePendingExtraTurn(GameSession gameSession, GamePlayer currentPlayer, List<String> logs);

    void applyAfterMoveArrival(GameSession gameSession, GamePlayer gamePlayer, MapCell targetCell, List<String> logs);

    boolean canAcceptQuestAnywhere(GameSession gameSession, GamePlayer gamePlayer);

    void markAcceptQuestAnywhereUsed(GameSession gameSession, GamePlayer gamePlayer);

    boolean canUseFreeRailway(GameSession gameSession, GamePlayer gamePlayer);

    void markFreeRailwayUsed(GameSession gameSession, GamePlayer gamePlayer);

    int resolveWinTargetPrestige(GamePlayer gamePlayer, int defaultTargetPrestige);

    Set<String> implementedEffectIds();
}
