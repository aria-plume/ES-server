package com.ariaplume.es.investigation.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.investigation.service.result.InvestigationRewardResult;
import com.ariaplume.es.investigation.vo.InvestigationCardVO;

public interface InvestigationRewardService {

    InvestigationRewardResult resolveReward(GameSession gameSession,
                                            GamePlayer gamePlayer,
                                            InvestigationCardVO card);
}
