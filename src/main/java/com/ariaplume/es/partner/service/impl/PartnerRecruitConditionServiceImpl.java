package com.ariaplume.es.partner.service.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.vo.CheckLogVO;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.history.service.GameHistoryService;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.partner.entity.PartnerConfig;
import com.ariaplume.es.partner.entity.PartnerRecruitCondition;
import com.ariaplume.es.partner.mapper.PartnerRecruitConditionMapper;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import com.ariaplume.es.partner.service.PartnerRecruitConditionService;
import com.ariaplume.es.partner.service.PartnerSkillRuleService;
import com.ariaplume.es.partner.service.result.PartnerRecruitCostResult;
import com.ariaplume.es.partner.service.result.PartnerActionChange;
import com.ariaplume.es.item.service.result.ItemCardChange;
import com.ariaplume.es.quest.constant.QuestLifecycleEffectIds;
import com.ariaplume.es.rule.attribute.TeamAttributeService;
import com.ariaplume.es.rule.check.GameCheckService;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import com.ariaplume.es.rule.check.util.CheckPayloadOptions;
import com.ariaplume.es.rule.prestige.EquivalentPrestigeService;
import com.ariaplume.es.shop.entity.PlayerItem;
import com.ariaplume.es.shop.mapper.GameItemCardMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class PartnerRecruitConditionServiceImpl implements PartnerRecruitConditionService {

    private static final String PAYLOAD_CONDITION_INDEX = "conditionIndex";
    private static final String PAYLOAD_RECRUIT_CONDITION_INDEX = "recruitConditionIndex";
    private static final String DISCARD_REASON_PARTNER_RECRUIT = "PARTNER_RECRUIT";
    private static final String CHECK_SOURCE_PARTNER_RECRUIT = "PARTNER_RECRUIT";
    private static final String CONDITION_DEFAULT_PRESTIGE = "DEFAULT_PRESTIGE";
    private static final String CONDITION_COINS_SPEND = "COINS_SPEND";
    private static final String CONDITION_ITEM_OWNED = "ITEM_OWNED";
    private static final String CONDITION_ITEM_SPEND = "ITEM_SPEND";
    private static final String CONDITION_ITEM_CATEGORY_SPEND = "ITEM_CATEGORY_SPEND";
    private static final String CONDITION_NO_PARTNER_PRESTIGE = "NO_PARTNER_PRESTIGE";
    private static final String CONDITION_NO_PARTNER_ITEM_SPEND = "NO_PARTNER_ITEM_SPEND";
    private static final String CONDITION_LOWEST_EQUIV_PRESTIGE = "LOWEST_EQUIV_PRESTIGE";
    private static final String CONDITION_ATTRIBUTE_MIN = "ATTRIBUTE_MIN";
    private static final String CONDITION_SOCIAL_CHECK = "SOCIAL_CHECK";
    private static final String CONDITION_HISTORY_EVENT = "HISTORY_EVENT";
    private static final String CONDITION_ARRIVED_CELL_CONTAINS = "ARRIVED_CELL_CONTAINS";
    private static final Pattern FIRST_NUMBER = Pattern.compile("(\\d+)");
    private static final Pattern SPEND_PRESTIGE = Pattern.compile("花费(\\d+)点?声望");
    private static final Pattern SPEND_COINS = Pattern.compile("花费(\\d+)金币");
    private static final Pattern SPEND_SOCIAL_SPEED_CHECK = Pattern.compile("花费(\\d+)社交点成功进行一次速度≥(\\d+)的判定");
    private static final Pattern ATTRIBUTE_CHARM_AT_LEAST = Pattern.compile("你的魅力≥(\\d+)");
    private static final Set<String> ITEM_CATEGORIES = Set.of("书籍", "工具", "服装", "载具", "杂物", "法器", "食品", "乐器");
    private static final Set<String> ALICORN_PARTNER_CODES = Set.of(
            "TWILIGHT_SPARKLE",
            "PRINCESS_CELESTIA",
            "PRINCESS_LUNA",
            "PRINCESS_CADANCE",
            "FLURRY_HEART"
    );
    private static final int ALICORN_RECRUIT_PRESTIGE_COST_REDUCTION = 3;

    private final GamePlayerMapper gamePlayerMapper;
    private final PlayerPartnerMapper playerPartnerMapper;
    private final PlayerItemMapper playerItemMapper;
    private final GameItemCardMapper gameItemCardMapper;
    private final PartnerRecruitConditionMapper partnerRecruitConditionMapper;
    private final GameCheckService gameCheckService;
    private final GameHistoryService gameHistoryService;
    private final TeamAttributeService teamAttributeService;
    private final EquivalentPrestigeService equivalentPrestigeService;
    private final PartnerSkillRuleService partnerSkillRuleService;
    private final PlayerEffectStateMapper playerEffectStateMapper;

    public PartnerRecruitConditionServiceImpl(GamePlayerMapper gamePlayerMapper,
                                              PlayerPartnerMapper playerPartnerMapper,
                                              PlayerItemMapper playerItemMapper,
                                              GameItemCardMapper gameItemCardMapper,
                                              PartnerRecruitConditionMapper partnerRecruitConditionMapper,
                                              GameCheckService gameCheckService,
                                              GameHistoryService gameHistoryService,
                                              TeamAttributeService teamAttributeService,
                                              EquivalentPrestigeService equivalentPrestigeService,
                                              PartnerSkillRuleService partnerSkillRuleService,
                                              PlayerEffectStateMapper playerEffectStateMapper) {
        this.gamePlayerMapper = gamePlayerMapper;
        this.playerPartnerMapper = playerPartnerMapper;
        this.playerItemMapper = playerItemMapper;
        this.gameItemCardMapper = gameItemCardMapper;
        this.partnerRecruitConditionMapper = partnerRecruitConditionMapper;
        this.gameCheckService = gameCheckService;
        this.gameHistoryService = gameHistoryService;
        this.teamAttributeService = teamAttributeService;
        this.equivalentPrestigeService = equivalentPrestigeService;
        this.partnerSkillRuleService = partnerSkillRuleService;
        this.playerEffectStateMapper = playerEffectStateMapper;
    }

    @Override
    public PartnerRecruitCostResult payRecruitCost(GameSession gameSession,
                                                   GamePlayer gamePlayer,
                                                   PartnerConfig partnerConfig,
                                                   Long stateVersion,
                                                   Map<String, Object> payload) {
        int coins = safeInt(gamePlayer.getCoins());
        int prestige = safeInt(gamePlayer.getPrestige());
        int social = safeInt(gamePlayer.getCurrentSocialPoints());
        List<PartnerRecruitCondition> structuredConditions = partnerRecruitConditionMapper.selectEnabledByPartnerId(
                partnerConfig.getId()
        );
        if (!structuredConditions.isEmpty()) {
            return payStructuredRecruitCost(
                    gameSession,
                    gamePlayer,
                    partnerConfig,
                    structuredConditions,
                    stateVersion,
                    payload,
                    coins,
                    prestige,
                    social
            );
        }
        String condition = partnerConfig.getRecruitCondition();
        if (condition == null || condition.isBlank()) {
            return passed(coins, prestige, social, "FREE", "no recruit cost");
        }

        String[] options = condition.split("或");
        Integer selectedIndex = resolveConditionIndex(payload);
        if (selectedIndex != null) {
            if (selectedIndex < 1 || selectedIndex > options.length) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid conditionIndex");
            }
            PartnerRecruitCostResult result = evaluateOption(
                    gameSession,
                    gamePlayer,
                    options[selectedIndex - 1],
                    partnerConfig,
                    stateVersion,
                    false,
                    payload
            );
            if (!result.isPassed()) {
                return result;
            }
            return result;
        }

        String bestOption = null;
        int bestPriority = Integer.MAX_VALUE;
        for (String option : options) {
            PartnerRecruitCostResult dryRun = evaluateOption(
                    gameSession,
                    gamePlayer,
                    option,
                    partnerConfig,
                    stateVersion,
                    true,
                    payload
            );
            if (dryRun.isPassed()) {
                int priority = resolvePaymentPriority(dryRun.getPaymentDescription());
                if (priority < bestPriority) {
                    bestPriority = priority;
                    bestOption = option;
                }
            }
        }

        if (bestOption != null) {
            return evaluateOption(gameSession, gamePlayer, bestOption, partnerConfig, stateVersion, false, payload);
        }

        throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "no recruit condition can be satisfied");
    }

    private PartnerRecruitCostResult payStructuredRecruitCost(GameSession gameSession,
                                                              GamePlayer gamePlayer,
                                                              PartnerConfig partnerConfig,
                                                              List<PartnerRecruitCondition> conditions,
                                                              Long stateVersion,
                                                              Map<String, Object> payload,
                                                              int coins,
                                                              int prestige,
                                                              int social) {
        Integer selectedIndex = resolveConditionIndex(payload);
        if (selectedIndex != null) {
            if (selectedIndex < 1 || selectedIndex > conditions.size()) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid conditionIndex");
            }
            return evaluateStructuredCondition(
                    gameSession,
                    gamePlayer,
                    partnerConfig,
                    conditions.get(selectedIndex - 1),
                    stateVersion,
                    false,
                    coins,
                    prestige,
                    social,
                    payload
            );
        }

        PartnerRecruitCondition bestCondition = null;
        int bestPriority = Integer.MAX_VALUE;
        for (PartnerRecruitCondition condition : conditions) {
            PartnerRecruitCostResult dryRun = evaluateStructuredCondition(
                    gameSession,
                    gamePlayer,
                    partnerConfig,
                    condition,
                    stateVersion,
                    true,
                    coins,
                    prestige,
                    social,
                    payload
            );
            if (dryRun.isPassed()) {
                int priority = resolvePaymentPriority(dryRun.getPaymentDescription());
                if (priority < bestPriority) {
                    bestPriority = priority;
                    bestCondition = condition;
                }
            }
        }
        if (bestCondition == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "no recruit condition can be satisfied");
        }
        return evaluateStructuredCondition(
                gameSession,
                gamePlayer,
                partnerConfig,
                bestCondition,
                stateVersion,
                false,
                coins,
                prestige,
                social,
                payload
        );
    }

    private PartnerRecruitCostResult evaluateStructuredCondition(GameSession gameSession,
                                                                 GamePlayer gamePlayer,
                                                                 PartnerConfig partnerConfig,
                                                                 PartnerRecruitCondition condition,
                                                                 Long stateVersion,
                                                                 boolean dryRun,
                                                                 int coins,
                                                                 int prestige,
                                                                 int social,
                                                                 Map<String, Object> payload) {
        String conditionType = condition.getConditionType();
        if (CONDITION_DEFAULT_PRESTIGE.equals(conditionType)) {
            return payPrestige(gamePlayer, partnerConfig, safeInt(condition.getCostPrestige()), dryRun, coins, prestige, social, "PRESTIGE");
        }
        if (CONDITION_COINS_SPEND.equals(conditionType)) {
            return payCoins(gamePlayer, safeInt(condition.getCostCoins()), dryRun, coins, prestige, social);
        }
        if (CONDITION_ITEM_OWNED.equals(conditionType)) {
            return payStructuredItem(gamePlayer, condition, true, dryRun, coins, prestige, social);
        }
        if (CONDITION_ITEM_SPEND.equals(conditionType) || CONDITION_ITEM_CATEGORY_SPEND.equals(conditionType)) {
            return payStructuredItem(gamePlayer, condition, false, dryRun, coins, prestige, social);
        }
        if (CONDITION_NO_PARTNER_PRESTIGE.equals(conditionType)) {
            if (playerPartnerMapper.countOwnedConsideredByGameAndPlayer(gamePlayer.getGameId(), gamePlayer.getId()) > 0) {
                return failed(coins, prestige, social, "player already has partners");
            }
            return payPrestige(gamePlayer, partnerConfig, safeInt(condition.getCostPrestige()), dryRun, coins, prestige, social, "NO_PARTNER_PRESTIGE");
        }
        if (CONDITION_NO_PARTNER_ITEM_SPEND.equals(conditionType)) {
            if (playerPartnerMapper.countOwnedConsideredByGameAndPlayer(gamePlayer.getGameId(), gamePlayer.getId()) > 0) {
                return failed(coins, prestige, social, "player already has partners");
            }
            return payStructuredItem(gamePlayer, condition, false, dryRun, coins, prestige, social);
        }
        if (CONDITION_LOWEST_EQUIV_PRESTIGE.equals(conditionType)) {
            if (!equivalentPrestigeService.isLowestInGame(gameSession.getId(), gamePlayer.getId())) {
                return failed(coins, prestige, social, "player is not lowest equivalent prestige");
            }
            return payPrestige(gamePlayer, partnerConfig, safeInt(condition.getCostPrestige()), dryRun, coins, prestige, social, "LOWEST_EQUIV_PRESTIGE");
        }
        if (CONDITION_ATTRIBUTE_MIN.equals(conditionType)) {
            String attributeType = condition.getAttributeType();
            int requiredValue = safeInt(condition.getRequiredAttributeValue());
            int teamValue = teamAttributeService.resolveBestAttribute(
                    gamePlayer.getGameId(),
                    gamePlayer.getId(),
                    gamePlayer.getInitialCharacterId(),
                    attributeType
            );
            if (teamValue < requiredValue) {
                return failed(coins, prestige, social, "team attribute is too low");
            }
            return passed(coins, prestige, social, "ATTRIBUTE:" + attributeType + ">=" + requiredValue, "team attribute requirement met");
        }
        if (CONDITION_HISTORY_EVENT.equals(conditionType)) {
            if (!gameHistoryService.hasEvent(gamePlayer.getGameId(), gamePlayer.getId(), condition.getHistoryEventType())) {
                return failed(coins, prestige, social, "required history event not found");
            }
            return passed(coins, prestige, social, "HISTORY:" + condition.getHistoryEventType(), "history requirement met");
        }
        if (CONDITION_ARRIVED_CELL_CONTAINS.equals(conditionType)) {
            boolean hasArrived;
            if (condition.getTargetCellTag() != null && !condition.getTargetCellTag().isBlank()) {
                hasArrived = gameHistoryService.hasArrivedCellWithTag(
                        gamePlayer.getGameId(),
                        gamePlayer.getId(),
                        condition.getTargetCellTag().trim()
                );
            } else {
                hasArrived = gameHistoryService.hasArrivedCellNameContaining(
                        gamePlayer.getGameId(),
                        gamePlayer.getId(),
                        condition.getTargetCellNameContains()
                );
            }
            if (!hasArrived) {
                return failed(coins, prestige, social, "target cell has not been visited");
            }
            String target = condition.getTargetCellTag() != null && !condition.getTargetCellTag().isBlank()
                    ? condition.getTargetCellTag().trim()
                    : condition.getTargetCellNameContains();
            return passed(coins, prestige, social, "HISTORY:ARRIVE_CELL:" + target, "arrival record found");
        }
        if (CONDITION_SOCIAL_CHECK.equals(conditionType)) {
            return performStructuredSocialCheck(gameSession, gamePlayer, condition, stateVersion, dryRun, coins, prestige, social, payload);
        }
        return failed(coins, prestige, social, "unsupported recruit condition: " + conditionType);
    }

    private PartnerRecruitCostResult payPrestige(GamePlayer gamePlayer,
                                                 PartnerConfig partnerConfig,
                                                 int cost,
                                                 boolean dryRun,
                                                 int coins,
                                                 int prestige,
                                                 int social,
                                                 String paymentPrefix) {
        int reduction = partnerSkillRuleService.resolveRecruitPrestigeCostReduction(
                gamePlayer.getGameId(),
                gamePlayer.getId()
        );
        reduction += resolveAlicornRecruitPrestigeCostReduction(gamePlayer, partnerConfig);
        int finalCost = Math.max(0, cost - reduction);
        int prestigeSpent = Math.min(prestige, finalCost);
        int missingPrestige = finalCost - prestigeSpent;
        int substitutionRate = partnerSkillRuleService.resolveRecruitPrestigeCoinSubstitutionRate(
                gamePlayer.getGameId(),
                gamePlayer.getId()
        );
        int substituteCoins = missingPrestige * substitutionRate;
        if (missingPrestige > 0 && (substitutionRate <= 0 || coins < substituteCoins)) {
            return failed(coins, prestige, social, "not enough prestige");
        }
        if (!dryRun) {
            requireResourceWrite(gamePlayerMapper.updatePrestige(gamePlayer.getId(), prestige - prestigeSpent));
            if (substituteCoins > 0) {
                requireResourceWrite(gamePlayerMapper.updateCoins(gamePlayer.getId(), coins - substituteCoins));
            }
        }
        String paymentDescription = substituteCoins > 0
                ? paymentPrefix + ":" + prestigeSpent + ";COINS_AS_PRESTIGE:" + substituteCoins
                : paymentPrefix + ":" + finalCost;
        String message = substituteCoins > 0
                ? "spent " + prestigeSpent + " prestige and " + substituteCoins + " coins"
                : "spent " + finalCost + " prestige";
        return passed(
                coins - substituteCoins,
                prestige - prestigeSpent,
                social,
                paymentDescription,
                message
        ).withChanges(dryRun ? List.of() : resourceChanges(gamePlayer.getId(), -substituteCoins, -prestigeSpent, 0), List.of());
    }

    private int resolveAlicornRecruitPrestigeCostReduction(GamePlayer gamePlayer,
                                                           PartnerConfig partnerConfig) {
        if (gamePlayer == null || partnerConfig == null || partnerConfig.getPartnerCode() == null) {
            return 0;
        }
        if (!ALICORN_PARTNER_CODES.contains(partnerConfig.getPartnerCode())) {
            return 0;
        }
        return playerEffectStateMapper.countActiveByTargetAndEffect(
                gamePlayer.getGameId(),
                gamePlayer.getId(),
                QuestLifecycleEffectIds.ALICORN_RECRUIT_PRESTIGE_COST_MINUS_3
        ) > 0 ? ALICORN_RECRUIT_PRESTIGE_COST_REDUCTION : 0;
    }

    private PartnerRecruitCostResult payCoins(GamePlayer gamePlayer,
                                              int cost,
                                              boolean dryRun,
                                              int coins,
                                              int prestige,
                                              int social) {
        if (coins < cost) {
            return failed(coins, prestige, social, "not enough coins");
        }
        if (!dryRun) {
            requireResourceWrite(gamePlayerMapper.updateCoins(gamePlayer.getId(), coins - cost));
        }
        return passed(coins - cost, prestige, social, "COINS:" + cost, "spent " + cost + " coins")
                .withChanges(dryRun ? List.of() : resourceChanges(gamePlayer.getId(), -cost, 0, 0), List.of());
    }

    private PartnerRecruitCostResult payStructuredItem(GamePlayer gamePlayer,
                                                       PartnerRecruitCondition condition,
                                                       boolean ownOnly,
                                                       boolean dryRun,
                                                       int coins,
                                                       int prestige,
                                                       int social) {
        int requiredQuantity = condition.getRequiredItemQuantity() == null || condition.getRequiredItemQuantity() < 1
                ? 1
                : condition.getRequiredItemQuantity();
        String requiredCategory = condition.getRequiredItemCategory() == null
                ? null
                : condition.getRequiredItemCategory().trim();
        boolean byCategory = requiredCategory != null && !requiredCategory.isBlank();
        if (!byCategory && condition.getRequiredItemId() == null) {
            return failed(coins, prestige, social, "missing required item config");
        }
        int ownedCount = byCategory
                ? playerItemMapper.countOwnedItemByCategory(gamePlayer.getGameId(), gamePlayer.getId(), requiredCategory)
                : playerItemMapper.countOwnedItem(gamePlayer.getGameId(), gamePlayer.getId(), condition.getRequiredItemId());
        if (ownedCount < requiredQuantity) {
            return failed(coins, prestige, social, "missing required item");
        }
        boolean consumeItem = !ownOnly && Integer.valueOf(1).equals(condition.getConsumeItem());
        List<ItemCardChange> consumed = new java.util.ArrayList<>();
        if (!dryRun && consumeItem) {
            for (int i = 0; i < requiredQuantity; i++) {
                PlayerItem playerItem = byCategory
                        ? playerItemMapper.selectOwnedItemByCategory(gamePlayer.getGameId(), gamePlayer.getId(), requiredCategory)
                        : playerItemMapper.selectOwnedItem(gamePlayer.getGameId(), gamePlayer.getId(), condition.getRequiredItemId());
                if (playerItem == null) {
                    throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "missing required item");
                }
                if (playerItemMapper.updateLocation(playerItem.getId(), ItemConstants.ITEM_LOCATION_DISCARD) != 1)
                    throw new IllegalStateException("招募支付道具更新失败");
                if (playerItem.getItemCardId() != null) {
                    if (gameItemCardMapper.discardCard(playerItem.getItemCardId(), DISCARD_REASON_PARTNER_RECRUIT) != 1)
                        throw new IllegalStateException("招募支付实卡更新失败");
                }
                consumed.add(consumedItem(playerItem));
            }
        }
        String payment = ownOnly ? "OWN_ITEM" : "SPEND_ITEM";
        String paymentTarget = byCategory ? requiredCategory : String.valueOf(condition.getRequiredItemId());
        return passed(coins, prestige, social, payment + ":" + paymentTarget + ":" + requiredQuantity, ownOnly ? "owned required item" : "spent required item")
                .withChanges(List.of(), consumed);
    }

    private PartnerRecruitCostResult performStructuredSocialCheck(GameSession gameSession,
                                                                  GamePlayer gamePlayer,
                                                                  PartnerRecruitCondition condition,
                                                                  Long stateVersion,
                                                                  boolean dryRun,
                                                                  int coins,
                                                                  int prestige,
                                                                  int social,
                                                                  Map<String, Object> payload) {
        int socialCost = safeInt(condition.getCostSocial());
        int difficulty = safeInt(condition.getCheckDifficulty());
        String attributeType = condition.getCheckAttributeType();
        if (social < socialCost) {
            return failed(coins, prestige, social, "not enough social points");
        }
        if (dryRun) {
            return passed(coins, prestige, social, "CHECK:" + attributeType + ":" + difficulty, "can attempt check");
        }
        int socialAfter = social - socialCost;
        requireResourceWrite(gamePlayerMapper.updateSocialPoints(gamePlayer.getId(), socialAfter));
        boolean sweetiePaidRerollIfNeeded = CheckPayloadOptions.sweetiePaidRerollIfNeeded(payload)
                && socialAfter >= 1;
        CheckLogVO checkLog = gameCheckService.performCheck(new GameCheckCommand(
                gameSession.getId(),
                gamePlayer.getId(),
                gamePlayer.getInitialCharacterId(),
                gamePlayer.getCurrentCellId(),
                stateVersion,
                CHECK_SOURCE_PARTNER_RECRUIT,
                attributeType,
                difficulty,
                0
        ).withSweetiePaidRerollIfNeeded(sweetiePaidRerollIfNeeded)).getCheckLog();
        int socialAfterCheck = resolveCurrentSocial(gamePlayer.getId(), socialAfter);
        GamePlayer latestPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        coins = latestPlayer.getCoins();
        prestige = latestPlayer.getPrestige();
        var changes = new ArrayList<>(resourceChanges(gamePlayer.getId(), 0, 0, socialAfterCheck - social));
        changes.add(PartnerActionChange.check(gamePlayer.getId(), checkLog, CHECK_SOURCE_PARTNER_RECRUIT));
        if (checkLog == null || !Boolean.TRUE.equals(checkLog.getSuccess())) {
            return new PartnerRecruitCostResult(
                    false,
                    coins,
                    prestige,
                    socialAfterCheck,
                    "CHECK:" + attributeType + ":" + difficulty,
                    "check failed"
            ).withChanges(changes, List.of());
        }
        return passed(coins, prestige, socialAfterCheck, "CHECK:" + attributeType + ":" + difficulty, "check passed")
                .withChanges(changes, List.of());
    }

    private PartnerRecruitCostResult evaluateOption(GameSession gameSession,
                                                    GamePlayer gamePlayer,
                                                    String rawOption,
                                                    PartnerConfig partnerConfig,
                                                    Long stateVersion,
                                                    boolean dryRun,
                                                    Map<String, Object> payload) {
        String option = normalizeOption(rawOption);
        int coins = safeInt(gamePlayer.getCoins());
        int prestige = safeInt(gamePlayer.getPrestige());
        int social = safeInt(gamePlayer.getCurrentSocialPoints());

        Matcher spendPrestige = SPEND_PRESTIGE.matcher(option);
        if (spendPrestige.find()) {
            int cost = Integer.parseInt(spendPrestige.group(1));
            return payPrestige(gamePlayer, partnerConfig, cost, dryRun, coins, prestige, social, "PRESTIGE");
        }

        Matcher spendCoins = SPEND_COINS.matcher(option);
        if (spendCoins.find()) {
            int cost = Integer.parseInt(spendCoins.group(1));
            return payCoins(gamePlayer, cost, dryRun, coins, prestige, social);
        }

        Matcher socialSpeedCheck = SPEND_SOCIAL_SPEED_CHECK.matcher(option);
        if (socialSpeedCheck.find()) {
            int socialCost = Integer.parseInt(socialSpeedCheck.group(1));
            int difficulty = Integer.parseInt(socialSpeedCheck.group(2));
            if (social < socialCost) {
                return failed(coins, prestige, social, "not enough social points");
            }
            if (dryRun) {
                return passed(coins, prestige, social, "CHECK:SPEED:" + difficulty, "can attempt speed check");
            }
            int socialAfter = social - socialCost;
            requireResourceWrite(gamePlayerMapper.updateSocialPoints(gamePlayer.getId(), socialAfter));
            boolean sweetiePaidRerollIfNeeded = CheckPayloadOptions.sweetiePaidRerollIfNeeded(payload)
                    && socialAfter >= 1;
            CheckLogVO checkLog = gameCheckService.performCheck(new GameCheckCommand(
                    gameSession.getId(),
                    gamePlayer.getId(),
                    gamePlayer.getInitialCharacterId(),
                    gamePlayer.getCurrentCellId(),
                    stateVersion,
                    CHECK_SOURCE_PARTNER_RECRUIT,
                    "SPEED",
                    difficulty,
                    0
            ).withSweetiePaidRerollIfNeeded(sweetiePaidRerollIfNeeded)).getCheckLog();
            int socialAfterCheck = resolveCurrentSocial(gamePlayer.getId(), socialAfter);
            GamePlayer latestPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
            coins = latestPlayer.getCoins();
            prestige = latestPlayer.getPrestige();
            var changes = new ArrayList<>(resourceChanges(gamePlayer.getId(), 0, 0, socialAfterCheck - social));
            changes.add(PartnerActionChange.check(gamePlayer.getId(), checkLog, CHECK_SOURCE_PARTNER_RECRUIT));
            if (checkLog == null || !Boolean.TRUE.equals(checkLog.getSuccess())) {
                return new PartnerRecruitCostResult(
                        false,
                        coins,
                        prestige,
                        socialAfterCheck,
                        "CHECK:SPEED:" + difficulty,
                        "speed check failed"
                ).withChanges(changes, List.of());
            }
            return passed(coins, prestige, socialAfterCheck, "CHECK:SPEED:" + difficulty, "speed check passed")
                    .withChanges(changes, List.of());
        }

        Matcher charmAtLeast = ATTRIBUTE_CHARM_AT_LEAST.matcher(option);
        if (charmAtLeast.find()) {
            int requiredCharm = Integer.parseInt(charmAtLeast.group(1));
            int teamCharm = teamAttributeService.resolveBestAttribute(
                    gamePlayer.getGameId(),
                    gamePlayer.getId(),
                    gamePlayer.getInitialCharacterId(),
                    "CHARM"
            );
            if (teamCharm < requiredCharm) {
                return failed(coins, prestige, social, "team charm is too low");
            }
            return passed(coins, prestige, social, "ATTRIBUTE:CHARM>=" + requiredCharm, "team charm requirement met");
        }

        if (option.contains("没有伙伴的情况下")) {
            if (playerPartnerMapper.countOwnedConsideredByGameAndPlayer(gamePlayer.getGameId(), gamePlayer.getId()) > 0) {
                return failed(coins, prestige, social, "player already has partners");
            }
            Matcher nestedPrestige = SPEND_PRESTIGE.matcher(option);
            if (nestedPrestige.find()) {
                int cost = Integer.parseInt(nestedPrestige.group(1));
                return payPrestige(gamePlayer, partnerConfig, cost, dryRun, coins, prestige, social, "NO_PARTNER_PRESTIGE");
            }
            String itemName = textAfter(option, "花费一个");
            if (itemName != null) {
                return payItem(gamePlayer, itemName, 1, false, dryRun, coins, prestige, social);
            }
        }

        if (option.contains("折合声望全场最低")) {
            Matcher nestedPrestige = SPEND_PRESTIGE.matcher(option);
            int cost = nestedPrestige.find() ? Integer.parseInt(nestedPrestige.group(1)) : 0;
            if (!equivalentPrestigeService.isLowestInGame(gameSession.getId(), gamePlayer.getId())) {
                return failed(coins, prestige, social, "player is not lowest equivalent prestige");
            }
            return payPrestige(gamePlayer, partnerConfig, cost, dryRun, coins, prestige, social, "LOWEST_EQUIV_PRESTIGE");
        }

        if (option.contains("调查成功过")) {
            boolean hasQuestCheckSuccess = gameHistoryService.hasEvent(
                    gamePlayer.getGameId(),
                    gamePlayer.getId(),
                    GameEventTypes.INVESTIGATION_SUCCESS
            );
            if (!hasQuestCheckSuccess) {
                return failed(coins, prestige, social, "no successful investigation record");
            }
            return passed(coins, prestige, social, "HISTORY:INVESTIGATION_SUCCESS", "successful investigation record found");
        }

        if (option.contains("到达过")) {
            String targetName = option.substring(option.indexOf("到达过") + "到达过".length()).trim();
            boolean hasArrived;
            String targetTag = resolveArrivalTargetTag(targetName);
            if (targetTag != null) {
                hasArrived = gameHistoryService.hasArrivedCellWithTag(
                        gamePlayer.getGameId(),
                        gamePlayer.getId(),
                        targetTag
                );
            } else if (targetName.contains("小屋")) {
                hasArrived = gameHistoryService.hasArrivedCellNameContaining(
                        gamePlayer.getGameId(),
                        gamePlayer.getId(),
                        "小屋"
                );
            } else {
                hasArrived = gameHistoryService.hasArrivedCellNamed(
                        gamePlayer.getGameId(),
                        gamePlayer.getId(),
                        targetName
                );
            }
            if (!hasArrived) {
                return failed(coins, prestige, social, "target cell has not been visited");
            }
            return passed(coins, prestige, social, "HISTORY:ARRIVE_CELL:" + targetName, "arrival record found");
        }

        if (option.startsWith("拥有")) {
            String itemName = option.substring("拥有".length()).trim();
            return payItem(gamePlayer, itemName, 1, true, dryRun, coins, prestige, social);
        }

        if (option.startsWith("花费两个")) {
            String itemText = option.substring("花费两个".length()).trim();
            return payItem(gamePlayer, itemText, 2, false, dryRun, coins, prestige, social);
        }

        if (option.startsWith("花费一个")) {
            String itemText = option.substring("花费一个".length()).trim();
            return payItem(gamePlayer, itemText, 1, false, dryRun, coins, prestige, social);
        }

        return failed(coins, prestige, social, "unsupported recruit condition: " + option);
    }

    private PartnerRecruitCostResult payItem(GamePlayer gamePlayer,
                                             String itemText,
                                             int count,
                                             boolean ownOnly,
                                             boolean dryRun,
                                             int coins,
                                             int prestige,
                                             int social) {
        String normalizedItem = normalizeItemText(itemText);
        boolean byCategory = ITEM_CATEGORIES.contains(normalizedItem);
        int ownedCount = byCategory
                ? playerItemMapper.countOwnedItemByCategory(gamePlayer.getGameId(), gamePlayer.getId(), normalizedItem)
                : playerItemMapper.countOwnedItemByName(gamePlayer.getGameId(), gamePlayer.getId(), normalizedItem);
        if (ownedCount < count) {
            return failed(coins, prestige, social, "missing item " + normalizedItem);
        }
        List<ItemCardChange> consumed = new java.util.ArrayList<>();
        if (!dryRun && !ownOnly) {
            for (int i = 0; i < count; i++) {
                PlayerItem playerItem = byCategory
                        ? playerItemMapper.selectOwnedItemByCategory(gamePlayer.getGameId(), gamePlayer.getId(), normalizedItem)
                        : playerItemMapper.selectOwnedItemByName(gamePlayer.getGameId(), gamePlayer.getId(), normalizedItem);
                if (playerItem == null) {
                    throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "missing item " + normalizedItem);
                }
                if (playerItemMapper.updateLocation(playerItem.getId(), ItemConstants.ITEM_LOCATION_DISCARD) != 1)
                    throw new IllegalStateException("招募支付道具更新失败");
                if (playerItem.getItemCardId() != null) {
                    if (gameItemCardMapper.discardCard(playerItem.getItemCardId(), DISCARD_REASON_PARTNER_RECRUIT) != 1)
                        throw new IllegalStateException("招募支付实卡更新失败");
                }
                consumed.add(consumedItem(playerItem));
            }
        }
        String payment = (ownOnly ? "OWN_ITEM:" : "SPEND_ITEM:") + normalizedItem + ":" + count;
        String message = ownOnly ? "owned required item " + normalizedItem : "spent item " + normalizedItem;
        return passed(coins, prestige, social, payment, message).withChanges(List.of(), consumed);
    }

    private Integer resolveConditionIndex(Map<String, Object> payload) {
        if (payload == null) {
            return null;
        }
        Object rawValue = payload.containsKey(PAYLOAD_CONDITION_INDEX)
                ? payload.get(PAYLOAD_CONDITION_INDEX)
                : payload.get(PAYLOAD_RECRUIT_CONDITION_INDEX);
        if (rawValue instanceof Number number) {
            return number.intValue();
        }
        if (rawValue instanceof String text && !text.isBlank()) {
            try {
                return Integer.valueOf(text);
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "conditionIndex must be a number");
            }
        }
        return null;
    }

    private String textAfter(String option, String marker) {
        int index = option.indexOf(marker);
        if (index < 0) {
            return null;
        }
        return option.substring(index + marker.length()).trim();
    }

    private String normalizeOption(String option) {
        return option == null ? "" : option.replace("，", ",").trim();
    }

    private int resolvePaymentPriority(String paymentDescription) {
        if (paymentDescription == null) {
            return 99;
        }
        if (paymentDescription.startsWith("HISTORY:")
                || paymentDescription.startsWith("OWN_ITEM:")
                || paymentDescription.startsWith("ATTRIBUTE:")
                || "FREE".equals(paymentDescription)) {
            return 1;
        }
        if (paymentDescription.startsWith("COINS:")) {
            return 2;
        }
        if (paymentDescription.startsWith("PRESTIGE:")
                || paymentDescription.startsWith("NO_PARTNER_PRESTIGE:")
                || paymentDescription.startsWith("LOWEST_EQUIV_PRESTIGE:")) {
            return 3;
        }
        if (paymentDescription.startsWith("SPEND_ITEM:")) {
            return 4;
        }
        if (paymentDescription.startsWith("CHECK:")) {
            return 5;
        }
        return 50;
    }

    private String normalizeItemText(String itemText) {
        if (itemText == null) {
            return "";
        }
        String text = itemText.trim();
        Matcher matcher = FIRST_NUMBER.matcher(text);
        if (matcher.find()) {
            text = text.substring(0, matcher.start()).trim();
        }
        if (text.endsWith("时")) {
            text = text.substring(0, text.length() - 1).trim();
        }
        return text;
    }

    private String resolveArrivalTargetTag(String targetName) {
        if (targetName == null || targetName.isBlank()) {
            return null;
        }
        if (targetName.contains("可拉") || targetName.contains("泽科拉") || targetName.contains("小屋")) {
            return "ZECORA_HUT";
        }
        if (targetName.contains("小蝶家") || targetName.contains("柔柔")) {
            return "FLUTTERSHY_COTTAGE";
        }
        if (targetName.contains("无尽之森") || targetName.contains("森林")) {
            return "EVERFREE";
        }
        if (targetName.contains("皇家城") || targetName.contains("皇城") || targetName.contains("坎特洛特")) {
            return "ROYAL_CITY";
        }
        return null;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private List<PartnerActionChange> resourceChanges(Long playerId, int coins, int prestige, int social) {
        List<PartnerActionChange> changes = new java.util.ArrayList<>();
        if (coins != 0) changes.add(PartnerActionChange.resource(playerId, "COINS", coins, "PARTNER_RECRUIT_COST"));
        if (prestige != 0) changes.add(PartnerActionChange.resource(playerId, "PRESTIGE", prestige, "PARTNER_RECRUIT_COST"));
        if (social != 0) changes.add(PartnerActionChange.resource(playerId, "SOCIAL", social, "PARTNER_RECRUIT_COST"));
        return changes;
    }

    private ItemCardChange consumedItem(PlayerItem item) {
        return new ItemCardChange(GameEventTypes.ITEM_DISCARDED, item.getId(), item.getItemCardId(), item.getItemId(),
                null, item.getLocation(), ItemConstants.ITEM_LOCATION_DISCARD, DISCARD_REASON_PARTNER_RECRUIT);
    }

    private void requireResourceWrite(int count) {
        if (count != 1) throw new IllegalStateException("招募资源更新失败");
    }

    private int resolveCurrentSocial(Long playerId, int fallback) {
        GamePlayer latestPlayer = gamePlayerMapper.selectById(playerId);
        return latestPlayer == null || latestPlayer.getCurrentSocialPoints() == null
                ? fallback
                : latestPlayer.getCurrentSocialPoints();
    }

    private PartnerRecruitCostResult passed(Integer coinsAfter,
                                            Integer prestigeAfter,
                                            Integer socialAfter,
                                            String paymentDescription,
                                            String message) {
        return new PartnerRecruitCostResult(true, coinsAfter, prestigeAfter, socialAfter, paymentDescription, message);
    }

    private PartnerRecruitCostResult failed(Integer coinsAfter,
                                            Integer prestigeAfter,
                                            Integer socialAfter,
                                            String message) {
        return new PartnerRecruitCostResult(false, coinsAfter, prestigeAfter, socialAfter, null, message);
    }
}
