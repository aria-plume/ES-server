package com.ariaplume.es.rule.prestige;

public interface EquivalentPrestigeService {

    EquivalentPrestigeBreakdown calculate(Long gameId, Long playerId);

    boolean isLowestInGame(Long gameId, Long playerId);

    boolean hasAnyGreaterThan(Long gameId, int threshold);

    boolean isSameCellWithHighestInGame(Long gameId, Long playerId);
}
