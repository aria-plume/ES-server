package com.ariaplume.es.quest.service.impl;

import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GameActionLog;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GameActionLogMapper;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import com.ariaplume.es.partner.service.PartnerItemEffectService;
import com.ariaplume.es.partner.service.PartnerSkillRuleService;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.quest.entity.PlayerQuest;
import com.ariaplume.es.quest.entity.QuestConfig;
import com.ariaplume.es.quest.entity.QuestPointConfig;
import com.ariaplume.es.quest.constant.QuestProgressModes;
import com.ariaplume.es.quest.constant.QuestRewardEffectIds;
import com.ariaplume.es.quest.constant.QuestTriggerTypes;
import com.ariaplume.es.quest.mapper.PlayerQuestMapper;
import com.ariaplume.es.quest.mapper.PlayerQuestCheckProgressMapper;
import com.ariaplume.es.quest.mapper.QuestConfigMapper;
import com.ariaplume.es.quest.mapper.QuestPointConfigMapper;
import com.ariaplume.es.quest.service.QuestActionService;
import com.ariaplume.es.quest.service.QuestLifecycleEffectService;
import com.ariaplume.es.quest.service.QuestRewardService;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.service.result.QuestAcceptResult;
import com.ariaplume.es.quest.service.result.QuestRewardContext;
import com.ariaplume.es.quest.service.result.QuestSpecialRewardResult;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.quest.vo.QuestUpdateVO;
import com.ariaplume.es.rule.check.GameCheckService;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import com.ariaplume.es.rule.check.vo.GameCheckResult;
import com.ariaplume.es.rule.attribute.TeamAttributeService;
import com.ariaplume.es.rule.condition.ConditionChecker;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.item.service.result.ItemGrantResult;
import com.ariaplume.es.quest.event.QuestOperationEvents;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class QuestTriggerServiceImpl implements QuestTriggerService {

    private static final java.util.Set<String> EVENT_DRIVEN_PHASE1_QUESTS = java.util.Set.of(
            "OFFICIAL_QUEST_050", "OFFICIAL_QUEST_023", "OFFICIAL_QUEST_052"
    );

    private static final String QUEST_STATUS_IN_PROGRESS = "IN_PROGRESS";
    private static final String QUEST_STATUS_COMPLETED = "COMPLETED";
    private static final String QUEST_DISCARD_REASON_COMPLETED = "COMPLETED";
    private static final String EFFECT_STORYBOOK = "STORYBOOK_AFTER_QUEST_MAGIC_REVEAL";
    private static final String CHECK_SOURCE_STORYBOOK = "ITEM_STORYBOOK_AFTER_QUEST";
    private static final String ATTRIBUTE_MAGIC = "MAGIC";
    private static final String ATTRIBUTE_MIND = "MIND";
    private static final String QUEST_POOL_TREASURE = "TREASURE";
    private static final String QUEST_LURE_IN = "OFFICIAL_QUEST_071";
    private static final String QUEST_MYSTERIOUS_SAVIOR = "OFFICIAL_QUEST_072";
    private static final int STORYBOOK_DIFFICULTY = 7;

    private final QuestConfigMapper questConfigMapper;
    private final PlayerQuestMapper playerQuestMapper;
    private final PlayerQuestCheckProgressMapper playerQuestCheckProgressMapper;
    private final QuestPointConfigMapper questPointConfigMapper;
    private final PlayerPartnerMapper playerPartnerMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final GameSessionMapper gameSessionMapper;
    private final GameActionLogMapper gameActionLogMapper;
    private final ConditionChecker conditionChecker;
    private final PartnerSkillRuleService partnerSkillRuleService;
    private final PartnerItemEffectService partnerItemEffectService;
    private final PlayerItemMapper playerItemMapper;
    private final GameCheckService gameCheckService;
    private final QuestActionService questActionService;
    private final QuestRewardService questRewardService;
    private final QuestLifecycleEffectService questLifecycleEffectService;
    private final MapCellMapper mapCellMapper;
    private final TeamAttributeService teamAttributeService;
    private final GameSettlementService gameSettlementService;

    public QuestTriggerServiceImpl(QuestConfigMapper questConfigMapper,
                                   PlayerQuestMapper playerQuestMapper,
                                   PlayerQuestCheckProgressMapper playerQuestCheckProgressMapper,
                                   QuestPointConfigMapper questPointConfigMapper,
                                   PlayerPartnerMapper playerPartnerMapper,
                                   GamePlayerMapper gamePlayerMapper,
                                   GameSessionMapper gameSessionMapper,
                                   GameActionLogMapper gameActionLogMapper,
                                   ConditionChecker conditionChecker,
                                   PartnerSkillRuleService partnerSkillRuleService,
                                   PartnerItemEffectService partnerItemEffectService,
                                   PlayerItemMapper playerItemMapper,
                                   GameCheckService gameCheckService,
                                   QuestActionService questActionService,
                                   QuestRewardService questRewardService,
                                   QuestLifecycleEffectService questLifecycleEffectService,
                                   MapCellMapper mapCellMapper,
                                   TeamAttributeService teamAttributeService,
                                   GameSettlementService gameSettlementService) {
        this.questConfigMapper = questConfigMapper;
        this.playerQuestMapper = playerQuestMapper;
        this.playerQuestCheckProgressMapper = playerQuestCheckProgressMapper;
        this.questPointConfigMapper = questPointConfigMapper;
        this.playerPartnerMapper = playerPartnerMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.gameSessionMapper = gameSessionMapper;
        this.gameActionLogMapper = gameActionLogMapper;
        this.conditionChecker = conditionChecker;
        this.partnerSkillRuleService = partnerSkillRuleService;
        this.partnerItemEffectService = partnerItemEffectService;
        this.playerItemMapper = playerItemMapper;
        this.gameCheckService = gameCheckService;
        this.questActionService = questActionService;
        this.questRewardService = questRewardService;
        this.questLifecycleEffectService = questLifecycleEffectService;
        this.mapCellMapper = mapCellMapper;
        this.teamAttributeService = teamAttributeService;
        this.gameSettlementService = gameSettlementService;
    }

    @Override
    @Transactional
    public QuestTriggerResult triggerQuests(Long gameId,
                                            GamePlayer gamePlayer,
                                            String triggerType,
                                            Integer coinsAfter,
                                            Integer prestigeAfter,
                                            Integer currentSocialPoints,
                                            Long stateVersion) {
        return triggerQuests(
                gameId,
                gamePlayer,
                triggerType,
                coinsAfter,
                prestigeAfter,
                currentSocialPoints,
                stateVersion,
                null
        );
    }

    @Override
    @Transactional
    public QuestTriggerResult triggerQuests(Long gameId,
                                            GamePlayer gamePlayer,
                                            String triggerType,
                                            Integer coinsAfter,
                                            Integer prestigeAfter,
                                            Integer currentSocialPoints,
                                            Long stateVersion,
                                            QuestRewardContext rewardContext) {
        List<QuestConfig> questConfigs = new ArrayList<>(questConfigMapper.selectEnabledByTriggerType(triggerType));
        // 第一阶段试点任务只由结构化事件入口推进，防止旧触发器重复结算。
        questConfigs.removeIf(config -> EVENT_DRIVEN_PHASE1_QUESTS.contains(config.getQuestCode()));
        return triggerQuestConfigs(
                gameId,
                gamePlayer,
                questConfigs,
                coinsAfter,
                prestigeAfter,
                currentSocialPoints,
                stateVersion,
                rewardContext
        );
    }

    @Override
    @Transactional
    public QuestTriggerResult triggerQuest(Long gameId,
                                           GamePlayer gamePlayer,
                                           Long questId,
                                           String triggerType,
                                           Integer coinsAfter,
                                           Integer prestigeAfter,
                                           Integer currentSocialPoints,
                                           Long stateVersion) {
        return triggerQuest(
                gameId,
                gamePlayer,
                questId,
                triggerType,
                coinsAfter,
                prestigeAfter,
                currentSocialPoints,
                stateVersion,
                null
        );
    }

    @Override
    @Transactional
    public QuestTriggerResult triggerQuest(Long gameId,
                                           GamePlayer gamePlayer,
                                           Long questId,
                                           String triggerType,
                                           Integer coinsAfter,
                                           Integer prestigeAfter,
                                           Integer currentSocialPoints,
                                           Long stateVersion,
                                           QuestRewardContext rewardContext) {
        QuestConfig questConfig = questConfigMapper.selectById(questId);
        if (questConfig == null
                || questConfig.getEnabled() == null
                || questConfig.getEnabled() != 1
                || !triggerType.equals(questConfig.getTriggerType())) {
            return emptyResult(coinsAfter, prestigeAfter);
        }
        return triggerQuestConfigs(
                gameId,
                gamePlayer,
                Collections.singletonList(questConfig),
                coinsAfter,
                prestigeAfter,
                currentSocialPoints,
                stateVersion,
                rewardContext
        );
    }

    private QuestTriggerResult triggerQuestConfigs(Long gameId,
                                                   GamePlayer gamePlayer,
                                                   List<QuestConfig> questConfigs,
                                                   Integer coinsAfter,
                                                   Integer prestigeAfter,
                                                   Integer currentSocialPoints,
                                                   Long stateVersion,
                                                   QuestRewardContext rewardContext) {
        List<QuestUpdateVO> questUpdates = new ArrayList<>();
        List<String> questLogs = new ArrayList<>();
        int finalCoins = coinsAfter == null ? 0 : coinsAfter;
        int finalPrestige = prestigeAfter == null ? 0 : prestigeAfter;
        GameSession currentSession = gameSessionMapper.selectById(gameId);

        for (QuestConfig questConfig : questConfigs) {
            // 074 的一次领奖不是整张完成，只有持久化待判定的最终结算入口可以处理。
            if (com.ariaplume.es.quest.service.ContinuousQuestSettlementService.QUEST_CODE.equals(questConfig.getQuestCode())) {
                continue;
            }
            PlayerQuest playerQuest = playerQuestMapper.selectByGamePlayerAndQuest(
                    gameId,
                    gamePlayer.getId(),
                    questConfig.getId()
            );

            if (playerQuest == null || !QUEST_STATUS_IN_PROGRESS.equals(playerQuest.getStatus())) {
                continue;
            }

            if (isAcceptedThisTurnStayQuest(playerQuest, questConfig, currentSession)) {
                continue;
            }

            if (!isWithinAcceptedTurnWindow(playerQuest, questConfig, currentSession)) {
                continue;
            }

            Integer conditionSocial = QuestTriggerTypes.QUEST_DUEL.equals(questConfig.getTriggerType())
                    && rewardContext != null && rewardContext.getConditionSocialPoints() != null
                    ? rewardContext.getConditionSocialPoints() : currentSocialPoints;
            if (!conditionChecker.checkQuest(gamePlayer, questConfig, conditionSocial).isPassed()) {
                continue;
            }

            int previousProgress = safeInt(playerQuest.getProgress());
            int progress = resolveNextProgress(gameId, playerQuest, questConfig, rewardContext);
            if (progress <= previousProgress && previousProgress < questConfig.getTargetCount()) {
                continue;
            }
            int effectiveTargetCount = resolveEffectiveTargetCount(gameId, gamePlayer, questConfig);
            boolean completedSuccessfully = progress >= effectiveTargetCount
                    && isCompletionAttemptRequirementMet(playerQuest, questConfig);
            boolean completedByFailure = !completedSuccessfully && isFailureCompletion(playerQuest, questConfig);
            boolean completed = completedSuccessfully || completedByFailure;
            String status = completed ? QUEST_STATUS_COMPLETED : QUEST_STATUS_IN_PROGRESS;

            if (playerQuestMapper.updateProgressAndStatus(playerQuest.getId(), progress, status) != 1) {
                throw new IllegalStateException("任务进度结算写入失败");
            }
            playerQuest.setProgress(progress);
            playerQuest.setStatus(status);

            int rewardCoins = completedSuccessfully ? questConfig.getRewardCoins() : 0;
            int rewardPrestige = completedSuccessfully ? questConfig.getRewardPrestige() : 0;
            int rewardItemCount = completedSuccessfully && questConfig.getRewardItemCount() != null
                    ? questConfig.getRewardItemCount()
                    : 0;
            List<String> rewardItemNames = Collections.emptyList();
            if (completedSuccessfully) {
                if (shouldSuppressCompletedQuestReward(gameId, gamePlayer, questConfig)) {
                    rewardCoins = 0;
                    rewardPrestige = 0;
                    rewardItemCount = 0;
                    questLogs.add("treasure quest effect: completed quest reward suppressed");
                } else {
                    RewardDelta dynamicReward = resolveDynamicReward(questConfig, playerQuest, rewardContext);
                    rewardCoins += dynamicReward.coins();
                    rewardPrestige += dynamicReward.prestige();
                    if (dynamicReward.hasReward()) {
                        questLogs.add("quest dynamic reward: +" + dynamicReward.coins()
                                + " coins, +" + dynamicReward.prestige() + " prestige");
                    }
                    rewardCoins += partnerSkillRuleService.resolveQuestCompleteCoinBonus(gameId, gamePlayer.getId());
                    rewardPrestige += partnerSkillRuleService.resolveQuestCompletePrestigeBonus(gameId, gamePlayer.getId());
                    if (shouldDoubleCompletedQuestReward(gameId, gamePlayer, questConfig)) {
                        rewardCoins *= 2;
                        rewardPrestige *= 2;
                        rewardItemCount *= 2;
                        questLogs.add("treasure quest effect: completed quest reward doubled");
                    }
                    ItemGrantResult partnerGrant = partnerItemEffectService.grantQuestCompleteItemRewards(gamePlayer);
                    if (partnerGrant != null) {
                        questLogs.addAll(partnerGrant.messages());
                        GameOperationEventScope.recordItemRewards(currentSession, gamePlayer, playerQuest.getId(),
                                questConfig.getQuestCode(), stateVersion, partnerGrant.changes());
                    }
                    if (hasText(questConfig.getRewardSpecialEffectId())) {
                        QuestSpecialRewardResult specialRewardResult = questRewardService.applySpecialRewards(
                                currentSession == null ? gameSessionMapper.selectById(gameId) : currentSession,
                                gamePlayer,
                                questConfig,
                                rewardContext
                        );
                        rewardCoins += specialRewardResult.getRewardCoins();
                        rewardPrestige += specialRewardResult.getRewardPrestige();
                        questLogs.addAll(specialRewardResult.getLogs());
                        GameOperationEventScope.recordItemRewards(currentSession, gamePlayer, playerQuest.getId(),
                                questConfig.getQuestCode(), stateVersion, specialRewardResult.getItemChanges());
                        for (var change : specialRewardResult.getPartnerChanges()) {
                            QuestOperationEvents.partner(currentSession, gamePlayer, playerQuest.getId(),
                                    questConfig.getId(), questConfig.getQuestCode(), questConfig.getQuestName(), stateVersion, change);
                        }
                    }
                    ItemGrantResult grant = questRewardService.grantRandomItems(gamePlayer, rewardItemCount);
                    if (grant != null) {
                        rewardItemNames = grant.messages();
                        GameOperationEventScope.recordItemRewards(currentSession, gamePlayer, playerQuest.getId(),
                                questConfig.getQuestCode(), stateVersion, grant.changes());
                    }
                    if (!rewardItemNames.isEmpty()) {
                        questLogs.add("quest reward items: " + String.join(", ", rewardItemNames));
                    }
                }
                questLogs.addAll(questLifecycleEffectService.clearOnComplete(gamePlayer, questConfig));
            }
            if (completedByFailure) {
                rewardCoins += safeInt(questConfig.getRewardFailureCoins());
                rewardPrestige += safeInt(questConfig.getRewardFailurePrestige());
                rewardItemCount += safeInt(questConfig.getRewardFailureItemCount());
                ItemGrantResult grant = questRewardService.grantRandomItems(gamePlayer, rewardItemCount);
                if (grant != null) {
                    rewardItemNames = grant.messages();
                    GameOperationEventScope.recordItemRewards(currentSession, gamePlayer, playerQuest.getId(),
                            questConfig.getQuestCode(), stateVersion, grant.changes());
                }
                if (!rewardItemNames.isEmpty()) {
                    questLogs.add("quest failure reward items: " + String.join(", ", rewardItemNames));
                }
                questLogs.add("quest completed by failure condition");
                questLogs.addAll(questLifecycleEffectService.clearOnComplete(gamePlayer, questConfig));
            }
            int coinsBeforeReward = finalCoins;
            int prestigeBeforeReward = finalPrestige;
            finalCoins += rewardCoins;
            finalPrestige += rewardPrestige;
            // 在附加判定/链式任务之前落库，监听器必须读到已结算资源；事件只在外层结算完成后发布。
            if (gamePlayerMapper.updateCoinsPrestigeAndSocialPoints(
                    gamePlayer.getId(), finalCoins, finalPrestige, currentSocialPoints) != 1) {
                throw new IllegalStateException("任务奖励资源写入失败");
            }
            gamePlayer.setCoins(finalCoins);
            gamePlayer.setPrestige(finalPrestige);
            gamePlayer.setCurrentSocialPoints(currentSocialPoints);
            String rewardSource = completedByFailure ? "QUEST_FAILURE_REWARD" : "QUEST_COMPLETION_REWARD";
            QuestOperationEvents.resource(currentSession, gamePlayer, playerQuest.getId(), questConfig.getId(),
                    questConfig.getQuestCode(), questConfig.getQuestName(), stateVersion,
                    "COINS", coinsBeforeReward, finalCoins, rewardSource);
            QuestOperationEvents.resource(currentSession, gamePlayer, playerQuest.getId(), questConfig.getId(),
                    questConfig.getQuestCode(), questConfig.getQuestName(), stateVersion,
                    "PRESTIGE", prestigeBeforeReward, finalPrestige, rewardSource);

            questUpdates.add(new QuestUpdateVO(
                    playerQuest.getId(),
                    questConfig.getId(),
                    questConfig.getQuestName(),
                    progress,
                    effectiveTargetCount,
                    status,
                    rewardCoins,
                    rewardPrestige,
                    rewardItemCount,
                    rewardItemNames
            ));

            if (completed) {
                questConfigMapper.insertQuestDiscardIgnore(
                        gameId,
                        questConfig.getId(),
                        QUEST_DISCARD_REASON_COMPLETED
                );
                String message = completedSuccessfully ? "quest completed" : "quest failed";
                insertActionLog(
                        gameId,
                        stateVersion,
                        gamePlayer.getId(),
                        GameConstants.ACTION_TYPE_QUEST_COMPLETED,
                        message
                );
                questLogs.add(message);
                QuestOperationEvents.lifecycle(currentSession, gamePlayer, playerQuest.getId(), questConfig.getId(),
                        questConfig.getQuestCode(), questConfig.getQuestName(), stateVersion,
                        GameEventTypes.QUEST_COMPLETED, completedSuccessfully ? "SUCCESS" : "FAILURE",
                        completedSuccessfully ? "TARGET_REACHED" : "FAILURE_RULE_COMPLETED");
                applyStorybookAfterQuestIfPresent(
                        gameId,
                        gamePlayer,
                        stateVersion,
                        questUpdates,
                        questLogs
                );
                // 完成后的附加判定可能完成另一张任务，不能用之前的本地值覆盖监听器的新奖励。
                GamePlayer latestAfterEffects = gamePlayerMapper.selectById(gamePlayer.getId());
                if (latestAfterEffects != null) {
                    finalCoins = safeInt(latestAfterEffects.getCoins());
                    finalPrestige = safeInt(latestAfterEffects.getPrestige());
                    currentSocialPoints = latestAfterEffects.getCurrentSocialPoints();
                }
                if (completedSuccessfully && QuestRewardEffectIds.IMMEDIATE_WIN.equals(questConfig.getRewardSpecialEffectId())) {
                    String finishMessage = gameSettlementService.finishGameImmediately(
                            gameId,
                            gamePlayer,
                            stateVersion,
                            "quest immediate win: " + questConfig.getQuestName()
                    );
                    if (finishMessage != null) {
                        questLogs.add(finishMessage);
                    }
                }
                if (!isTreasureQuest(questConfig)) {
                    QuestTriggerResult followerResult = triggerQuests(
                            gameId,
                            gamePlayer,
                            QuestTriggerTypes.QUEST_COMPLETED,
                            finalCoins,
                            finalPrestige,
                            currentSocialPoints,
                            stateVersion
                    );
                    finalCoins = followerResult.getCoinsAfter();
                    finalPrestige = followerResult.getPrestigeAfter();
                    questUpdates.addAll(followerResult.getQuestUpdates());
                    questLogs.addAll(followerResult.getLogs());
                }
            }
        }

        if (!containsTriggerType(questConfigs, QuestTriggerTypes.TREASURE_STATE_CHECK)) {
            QuestTriggerResult stateCheckResult = triggerTreasureStateChecks(
                    gameId,
                    gamePlayer,
                    finalCoins,
                    finalPrestige,
                    currentSocialPoints,
                    stateVersion
            );
            finalCoins = stateCheckResult.getCoinsAfter();
            finalPrestige = stateCheckResult.getPrestigeAfter();
            questUpdates.addAll(stateCheckResult.getQuestUpdates());
            questLogs.addAll(stateCheckResult.getLogs());
        }

        if (!questUpdates.isEmpty()) {
            gamePlayerMapper.updateCoinsPrestigeAndSocialPoints(
                    gamePlayer.getId(),
                    finalCoins,
                    finalPrestige,
                    currentSocialPoints
            );
        }

        return new QuestTriggerResult(finalCoins, finalPrestige, questUpdates, questLogs);
    }

    private QuestTriggerResult triggerTreasureStateChecks(Long gameId,
                                                          GamePlayer gamePlayer,
                                                          Integer coinsAfter,
                                                          Integer prestigeAfter,
                                                          Integer currentSocialPoints,
                                                          Long stateVersion) {
        List<QuestConfig> stateCheckQuests = questConfigMapper.selectEnabledByTriggerType(
                QuestTriggerTypes.TREASURE_STATE_CHECK
        );
        if (stateCheckQuests.isEmpty()) {
            return emptyResult(coinsAfter, prestigeAfter);
        }
        GamePlayer latestPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        GamePlayer statePlayer = latestPlayer == null ? gamePlayer : latestPlayer;
        if (coinsAfter != null) {
            statePlayer.setCoins(coinsAfter);
        }
        if (prestigeAfter != null) {
            statePlayer.setPrestige(prestigeAfter);
        }
        return triggerQuestConfigs(
                gameId,
                statePlayer,
                stateCheckQuests,
                coinsAfter,
                prestigeAfter,
                currentSocialPoints,
                stateVersion,
                null
        );
    }

    private boolean shouldSuppressCompletedQuestReward(Long gameId,
                                                       GamePlayer gamePlayer,
                                                       QuestConfig completedQuest) {
        return !isTreasureQuest(completedQuest)
                && hasActiveIncompleteQuest(gameId, gamePlayer.getId(), QUEST_MYSTERIOUS_SAVIOR);
    }

    private boolean shouldDoubleCompletedQuestReward(Long gameId,
                                                     GamePlayer gamePlayer,
                                                     QuestConfig completedQuest) {
        return !isTreasureQuest(completedQuest)
                && playerPartnerMapper.countActiveConsideredByGameAndPlayer(gameId, gamePlayer.getId()) <= 0
                && hasActiveIncompleteQuest(gameId, gamePlayer.getId(), QUEST_LURE_IN);
    }

    private boolean hasActiveIncompleteQuest(Long gameId, Long playerId, String questCode) {
        QuestConfig treasureQuest = questConfigMapper.selectByQuestCode(questCode);
        if (treasureQuest == null || treasureQuest.getId() == null) {
            return false;
        }
        PlayerQuest playerQuest = playerQuestMapper.selectByGamePlayerAndQuest(
                gameId,
                playerId,
                treasureQuest.getId()
        );
        return playerQuest != null
                && QUEST_STATUS_IN_PROGRESS.equals(playerQuest.getStatus())
                && safeInt(playerQuest.getProgress()) < safeInt(treasureQuest.getTargetCount());
    }

    private boolean isTreasureQuest(QuestConfig questConfig) {
        return questConfig != null && QUEST_POOL_TREASURE.equals(questConfig.getQuestPoolType());
    }

    private boolean containsTriggerType(List<QuestConfig> questConfigs, String triggerType) {
        if (questConfigs == null || triggerType == null) {
            return false;
        }
        for (QuestConfig questConfig : questConfigs) {
            if (questConfig != null && triggerType.equals(questConfig.getTriggerType())) {
                return true;
            }
        }
        return false;
    }

    private RewardDelta resolveDynamicReward(QuestConfig questConfig,
                                             PlayerQuest playerQuest,
                                             QuestRewardContext rewardContext) {
        int dynamicCoins = 0;
        int dynamicPrestige = 0;

        int coinPerSuccessfulCheck = safeInt(questConfig.getRewardCoinPerSuccessfulCheck());
        int prestigePerSuccessfulCheck = safeInt(questConfig.getRewardPrestigePerSuccessfulCheck());
        if ((coinPerSuccessfulCheck != 0 || prestigePerSuccessfulCheck != 0) && playerQuest != null) {
            int successCount = playerQuestCheckProgressMapper.countSuccessByPlayerQuest(playerQuest.getId());
            dynamicCoins += successCount * coinPerSuccessfulCheck;
            dynamicPrestige += successCount * prestigePerSuccessfulCheck;
        }

        if (rewardContext == null || rewardContext.getCheckFinalValue() == null) {
            return new RewardDelta(dynamicCoins, dynamicPrestige);
        }
        int coinPerMargin = safeInt(questConfig.getRewardCoinPerMargin());
        int prestigePerMargin = safeInt(questConfig.getRewardPrestigePerMargin());
        if (coinPerMargin == 0 && prestigePerMargin == 0) {
            return new RewardDelta(dynamicCoins, dynamicPrestige);
        }

        Integer rawBase = questConfig.getRewardMarginBase() == null
                ? rewardContext.getCheckDifficulty()
                : questConfig.getRewardMarginBase();
        if (rawBase == null) {
            return new RewardDelta(dynamicCoins, dynamicPrestige);
        }

        int margin = Math.max(0, rewardContext.getCheckFinalValue() - rawBase);
        if (questConfig.getRewardMarginCap() != null) {
            margin = Math.min(margin, Math.max(0, questConfig.getRewardMarginCap()));
        }
        if (margin <= 0) {
            return new RewardDelta(dynamicCoins, dynamicPrestige);
        }
        return new RewardDelta(dynamicCoins + margin * coinPerMargin, dynamicPrestige + margin * prestigePerMargin);
    }

    private int resolveNextProgress(Long gameId,
                                    PlayerQuest playerQuest,
                                    QuestConfig questConfig,
                                    QuestRewardContext rewardContext) {
        if (questConfig.getRequiredCheckFinalValue() != null
                && (rewardContext == null
                || rewardContext.getCheckFinalValue() == null
                || !questConfig.getRequiredCheckFinalValue().equals(rewardContext.getCheckFinalValue()))) {
            return safeInt(playerQuest.getProgress());
        }
        if (QuestProgressModes.CHECK_FINAL_VALUE_SUM.equals(questConfig.getProgressMode())) {
            int addedProgress = rewardContext == null ? 0 : safeInt(rewardContext.getCheckFinalValue());
            return Math.min(safeInt(playerQuest.getProgress()) + Math.max(0, addedProgress), questConfig.getTargetCount());
        }
        if (QuestProgressModes.CHECK_DICE_SUM.equals(questConfig.getProgressMode())) {
            int addedProgress = rewardContext == null ? 0 : safeInt(rewardContext.getCheckDice());
            if (hasText(questConfig.getRequiredSuccessAttributes())) {
                String attributeType = rewardContext == null ? null : rewardContext.getCheckAttributeType();
                String progressKey = resolveQuestCheckProgressKey(playerQuest, questConfig, attributeType);
                if (!isRequiredSuccessAttribute(questConfig.getRequiredSuccessAttributes(), progressKey)) {
                    return playerQuest.getProgress();
                }
                playerQuestCheckProgressMapper.insertIgnore(
                        gameId,
                        playerQuest.getId(),
                        progressKey,
                        1
                );
            }
            return Math.min(safeInt(playerQuest.getProgress()) + Math.max(0, addedProgress), questConfig.getTargetCount());
        }
        if (QuestProgressModes.RESOURCE_AMOUNT_SUM.equals(questConfig.getProgressMode())) {
            int addedProgress = rewardContext == null ? 0 : safeInt(rewardContext.getProgressAmount());
            return Math.min(safeInt(playerQuest.getProgress()) + Math.max(0, addedProgress), questConfig.getTargetCount());
        }
        if (QuestProgressModes.CHECK_ATTEMPT_COUNT.equals(questConfig.getProgressMode())) {
            String attributeType = rewardContext == null ? null : rewardContext.getCheckAttributeType();
            String progressKey = resolveQuestCheckProgressKey(playerQuest, questConfig, attributeType);
            if (!isRequiredSuccessAttribute(questConfig.getRequiredSuccessAttributes(), progressKey)) {
                return playerQuest.getProgress();
            }
            playerQuestCheckProgressMapper.insertIgnore(
                    gameId,
                    playerQuest.getId(),
                    progressKey,
                    Boolean.TRUE.equals(rewardContext.getCheckSuccess()) ? 1 : 0
            );
            return Math.min(playerQuestCheckProgressMapper.countByPlayerQuest(playerQuest.getId()), questConfig.getTargetCount());
        }
        if (QuestProgressModes.CHECK_ATTEMPT_SUCCESS_THRESHOLD.equals(questConfig.getProgressMode())) {
            String attributeType = rewardContext == null ? null : rewardContext.getCheckAttributeType();
            String progressKey = resolveQuestCheckProgressKey(playerQuest, questConfig, attributeType);
            if (!isRequiredSuccessAttribute(questConfig.getRequiredSuccessAttributes(), progressKey)) {
                return playerQuest.getProgress();
            }
            playerQuestCheckProgressMapper.insertIgnore(
                    gameId,
                    playerQuest.getId(),
                    progressKey,
                    Boolean.TRUE.equals(rewardContext.getCheckSuccess()) ? 1 : 0
            );
            return Math.min(playerQuestCheckProgressMapper.countSuccessByPlayerQuest(playerQuest.getId()), questConfig.getTargetCount());
        }
        if (QuestProgressModes.MOVE_STEP_COUNT.equals(questConfig.getProgressMode())) {
            GamePlayer latestPlayer = gamePlayerMapper.selectById(playerQuest.getPlayerId());
            int effectiveTargetCount = resolveEffectiveTargetCount(gameId, latestPlayer, questConfig);
            return Math.min(safeInt(playerQuest.getProgress()) + 1, effectiveTargetCount);
        }

        if (!hasText(questConfig.getRequiredSuccessAttributes())) {
            return Math.min(safeInt(playerQuest.getProgress()) + 1, questConfig.getTargetCount());
        }

        String attributeType = rewardContext == null ? null : rewardContext.getCheckAttributeType();
        String progressKey = resolveQuestCheckProgressKey(playerQuest, questConfig, attributeType);
        if (!isRequiredSuccessAttribute(questConfig.getRequiredSuccessAttributes(), progressKey)) {
            return playerQuest.getProgress();
        }

        playerQuestCheckProgressMapper.insertIgnore(
                gameId,
                playerQuest.getId(),
                progressKey,
                1
        );
        int completedAttributeCount = playerQuestCheckProgressMapper.countByPlayerQuest(playerQuest.getId());
        return Math.min(completedAttributeCount, questConfig.getTargetCount());
    }

    private boolean isRequiredSuccessAttribute(String requiredSuccessAttributes,
                                               String progressKey) {
        if (!hasText(requiredSuccessAttributes) || !hasText(progressKey)) {
            return false;
        }
        String normalizedProgressKey = progressKey.trim().toUpperCase();
        String[] requiredKeys = requiredSuccessAttributes.split(",");
        for (String requiredKey : requiredKeys) {
            String normalizedRequiredKey = requiredKey.trim().toUpperCase();
            if (normalizedProgressKey.equals(normalizedRequiredKey)) {
                return true;
            }
            if (!normalizedRequiredKey.contains("@")
                    && normalizedProgressKey.equals(normalizedRequiredKey)) {
                return true;
            }
        }
        return false;
    }

    private boolean isCompletionAttemptRequirementMet(PlayerQuest playerQuest,
                                                      QuestConfig questConfig) {
        if (playerQuest == null
                || questConfig == null
                || !QuestProgressModes.CHECK_DICE_SUM.equals(questConfig.getProgressMode())
                || !hasText(questConfig.getRequiredSuccessAttributes())) {
            return true;
        }
        int requiredAttemptCount = countRequiredKeys(questConfig.getRequiredSuccessAttributes());
        if (requiredAttemptCount <= 0) {
            return true;
        }
        return playerQuestCheckProgressMapper.countByPlayerQuest(playerQuest.getId()) >= requiredAttemptCount;
    }

    private boolean isFailureCompletion(PlayerQuest playerQuest, QuestConfig questConfig) {
        if (playerQuest == null
                || questConfig == null
                || !QuestProgressModes.CHECK_ATTEMPT_SUCCESS_THRESHOLD.equals(questConfig.getProgressMode())
                || !hasText(questConfig.getRequiredSuccessAttributes())) {
            return false;
        }
        int requiredAttemptCount = countRequiredKeys(questConfig.getRequiredSuccessAttributes());
        if (requiredAttemptCount <= 0) {
            return false;
        }
        return playerQuestCheckProgressMapper.countByPlayerQuest(playerQuest.getId()) >= requiredAttemptCount
                && safeInt(playerQuest.getProgress()) < safeInt(questConfig.getTargetCount());
    }

    private int countRequiredKeys(String requiredSuccessAttributes) {
        if (!hasText(requiredSuccessAttributes)) {
            return 0;
        }
        int count = 0;
        String[] requiredKeys = requiredSuccessAttributes.split(",");
        for (String requiredKey : requiredKeys) {
            if (hasText(requiredKey)) {
                count++;
            }
        }
        return count;
    }

    private String resolveQuestCheckProgressKey(PlayerQuest playerQuest,
                                                QuestConfig questConfig,
                                                String attributeType) {
        if (!hasText(attributeType)) {
            return null;
        }
        String normalizedAttribute = attributeType.trim().toUpperCase();
        if (!hasText(questConfig.getRequiredSuccessAttributes())) {
            return normalizedAttribute;
        }

        GamePlayer latestPlayer = gamePlayerMapper.selectById(playerQuest.getPlayerId());
        MapCell currentCell = latestPlayer == null ? null : mapCellMapper.selectById(latestPlayer.getCurrentCellId());
        String[] requiredKeys = questConfig.getRequiredSuccessAttributes().split(",");
        for (String requiredKey : requiredKeys) {
            String normalizedRequiredKey = requiredKey == null ? "" : requiredKey.trim().toUpperCase();
            if (!normalizedRequiredKey.startsWith(normalizedAttribute + "@")) {
                continue;
            }
            String requiredTag = normalizedRequiredKey.substring(normalizedRequiredKey.indexOf('@') + 1);
            if (hasInteractionTag(currentCell, requiredTag)) {
                return normalizedRequiredKey;
            }
        }
        return normalizedAttribute;
    }

    private boolean hasInteractionTag(MapCell cell, String expectedTag) {
        if (cell == null || !hasText(cell.getInteractionTags()) || !hasText(expectedTag)) {
            return false;
        }
        String[] tags = cell.getInteractionTags().split(",");
        for (String tag : tags) {
            if (expectedTag.trim().equalsIgnoreCase(tag.trim())) {
                return true;
            }
        }
        return false;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private boolean containsStayEndTurnQuest(List<QuestConfig> questConfigs) {
        for (QuestConfig questConfig : questConfigs) {
            if (QuestTriggerTypes.STAY_END_TURN.equals(questConfig.getTriggerType())) {
                return true;
            }
        }
        return false;
    }

    private boolean isAcceptedThisTurnStayQuest(PlayerQuest playerQuest,
                                                QuestConfig questConfig,
                                                GameSession currentSession) {
        return QuestTriggerTypes.STAY_END_TURN.equals(questConfig.getTriggerType())
                && currentSession != null
                && playerQuest.getAcceptedTurnSeq() != null
                && currentSession.getCurrentTurnSeq() != null
                && playerQuest.getAcceptedTurnSeq().equals(currentSession.getCurrentTurnSeq());
    }

    private boolean isWithinAcceptedTurnWindow(PlayerQuest playerQuest,
                                               QuestConfig questConfig,
                                               GameSession currentSession) {
        if (currentSession == null || currentSession.getCurrentTurnSeq() == null
                || playerQuest == null || playerQuest.getAcceptedTurnSeq() == null) {
            return true;
        }
        long turnsAfterAccept = currentSession.getCurrentTurnSeq() - playerQuest.getAcceptedTurnSeq();
        if (questConfig.getRequiredMinTurnsAfterAccept() != null
                && questConfig.getRequiredMinTurnsAfterAccept() > 0
                && turnsAfterAccept < questConfig.getRequiredMinTurnsAfterAccept()) {
            return false;
        }
        return questConfig.getRequiredMaxTurnsAfterAccept() == null
                || questConfig.getRequiredMaxTurnsAfterAccept() <= 0
                || turnsAfterAccept <= questConfig.getRequiredMaxTurnsAfterAccept();
    }

    private int resolveEffectiveTargetCount(Long gameId,
                                            GamePlayer gamePlayer,
                                            QuestConfig questConfig) {
        int targetCount = questConfig.getTargetCount() == null ? 0 : questConfig.getTargetCount();
        if (gamePlayer == null
                || !hasText(questConfig.getTargetCountDiscountAttributeType())
                || questConfig.getTargetCountDiscountBelowValue() == null
                || questConfig.getTargetCountDiscountValue() == null
                || questConfig.getTargetCountDiscountValue() <= 0) {
            return targetCount;
        }

        int attributeValue = resolveDiscountAttributeValue(
                gameId,
                gamePlayer,
                questConfig.getTargetCountDiscountAttributeType()
        );
        if (attributeValue < questConfig.getTargetCountDiscountBelowValue()) {
            return Math.max(1, targetCount - questConfig.getTargetCountDiscountValue());
        }
        return targetCount;
    }

    private int resolveDiscountAttributeValue(Long gameId,
                                              GamePlayer gamePlayer,
                                              String attributeType) {
        String normalizedAttribute = attributeType.trim().toUpperCase();
        if (ATTRIBUTE_MIND.equals(normalizedAttribute)) {
            return teamAttributeService.resolveLowestMind(
                    gameId,
                    gamePlayer.getId(),
                    gamePlayer.getInitialCharacterId()
            );
        }
        return teamAttributeService.resolveBestAttribute(
                gameId,
                gamePlayer.getId(),
                gamePlayer.getInitialCharacterId(),
                normalizedAttribute
        );
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private record RewardDelta(int coins, int prestige) {
        static RewardDelta none() {
            return new RewardDelta(0, 0);
        }

        boolean hasReward() {
            return coins != 0 || prestige != 0;
        }
    }

    private QuestTriggerResult emptyResult(Integer coinsAfter, Integer prestigeAfter) {
        return new QuestTriggerResult(
                coinsAfter == null ? 0 : coinsAfter,
                prestigeAfter == null ? 0 : prestigeAfter,
                Collections.emptyList(),
                Collections.emptyList()
        );
    }

    private void applyStorybookAfterQuestIfPresent(Long gameId,
                                                   GamePlayer gamePlayer,
                                                   Long stateVersion,
                                                   List<QuestUpdateVO> questUpdates,
                                                   List<String> questLogs) {
        if (playerItemMapper.countEquippedSpecialEffect(gameId, gamePlayer.getId(), EFFECT_STORYBOOK) <= 0) {
            return;
        }
        GameCheckResult checkResult = gameCheckService.performCheck(new GameCheckCommand(
                gameId,
                gamePlayer.getId(),
                gamePlayer.getInitialCharacterId(),
                gamePlayer.getCurrentCellId(),
                stateVersion,
                CHECK_SOURCE_STORYBOOK,
                ATTRIBUTE_MAGIC,
                STORYBOOK_DIFFICULTY,
                0
        ));
        if (checkResult.getCheckLog() == null || !Boolean.TRUE.equals(checkResult.getCheckLog().getSuccess())) {
            questLogs.add("Storybook magic check failed");
            return;
        }
        QuestAcceptResult acceptResult = questActionService.acceptFirstAvailableQuestIfPossible(gameId, gamePlayer, "STORYBOOK_AUTO_ACCEPT");
        if (acceptResult == null) {
            questLogs.add("Storybook magic check succeeded, but no quest could be accepted");
            return;
        }
        questUpdates.add(acceptResult.getQuestUpdate());
        questLogs.add("Storybook magic check succeeded: " + acceptResult.getMessage());
    }

    @Override
    @Transactional
    public QuestTriggerResult triggerArrivalQuestPoint(GameSession gameSession,
                                                       GamePlayer gamePlayer,
                                                       Long targetCellId,
                                                       Long stateVersion) {
        gamePlayer.setCurrentCellId(targetCellId);
        int coinsAfter = gamePlayer.getCoins() == null ? 0 : gamePlayer.getCoins();
        int prestigeAfter = gamePlayer.getPrestige() == null ? 0 : gamePlayer.getPrestige();
        int socialPoints = gamePlayer.getCurrentSocialPoints() == null ? 0 : gamePlayer.getCurrentSocialPoints();
        QuestPointConfig questPointConfig = questPointConfigMapper.selectEnabledByMapAndCell(
                gameSession.getMapConfigId(),
                targetCellId
        );

        if (questPointConfig == null) {
            return new QuestTriggerResult(
                    coinsAfter,
                    prestigeAfter,
                    Collections.emptyList(),
                    Collections.emptyList()
            );
        }

        List<QuestUpdateVO> questUpdates = new ArrayList<>();
        List<String> logs = new ArrayList<>();
        QuestTriggerResult arriveResult = triggerQuests(
                gameSession.getId(),
                gamePlayer,
                QuestTriggerTypes.ARRIVE_QUEST_POINT,
                coinsAfter,
                prestigeAfter,
                socialPoints,
                stateVersion
        );
        coinsAfter = arriveResult.getCoinsAfter();
        prestigeAfter = arriveResult.getPrestigeAfter();
        questUpdates.addAll(arriveResult.getQuestUpdates());
        logs.addAll(arriveResult.getLogs());

        if (playerPartnerMapper.countActiveConsideredByGameAndPlayer(gameSession.getId(), gamePlayer.getId()) > 0) {
            QuestTriggerResult partnerResult = triggerQuests(
                    gameSession.getId(),
                    gamePlayer,
                    QuestTriggerTypes.ARRIVE_QUEST_POINT_WITH_PARTNER,
                    coinsAfter,
                    prestigeAfter,
                    socialPoints,
                    stateVersion
            );
            coinsAfter = partnerResult.getCoinsAfter();
            prestigeAfter = partnerResult.getPrestigeAfter();
            questUpdates.addAll(partnerResult.getQuestUpdates());
            logs.addAll(partnerResult.getLogs());
        }

        return new QuestTriggerResult(coinsAfter, prestigeAfter, questUpdates, logs);
    }

    private void insertActionLog(Long gameId,
                                 Long stateVersion,
                                 Long playerId,
                                 String actionType,
                                 String message) {
        GameActionLog actionLog = new GameActionLog();
        actionLog.setGameId(gameId);
        actionLog.setStateVersion(stateVersion);
        actionLog.setPlayerId(playerId);
        actionLog.setActionType(actionType);
        actionLog.setMessage(message);
        gameActionLogMapper.insert(actionLog);
    }
}
