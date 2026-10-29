package com.ariaplume.es.partner.service.result;

public class PartnerRecruitCostResult {

    private final boolean passed;
    private final Integer coinsAfter;
    private final Integer prestigeAfter;
    private final Integer socialAfter;
    private final String paymentDescription;
    private final String message;
    private java.util.List<PartnerActionChange> changes = java.util.List.of();
    private java.util.List<com.ariaplume.es.item.service.result.ItemCardChange> itemChanges = java.util.List.of();
    public java.util.List<PartnerActionChange> getChanges() { return changes; }
    public java.util.List<com.ariaplume.es.item.service.result.ItemCardChange> getItemChanges() { return itemChanges; }
    public PartnerRecruitCostResult withChanges(java.util.List<PartnerActionChange> changes,
            java.util.List<com.ariaplume.es.item.service.result.ItemCardChange> items) {
        this.changes = java.util.List.copyOf(changes);
        this.itemChanges = java.util.List.copyOf(items);
        return this;
    }

    public PartnerRecruitCostResult(boolean passed,
                                    Integer coinsAfter,
                                    Integer prestigeAfter,
                                    Integer socialAfter,
                                    String paymentDescription,
                                    String message) {
        this.passed = passed;
        this.coinsAfter = coinsAfter;
        this.prestigeAfter = prestigeAfter;
        this.socialAfter = socialAfter;
        this.paymentDescription = paymentDescription;
        this.message = message;
    }

    public boolean isPassed() {
        return passed;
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

    public String getMessage() {
        return message;
    }
}
