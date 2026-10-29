package com.ariaplume.es.game.turn;

import com.ariaplume.es.game.entity.GamePlayer;

public class AdvanceTurnResult {

    private final GamePlayer nextPlayer;
    private final Long firstStateVersion;
    private final Long finalStateVersion;

    public AdvanceTurnResult(GamePlayer nextPlayer, Long firstStateVersion, Long finalStateVersion) {
        this.nextPlayer = nextPlayer;
        this.firstStateVersion = firstStateVersion;
        this.finalStateVersion = finalStateVersion;
    }

    public GamePlayer getNextPlayer() {
        return nextPlayer;
    }

    public Long getFirstStateVersion() {
        return firstStateVersion;
    }

    public Long getFinalStateVersion() {
        return finalStateVersion;
    }

    public AdvanceTurnResult withFirstStateVersion(Long newFirstStateVersion) {
        return new AdvanceTurnResult(nextPlayer, newFirstStateVersion, finalStateVersion);
    }
}
