package com.ariaplume.es.quest.service.impl;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.effect.entity.PlayerEffectState;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.history.service.GameHistoryService;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.quest.constant.QuestProgressModes;
import com.ariaplume.es.quest.constant.QuestTriggerTypes;
import com.ariaplume.es.quest.entity.PlayerQuestDetail;
import com.ariaplume.es.quest.entity.QuestConfig;
import com.ariaplume.es.quest.entity.QuestPointConfig;
import com.ariaplume.es.quest.mapper.PlayerQuestMapper;
import com.ariaplume.es.quest.mapper.PlayerQuestCheckProgressMapper;
import com.ariaplume.es.quest.mapper.QuestConfigMapper;
import com.ariaplume.es.quest.mapper.QuestPointConfigMapper;
import com.ariaplume.es.quest.service.QuestCheckActionService;
import com.ariaplume.es.quest.service.QuestTerminationService;
import com.ariaplume.es.quest.service.result.QuestCheckActionResult;
import com.ariaplume.es.quest.vo.QuestCheckResultVO;
import com.ariaplume.es.rule.check.GameCheckService;
import com.ariaplume.es.rule.check.constant.CheckConstants;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import com.ariaplume.es.rule.check.util.CheckPayloadOptions;
import com.ariaplume.es.rule.check.vo.GameCheckResult;
import com.ariaplume.es.rule.check.vo.GameCheckPreparation;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import com.ariaplume.es.rule.condition.ConditionChecker;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.time.LocalDateTime;

@Service
public class QuestCheckActionServiceImpl implements QuestCheckActionService {

    private static final String DEFAULT_QUEST_CHECK_ATTRIBUTE = "SOCIAL";
    private static final int DEFAULT_QUEST_CHECK_DIFFICULTY = 5;
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String EFFECT_QUEST_FAIL_SKIP_TURN = "STEAL_JAIL_SKIP_TURN";
    private static final String QUEST_BABY_ALICORN_CARE = "OFFICIAL_QUEST_074";
    private static final String QUEST_COWBOY_COMPETITION = "OFFICIAL_QUEST_044";
    private static final String QUEST_STATUS_COMPLETED = "COMPLETED";
    private static final String QUEST_DISCARD_REASON_FAILED = "FAILED";
    private static final String RANDOM_ATTRIBUTE = "RANDOM";
    private static final String[] CHECK_ATTRIBUTES = {
            "STRENGTH", "SPEED", "SOCIAL", "MAGIC", "CHARM", "MIND"
    };
    private static final int PENDING_CHECK_TIMEOUT_SECONDS = 120;

    private final QuestPointConfigMapper questPointConfigMapper;
    private final PlayerQuestMapper playerQuestMapper;
    private final PlayerQuestCheckProgressMapper playerQuestCheckProgressMapper;
    private final QuestConfigMapper questConfigMapper;
    private final CharacterConfigMapper characterConfigMapper;
    private final GameCheckService gameCheckService;
    private final GamePlayerMapper gamePlayerMapper;
    private final GameSessionMapper gameSessionMapper;
    private final GameHistoryService gameHistoryService;
    private final MapCellMapper mapCellMapper;
    private final ConditionChecker conditionChecker;
    private final PlayerEffectStateMapper playerEffectStateMapper;
    private final PendingGameCheckMapper pendingGameCheckMapper;
    private final QuestTerminationService questTerminationService;

    public QuestCheckActionServiceImpl(QuestPointConfigMapper questPointConfigMapper,
                                       PlayerQuestMapper playerQuestMapper,
                                       PlayerQuestCheckProgressMapper playerQuestCheckProgressMapper,
                                       QuestConfigMapper questConfigMapper,
                                       CharacterConfigMapper characterConfigMapper,
                                       GameCheckService gameCheckService,
                                       GamePlayerMapper gamePlayerMapper,
                                       GameSessionMapper gameSessionMapper,
                                       GameHistoryService gameHistoryService,
                                       MapCellMapper mapCellMapper,
                                       ConditionChecker conditionChecker,
                                       PlayerEffectStateMapper playerEffectStateMapper,
                                       PendingGameCheckMapper pendingGameCheckMapper,
                                       QuestTerminationService questTerminationService) {
        this.questPointConfigMapper = questPointConfigMapper;
        this.playerQuestMapper = playerQuestMapper;
        this.playerQuestCheckProgressMapper = playerQuestCheckProgressMapper;
        this.questConfigMapper = questConfigMapper;
        this.characterConfigMapper = characterConfigMapper;
        this.gameCheckService = gameCheckService;
        this.gamePlayerMapper = gamePlayerMapper;
        this.gameSessionMapper = gameSessionMapper;
        this.gameHistoryService = gameHistoryService;
        this.mapCellMapper = mapCellMapper;
        this.conditionChecker = conditionChecker;
        this.playerEffectStateMapper = playerEffectStateMapper;
        this.pendingGameCheckMapper = pendingGameCheckMapper;
        this.questTerminationService = questTerminationService;
    }

