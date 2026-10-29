package com.ariaplume.es.partner.entity;

public class PlayerPartnerOffer {

    private Long id;
    private Long gameId;
    private Long playerId;
    private String status;
    private Long checkLogId;
    private Integer checkResult;
    private Integer offeredCount;
    private Integer createdRound;
    private Long createdTurnSeq;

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

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Long getCheckLogId() {
        return checkLogId;
    }

    public void setCheckLogId(Long checkLogId) {
        this.checkLogId = checkLogId;
    }

    public Integer getCheckResult() {
        return checkResult;
    }

    public void setCheckResult(Integer checkResult) {
        this.checkResult = checkResult;
    }

    public Integer getOfferedCount() {
        return offeredCount;
    }

    public void setOfferedCount(Integer offeredCount) {
        this.offeredCount = offeredCount;
    }

    public Integer getCreatedRound() {
        return createdRound;
    }

    public void setCreatedRound(Integer createdRound) {
        this.createdRound = createdRound;
    }

    public Long getCreatedTurnSeq() {
        return createdTurnSeq;
    }

    public void setCreatedTurnSeq(Long createdTurnSeq) {
        this.createdTurnSeq = createdTurnSeq;
    }
}
