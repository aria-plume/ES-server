package com.ariaplume.es.investigation.service.impl;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.mapper.GameCheckLogMapper;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.investigation.action.InvestigationOperationEvents;
import com.ariaplume.es.investigation.entity.InvestigationConfig;
import com.ariaplume.es.investigation.service.InvestigationActionService;
import com.ariaplume.es.investigation.service.InvestigationCardDeckService;
import com.ariaplume.es.investigation.service.InvestigationPointService;
import com.ariaplume.es.investigation.service.InvestigationRewardService;
import com.ariaplume.es.investigation.service.InvestigationSocialCostService;
import com.ariaplume.es.investigation.service.result.InvestigationActionResult;
import com.ariaplume.es.investigation.service.result.InvestigationRewardResult;
import com.ariaplume.es.investigation.service.result.InvestigationSocialCost;
import com.ariaplume.es.investigation.vo.InvestigationCardVO;
import com.ariaplume.es.investigation.vo.InvestigationResultVO;
import com.ariaplume.es.partner.constant.PartnerSkillEffectIds;
import com.ariaplume.es.partner.mapper.PartnerSkillMapper;
import com.ariaplume.es.quest.constant.QuestTriggerTypes;
import com.ariaplume.es.quest.entity.QuestConfig;
import com.ariaplume.es.quest.mapper.QuestConfigMapper;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.quest.vo.QuestUpdateVO;
import com.ariaplume.es.rule.check.GameCheckService;
import com.ariaplume.es.rule.check.constant.CheckConstants;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import com.ariaplume.es.rule.check.util.CheckPayloadOptions;
import com.ariaplume.es.rule.check.vo.GameCheckResult;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.Map;
import java.util.Set;

@Service
public class InvestigationActionServiceImpl implements InvestigationActionService {

    private static final int INVESTIGATION_CARD_EQUIVALENT_PRESTIGE = 4;
    private static final int SHINING_TWILIGHT_INVESTIGATION_PRESTIGE = 2;
    private static final int STARSWIRL_PRESTIGE_REWARD = 5;
    private static final int STARSWIRL_COINS_REWARD = 10;
    private static final String QUEST_FRIENDSHIP_AMBASSADOR = "OFFICIAL_QUEST_069";
    private static final String DEFAULT_ATTRIBUTE_TYPE = "SOCIAL";
    private static final String PARTNER_TWILIGHT_SPARKLE = "TWILIGHT_SPARKLE";
    private static final String STARSWIRL_CHOICE_CARD = "CARD";
    private static final String STARSWIRL_CHOICE_PRESTIGE = "PRESTIGE";
    private static final String STARSWIRL_CHOICE_COINS = "COINS";
    private static final Set<String> ATTRIBUTE_TYPES = Set.of(
            "STRENGTH",
            "SPEED",
            "SOCIAL",
            "CHARM",
            "MAGIC",
            "MIND"
    );

    private final CharacterConfigMapper characterConfigMapper;
    private final GameCheckService gameCheckService;
    private final GamePlayerMapper gamePlayerMapper;
    private final GameSessionMapper gameSessionMapper;
    private final InvestigationCardDeckService investigationCardDeckService;
    private final InvestigationRewardService investigationRewardService;
    private final PartnerSkillMapper partnerSkillMapper;
    private final InvestigationSocialCostService investigationSocialCostService;
    private final InvestigationPointService investigationPointService;
    private final QuestTriggerService questTriggerService;
    private final QuestConfigMapper questConfigMapper;
    private final GameCheckLogMapper checkLogs;

    public InvestigationActionServiceImpl(CharacterConfigMapper characterConfigMapper,
                                          GameCheckService gameCheckService,
                                          GamePlayerMapper gamePlayerMapper,
                                          GameSessionMapper gameSessionMapper,
                                          InvestigationCardDeckService investigationCardDeckService,
                                          InvestigationRewardService investigationRewardService,
                                          PartnerSkillMapper partnerSkillMapper,
                                          InvestigationSocialCostService investigationSocialCostService,
                                          InvestigationPointService investigationPointService,
                                          QuestTriggerService questTriggerService,
                                          QuestConfigMapper questConfigMapper,
                                          GameCheckLogMapper checkLogs) {
        this.characterConfigMapper = characterConfigMapper;
        this.gameCheckService = gameCheckService;
        this.gamePlayerMapper = gamePlayerMapper;
        this.gameSessionMapper = gameSessionMapper;
        this.investigationCardDeckService = investigationCardDeckService;
        this.investigationRewardService = investigationRewardService;
        this.partnerSkillMapper = partnerSkillMapper;
        this.investigationSocialCostService = investigationSocialCostService;
        this.investigationPointService = investigationPointService;
        this.questTriggerService = questTriggerService;
        this.questConfigMapper = questConfigMapper;
        this.checkLogs = checkLogs;
    }

