package com.ariaplume.es.quest.service.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.quest.constant.QuestTriggerTypes;
import com.ariaplume.es.quest.entity.PlayerQuestDetail;
import com.ariaplume.es.quest.entity.QuestConfig;
import com.ariaplume.es.quest.mapper.PlayerQuestMapper;
import com.ariaplume.es.quest.mapper.QuestConfigMapper;
import com.ariaplume.es.quest.service.QuestPayResourceActionService;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.service.result.QuestPayResourceActionResult;
import com.ariaplume.es.quest.service.result.QuestRewardContext;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.rule.condition.ConditionChecker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
public class QuestPayResourceActionServiceImpl implements QuestPayResourceActionService {

    private final PlayerQuestMapper playerQuestMapper;
    private final QuestConfigMapper questConfigMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final ConditionChecker conditionChecker;
    private final QuestTriggerService questTriggerService;
    private final com.ariaplume.es.game.mapper.GameSessionMapper gameSessionMapper;

    public QuestPayResourceActionServiceImpl(PlayerQuestMapper playerQuestMapper,
                                             QuestConfigMapper questConfigMapper,
                                             GamePlayerMapper gamePlayerMapper,
                                             ConditionChecker conditionChecker,
                                             QuestTriggerService questTriggerService,
                                             com.ariaplume.es.game.mapper.GameSessionMapper gameSessionMapper) {
        this.playerQuestMapper = playerQuestMapper;
        this.questConfigMapper = questConfigMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.conditionChecker = conditionChecker;
        this.questTriggerService = questTriggerService;
        this.gameSessionMapper = gameSessionMapper;
    }

    @Override
    @Transactional
    public QuestPayResourceActionResult payResource(Long gameId,
                                                    GamePlayer gamePlayer,
                                                    Long stateVersion,
                                                    Map<String, Object> payload) {
        Long questId = resolveOptionalLong(payload, "questId");
        PlayerQuestDetail questDetail = playerQuestMapper.selectInProgressDetailByTriggerType(
                gameId,
                gamePlayer.getId(),
                QuestTriggerTypes.PAY_RESOURCE,
                questId
        );
        if (questDetail == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "no accepted resource payment quest");
        }
        gamePlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        if (gamePlayer == null || !gameId.equals(gamePlayer.getGameId())) {
            throw new IllegalStateException("任务支付玩家状态缺失");
        }
        QuestConfig questConfig = questConfigMapper.selectById(questDetail.getQuestId());
        if (questConfig == null || !conditionChecker.checkQuest(gamePlayer, questConfig, gamePlayer.getCurrentSocialPoints()).isPassed()) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "quest payment conditions are not satisfied");
        }

        int coinCost = safeInt(questDetail.getRequiredCoinCost());
        int socialCost = safeInt(questDetail.getRequiredSocialCost());
        int prestigeCost = safeInt(questDetail.getRequiredPrestigeCost());
        if (coinCost <= 0 && socialCost <= 0 && prestigeCost <= 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "quest has no resource payment cost");
        }

        int coinsBefore = safeInt(gamePlayer.getCoins());
        int socialBefore = safeInt(gamePlayer.getCurrentSocialPoints());
        int prestigeBefore = safeInt(gamePlayer.getPrestige());
        if (coinsBefore < coinCost || socialBefore < socialCost || prestigeBefore < prestigeCost) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH);
        }

        int coinsAfterPayment = coinsBefore - coinCost;
        int socialAfterPayment = socialBefore - socialCost;
        int prestigeAfterPayment = prestigeBefore - prestigeCost;
        String rewardChoice = resolveOptionalString(payload, "rewardChoice");
        if (gamePlayerMapper.updateCoinsPrestigeAndSocialPoints(
                gamePlayer.getId(),
                coinsAfterPayment,
                prestigeAfterPayment,
                socialAfterPayment
        ) != 1) throw new IllegalStateException("任务资源支付写入失败");
        GamePlayer paidPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        if (paidPlayer == null) throw new IllegalStateException("任务支付后的玩家状态缺失");
        var changes = new java.util.ArrayList<com.ariaplume.es.quest.service.result.QuestActionChange>();
        com.ariaplume.es.quest.event.QuestActionEvents.resource(changes, paidPlayer, questDetail, "QUEST_RESOURCE_PAYMENT",
                "COINS", coinsBefore, safeInt(paidPlayer.getCoins()));
        com.ariaplume.es.quest.event.QuestActionEvents.resource(changes, paidPlayer, questDetail, "QUEST_RESOURCE_PAYMENT",
                "SOCIAL", socialBefore, safeInt(paidPlayer.getCurrentSocialPoints()));
        com.ariaplume.es.quest.event.QuestActionEvents.resource(changes, paidPlayer, questDetail, "QUEST_RESOURCE_PAYMENT",
                "PRESTIGE", prestigeBefore, safeInt(paidPlayer.getPrestige()));
        changes.add(new com.ariaplume.es.quest.service.result.QuestActionChange(
                com.ariaplume.es.history.constant.GameEventTypes.QUEST_RESOURCE_PAID, paidPlayer.getId(),
                "PLAYER_QUEST", questDetail.getPlayerQuestId(), questDetail.getQuestCode(), questDetail.getQuestName(),
                "QUEST", questDetail.getQuestId(), questDetail.getQuestCode(), "QUEST_PAYMENT", null,
                com.ariaplume.es.quest.event.QuestActionEvents.source(questDetail, "QUEST_RESOURCE_PAYMENT")));
        com.ariaplume.es.quest.event.QuestActionEvents.record(gameSessionMapper.selectById(gameId), paidPlayer,
                stateVersion, changes, gamePlayerMapper);

        QuestTriggerResult triggerResult = questTriggerService.triggerQuest(
                gameId,
                paidPlayer,
                questDetail.getQuestId(),
                QuestTriggerTypes.PAY_RESOURCE,
                paidPlayer.getCoins(),
                paidPlayer.getPrestige(),
                paidPlayer.getCurrentSocialPoints(),
                stateVersion,
                new QuestRewardContext(null, rewardChoice)
        );
        if (triggerResult.getQuestUpdates().isEmpty()) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "quest payment conditions are not satisfied");
        }

        return new QuestPayResourceActionResult(
                triggerResult,
                coinCost,
                socialCost,
                coinsAfterPayment,
                socialAfterPayment,
                "paid quest resource for: " + questDetail.getQuestName()
        ).withChanges(changes);
    }

    private Long resolveOptionalLong(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            return null;
        }
        Object rawValue = payload.get(key);
        if (rawValue instanceof Number number) {
            return number.longValue();
        }
        if (rawValue instanceof String text && !text.isBlank()) {
            try {
                return Long.valueOf(text);
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid action");
            }
        }
        return null;
    }

    private String resolveOptionalString(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            return null;
        }
        Object rawValue = payload.get(key);
        if (rawValue instanceof String text) {
            return text.isBlank() ? null : text.trim();
        }
        if (rawValue != null) {
            return String.valueOf(rawValue);
        }
        return null;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
