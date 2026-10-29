package com.ariaplume.es.quest.vo;

import java.util.List;

public class QuestOfferListResponse {

    private Long gameId;
    private Long playerId;
    private Integer refreshSocialCost;
    private List<QuestOfferVO> offers;

    public QuestOfferListResponse(Long gameId,
                                  Long playerId,
                                  Integer refreshSocialCost,
                                  List<QuestOfferVO> offers) {
        this.gameId = gameId;
        this.playerId = playerId;
        this.refreshSocialCost = refreshSocialCost;
        this.offers = offers;
    }

    public Long getGameId() {
        return gameId;
    }

    public Long getPlayerId() {
        return playerId;
    }

    public Integer getRefreshSocialCost() {
        return refreshSocialCost;
    }

    public List<QuestOfferVO> getOffers() {
        return offers;
    }
}

