package com.ariaplume.es.investigation.action;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.game.action.AvailableActionContext;
import com.ariaplume.es.game.action.AvailableActionProvider;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.vo.AvailableActionVO;
import com.ariaplume.es.investigation.entity.InvestigationConfig;
import com.ariaplume.es.investigation.service.InvestigationCardDeckService;
import com.ariaplume.es.investigation.service.InvestigationPointService;
import com.ariaplume.es.investigation.service.InvestigationSocialCostService;
import com.ariaplume.es.investigation.service.result.InvestigationSocialCost;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class InvestigationAvailableActionProvider implements AvailableActionProvider {

    private final CharacterConfigMapper characterConfigMapper;
    private final InvestigationCardDeckService investigationCardDeckService;
    private final InvestigationSocialCostService investigationSocialCostService;
    private final InvestigationPointService investigationPointService;

    public InvestigationAvailableActionProvider(CharacterConfigMapper characterConfigMapper,
                                                InvestigationCardDeckService investigationCardDeckService,
                                                InvestigationSocialCostService investigationSocialCostService,
                                                InvestigationPointService investigationPointService) {
        this.characterConfigMapper = characterConfigMapper;
        this.investigationCardDeckService = investigationCardDeckService;
        this.investigationSocialCostService = investigationSocialCostService;
        this.investigationPointService = investigationPointService;
    }

    @Override
    public List<AvailableActionVO> getAvailableActions(AvailableActionContext context) {
        GamePlayer gamePlayer = context.getGamePlayer();
        InvestigationConfig investigationConfig = investigationPointService.resolveInvestigationPoint(gamePlayer);
        boolean hasInvestigationPoint = investigationConfig != null;
        CharacterConfig characterConfig = characterConfigMapper.selectById(gamePlayer.getInitialCharacterId());
        InvestigationSocialCost socialCost = investigationSocialCostService.resolveCost(gamePlayer, characterConfig);
        boolean hasEnoughSocial = investigationSocialCostService.canPay(gamePlayer, socialCost);
        boolean hasPendingCard = investigationCardDeckService.countPendingCards(
                gamePlayer.getGameId(),
                gamePlayer.getId()
        ) > 0;

        List<AvailableActionVO> actions = new ArrayList<>();
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_INVESTIGATE,
                context.isRunning() && context.isCurrentPlayer() && hasInvestigationPoint && hasEnoughSocial,
                resolveUnavailableReason(context, hasInvestigationPoint, hasEnoughSocial, socialCost)
        ));
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_RESOLVE_INVESTIGATION_CARD,
                context.isRunning() && context.isCurrentPlayer() && hasPendingCard,
                resolvePendingUnavailableReason(context, hasPendingCard)
        ));
        return actions;
    }

    private String resolveUnavailableReason(AvailableActionContext context,
                                            boolean hasInvestigationPoint,
                                            boolean hasEnoughSocial,
                                            InvestigationSocialCost socialCost) {
        if (!context.isRunning()) {
            return "game is not running";
        }
        if (!context.isCurrentPlayer()) {
            return "not current turn";
        }
        if (!hasInvestigationPoint) {
            return "current cell is not an investigation point";
        }
        if (!hasEnoughSocial) {
            return investigationSocialCostService.unavailableReason(socialCost);
        }
        return null;
    }

    private String resolvePendingUnavailableReason(AvailableActionContext context,
                                                   boolean hasPendingCard) {
        if (!context.isRunning()) {
            return "game is not running";
        }
        if (!context.isCurrentPlayer()) {
            return "not current turn";
        }
        if (!hasPendingCard) {
            return "no pending investigation card";
        }
        return null;
    }
}
