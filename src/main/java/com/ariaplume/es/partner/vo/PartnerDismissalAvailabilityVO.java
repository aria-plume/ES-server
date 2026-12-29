package com.ariaplume.es.partner.vo;

public record PartnerDismissalAvailabilityVO(boolean canExecute, String unavailableReasonCode,
                                             String unavailableReason, int socialCost) {
}
