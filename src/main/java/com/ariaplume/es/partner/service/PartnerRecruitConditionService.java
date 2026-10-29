package com.ariaplume.es.partner.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.partner.entity.PartnerConfig;
import com.ariaplume.es.partner.service.result.PartnerRecruitCostResult;

import java.util.Map;

public interface PartnerRecruitConditionService {

    PartnerRecruitCostResult payRecruitCost(GameSession gameSession,
                                            GamePlayer gamePlayer,
                                            PartnerConfig partnerConfig,
                                            Long stateVersion,
                                            Map<String, Object> payload);
}
