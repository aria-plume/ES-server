package com.ariaplume.es.game.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

import java.time.LocalDateTime;

public class ActionLogVO {

    private Long logId;
    private Long gameId;
    private Long stateVersion;
    private Long playerId;
    private String playerName;
    private String actionType;
    private String actionTypeText;
    private String message;
    private String rawMessageText;
    private String rawMessage;
    private LocalDateTime createdAt;

    public ActionLogVO(Long logId,
                       Long gameId,
                       Long stateVersion,
                       Long playerId,
                       String playerName,
                       String actionType,
                       String message,
                       String rawMessage,
                       LocalDateTime createdAt) {
        this.logId = logId;
        this.gameId = gameId;
        this.stateVersion = stateVersion;
        this.playerId = playerId;
        this.playerName = playerName;
        this.actionType = actionType;
        this.actionTypeText = ChineseTextMapper.actionText(actionType);
        this.message = message;
        this.rawMessageText = ChineseTextMapper.rawMessageText(rawMessage);
        this.rawMessage = rawMessage;
        this.createdAt = createdAt;
    }

    public Long getLogId() {
        return logId;
    }

    public Long getGameId() {
        return gameId;
    }

    public Long getStateVersion() {
        return stateVersion;
    }

    public Long getPlayerId() {
        return playerId;
    }

    public String getPlayerName() {
        return playerName;
    }

    public String getActionType() {
        return actionType;
    }

    public String getActionTypeText() {
        return actionTypeText;
    }

    public String getMessage() {
        return message;
    }

    public String getRawMessageText() {
        return rawMessageText;
    }

    public String getRawMessage() {
        return rawMessage;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