    @Override
    public InvestigationActionResult investigate(Long gameId,
                                                 Long mapId,
                                                 GamePlayer gamePlayer,
                                                 Long stateVersion,
                                                 Map<String, Object> payload) {
        InvestigationConfig investigationConfig = investigationPointService.resolveInvestigationPoint(gamePlayer);
        if (investigationConfig == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "current cell is not an investigation point");
        }

        CharacterConfig characterConfig = characterConfigMapper.selectById(gamePlayer.getInitialCharacterId());
        if (characterConfig == null) {
            throw new BusinessException(ErrorCode.CHARACTER_NOT_FOUND);
        }

        InvestigationSocialCost socialCost = investigationSocialCostService.resolveCost(gamePlayer, characterConfig);
        if (!investigationSocialCostService.canPay(gamePlayer, socialCost)) {
            throw new BusinessException(
                    ErrorCode.RESOURCE_NOT_ENOUGH,
                    investigationSocialCostService.unavailableReason(socialCost)
            );
        }

        String attributeType = resolveAttributeType(payload);
        boolean sweetiePaidRerollIfNeeded = CheckPayloadOptions.sweetiePaidRerollIfNeeded(payload)
                && safeInt(gamePlayer.getCurrentSocialPoints()) >= socialCostValue(socialCost) + 1;
        GameCheckResult checkResult = gameCheckService.performCheck(new GameCheckCommand(
                gameId,
                gamePlayer.getId(),
                gamePlayer.getInitialCharacterId(),
                gamePlayer.getCurrentCellId(),
                stateVersion,
                CheckConstants.CHECK_SOURCE_INVESTIGATION,
                attributeType,
                investigationConfig.getDifficulty(),
                0
        ).withSweetiePaidRerollIfNeeded(sweetiePaidRerollIfNeeded));

