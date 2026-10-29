package com.ariaplume.es.investigation.service.impl;

import com.ariaplume.es.investigation.entity.GameInvestigationCard;
import com.ariaplume.es.investigation.entity.GameInvestigationCardDetail;
import com.ariaplume.es.investigation.mapper.GameInvestigationCardMapper;
import com.ariaplume.es.investigation.service.InvestigationCardDeckService;
import com.ariaplume.es.investigation.vo.InvestigationCardVO;
import org.springframework.stereotype.Service;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.investigation.action.InvestigationOperationEvents;

import java.util.ArrayList;
import java.util.List;

@Service
public class InvestigationCardDeckServiceImpl implements InvestigationCardDeckService {

    private final GameInvestigationCardMapper gameInvestigationCardMapper;
    private final GameSessionMapper sessions;
    private final GamePlayerMapper players;

    public InvestigationCardDeckServiceImpl(GameInvestigationCardMapper gameInvestigationCardMapper,
                                            GameSessionMapper sessions, GamePlayerMapper players) {
        this.gameInvestigationCardMapper = gameInvestigationCardMapper;
        this.sessions = sessions;
        this.players = players;
    }

    @Override
    public void initializeDeck(Long gameId) {
        if (gameInvestigationCardMapper.countByGameId(gameId) > 0) {
            return;
        }
        gameInvestigationCardMapper.insertInitialDeckCards(gameId);
    }

    @Override
    public InvestigationCardVO drawCard(Long gameId, Long playerId) {
        GameInvestigationCard gameCard = gameInvestigationCardMapper.selectRandomDeckCard(gameId);
        if (gameCard == null) {
            gameInvestigationCardMapper.reshuffleDiscardIntoDeck(gameId);
            gameCard = gameInvestigationCardMapper.selectRandomDeckCard(gameId);
        }
        if (gameCard == null) {
            return null;
        }

        requireChanged(gameInvestigationCardMapper.moveToDrawn(gameCard.getId(), playerId));
        GameInvestigationCardDetail detail = gameInvestigationCardMapper.selectDetailByGameCardId(gameCard.getId());
        if (detail == null) {
            throw new IllegalStateException("调查卡抽取后配置详情缺失");
        }
        InvestigationCardVO card = toVO(detail);
        record(gameId, playerId, card, GameEventTypes.INVESTIGATION_CARD_DRAWN, "DECK", "DRAWN");
        return card;
    }

    @Override
    public List<InvestigationCardVO> drawCards(Long gameId, Long playerId, int count) {
        List<InvestigationCardVO> drawnCards = new ArrayList<>();
        int drawCount = Math.max(0, count);
        for (int i = 0; i < drawCount; i++) {
            InvestigationCardVO drawnCard = drawCard(gameId, playerId);
            if (drawnCard == null) {
                break;
            }
            drawnCards.add(drawnCard);
        }
        return drawnCards;
    }

    @Override
    public InvestigationCardVO getPendingCard(Long gameId, Long playerId, Long gameCardId) {
        GameInvestigationCardDetail detail = gameInvestigationCardMapper.selectPendingDetailForPlayer(
                gameId,
                playerId,
                gameCardId
        );
        return detail == null ? null : toVO(detail);
    }

    @Override
    public int countPendingCards(Long gameId, Long playerId) {
        return gameInvestigationCardMapper.countPendingByGameAndPlayer(gameId, playerId);
    }

    @Override
    public void markResolved(Long gameCardId, Long playerId) {
        var detail = requirePending(gameCardId, playerId);
        requireChanged(gameInvestigationCardMapper.moveToResolved(gameCardId, playerId));
        record(players.selectById(playerId).getGameId(), playerId, toVO(detail),
                GameEventTypes.INVESTIGATION_CARD_RESOLVED, "DRAWN", "RESOLVED");
    }

    @Override
    public void discardPendingCard(Long gameCardId, Long playerId) {
        var detail = requirePending(gameCardId, playerId);
        requireChanged(gameInvestigationCardMapper.movePendingToDiscard(gameCardId, playerId));
        record(players.selectById(playerId).getGameId(), playerId, toVO(detail),
                GameEventTypes.INVESTIGATION_CARD_DISCARDED, "DRAWN", "DISCARD");
    }

    @Override
    public void discardOtherPendingCards(Long gameId, Long playerId, Long keptGameCardId) {
        // 逐张使用原条件更新，保留实际身份；不把批量影响行数伪装成不存在的卡。
        for (var detail : gameInvestigationCardMapper.selectPendingDetailsForPlayer(gameId, playerId)) {
            if (!detail.getGameCardId().equals(keptGameCardId)) discardPendingCard(detail.getGameCardId(), playerId);
        }
    }

    private GameInvestigationCardDetail requirePending(Long cardId, Long playerId) {
        var player = players.selectById(playerId);
        var detail = player == null ? null : gameInvestigationCardMapper.selectPendingDetailForPlayer(
                player.getGameId(), playerId, cardId);
        if (detail == null) throw new IllegalStateException("调查卡待结算归属或状态不一致");
        return detail;
    }

    private void requireChanged(int rows) {
        if (rows != 1) throw new IllegalStateException("调查卡状态写入失败");
    }

    private void record(Long gameId, Long playerId, InvestigationCardVO card, String type, String from, String to) {
        if (InvestigationOperationEvents.active()) {
            InvestigationOperationEvents.card(sessions.selectById(gameId), players.selectById(playerId), card, type, from, to);
        }
    }

    private InvestigationCardVO toVO(GameInvestigationCardDetail detail) {
        return new InvestigationCardVO(
                detail.getGameCardId(),
                detail.getInvestigationCardId(),
                detail.getCardCode(),
                detail.getCardName(),
                detail.getCardType(),
                detail.getTargetType(),
                detail.getTargetId(),
                detail.getCardText()
        );
    }
}
