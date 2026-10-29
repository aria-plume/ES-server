package com.ariaplume.es.investigation.service;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.investigation.service.result.InvestigationSocialCost;

public interface InvestigationSocialCostService {

    InvestigationSocialCost resolveCost(GamePlayer gamePlayer, CharacterConfig characterConfig);

    boolean canPay(GamePlayer gamePlayer, InvestigationSocialCost socialCost);

    String unavailableReason(InvestigationSocialCost socialCost);
}
