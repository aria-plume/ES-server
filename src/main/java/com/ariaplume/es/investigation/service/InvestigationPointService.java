package com.ariaplume.es.investigation.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.investigation.entity.InvestigationConfig;

public interface InvestigationPointService {

    InvestigationConfig resolveInvestigationPoint(GamePlayer gamePlayer);
}
