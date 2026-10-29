package com.ariaplume.es.room.vo;

public class FinishRoomGameResponse {

    private Long roomId;
    private Long gameId;
    private Long operatorUserId;
    private String roomStatus;
    private String gameStatus;
    private String playerFacingMessage;

    public FinishRoomGameResponse() {
    }

    public FinishRoomGameResponse(Long roomId,
                                  Long gameId,
                                  Long operatorUserId,
                                  String roomStatus,
                                  String gameStatus,
                                  String playerFacingMessage) {
        this.roomId = roomId;
        this.gameId = gameId;
        this.operatorUserId = operatorUserId;
        this.roomStatus = roomStatus;
        this.gameStatus = gameStatus;
        this.playerFacingMessage = playerFacingMessage;
    }

    public Long getRoomId() {
        return roomId;
    }

    public Long getGameId() {
        return gameId;
    }

    public Long getOperatorUserId() {
        return operatorUserId;
    }

    public String getRoomStatus() {
        return roomStatus;
    }

    public String getGameStatus() {
        return gameStatus;
    }

    public String getPlayerFacingMessage() {
        return playerFacingMessage;
    }
}
