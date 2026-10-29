package com.ariaplume.es.partner.service.result;

import com.ariaplume.es.partner.vo.PartnerOfferResultVO;

public class PartnerOfferDrawResult {

    private final PartnerOfferResultVO partnerOffer;
    private final String message;
    private java.util.List<PartnerActionChange> changes = java.util.List.of();
    public java.util.List<PartnerActionChange> getChanges() { return changes; }
    public PartnerOfferDrawResult withChanges(java.util.List<PartnerActionChange> changes) {
        this.changes = java.util.List.copyOf(changes);
        return this;
    }

    public PartnerOfferDrawResult(PartnerOfferResultVO partnerOffer, String message) {
        this.partnerOffer = partnerOffer;
        this.message = message;
    }

    public PartnerOfferResultVO getPartnerOffer() {
        return partnerOffer;
    }

    public String getMessage() {
        return message;
    }
}
