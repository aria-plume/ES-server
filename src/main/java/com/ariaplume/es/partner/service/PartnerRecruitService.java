package com.ariaplume.es.partner.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.partner.service.result.PartnerRecruitExecutionResult;

public interface PartnerRecruitService {

    PartnerRecruitExecutionResult recruitPartner(Long gameId, GamePlayer gamePlayer, Long partnerId);
}
