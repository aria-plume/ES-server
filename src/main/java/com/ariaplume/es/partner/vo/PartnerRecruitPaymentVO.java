package com.ariaplume.es.partner.vo;

public record PartnerRecruitPaymentVO(int conditionIndex, String method, Cost cost, Long playerItemId,
        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL) java.util.List<Long> paidPlayerItemIds) {
    public PartnerRecruitPaymentVO(int conditionIndex,String method,Cost cost,Long playerItemId){this(conditionIndex,method,cost,playerItemId,playerItemId==null?java.util.List.of():java.util.List.of(playerItemId));}
    public record Cost(long prestige, long coins, long social, long itemQuantity) {}
}
