package com.ariaplume.es.partner.service.result;

import com.ariaplume.es.partner.entity.PartnerConfig;
import com.ariaplume.es.partner.entity.PlayerPartner;

public class PartnerRecruitExecutionResult {

    private final PartnerConfig partnerConfig;
    private final PlayerPartner playerPartner;
    private final String message;

    public PartnerRecruitExecutionResult(PartnerConfig partnerConfig,
                                         PlayerPartner playerPartner,
                                         String message) {
        this.partnerConfig = partnerConfig;
        this.playerPartner = playerPartner;
        this.message = message;
    }

    public PartnerConfig getPartnerConfig() {
        return partnerConfig;
    }

    public PlayerPartner getPlayerPartner() {
        return playerPartner;
    }

    public String getMessage() {
        return message;
    }
}