        boolean success = Boolean.TRUE.equals(checkResult.getCheckLog().getSuccess());
        int socialCostValue = socialCost.socialCost() == null ? 0 : socialCost.socialCost();
        GamePlayer latestAfterCheck = requireLatestPlayer(gamePlayer);
        int currentSocialAfterCheck = safeInt(latestAfterCheck.getCurrentSocialPoints());
        int remainingSocial = Math.max(0, currentSocialAfterCheck - socialCostValue);
        GameSession gameSession = gameSessionMapper.selectById(gameId);
        if (gameSession == null) throw new IllegalStateException("调查对局状态缺失");
        if (currentSocialAfterCheck != remainingSocial
                && gamePlayerMapper.updateSocialPoints(gamePlayer.getId(), remainingSocial) != 1) {
            throw new IllegalStateException("调查社交费用写入失败");
        }
        InvestigationOperationEvents.resource(gameSession, gamePlayer, "SOCIAL", currentSocialAfterCheck,
                remainingSocial, "INVESTIGATION_COST", null);
        var finalLog = checkLogs.selectLatestByContext(gameId, gamePlayer.getId(), stateVersion,
                CheckConstants.CHECK_SOURCE_INVESTIGATION);
        if (finalLog == null || finalLog.getId() == null
                || !checkResult.getCheckLog().getFinalValue().equals(finalLog.getFinalValue())
                || !checkResult.getCheckLog().getAttributeType().equals(finalLog.getAttributeType())) {
            throw new IllegalStateException("调查最终判定记录缺失或不一致");
        }
        var fact = new java.util.LinkedHashMap<String, Object>();
        fact.put("source", CheckConstants.CHECK_SOURCE_INVESTIGATION);
        fact.put("cellId", gamePlayer.getCurrentCellId());
        fact.put("investigationPointId", investigationConfig.getId());
        fact.put("checkLogId", finalLog.getId()); fact.put("attributeType", finalLog.getAttributeType());
        fact.put("dice", finalLog.getDice()); fact.put("attributeValue", finalLog.getAttributeValue());
        fact.put("modifier", finalLog.getModifier()); fact.put("difficulty", finalLog.getDifficulty());
        fact.put("finalValue", finalLog.getFinalValue()); fact.put("success", success);
        InvestigationOperationEvents.record(gameSession, gamePlayer, stateVersion,
                success ? GameEventTypes.INVESTIGATION_SUCCESS : GameEventTypes.INVESTIGATION_FAILED,
                "INVESTIGATION_POINT", investigationConfig.getId(), investigationConfig.getPointCode(),
                investigationConfig.getPointName(), "CHECK", finalLog.getId(), CheckConstants.CHECK_SOURCE_INVESTIGATION,
                success ? "SUCCESS" : "FAILURE", "INVESTIGATION_RESULT", null, fact);
        InvestigationCardVO drawnCard = null;
        InvestigationRewardResult rewardResult = new InvestigationRewardResult(false, null);
        QuestTriggerResult questTriggerResult = new QuestTriggerResult(
                gamePlayer.getCoins(),
                gamePlayer.getPrestige(),
                Collections.emptyList(),
                Collections.emptyList()
        );
        if (success) {
            if (gameSession != null) {
                // 成功调查历史复用上面的结构化事实；通用成功判定历史仍保留原唯一入口。
                InvestigationOperationEvents.record(gameSession, gamePlayer, stateVersion, GameEventTypes.CHECK_SUCCESS,
                        "CHECK_SOURCE", null, CheckConstants.CHECK_SOURCE_INVESTIGATION,
                        CheckConstants.CHECK_SOURCE_INVESTIGATION, "CHECK", finalLog.getId(),
                        CheckConstants.CHECK_SOURCE_INVESTIGATION, "SUCCESS", "CHECK_RESULT", null, fact);
                GamePlayer rewardBase = requireLatestPlayer(gamePlayer);
                questTriggerResult = questTriggerService.triggerQuests(
                        gameId,
                        rewardBase,
                        QuestTriggerTypes.INVESTIGATION_SUCCESS,
                        rewardBase.getCoins(),
                        rewardBase.getPrestige(),
                        rewardBase.getCurrentSocialPoints(),
                        stateVersion
                );
                if (shouldSuppressInvestigationReward(questTriggerResult)) {
                    rewardResult = new InvestigationRewardResult(
                            true,
                            "Friendship Ambassador: investigation success counted for the treasure quest, no treasure card drawn"
                    );
                } else {
                    drawnCard = investigationCardDeckService.drawCard(gameId, gamePlayer.getId());
                }
                if (drawnCard != null && hasStarswirlInvestigationChoice(gameId, gamePlayer.getId())) {
                    rewardResult = new InvestigationRewardResult(
                            false,
                            "Starswirl: resolve pending card with starswirlReward=CARD, PRESTIGE, or COINS"
                    );
                } else if (drawnCard != null) {
                    rewardResult = investigationRewardService.resolveReward(gameSession, requireLatestPlayer(gamePlayer), drawnCard);
                    if (rewardResult.isResolved() && drawnCard != null) {
                        investigationCardDeckService.markResolved(drawnCard.getGameCardId(), gamePlayer.getId());
                    }
                }
            }
        }
        String partnerBonusMessage = applyShiningTwilightInvestigationBonus(gameId, gamePlayer, success);
        remainingSocial = safeInt(requireLatestPlayer(gamePlayer).getCurrentSocialPoints());
        String rewardMessage = appendMessage(rewardResult.getMessage(), partnerBonusMessage);

