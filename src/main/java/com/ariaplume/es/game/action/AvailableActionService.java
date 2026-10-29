package com.ariaplume.es.game.action;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.vo.AvailableActionVO;

import java.util.List;

public interface AvailableActionService {

    List<AvailableActionVO> getAvailableActions(GameSession gameSession,
                                                GamePlayer gamePlayer,
                                                Long currentUserId);
}
