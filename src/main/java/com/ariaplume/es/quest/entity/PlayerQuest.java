package com.ariaplume.es.quest.entity;

import java.time.LocalDateTime;

public class PlayerQuest {

    private Long id;
    private Long gameId;
    private Long playerId;
    private Long questId;
    private Integer progress;
    private String status;
    private Integer acceptedRound;
    private Long acceptedTurnSeq;
    private LocalDateTime completedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getGameId() {
        return gameId;
    }

    public void setGameId(Long gameId) {
        this.gameId = gameId;
    }

    public Long getPlayerId() {
        return playerId;
    }

    public void setPlayerId(Long playerId) {
        this.playerId = playerId;
    }

    public Long getQuestId() {
        return questId;
    }

    public void setQuestId(Long questId) {
        this.questId = questId;
    }

    public Integer getProgress() {
        return progress;
    }

    public void setProgress(Integer progress) {
        this.progress = progress;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getAcceptedRound() {
        return acceptedRound;
    }

    public void setAcceptedRound(Integer acceptedRound) {
        this.acceptedRound = acceptedRound;
    }

    public Long getAcceptedTurnSeq() {
        return acceptedTurnSeq;
    }

    public void setAcceptedTurnSeq(Long acceptedTurnSeq) {
        this.acceptedTurnSeq = acceptedTurnSeq;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }
}
