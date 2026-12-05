package com.ariaplume.es.partner.vo;

import java.util.List;

public class PlayerPartnerListResponse {

    private Long gameId;
    private Long playerId;
    private List<PlayerPartnerVO> partners;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private PartnerDismissalAvailabilityVO dismissal;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long stateVersion;

    public PartnerDismissalAvailabilityVO getDismissal(){return dismissal;}
    public Long getStateVersion(){return stateVersion;}
    public void setDismissal(PartnerDismissalAvailabilityVO dismissal, long stateVersion){
        this.dismissal=dismissal;this.stateVersion=stateVersion;
    }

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
