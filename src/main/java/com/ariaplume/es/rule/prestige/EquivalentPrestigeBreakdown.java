package com.ariaplume.es.rule.prestige;

public class EquivalentPrestigeBreakdown {

    private final Long gameId;
    private final Long playerId;
    private final int basePrestige;
    private final int partnerPrestige;
    private final int investigationPrestige;
    private final int totalPrestige;

    public EquivalentPrestigeBreakdown(Long gameId,
                                       Long playerId,
                                       int basePrestige,
                                       int partnerPrestige,
                                       int investigationPrestige) {
        this.gameId = gameId;
        this.playerId = playerId;
        this.basePrestige = basePrestige;
        this.partnerPrestige = partnerPrestige;
        this.investigationPrestige = investigationPrestige;
        this.totalPrestige = basePrestige + partnerPrestige + investigationPrestige;
    }

    public Long getGameId() {
        return gameId;
    }

    public Long getPlayerId() {
        return playerId;
    }

    public int getBasePrestige() {
        return basePrestige;
    }

    public int getPartnerPrestige() {
        return partnerPrestige;
    }

    public int getInvestigationPrestige() {
        return investigationPrestige;
    }

    public int getTotalPrestige() {
        return totalPrestige;
    }
}
