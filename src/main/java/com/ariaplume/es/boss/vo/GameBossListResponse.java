package com.ariaplume.es.boss.vo;

import java.util.List;

public class GameBossListResponse {

    private final Long gameId;
    private final List<GameBossVO> bosses;

    public GameBossListResponse(Long gameId, List<GameBossVO> bosses) {
        this.gameId = gameId;
        this.bosses = bosses;
    }

    public Long getGameId() {
        return gameId;
    }

    public List<GameBossVO> getBosses() {
        return bosses;
    }
}
