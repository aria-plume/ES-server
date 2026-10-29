package com.ariaplume.es.partner.action;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.action.execution.GameActionExecutionContext;
import com.ariaplume.es.game.action.execution.GameActionHandler;
import com.ariaplume.es.game.action.execution.GameActionSupport;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.partner.service.result.PartnerActionChange;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.item.action.ItemChangeEvents;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import com.ariaplume.es.partner.entity.PartnerConfig;
import com.ariaplume.es.partner.entity.PlayerPartner;
import com.ariaplume.es.partner.service.PartnerRecruitService;
import com.ariaplume.es.partner.service.PartnerSkillRuleService;
import com.ariaplume.es.partner.service.result.PartnerRecruitExecutionResult;
import com.ariaplume.es.partner.vo.PartnerRecruitResultVO;
import com.ariaplume.es.quest.constant.QuestTriggerTypes;
import com.ariaplume.es.quest.service.QuestActionService;
import com.ariaplume.es.quest.service.result.QuestAcceptResult;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.quest.vo.QuestUpdateVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class PartnerGameActionHandler implements GameActionHandler {

    private final GameActionSupport gameActionSupport;
    private final PartnerRecruitService partnerRecruitService;
    private final PartnerSkillRuleService partnerSkillRuleService;
    private final QuestActionService questActionService;
    private final QuestTriggerService questTriggerService;
    private final GameSettlementService gameSettlementService;
    private final PartnerChangeEvents partnerEvents;
    private final GamePlayerMapper players;

    public PartnerGameActionHandler(GameActionSupport gameActionSupport,
                                    PartnerRecruitService partnerRecruitService,
                                    PartnerSkillRuleService partnerSkillRuleService,
                                    QuestActionService questActionService,
                                    QuestTriggerService questTriggerService,
                                    GameSettlementService gameSettlementService,
                                    PartnerChangeEvents partnerEvents, GamePlayerMapper players) {
        this.gameActionSupport = gameActionSupport;
        this.partnerRecruitService = partnerRecruitService;
        this.partnerSkillRuleService = partnerSkillRuleService;
        this.questActionService = questActionService;
        this.questTriggerService = questTriggerService;
        this.gameSettlementService = gameSettlementService;
        this.partnerEvents = partnerEvents;
        this.players = players;
    }

    @Override
    public Set<String> supportedActionTypes() {
        return Set.of(GameConstants.ACTION_TYPE_RECRUIT_PARTNER);
    }

    @Override
    public GameActionResponse execute(Long gameId, GameActionRequest request, String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GamePlayer gamePlayer = context.getGamePlayer();
        Long partnerId = resolvePartnerId(request.getPayload());
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        PartnerRecruitExecutionResult recruitResult = partnerRecruitService.recruitPartner(
                gameId,
                gamePlayer,
                partnerId
        );
        PartnerConfig partnerConfig = recruitResult.getPartnerConfig();
        PlayerPartner playerPartner = recruitResult.getPlayerPartner();

        var eventResult = partnerEvents.publish(context.getGameSession(), request, newStateVersion, List.of(
                new PartnerActionChange(GameEventTypes.PARTNER_RECRUITED, gamePlayer.getId(), playerPartner.getId(),
                        partnerConfig.getId(), partnerConfig.getPartnerCode(), partnerConfig.getPartnerName(), null,
                        playerPartner.getPartnerCardId(), null, playerPartner.getStatus(), null, 1, "DIRECT_PARTNER_RECRUIT")));
        gamePlayer = players.selectById(gamePlayer.getId());

        int coinsBefore = gamePlayer.getCoins() == null ? 0 : gamePlayer.getCoins();
        int prestigeBefore = gamePlayer.getPrestige() == null ? 0 : gamePlayer.getPrestige();
        int socialPoints = gamePlayer.getCurrentSocialPoints() == null ? 0 : gamePlayer.getCurrentSocialPoints();
        QuestTriggerResult questTriggerResult = questTriggerService.triggerQuests(
                gameId,
                gamePlayer,
                QuestTriggerTypes.RECRUIT_PARTNER,
                coinsBefore,
                prestigeBefore,
                socialPoints,
                newStateVersion
        );
        questTriggerResult = ItemChangeEvents.merge(eventResult, questTriggerResult);
        String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                gameId,
                gamePlayer,
                questTriggerResult.getPrestigeAfter(),
                newStateVersion
        );
        QuestAcceptResult autoAcceptQuest = null;
        if (partnerSkillRuleService.shouldAutoAcceptQuestAfterRecruit(
                gameId,
                gamePlayer.getId(),
                partnerConfig.getId()
        )) {
            autoAcceptQuest = questActionService.acceptFirstAvailableQuestIfPossible(gameId, gamePlayer, "PARTNER_AUTO_ACCEPT");
        }

        PartnerRecruitResultVO partnerRecruit = new PartnerRecruitResultVO(
                playerPartner.getId(),
                partnerConfig.getId(),
                partnerConfig.getPartnerName(),
                playerPartner.getStatus(),
                questTriggerResult.getCoinsAfter(),
                questTriggerResult.getPrestigeAfter()
        );
        String message = recruitResult.getMessage();
        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_RECRUIT_PARTNER,
                message
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        List<String> logs = new ArrayList<>();
        logs.add(message);
        logs.addAll(questTriggerResult.getLogs());
        if (autoAcceptQuest != null) {
            logs.add("partner effect: " + autoAcceptQuest.getMessage());
        }
        if (finishMessage != null) {
            logs.add(finishMessage);
        }
        List<QuestUpdateVO> questUpdates = new ArrayList<>(questTriggerResult.getQuestUpdates());
        if (autoAcceptQuest != null) {
            questUpdates.add(autoAcceptQuest.getQuestUpdate());
        }

        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_RECRUIT_PARTNER,
                GameConstants.RESULT_TYPE_RECRUIT_PARTNER,
                null,
                null,
                null,
                null,
                null,
                null,
                partnerRecruit,
                null,
                questUpdates,
                Collections.emptyList(),
                logs,
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }

    private Long resolvePartnerId(Map<String, Object> payload) {
        if (payload == null || !payload.containsKey("partnerId")) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "partnerId cannot be empty");
        }

        Object rawPartnerId = payload.get("partnerId");
        if (rawPartnerId instanceof Number number) {
            return number.longValue();
        }
        if (rawPartnerId instanceof String text && !text.isBlank()) {
            try {
                return Long.valueOf(text);
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "partnerId must be a number");
            }
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "partnerId must be a number");
    }
}