        InvestigationResultVO investigation = new InvestigationResultVO(
                investigationConfig.getId(),
                investigationConfig.getCellId(),
                investigationConfig.getPointName(),
                socialCostValue,
                remainingSocial,
                success,
                success ? INVESTIGATION_CARD_EQUIVALENT_PRESTIGE : 0,
                drawnCard,
                rewardResult.isResolved(),
                rewardMessage,
                checkResult.getCheckLog()
        );
        String message;
        if (success && drawnCard != null && rewardMessage != null) {
            message = "investigation succeeded: " + investigationConfig.getPointName()
                    + ", drew " + drawnCard.getCardName()
                    + ", " + rewardMessage;
        } else if (success && drawnCard != null) {
            message = "investigation succeeded: " + investigationConfig.getPointName()
                    + ", drew " + drawnCard.getCardName();
        } else if (success && partnerBonusMessage != null) {
            message = "investigation succeeded: " + investigationConfig.getPointName()
                    + ", " + partnerBonusMessage;
        } else if (success) {
            message = "investigation succeeded: " + investigationConfig.getPointName()
                    + ", but investigation deck is empty";
        } else {
            message = "investigation failed: " + investigationConfig.getPointName();
        }
        return new InvestigationActionResult(
                investigation,
                checkResult.getResultType(),
                remainingSocial,
                message,
                questTriggerResult.getQuestUpdates(),
                questTriggerResult.getLogs()
        );
    }

    @Override
    public InvestigationActionResult resolvePendingCard(GameSession gameSession,
                                                        GamePlayer gamePlayer,
                                                        Map<String, Object> payload) {
        Long gameCardId = resolveOptionalGameCardId(payload);
        InvestigationCardVO pendingCard = investigationCardDeckService.getPendingCard(
                gameSession.getId(),
                gamePlayer.getId(),
                gameCardId
        );
        if (pendingCard == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "no pending investigation card");
        }

        String starswirlReward = resolveStarswirlReward(payload);
        InvestigationRewardResult rewardResult;
        if (isStarswirlAlternativeReward(starswirlReward)) {
            rewardResult = resolveStarswirlAlternativeReward(gameSession, gamePlayer, pendingCard, starswirlReward);
        } else {
            rewardResult = investigationRewardService.resolveReward(
                    gameSession,
                    requireLatestPlayer(gamePlayer),
                    pendingCard
            );
        }
        if (rewardResult.isResolved()) {
            if (isStarswirlAlternativeReward(starswirlReward)) {
                investigationCardDeckService.discardPendingCard(pendingCard.getGameCardId(), gamePlayer.getId());
            } else {
                investigationCardDeckService.markResolved(pendingCard.getGameCardId(), gamePlayer.getId());
            }
            investigationCardDeckService.discardOtherPendingCards(
                    gameSession.getId(),
                    gamePlayer.getId(),
                    pendingCard.getGameCardId()
            );
        }

        InvestigationResultVO investigation = new InvestigationResultVO(
                null,
                gamePlayer.getCurrentCellId(),
                null,
                0,
                requireLatestPlayer(gamePlayer).getCurrentSocialPoints(),
                true,
                0,
                pendingCard,
                rewardResult.isResolved(),
                rewardResult.getMessage(),
                null
        );
        String message = rewardResult.isResolved()
                ? "resolved pending investigation card: " + pendingCard.getCardName()
                : "pending investigation card is not resolved: " + pendingCard.getCardName()
                + ", " + rewardResult.getMessage();
        return new InvestigationActionResult(
                investigation,
                rewardResult.isResolved()
                        ? GameConstants.RESULT_TYPE_INVESTIGATION_CARD_RESOLVED
                        : GameConstants.RESULT_TYPE_INVESTIGATION_CARD_PENDING,
                safeInt(requireLatestPlayer(gamePlayer).getCurrentSocialPoints()),
                message
        );
    }

    private Long resolveOptionalGameCardId(Map<String, Object> payload) {
        if (payload == null || !payload.containsKey("gameCardId")) {
            return null;
        }

        Object rawValue = payload.get("gameCardId");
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
        throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid action");
    }

    private String resolveStarswirlReward(Map<String, Object> payload) {
        String reward = resolveText(payload, "starswirlReward");
        if (reward == null) {
            reward = resolveText(payload, "reward");
        }
        if (reward == null) {
            reward = resolveText(payload, "choice");
        }
        if (reward == null || STARSWIRL_CHOICE_CARD.equals(reward)) {
            return STARSWIRL_CHOICE_CARD;
        }
        if (STARSWIRL_CHOICE_PRESTIGE.equals(reward) || STARSWIRL_CHOICE_COINS.equals(reward)) {
            return reward;
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "starswirlReward must be CARD, PRESTIGE, or COINS");
    }

    private boolean isStarswirlAlternativeReward(String starswirlReward) {
        return STARSWIRL_CHOICE_PRESTIGE.equals(starswirlReward) || STARSWIRL_CHOICE_COINS.equals(starswirlReward);
    }

    private boolean shouldSuppressInvestigationReward(QuestTriggerResult questTriggerResult) {
        if (questTriggerResult == null || questTriggerResult.getQuestUpdates() == null) {
            return false;
        }
        QuestConfig questConfig = questConfigMapper.selectByQuestCode(QUEST_FRIENDSHIP_AMBASSADOR);
        if (questConfig == null || questConfig.getId() == null) {
            return false;
        }
        for (QuestUpdateVO questUpdate : questTriggerResult.getQuestUpdates()) {
            if (questConfig.getId().equals(questUpdate.getQuestId())) {
                return true;
            }
        }
        return false;
    }

    private InvestigationRewardResult resolveStarswirlAlternativeReward(GameSession gameSession,
                                                                        GamePlayer gamePlayer,
                                                                        InvestigationCardVO pendingCard,
                                                                        String starswirlReward) {
        if (!hasStarswirlInvestigationChoice(gameSession.getId(), gamePlayer.getId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "Starswirl is required");
        }
        if (STARSWIRL_CHOICE_PRESTIGE.equals(starswirlReward)) {
            int before = safeInt(requireLatestPlayer(gamePlayer).getPrestige());
            int prestigeAfter = before + STARSWIRL_PRESTIGE_REWARD;
            if (gamePlayerMapper.updatePrestige(gamePlayer.getId(), prestigeAfter) != 1)
                throw new IllegalStateException("星璇声望奖励写入失败");
            InvestigationOperationEvents.resource(gameSession, gamePlayer, "PRESTIGE", before, prestigeAfter,
                    "STARSWIRL_INVESTIGATION_PRESTIGE", pendingCard);
            gamePlayer.setPrestige(prestigeAfter);
            return new InvestigationRewardResult(
                    true,
                    "Starswirl skipped " + pendingCard.getCardName() + ": gained "
                            + STARSWIRL_PRESTIGE_REWARD + " prestige"
            );
        }

        int before = safeInt(requireLatestPlayer(gamePlayer).getCoins());
        int coinsAfter = before + STARSWIRL_COINS_REWARD;
        if (gamePlayerMapper.updateCoins(gamePlayer.getId(), coinsAfter) != 1)
            throw new IllegalStateException("星璇金币奖励写入失败");
        InvestigationOperationEvents.resource(gameSession, gamePlayer, "COINS", before, coinsAfter,
                "STARSWIRL_INVESTIGATION_COINS", pendingCard);
        gamePlayer.setCoins(coinsAfter);
        return new InvestigationRewardResult(
                true,
                "Starswirl skipped " + pendingCard.getCardName() + ": gained "
                        + STARSWIRL_COINS_REWARD + " coins"
        );
    }

    private boolean hasStarswirlInvestigationChoice(Long gameId, Long playerId) {
        return partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.STARSWIRL_INVESTIGATION_SKIP_CARD_REWARD
        ) > 0;
    }

    private String applyShiningTwilightInvestigationBonus(Long gameId,
                                                          GamePlayer gamePlayer,
                                                          boolean success) {
        if (!success) {
            return null;
        }
        if (partnerSkillMapper.countActivePlayerEffect(
                gameId,
                gamePlayer.getId(),
                PartnerSkillEffectIds.BOND_SHINING_TWILIGHT_INVESTIGATION_PRESTIGE_PLUS_2
        ) <= 0) {
            return null;
        }
        if (partnerSkillMapper.countActivePlayerPartnerByCode(
                gameId,
                gamePlayer.getId(),
                PARTNER_TWILIGHT_SPARKLE
        ) <= 0) {
            return null;
        }

        int before = safeInt(requireLatestPlayer(gamePlayer).getPrestige());
        int prestigeAfter = before + SHINING_TWILIGHT_INVESTIGATION_PRESTIGE;
        if (gamePlayerMapper.updatePrestige(gamePlayer.getId(), prestigeAfter) != 1)
            throw new IllegalStateException("闪耀暮光调查奖励写入失败");
        InvestigationOperationEvents.resource(gameSessionMapper.selectById(gameId), gamePlayer,
                "PRESTIGE", before, prestigeAfter, "SHINING_TWILIGHT_INVESTIGATION", null);
        gamePlayer.setPrestige(prestigeAfter);
        return "Shining Armor bond: gained 2 prestige";
    }

    private String appendMessage(String first, String second) {
        if (first == null || first.isBlank()) {
            return second;
        }
        if (second == null || second.isBlank()) {
            return first;
        }
        return first + "; " + second;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private GamePlayer requireLatestPlayer(GamePlayer player) {
        GamePlayer latest = gamePlayerMapper.selectById(player.getId());
        if (latest == null || !player.getGameId().equals(latest.getGameId()))
            throw new IllegalStateException("调查玩家状态缺失");
        return latest;
    }

    private int socialCostValue(InvestigationSocialCost socialCost) {
        return socialCost.socialCost() == null ? 0 : socialCost.socialCost();
    }

    private String resolveText(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key) || payload.get(key) == null) {
            return null;
        }
        String value = payload.get(key).toString().trim();
        return value.isEmpty() ? null : value.toUpperCase();
    }

    private String resolveAttributeType(Map<String, Object> payload) {
        if (payload == null || !payload.containsKey("attributeType")) {
            return DEFAULT_ATTRIBUTE_TYPE;
        }

        Object rawAttribute = payload.get("attributeType");
        if (rawAttribute instanceof String text && !text.isBlank()) {
            String attributeType = text.trim().toUpperCase();
            if (ATTRIBUTE_TYPES.contains(attributeType)) {
                return attributeType;
            }
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid action");
    }
}
