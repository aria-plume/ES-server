package com.ariaplume.es.partner.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.partner.service.result.PartnerSkillActionResult;

import java.util.Map;

public interface PartnerActiveSkillService {

    boolean hasAvailableActiveSkill(Long gameId, Long playerId);

    PartnerSkillActionResult useSkill(GameSession gameSession,
                                      GamePlayer gamePlayer,
                                      Long stateVersion,
                                      Map<String, Object> payload);
}