    @Override
    @Transactional
    public PendingGameCheck createFullSocialCheck(Long gameId,
                                                  Long mapId,
                                                  GamePlayer gamePlayer,
                                                  Long stateVersion,
                                                  Map<String, Object> payload) {
        return createPendingQuestCheck(
                gameId,
                mapId,
                gamePlayer,
                stateVersion,
                payload,
                QuestTriggerTypes.FULL_SOCIAL_CHECK,
                CheckConstants.CHECK_SOURCE_QUEST_FULL_SOCIAL,
                true
        );
    }

    @Override
    @Transactional
    public PendingGameCheck createSocialCheck(Long gameId,
                                              Long mapId,
                                              GamePlayer gamePlayer,
                                              Long stateVersion,
                                              Map<String, Object> payload) {
        return createPendingQuestCheck(
                gameId,
                mapId,
                gamePlayer,
                stateVersion,
                payload,
                QuestTriggerTypes.SOCIAL_CHECK,
                CheckConstants.CHECK_SOURCE_QUEST_SOCIAL,
                false
        );
    }

    private PendingGameCheck createPendingQuestCheck(Long gameId,
                                                     Long mapId,
                                                     GamePlayer gamePlayer,
                                                     Long stateVersion,
                                                     Map<String, Object> payload,
                                                     String triggerType,
                                                     String checkSource,
                                                     boolean requireFullSocial) {
        QuestPointConfig questPointConfig = questPointConfigMapper.selectEnabledByMapAndCell(
                mapId,
                gamePlayer.getCurrentCellId()
        );
        if (questPointConfig == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "current cell is not a quest point");
        }

        CharacterConfig characterConfig = characterConfigMapper.selectById(gamePlayer.getInitialCharacterId());
        if (characterConfig == null) {
            throw new BusinessException(ErrorCode.CHARACTER_NOT_FOUND);
        }

