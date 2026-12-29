package com.ariaplume.es.game.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

import java.util.List;

public class PlayerViewResponse {
    private java.util.Map<String, Object> engineState;

    public java.util.Map<String, Object> getEngineState() { return engineState; }
    public void setEngineState(java.util.Map<String, Object> engineState) { this.engineState = engineState; }

    private Long gameId;
    private Long mapConfigId;
    private String gameStatus;
    private String gameStatusText;
    private Integer currentRound;
    private Long currentTurnUserId;
    private Long currentTurnSeq;
    private Long stateVersion;
    private Long winnerUserId;
    private List<PlayerViewPlayerVO> players;

    public PlayerViewResponse() {
    }

    public PlayerViewResponse(Long gameId,
                              Long mapConfigId,
                              String gameStatus,
                              Integer currentRound,
                              Long currentTurnUserId,
                              Long currentTurnSeq,
                              Long stateVersion,
                              Long winnerUserId,
                              List<PlayerViewPlayerVO> players) {
        this.gameId = gameId;
        this.mapConfigId = mapConfigId;
        this.gameStatus = gameStatus;
        this.gameStatusText = ChineseTextMapper.statusText(gameStatus);
        this.currentRound = currentRound;
        this.currentTurnUserId = currentTurnUserId;
        this.currentTurnSeq = currentTurnSeq;
        this.stateVersion = stateVersion;
        this.winnerUserId = winnerUserId;
        this.players = players;
    }

    public Long getGameId() {
        return gameId;
    }

    public Long getMapConfigId() {
        return mapConfigId;
    }

    public String getGameStatus() {
        return gameStatus;
    }

    public String getGameStatusText() {
        return gameStatusText;
    }

    public Integer getCurrentRound() {
        return currentRound;
    }

    public Long getCurrentTurnUserId() {
        return currentTurnUserId;
    }

    public Long getCurrentTurnSeq() {
        return currentTurnSeq;
    }

    public Long getStateVersion() {
        return stateVersion;
    }

    public Long getWinnerUserId() {
        return winnerUserId;
    }

    public List<PlayerViewPlayerVO> getPlayers() {
        return players;
    }
}
