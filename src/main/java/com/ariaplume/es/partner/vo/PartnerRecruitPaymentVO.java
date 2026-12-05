package com.ariaplume.es.partner.vo;

public record PartnerRecruitPaymentVO(int conditionIndex, String method, Cost cost, Long playerItemId) {
    public record Cost(long prestige, long coins, long social, long itemQuantity) {}
}
