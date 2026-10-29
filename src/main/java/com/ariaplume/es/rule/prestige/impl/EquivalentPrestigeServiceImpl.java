package com.ariaplume.es.rule.prestige.impl;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.investigation.mapper.GameInvestigationCardMapper;
import com.ariaplume.es.partner.mapper.PartnerRecruitConditionMapper;
import com.ariaplume.es.rule.prestige.EquivalentPrestigeBreakdown;
import com.ariaplume.es.rule.prestige.EquivalentPrestigeService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class EquivalentPrestigeServiceImpl implements EquivalentPrestigeService {

    private static final int INVESTIGATION_CARD_PRESTIGE = 4;

    private final GamePlayerMapper gamePlayerMapper;
    private final PartnerRecruitConditionMapper partnerRecruitConditionMapper;
    private final GameInvestigationCardMapper gameInvestigationCardMapper;

    public EquivalentPrestigeServiceImpl(GamePlayerMapper gamePlayerMapper,
                                         PartnerRecruitConditionMapper partnerRecruitConditionMapper,
                                         GameInvestigationCardMapper gameInvestigationCardMapper) {
        this.gamePlayerMapper = gamePlayerMapper;
        this.partnerRecruitConditionMapper = partnerRecruitConditionMapper;
        this.gameInvestigationCardMapper = gameInvestigationCardMapper;
    }

    @Override
    public EquivalentPrestigeBreakdown calculate(Long gameId, Long playerId) {
        GamePlayer gamePlayer = gamePlayerMapper.selectById(playerId);
        int basePrestige = gamePlayer == null ? 0 : safeInt(gamePlayer.getPrestige());
        int partnerPrestige = safeInt(partnerRecruitConditionMapper.sumDefaultPrestigeCostByGamePlayer(gameId, playerId));
        int investigationCount = gameInvestigationCardMapper.countResolvedByGameAndPlayer(gameId, playerId);
        int investigationPrestige = investigationCount * INVESTIGATION_CARD_PRESTIGE;
        return new EquivalentPrestigeBreakdown(
                gameId,
                playerId,
                basePrestige,
                partnerPrestige,
                investigationPrestige
        );
    }

    @Override
    public boolean isLowestInGame(Long gameId, Long playerId) {
        int playerEquivalentPrestige = calculate(gameId, playerId).getTotalPrestige();
        List<GamePlayer> players = gamePlayerMapper.selectByGameId(gameId);
        for (GamePlayer other : players) {
            if (other.getId() != null
                    && !other.getId().equals(playerId)
                    && calculate(gameId, other.getId()).getTotalPrestige() < playerEquivalentPrestige) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean hasAnyGreaterThan(Long gameId, int threshold) {
        List<GamePlayer> players = gamePlayerMapper.selectByGameId(gameId);
        for (GamePlayer player : players) {
            if (player.getId() != null && calculate(gameId, player.getId()).getTotalPrestige() > threshold) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean isSameCellWithHighestInGame(Long gameId, Long playerId) {
        GamePlayer player = gamePlayerMapper.selectById(playerId);
        if (player == null || player.getCurrentCellId() == null) {
            return false;
        }

        List<GamePlayer> players = gamePlayerMapper.selectByGameId(gameId);
        int highestEquivalentPrestige = Integer.MIN_VALUE;
        for (GamePlayer other : players) {
            if (other.getId() != null) {
                highestEquivalentPrestige = Math.max(
                        highestEquivalentPrestige,
                        calculate(gameId, other.getId()).getTotalPrestige()
                );
            }
        }

        for (GamePlayer other : players) {
            if (other.getId() == null || other.getId().equals(playerId)) {
                continue;
            }
            if (!player.getCurrentCellId().equals(other.getCurrentCellId())) {
                continue;
            }
            if (calculate(gameId, other.getId()).getTotalPrestige() >= highestEquivalentPrestige) {
                return true;
            }
        }
        return false;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
