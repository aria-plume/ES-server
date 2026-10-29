package com.ariaplume.es.rule.check.event;

import com.ariaplume.es.game.vo.CheckLogVO;

public record GameCheckCompletedEvent(Long gameId,
                                      Long playerId,
                                      Long stateVersion,
                                      String sourceType,
                                      CheckLogVO checkLog) {
}