        Long requestedQuestId = resolveOptionalQuestId(payload);
        PlayerQuestDetail questDetail = resolveMatchingQuest(
                gameId,
                gamePlayer,
                questPointConfig,
                triggerType,
                requestedQuestId
        );
        if (questDetail == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "no accepted quest check can be performed here");
        }

        String attributeType = resolveQuestCheckAttributeType(payload, questDetail.getCheckAttributeTypes());
        if (QUEST_BABY_ALICORN_CARE.equals(questDetail.getQuestCode())) {
            String rewardChoice = resolveOptionalString(payload, "rewardChoice");
            if (rewardChoice == null || !("PRESTIGE".equalsIgnoreCase(rewardChoice) || "COINS".equalsIgnoreCase(rewardChoice))) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "rewardChoice 必须为 PRESTIGE 或 COINS");
            }
        }
        ensureAttributeNotAlreadyCompleted(gamePlayer, questDetail, attributeType);

        int maxSocial = characterConfig.getAttrSocial() == null ? 0 : characterConfig.getAttrSocial();
        int currentSocial = gamePlayer.getCurrentSocialPoints() == null ? 0 : gamePlayer.getCurrentSocialPoints();
        if (requireFullSocial && currentSocial != maxSocial && !isContinuingAlreadyPaidFullSocialCheck(questDetail)) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "social points must be full");
        }

        int socialCost = resolveQuestCheckSocialCost(questDetail, maxSocial, requireFullSocial);
        if (currentSocial < socialCost) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "not enough social points");
        }
        int socialAfterCost = currentSocial - socialCost;
        gamePlayerMapper.updateSocialPoints(gamePlayer.getId(), socialAfterCost);

        int difficulty = resolveQuestCheckDifficulty(questDetail);
        boolean sweetiePaidRerollIfNeeded = !requireFullSocial
                && CheckPayloadOptions.sweetiePaidRerollIfNeeded(payload)
                && socialAfterCost >= 1;
        GameCheckPreparation preparation = gameCheckService.prepareCheck(new GameCheckCommand(
                gameId,
                gamePlayer.getId(),
                gamePlayer.getInitialCharacterId(),
                gamePlayer.getCurrentCellId(),
                stateVersion,
                checkSource,
                attributeType,
                difficulty,
                0
        ).withSweetiePaidRerollIfNeeded(sweetiePaidRerollIfNeeded));

        PendingGameCheck pendingCheck = new PendingGameCheck();
        pendingCheck.setGameId(gameId);
        pendingCheck.setPlayerId(gamePlayer.getId());
        pendingCheck.setUserId(gamePlayer.getUserId());
        pendingCheck.setPlayerQuestId(questDetail.getPlayerQuestId());
        pendingCheck.setQuestId(questDetail.getQuestId());
        pendingCheck.setQuestPointId(questPointConfig.getId());
        pendingCheck.setQuestPointCellId(questPointConfig.getCellId());
        GameSession gameSession = gameSessionMapper.selectById(gameId);
        pendingCheck.setTurnSeq(gameSession == null ? stateVersion : gameSession.getCurrentTurnSeq());
        pendingCheck.setStateVersion(stateVersion);
        pendingCheck.setActionType(requireFullSocial ? "QUEST_FULL_SOCIAL_CHECK" : "QUEST_SOCIAL_CHECK");
        pendingCheck.setTriggerType(triggerType);
        pendingCheck.setSourceType(checkSource);
        pendingCheck.setAttributeType(preparation.attributeType());
        pendingCheck.setAttributeValue(preparation.attributeValue());
        pendingCheck.setModifier(preparation.modifier());
        pendingCheck.setDifficulty(preparation.difficulty());
        pendingCheck.setDiceOverride(preparation.diceOverride());
        pendingCheck.setSocialCost(socialCost);
        pendingCheck.setRemainingSocial(resolveCurrentSocial(gamePlayer.getId(), socialAfterCost));
        pendingCheck.setAttemptNo(1);
        pendingCheck.setRollType("INITIAL");
        pendingCheck.setStatus("WAITING_ROLL");
        pendingCheck.setPaidRerollRequested(sweetiePaidRerollIfNeeded);
        pendingCheck.setContinueOnFailure(resolveBoolean(payload, "continueOnFailure"));
        pendingCheck.setRewardChoice(resolveOptionalString(payload, "rewardChoice"));
        pendingCheck.setFallbackUsed(false);
        pendingCheck.setExpiresAt(LocalDateTime.now().plusSeconds(PENDING_CHECK_TIMEOUT_SECONDS));
        pendingGameCheckMapper.insert(pendingCheck);
        return pendingCheck;
    }

    @Override
    @Transactional
    public QuestCheckActionResult settlePendingCheck(PendingGameCheck pendingCheck,
                                                     GamePlayer gamePlayer,
                                                     GameCheckResult checkResult) {
        PlayerQuestDetail questDetail = playerQuestMapper.selectInProgressDetailById(pendingCheck.getPlayerQuestId());
        QuestPointConfig questPointConfig = questPointConfigMapper.selectById(pendingCheck.getQuestPointId());
        if (questDetail == null || questPointConfig == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "pending quest check is no longer valid");
        }
        int remainingSocial = resolveCurrentSocial(gamePlayer.getId(), pendingCheck.getRemainingSocial());
        QuestCheckResultVO questCheck = new QuestCheckResultVO(
                questPointConfig.getId(), questPointConfig.getCellId(), questPointConfig.getPointName(),
                questDetail.getQuestId(), questDetail.getQuestName(), pendingCheck.getSocialCost(),
                remainingSocial, checkResult.getCheckLog()
        );
        boolean success = isQuestCheckSuccess(questDetail, checkResult);
        boolean terminatedCowboyQuest = handleCowboyFinalFailure(
                pendingCheck, gamePlayer, questDetail, checkResult, success);
        if (success) {
            GameSession gameSession = gameSessionMapper.selectById(pendingCheck.getGameId());
            if (gameSession != null) {
                gameHistoryService.recordCheckSuccess(
                        gameSession,
                        gamePlayer,
                        pendingCheck.getSourceType(),
                        pendingCheck.getStateVersion()
                );
            }
        } else {
            applyFailureSkipTurnsIfNeeded(pendingCheck.getGameId(), gamePlayer, questDetail);
        }
        String failureSuffix = terminatedCowboyQuest
                ? "; quest failed after all attribute checks and gained 3 coins"
                : "";
        String message = success
                ? "Player " + gamePlayer.getId() + " completed quest check: " + questDetail.getQuestName()
                : "Player " + gamePlayer.getId() + " failed quest check: " + questDetail.getQuestName() + failureSuffix;
        boolean progressEligible = success
                || QuestProgressModes.CHECK_FINAL_VALUE_SUM.equals(questDetail.getProgressMode())
                || QuestProgressModes.CHECK_DICE_SUM.equals(questDetail.getProgressMode())
                || QuestProgressModes.CHECK_ATTEMPT_COUNT.equals(questDetail.getProgressMode())
                || QuestProgressModes.CHECK_ATTEMPT_SUCCESS_THRESHOLD.equals(questDetail.getProgressMode());
        return new QuestCheckActionResult(
                questCheck,
                questDetail.getQuestId(),
                checkResult.getResultType(),
                success,
                progressEligible,
                remainingSocial,
                message
        );
    }

    private boolean handleCowboyFinalFailure(PendingGameCheck pendingCheck,
                                              GamePlayer gamePlayer,
                                              PlayerQuestDetail questDetail,
                                              GameCheckResult checkResult,
                                              boolean currentSuccess) {
        if (questDetail == null || !QUEST_COWBOY_COMPETITION.equals(questDetail.getQuestCode())) {
            return false;
        }
        String progressKey = resolveQuestCheckProgressKey(
                gamePlayer, questDetail, pendingCheck.getAttributeType());
        playerQuestCheckProgressMapper.insertIgnore(
                pendingCheck.getGameId(), questDetail.getPlayerQuestId(), progressKey,
                currentSuccess ? 1 : 0);
        int attemptCount = playerQuestCheckProgressMapper.countByPlayerQuest(questDetail.getPlayerQuestId());
        int successCount = playerQuestCheckProgressMapper.countSuccessByPlayerQuest(questDetail.getPlayerQuestId());
        int requiredAttemptCount = questDetail.getRequiredSuccessAttributes() == null
                ? 0
                : (int) java.util.Arrays.stream(questDetail.getRequiredSuccessAttributes().split(","))
                .filter(value -> value != null && !value.isBlank())
                .count();
        int successTarget = questDetail.getTargetCount() == null ? 0 : questDetail.getTargetCount();
        if (requiredAttemptCount <= 0 || attemptCount < requiredAttemptCount || successCount >= successTarget) {
            return false;
        }
        questTerminationService.terminate(
                pendingCheck.getGameId(), gamePlayer, questDetail, 0, 3,
                QUEST_DISCARD_REASON_FAILED, "check-failure-" + pendingCheck.getId(),
                pendingCheck.getStateVersion(), "SYSTEM",
                new com.ariaplume.es.quest.service.QuestTerminationService.TerminationContext(
                        pendingCheck.getActionType(), 1, pendingCheck.getId()));
        return true;
    }

    private PlayerQuestDetail resolveMatchingQuest(Long gameId,
                                                   GamePlayer gamePlayer,
                                                   QuestPointConfig questPointConfig,
                                                   String triggerType,
                                                   Long requestedQuestId) {
        if (requestedQuestId != null) {
            PlayerQuestDetail questDetail = playerQuestMapper.selectInProgressDetailByTriggerType(
                    gameId,
                    gamePlayer.getId(),
                    triggerType,
                    requestedQuestId
            );
            return isMatchingQuest(gamePlayer, questPointConfig, triggerType, questDetail) ? questDetail : null;
        }

        List<PlayerQuestDetail> questDetails = playerQuestMapper.selectAcceptedDetailsByGameAndPlayer(
                gameId,
                gamePlayer.getId()
        );
        for (PlayerQuestDetail questDetail : questDetails) {
            if (isMatchingQuest(gamePlayer, questPointConfig, triggerType, questDetail)) {
                return questDetail;
            }
        }
        return null;
    }

    private boolean isMatchingQuest(GamePlayer gamePlayer,
                                    QuestPointConfig questPointConfig,
                                    String triggerType,
                                    PlayerQuestDetail questDetail) {
        if (questDetail == null || !triggerType.equals(questDetail.getTriggerType())) {
            return false;
        }
        if (questDetail.getRequiredCellId() != null
                && !questDetail.getRequiredCellId().equals(gamePlayer.getCurrentCellId())) {
            return false;
        }
        MapCell currentCell = mapCellMapper.selectById(gamePlayer.getCurrentCellId());
        if (hasText(questDetail.getRequiredCellTag()) && !hasInteractionTag(currentCell, questDetail.getRequiredCellTag())) {
            return false;
        }
        if (hasText(questDetail.getRequiredQuestPointCode())
                && (!hasText(questPointConfig.getPointCode())
                || !questDetail.getRequiredQuestPointCode().equalsIgnoreCase(questPointConfig.getPointCode()))) {
            return false;
        }
        QuestConfig questConfig = questConfigMapper.selectById(questDetail.getQuestId());
        return questConfig != null
                && conditionChecker.checkQuest(
                gamePlayer,
                questConfig,
                gamePlayer.getCurrentSocialPoints()
        ).isPassed();
    }

    private int resolveQuestCheckSocialCost(PlayerQuestDetail questDetail,
                                            int maxSocial,
                                            boolean requireFullSocial) {
        if (requireFullSocial) {
            if (isContinuingAlreadyPaidFullSocialCheck(questDetail)) {
                return 0;
            }
            return maxSocial;
        }
        int socialCost = questDetail.getRequiredSocialCost() == null ? 0 : questDetail.getRequiredSocialCost();
        return socialCost <= 0 ? 1 : socialCost;
    }

    private boolean isContinuingAlreadyPaidFullSocialCheck(PlayerQuestDetail questDetail) {
        return questDetail != null
                && (QuestProgressModes.CHECK_ATTEMPT_COUNT.equals(questDetail.getProgressMode())
                || QuestProgressModes.CHECK_ATTEMPT_SUCCESS_THRESHOLD.equals(questDetail.getProgressMode())
                || QuestProgressModes.CHECK_DICE_SUM.equals(questDetail.getProgressMode()))
                && hasText(questDetail.getAttemptedAttributes());
    }

    private int resolveCurrentSocial(Long playerId, int fallbackSocial) {
        GamePlayer latestPlayer = gamePlayerMapper.selectById(playerId);
        if (latestPlayer == null || latestPlayer.getCurrentSocialPoints() == null) {
            return fallbackSocial;
        }
        return latestPlayer.getCurrentSocialPoints();
    }

    private Long resolveOptionalQuestId(Map<String, Object> payload) {
        if (payload == null || !payload.containsKey("questId")) {
            return null;
        }

        Object rawQuestId = payload.get("questId");
        if (rawQuestId instanceof Number number) {
            return number.longValue();
        }
        if (rawQuestId instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text);
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "questId must be a number");
            }
        }
        return null;
    }

    private boolean resolveBoolean(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            return false;
        }
        Object rawValue = payload.get(key);
        if (rawValue instanceof Boolean bool) {
            return bool;
        }
        if (rawValue instanceof Number number) {
            return number.intValue() != 0;
        }
        return rawValue != null && "true".equalsIgnoreCase(rawValue.toString().trim());
    }

    private String resolveOptionalString(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key) || payload.get(key) == null) {
            return null;
        }
        String value = String.valueOf(payload.get(key)).trim();
        return value.isEmpty() ? null : value;
    }

    private void ensureAttributeNotAlreadyCompleted(GamePlayer gamePlayer,
                                                    PlayerQuestDetail questDetail,
                                                    String attributeType) {
        if (!hasText(questDetail.getRequiredSuccessAttributes()) || !hasText(attributeType)) {
            return;
        }
        String progressKey = resolveQuestCheckProgressKey(gamePlayer, questDetail, attributeType);
        if (playerQuestCheckProgressMapper.countByPlayerQuestAndAttribute(
                questDetail.getPlayerQuestId(),
                progressKey
        ) > 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "quest attribute already completed");
        }
    }

    private String resolveQuestCheckAttributeType(Map<String, Object> payload, String allowedAttributeTypes) {
        if (isRandomAttributeQuest(allowedAttributeTypes)) {
            return randomCheckAttribute();
        }
        String[] allowedAttributes = resolveAllowedAttributes(allowedAttributeTypes);
        if (payload == null || !payload.containsKey("attributeType")) {
            return allowedAttributes[0];
        }
        Object rawAttributeType = payload.get("attributeType");
        if (rawAttributeType instanceof String text && !text.isBlank()) {
            String requestedAttribute = text.trim().toUpperCase();
            for (String allowedAttribute : allowedAttributes) {
                if (allowedAttribute.equals(requestedAttribute)) {
                    return requestedAttribute;
                }
            }
            throw new BusinessException(ErrorCode.PARAM_INVALID, "attributeType is not allowed by this quest");
        }

        return allowedAttributes[0];
    }

    private String[] resolveAllowedAttributes(String allowedAttributeTypes) {
        if (allowedAttributeTypes == null || allowedAttributeTypes.isBlank()) {
            return new String[]{DEFAULT_QUEST_CHECK_ATTRIBUTE};
        }
        String[] rawAttributes = allowedAttributeTypes.split(",");
        java.util.List<String> normalized = new java.util.ArrayList<>();
        for (String rawAttribute : rawAttributes) {
            String attribute = rawAttribute == null ? "" : rawAttribute.trim().toUpperCase();
            if (!attribute.isBlank()) {
                normalized.add(attribute);
            }
        }
        if (normalized.isEmpty()) {
            return new String[]{DEFAULT_QUEST_CHECK_ATTRIBUTE};
        }
        return normalized.toArray(new String[0]);
    }

    private boolean isRandomAttributeQuest(String allowedAttributeTypes) {
        if (!hasText(allowedAttributeTypes)) {
            return false;
        }
        String[] attributes = allowedAttributeTypes.split(",");
        for (String attribute : attributes) {
            if (RANDOM_ATTRIBUTE.equalsIgnoreCase(attribute.trim())) {
                return true;
            }
        }
        return false;
    }

    private int resolveQuestCheckDifficulty(PlayerQuestDetail questDetail) {
        return questDetail.getDifficultyLevel() == null
                ? DEFAULT_QUEST_CHECK_DIFFICULTY
                : questDetail.getDifficultyLevel();
    }

    private boolean isQuestCheckSuccess(PlayerQuestDetail questDetail,
                                        GameCheckResult checkResult) {
        if (checkResult == null || checkResult.getCheckLog() == null
                || !Boolean.TRUE.equals(checkResult.getCheckLog().getSuccess())) {
            return false;
        }
        return questDetail.getRequiredCheckFinalValue() == null
                || questDetail.getRequiredCheckFinalValue().equals(checkResult.getCheckLog().getFinalValue());
    }

    private String resolveQuestCheckProgressKey(GamePlayer gamePlayer,
                                                PlayerQuestDetail questDetail,
                                                String attributeType) {
        String normalizedAttribute = attributeType.trim().toUpperCase();
        if (!hasText(questDetail.getRequiredSuccessAttributes())) {
            return normalizedAttribute;
        }

        MapCell currentCell = mapCellMapper.selectById(gamePlayer.getCurrentCellId());
        String[] requiredKeys = questDetail.getRequiredSuccessAttributes().split(",");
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

    private String randomCheckAttribute() {
        return CHECK_ATTRIBUTES[ThreadLocalRandom.current().nextInt(CHECK_ATTRIBUTES.length)];
    }

    private void applyFailureSkipTurnsIfNeeded(Long gameId,
                                               GamePlayer gamePlayer,
                                               PlayerQuestDetail questDetail) {
        int failureSkipTurns = questDetail.getFailureSkipTurns() == null
                ? 0
                : questDetail.getFailureSkipTurns();
        if (failureSkipTurns <= 0) {
            return;
        }
        GameSession gameSession = gameSessionMapper.selectById(gameId);
        if (gameSession == null) {
            return;
        }

        PlayerEffectState effectState = new PlayerEffectState();
        effectState.setGameId(gameId);
        effectState.setSourcePlayerId(gamePlayer.getId());
        effectState.setTargetPlayerId(gamePlayer.getId());
        effectState.setSpecialEffectId(EFFECT_QUEST_FAIL_SKIP_TURN);
        effectState.setStatus(STATUS_ACTIVE);
        effectState.setStartRound(gameSession.getCurrentRound());
        effectState.setStartTurnSeq(gameSession.getCurrentTurnSeq() == null
                ? 1L
                : gameSession.getCurrentTurnSeq());
        effectState.setRemainingTriggerCount(failureSkipTurns);
        playerEffectStateMapper.insert(effectState);
    }

    private boolean hasInteractionTag(MapCell cell, String expectedTag) {
        if (cell == null || !hasText(cell.getInteractionTags()) || !hasText(expectedTag)) {
            return false;
        }
        String normalizedExpectedTag = expectedTag.trim();
        String[] tags = cell.getInteractionTags().split(",");
        for (String tag : tags) {
            if (normalizedExpectedTag.equalsIgnoreCase(tag.trim())) {
                return true;
            }
        }
        return false;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
