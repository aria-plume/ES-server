package com.ariaplume.es.investigation.service;

import com.ariaplume.es.investigation.vo.InvestigationCardVO;

import java.util.List;

public interface InvestigationCardDeckService {

    void initializeDeck(Long gameId);

    InvestigationCardVO drawCard(Long gameId, Long playerId);

    List<InvestigationCardVO> drawCards(Long gameId, Long playerId, int count);

    InvestigationCardVO getPendingCard(Long gameId, Long playerId, Long gameCardId);

    int countPendingCards(Long gameId, Long playerId);

    void markResolved(Long gameCardId, Long playerId);

    void discardPendingCard(Long gameCardId, Long playerId);

    void discardOtherPendingCards(Long gameId, Long playerId, Long keptGameCardId);
}
