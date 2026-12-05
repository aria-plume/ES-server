package com.ariaplume.es.partner.vo;

public record PartnerDismissalResultVO(long playerPartnerId, long partnerId, String status,
                                      int socialCost, int currentSocialPoints) {
}
