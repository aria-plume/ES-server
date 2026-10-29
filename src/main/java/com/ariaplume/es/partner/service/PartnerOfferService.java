package com.ariaplume.es.partner.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.partner.service.result.PartnerOfferDrawResult;
import com.ariaplume.es.partner.service.result.PartnerOfferRecruitResult;

import java.util.Map;

public interface PartnerOfferService {

    PartnerOfferDrawResult drawOffer(GameSession gameSession,
                                     GamePlayer gamePlayer,
                                     Long stateVersion,
                                     Map<String, Object> payload);

    PartnerOfferRecruitResult recruitFromOffer(GameSession gameSession,
                                               GamePlayer gamePlayer,
                                               Long offerId,
                                               Long partnerCardId,
                                               Long dismissPlayerPartnerId,
                                               Long stateVersion,
                                               Map<String, Object> payload);
}
