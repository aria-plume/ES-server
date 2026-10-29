package com.ariaplume.es.partner.vo;

import java.util.List;

public class PlayerPartnerListResponse {

    private Long gameId;
    private Long playerId;
    private List<PlayerPartnerVO> partners;

    public PlayerPartnerListResponse(Long gameId,
                                     Long playerId,
                                     List<PlayerPartnerVO> partners) {
        this.gameId = gameId;
        this.playerId = playerId;
        this.partners = partners;
    }

    public Long getGameId() {
        return gameId;
    }

    public Long getPlayerId() {
        return playerId;
    }

    public List<PlayerPartnerVO> getPartners() {
        return partners;
    }
}
