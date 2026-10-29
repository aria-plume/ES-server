package com.ariaplume.es.history.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.map.entity.MapCell;

public interface GameHistoryService {

    void recordArriveCell(GameSession gameSession,
                          GamePlayer gamePlayer,
                          MapCell mapCell,
                          Long stateVersion);

    void recordCheckSuccess(GameSession gameSession,
                            GamePlayer gamePlayer,
                            String sourceType,
                            Long stateVersion);

    void recordInvestigationSuccess(GameSession gameSession,
                                    GamePlayer gamePlayer,
                                    Long investigationPointId,
                                    String investigationPointCode,
                                    String investigationPointName,
                                    Long stateVersion);

    boolean hasEvent(Long gameId,
                     Long playerId,
                     String eventType);

    boolean hasArrivedCell(Long gameId,
                           Long playerId,
                           Long cellId);

    boolean hasArrivedCellNamed(Long gameId,
                                Long playerId,
                                String cellName);

    boolean hasArrivedCellNameContaining(Long gameId,
                                         Long playerId,
                                         String cellNameKeyword);

    boolean hasArrivedCellWithTag(Long gameId,
                                  Long playerId,
                                  String cellTag);
}
