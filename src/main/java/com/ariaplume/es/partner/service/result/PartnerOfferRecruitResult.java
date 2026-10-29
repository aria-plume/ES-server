package com.ariaplume.es.partner.service.result;

import com.ariaplume.es.partner.entity.PartnerConfig;
import com.ariaplume.es.partner.entity.PlayerPartner;

public class PartnerOfferRecruitResult {

    private final PartnerConfig partnerConfig;
    private final PlayerPartner playerPartner;
    private final Integer coinsAfter;
    private final Integer prestigeAfter;
    private final Integer socialAfter;
    private final String paymentDescription;
    private final Long dismissedPlayerPartnerId;
    private final String message;
    private java.util.List<PartnerActionChange> changes = java.util.List.of();
    private java.util.List<com.ariaplume.es.item.service.result.ItemCardChange> itemChanges = java.util.List.of();
    public java.util.List<PartnerActionChange> getChanges() { return changes; }
    public java.util.List<com.ariaplume.es.item.service.result.ItemCardChange> getItemChanges() { return itemChanges; }
    public PartnerOfferRecruitResult withChanges(java.util.List<PartnerActionChange> changes,
            java.util.List<com.ariaplume.es.item.service.result.ItemCardChange> items) {
        this.changes = java.util.List.copyOf(changes);
        this.itemChanges = java.util.List.copyOf(items);
        return this;
    }

    public PartnerOfferRecruitResult(PartnerConfig partnerConfig,
                                     PlayerPartner playerPartner,
                                     Integer coinsAfter,
                                     Integer prestigeAfter,
                                     Integer socialAfter,
                                     String paymentDescription,
                                     Long dismissedPlayerPartnerId,
                                     String message) {
        this.partnerConfig = partnerConfig;
        this.playerPartner = playerPartner;
        this.coinsAfter = coinsAfter;
        this.prestigeAfter = prestigeAfter;
        this.socialAfter = socialAfter;
        this.paymentDescription = paymentDescription;
        this.dismissedPlayerPartnerId = dismissedPlayerPartnerId;
        this.message = message;
    }

    public PartnerConfig getPartnerConfig() {
        return partnerConfig;
    }

    public PlayerPartner getPlayerPartner() {
        return playerPartner;
    }

    public Integer getCoinsAfter() {
        return coinsAfter;
    }

    public Integer getPrestigeAfter() {
        return prestigeAfter;
    }

    public Integer getSocialAfter() {
        return socialAfter;
    }

    public String getPaymentDescription() {
        return paymentDescription;
    }

    public Long getDismissedPlayerPartnerId() {
        return dismissedPlayerPartnerId;
    }

    public String getMessage() {
        return message;
    }
}
