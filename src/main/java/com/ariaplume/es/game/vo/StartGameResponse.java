package com.ariaplume.es.game.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

import java.util.List;

public class StartGameResponse {

    private Long gameId;
    private Long roomId;
    private String roomStatus;
    private String roomStatusText;
    private String gameStatus;
    private String gameStatusText;
    private Integer currentRound;
    private Long currentTurnUserId;
    private Long currentTurnSeq;
    private Long stateVersion;
    private List<StartGamePlayerVO> players;

    public StartGameResponse() {
    }

    public StartGameResponse(Long gameId,
                             Long roomId,
                             String roomStatus,
                             String gameStatus,
                             Integer currentRound,
                             Long currentTurnUserId,
                             Long currentTurnSeq,
                             Long stateVersion,
                             List<StartGamePlayerVO> players) {
        this.gameId = gameId;
        this.roomId = roomId;
        this.roomStatus = roomStatus;
        this.roomStatusText = ChineseTextMapper.statusText(roomStatus);
        this.gameStatus = gameStatus;
        this.gameStatusText = ChineseTextMapper.statusText(gameStatus);
        this.currentRound = currentRound;
        this.currentTurnUserId = currentTurnUserId;
        this.currentTurnSeq = currentTurnSeq;
        this.stateVersion = stateVersion;
        this.players = players;
    }

    public Long getGameId() {
        return gameId;
    }

    public Long getRoomId() {
        return roomId;
    }

    public String getRoomStatus() {
        return roomStatus;
    }

    public String getRoomStatusText() {
        return roomStatusText;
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

    public List<StartGamePlayerVO> getPlayers() {
        return players;
    }
}
