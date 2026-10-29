package com.ariaplume.es.partner.service.intercept;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.partner.entity.GamePartnerCard;
import com.ariaplume.es.partner.entity.PartnerConfig;
import com.ariaplume.es.partner.service.result.PartnerOfferRecruitResult;

import java.util.Map;

public interface PartnerRecruitInterceptionService {

    PartnerOfferRecruitResult interceptRecruitFromOffer(GameSession gameSession,
                                                        GamePlayer recruiter,
                                                        Long offerId,
                                                        GamePartnerCard selectedCard,
                                                        PartnerConfig partnerConfig,
                                                        Long stateVersion,
                                                        Map<String, Object> payload);
}
