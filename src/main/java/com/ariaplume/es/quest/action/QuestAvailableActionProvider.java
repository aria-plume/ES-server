package com.ariaplume.es.quest.action;

import com.ariaplume.es.boss.entity.BossConfig;
import com.ariaplume.es.boss.mapper.BossConfigMapper;
import com.ariaplume.es.boss.mapper.GameBossMapper;
import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.character.service.CharacterSkillService;
import com.ariaplume.es.game.action.AvailableActionContext;
import com.ariaplume.es.game.action.AvailableActionProvider;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.vo.AvailableActionVO;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.quest.constant.QuestProgressModes;
import com.ariaplume.es.quest.constant.QuestTriggerTypes;
import com.ariaplume.es.quest.entity.QuestPointConfig;
import com.ariaplume.es.quest.entity.PlayerQuestDetail;
import com.ariaplume.es.quest.entity.QuestConfig;
import com.ariaplume.es.quest.mapper.PlayerQuestOfferMapper;
import com.ariaplume.es.quest.mapper.PlayerQuestMapper;
import com.ariaplume.es.quest.mapper.QuestConfigMapper;
import com.ariaplume.es.quest.mapper.QuestPointConfigMapper;
import com.ariaplume.es.partner.service.PartnerSkillRuleService;
import com.ariaplume.es.quest.service.QuestOfferService;
import com.ariaplume.es.rule.condition.ConditionChecker;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class QuestAvailableActionProvider implements AvailableActionProvider {

    private static final int QUEST_REFRESH_SOCIAL_COST = 1;
    private static final String QUEST_BOARD_TAG = "QUEST_BOARD";

    private final CharacterConfigMapper characterConfigMapper;
    private final QuestPointConfigMapper questPointConfigMapper;
    private final PlayerQuestOfferMapper playerQuestOfferMapper;
    private final PlayerQuestMapper playerQuestMapper;
    private final QuestOfferService questOfferService;
    private final PartnerSkillRuleService partnerSkillRuleService;
    private final PlayerItemMapper playerItemMapper;
    private final QuestConfigMapper questConfigMapper;
    private final ConditionChecker conditionChecker;
    private final GameSessionMapper gameSessionMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final BossConfigMapper bossConfigMapper;
    private final GameBossMapper gameBossMapper;
    private final CharacterSkillService characterSkillService;

    public QuestAvailableActionProvider(CharacterConfigMapper characterConfigMapper,
                                        QuestPointConfigMapper questPointConfigMapper,
                                        PlayerQuestOfferMapper playerQuestOfferMapper,
                                        PlayerQuestMapper playerQuestMapper,
                                        QuestOfferService questOfferService,
                                        PartnerSkillRuleService partnerSkillRuleService,
                                        PlayerItemMapper playerItemMapper,
                                        QuestConfigMapper questConfigMapper,
                                        ConditionChecker conditionChecker,
                                        GameSessionMapper gameSessionMapper,
                                        GamePlayerMapper gamePlayerMapper,
                                        BossConfigMapper bossConfigMapper,
                                        GameBossMapper gameBossMapper,
                                        CharacterSkillService characterSkillService) {
        this.characterConfigMapper = characterConfigMapper;
        this.questPointConfigMapper = questPointConfigMapper;
        this.playerQuestOfferMapper = playerQuestOfferMapper;
        this.playerQuestMapper = playerQuestMapper;
        this.questOfferService = questOfferService;
        this.partnerSkillRuleService = partnerSkillRuleService;
        this.playerItemMapper = playerItemMapper;
        this.questConfigMapper = questConfigMapper;
        this.conditionChecker = conditionChecker;
        this.gameSessionMapper = gameSessionMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.bossConfigMapper = bossConfigMapper;
        this.gameBossMapper = gameBossMapper;
        this.characterSkillService = characterSkillService;
    }

    @Override
    public List<AvailableActionVO> getAvailableActions(AvailableActionContext context) {
        GamePlayer gamePlayer = context.getGamePlayer();
        Long gameId = context.getGameSession().getId();
        CharacterConfig characterConfig = characterConfigMapper.selectById(gamePlayer.getInitialCharacterId());
        QuestPointConfig questPointConfig = questPointConfigMapper.selectEnabledByMapAndCell(
                context.getGameSession().getMapConfigId(),
                gamePlayer.getCurrentCellId()
        );
        boolean hasQuestPoint = questPointConfig != null;
        boolean hasQuestBoard = isStartQuestCell(context.getCurrentCell());
        boolean canAcceptAwayByPartner = !hasQuestBoard
                && partnerSkillRuleService.canAcceptQuestAnywhere(gameId, gamePlayer.getId());
        boolean canAcceptAwayByCharacter = !hasQuestBoard
                && characterSkillService.canAcceptQuestAnywhere(context.getGameSession(), gamePlayer);
        boolean canAcceptAway = canAcceptAwayByPartner || canAcceptAwayByCharacter;
        if (hasQuestBoard || canAcceptAway) {
            questOfferService.ensureQuestOffers(gameId);
        }
        boolean hasQuestOffers = (hasQuestBoard || canAcceptAway)
                && playerQuestOfferMapper.countByGameAndPlayer(gameId, QuestOfferService.PUBLIC_QUEST_BOARD_PLAYER_ID) > 0;
        int activeQuestCount = playerQuestMapper.countInProgressByGameAndPlayer(gameId, gamePlayer.getId());
        int activeQuestLimit = partnerSkillRuleService.resolveActiveQuestLimit(gameId, gamePlayer.getId());
        boolean hasQuestCapacity = activeQuestCount < activeQuestLimit;
        boolean hasSocialForQuestRefresh = gamePlayer.getCurrentSocialPoints() != null
                && gamePlayer.getCurrentSocialPoints() >= QUEST_REFRESH_SOCIAL_COST;
        boolean hasFullSocial = characterConfig != null
                && characterConfig.getAttrSocial() != null
                && gamePlayer.getCurrentSocialPoints() != null
                && gamePlayer.getCurrentSocialPoints().equals(characterConfig.getAttrSocial());
        PlayerQuestDetail fullSocialQuest = hasQuestPoint
                ? matchingCheckQuest(gamePlayer, questPointConfig, context.getCurrentCell(), QuestTriggerTypes.FULL_SOCIAL_CHECK)
                : null;
        boolean hasFullSocialQuest = fullSocialQuest != null;
        boolean hasSocialForFullSocialQuest = hasFullSocial || isContinuingAlreadyPaidFullSocialCheck(fullSocialQuest);
        PlayerQuestDetail socialCheckQuest = hasQuestPoint
                ? matchingCheckQuest(gamePlayer, questPointConfig, context.getCurrentCell(), QuestTriggerTypes.SOCIAL_CHECK)
                : null;
        boolean hasSocialCheckQuest = socialCheckQuest != null;
        boolean hasSocialForCheck = hasSocialCheckQuest && hasEnoughSocialForCheck(gamePlayer, socialCheckQuest);
        PlayerQuestDetail anySubmitItemQuest = playerQuestMapper.selectInProgressDetailByTriggerType(
                gameId,
                gamePlayer.getId(),
                QuestTriggerTypes.SUBMIT_ITEM,
                null
        );
        boolean hasSubmitItemQuest = anySubmitItemQuest != null;
        PlayerQuestDetail submitItemQuest = matchingConditionalQuest(gamePlayer, QuestTriggerTypes.SUBMIT_ITEM);
        boolean submitItemConditionsMet = submitItemQuest != null;
        boolean hasSubmittableItem = submitItemConditionsMet && hasMatchingItem(gameId, gamePlayer.getId(), submitItemQuest);
        PlayerQuestDetail anyPayResourceQuest = playerQuestMapper.selectInProgressDetailByTriggerType(
                gameId,
                gamePlayer.getId(),
                QuestTriggerTypes.PAY_RESOURCE,
                null
        );
        boolean hasPayResourceQuest = anyPayResourceQuest != null;
        PlayerQuestDetail payResourceQuest = matchingConditionalQuest(gamePlayer, QuestTriggerTypes.PAY_RESOURCE);
        boolean payResourceConditionsMet = payResourceQuest != null;
        boolean hasPayResource = payResourceConditionsMet && hasEnoughResources(gamePlayer, payResourceQuest);
        PlayerQuestDetail exchangeQuest = matchingExchangeQuest(gamePlayer, context.getCurrentCell());
        boolean hasExchangeQuest = exchangeQuest != null;
        boolean hasSameCellOpponent = hasSameCellOpponent(gameId, gamePlayer);
        PlayerQuestDetail duelQuest = matchingConditionalQuest(gamePlayer, QuestTriggerTypes.QUEST_DUEL);
        boolean hasDuelQuest = duelQuest != null;
        PlayerQuestDetail releaseBossQuest = matchingConditionalQuest(gamePlayer, QuestTriggerTypes.RELEASE_BOSS);
        boolean hasReleaseBossQuest = releaseBossQuest != null;
        boolean hasAvailableBossToRelease = hasAvailableBossToRelease(gameId);

        List<AvailableActionVO> actions = new ArrayList<>();
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_ACCEPT_QUEST,
                context.isRunning() && context.isCurrentPlayer()
                        && (hasQuestBoard || canAcceptAwayByCharacter || (canAcceptAwayByPartner && hasFullSocial))
                        && hasQuestOffers
                        && hasQuestCapacity,
                resolveQuestBoardUnavailableReason(
                        context,
                        hasQuestBoard,
                        canAcceptAwayByPartner,
                        canAcceptAwayByCharacter,
                        hasFullSocial,
                        hasQuestOffers,
                        hasQuestCapacity
                )
        ));
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_REFRESH_QUEST_OFFERS,
                context.isRunning() && context.isCurrentPlayer() && hasQuestBoard && hasSocialForQuestRefresh,
                resolveQuestRefreshUnavailableReason(context, hasQuestBoard, hasSocialForQuestRefresh)
        ));
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_QUEST_FULL_SOCIAL_CHECK,
                context.isRunning() && context.isCurrentPlayer() && hasQuestPoint && hasSocialForFullSocialQuest && hasFullSocialQuest,
                resolveQuestFullSocialCheckUnavailableReason(context, hasQuestPoint, hasSocialForFullSocialQuest, hasFullSocialQuest)
        ));
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_QUEST_SOCIAL_CHECK,
                context.isRunning() && context.isCurrentPlayer() && hasQuestPoint && hasSocialCheckQuest && hasSocialForCheck,
                resolveQuestSocialCheckUnavailableReason(context, hasQuestPoint, hasSocialCheckQuest, hasSocialForCheck)
        ));
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_SUBMIT_QUEST_ITEM,
                context.isRunning() && context.isCurrentPlayer() && hasSubmitItemQuest && submitItemConditionsMet && hasSubmittableItem,
                resolveSubmitQuestItemUnavailableReason(context, hasSubmitItemQuest, submitItemConditionsMet, hasSubmittableItem)
        ));
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_PAY_QUEST_RESOURCE,
                context.isRunning() && context.isCurrentPlayer() && hasPayResourceQuest && hasPayResource && payResourceConditionsMet,
                resolvePayQuestResourceUnavailableReason(context, hasPayResourceQuest, hasPayResource, payResourceConditionsMet)
        ));
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_QUEST_EXCHANGE,
                context.isRunning() && context.isCurrentPlayer() && hasExchangeQuest && hasSameCellOpponent,
                resolveQuestExchangeUnavailableReason(context, hasExchangeQuest, hasSameCellOpponent)
        ));
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_QUEST_DUEL,
                context.isRunning() && context.isCurrentPlayer() && hasDuelQuest && hasFullSocial && hasSameCellOpponent,
                resolveQuestDuelUnavailableReason(context, hasDuelQuest, hasFullSocial, hasSameCellOpponent)
        ));
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_QUEST_RELEASE_BOSS,
                context.isRunning() && context.isCurrentPlayer() && hasReleaseBossQuest && hasAvailableBossToRelease,
                resolveQuestReleaseBossUnavailableReason(context, hasReleaseBossQuest, hasAvailableBossToRelease)
        ));
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_ABANDON_QUEST,
                context.isRunning() && context.isCurrentPlayer() && activeQuestCount > 0
                        && gamePlayer.getPrestige() != null && gamePlayer.getPrestige() >= 1,
                !context.isRunning() || !context.isCurrentPlayer()
                        ? resolveCurrentTurnUnavailableReason(context)
                        : activeQuestCount <= 0 ? "no active quest"
                        : gamePlayer.getPrestige() == null || gamePlayer.getPrestige() < 1
                        ? "not enough prestige" : null
        ));
        return actions;
    }

    private String resolveQuestBoardUnavailableReason(AvailableActionContext context,
                                                      boolean hasQuestBoard,
                                                      boolean canAcceptAwayByPartner,
                                                      boolean canAcceptAwayByCharacter,
                                                      boolean hasFullSocial,
                                                      boolean hasQuestOffers,
                                                      boolean hasQuestCapacity) {
        String reason = resolveCurrentTurnUnavailableReason(context);
        if (reason != null) {
            return reason;
        }
        if (!hasQuestBoard && !canAcceptAwayByPartner && !canAcceptAwayByCharacter) {
            return "current cell is not a quest board";
        }
        if (!hasQuestBoard && canAcceptAwayByPartner && !canAcceptAwayByCharacter && !hasFullSocial) {
            return "social points must be full";
        }
        if (!hasQuestOffers) {
            return "no available quests";
        }
        if (!hasQuestCapacity) {
            return "active quest limit reached";
        }
        return null;
    }

    private String resolveQuestRefreshUnavailableReason(AvailableActionContext context,
                                                        boolean hasQuestBoard,
                                                        boolean hasSocialForRefresh) {
        String reason = resolveCurrentTurnUnavailableReason(context);
        if (reason != null) {
            return reason;
        }
        if (!hasQuestBoard) {
            return "current cell is not a quest board";
        }
        if (!hasSocialForRefresh) {
            return "not enough social points";
        }
        return null;
    }

    private String resolveQuestFullSocialCheckUnavailableReason(AvailableActionContext context,
                                                                boolean hasQuestPoint,
                                                                boolean hasFullSocial,
                                                                boolean hasFullSocialQuest) {
        String reason = resolveCurrentTurnUnavailableReason(context);
        if (reason != null) {
            return reason;
        }
        if (!hasQuestPoint) {
            return "current cell is not a quest point";
        }
        if (!hasFullSocial) {
            return "social points must be full";
        }
        if (!hasFullSocialQuest) {
            return "no accepted full social quest";
        }
        return null;
    }

    private String resolveQuestSocialCheckUnavailableReason(AvailableActionContext context,
                                                            boolean hasQuestPoint,
                                                            boolean hasSocialCheckQuest,
                                                            boolean hasSocialForCheck) {
        String reason = resolveCurrentTurnUnavailableReason(context);
        if (reason != null) {
            return reason;
        }
        if (!hasQuestPoint) {
            return "current cell is not a quest point";
        }
        if (!hasSocialCheckQuest) {
            return "no accepted social check quest";
        }
        if (!hasSocialForCheck) {
            return "not enough social points";
        }
        return null;
    }

    private String resolveSubmitQuestItemUnavailableReason(AvailableActionContext context,
                                                           boolean hasSubmitItemQuest,
                                                           boolean submitItemConditionsMet,
                                                           boolean hasSubmittableItem) {
        String reason = resolveCurrentTurnUnavailableReason(context);
        if (reason != null) {
            return reason;
        }
        if (!hasSubmitItemQuest) {
            return "no accepted item submit quest";
        }
        if (!submitItemConditionsMet) {
            return "quest submit conditions are not satisfied";
        }
        if (!hasSubmittableItem) {
            return "no matching item to submit";
        }
        return null;
    }

    private String resolvePayQuestResourceUnavailableReason(AvailableActionContext context,
                                                            boolean hasPayResourceQuest,
                                                            boolean hasPayResource,
                                                            boolean payResourceConditionsMet) {
        String reason = resolveCurrentTurnUnavailableReason(context);
        if (reason != null) {
            return reason;
        }
        if (!hasPayResourceQuest) {
            return "no accepted resource payment quest";
        }
        if (!hasPayResource) {
            return "not enough resources";
        }
        if (!payResourceConditionsMet) {
            return "quest payment conditions are not satisfied";
        }
        return null;
    }

    private String resolveQuestExchangeUnavailableReason(AvailableActionContext context,
                                                         boolean hasExchangeQuest,
                                                         boolean hasSameCellOpponent) {
        String reason = resolveCurrentTurnUnavailableReason(context);
        if (reason != null) {
            return reason;
        }
        if (!hasExchangeQuest) {
            return "no accepted exchange quest here";
        }
        if (!hasSameCellOpponent) {
            return "no other player on the same cell";
        }
        return null;
    }

    private String resolveQuestDuelUnavailableReason(AvailableActionContext context,
                                                     boolean hasDuelQuest,
                                                     boolean hasFullSocial,
                                                     boolean hasSameCellOpponent) {
        String reason = resolveCurrentTurnUnavailableReason(context);
        if (reason != null) {
            return reason;
        }
        if (!hasDuelQuest) {
            return "no accepted duel quest";
        }
        if (!hasFullSocial) {
            return "social points must be full";
        }
        if (!hasSameCellOpponent) {
            return "no other player on the same cell";
        }
        return null;
    }

    private String resolveQuestReleaseBossUnavailableReason(AvailableActionContext context,
                                                            boolean hasReleaseBossQuest,
                                                            boolean hasAvailableBossToRelease) {
        String reason = resolveCurrentTurnUnavailableReason(context);
        if (reason != null) {
            return reason;
        }
        if (!hasReleaseBossQuest) {
            return "no accepted boss release quest here";
        }
        if (!hasAvailableBossToRelease) {
            return "no unreleased boss is available";
        }
        return null;
    }

    private boolean hasMatchingItem(Long gameId, Long playerId, PlayerQuestDetail questDetail) {
        if (questDetail.getRequiredItemId() != null) {
            return playerItemMapper.countOwnedItem(gameId, playerId, questDetail.getRequiredItemId()) > 0;
        }
        if (questDetail.getRequiredItemCategory() != null && !questDetail.getRequiredItemCategory().isBlank()) {
            return playerItemMapper.countOwnedItemByCategory(
                    gameId,
                    playerId,
                    questDetail.getRequiredItemCategory().trim()
            ) > 0;
        }
        return playerItemMapper.countSellableItems(gameId, playerId) > 0;
    }

    private boolean hasEnoughResources(GamePlayer gamePlayer, PlayerQuestDetail questDetail) {
        int coinCost = questDetail.getRequiredCoinCost() == null ? 0 : questDetail.getRequiredCoinCost();
        int socialCost = questDetail.getRequiredSocialCost() == null ? 0 : questDetail.getRequiredSocialCost();
        int prestigeCost = questDetail.getRequiredPrestigeCost() == null ? 0 : questDetail.getRequiredPrestigeCost();
        return (gamePlayer.getCoins() == null ? 0 : gamePlayer.getCoins()) >= coinCost
                && (gamePlayer.getCurrentSocialPoints() == null ? 0 : gamePlayer.getCurrentSocialPoints()) >= socialCost
                && (gamePlayer.getPrestige() == null ? 0 : gamePlayer.getPrestige()) >= prestigeCost;
    }

    private boolean hasEnoughSocialForCheck(GamePlayer gamePlayer, PlayerQuestDetail questDetail) {
        int socialCost = questDetail.getRequiredSocialCost() == null ? 0 : questDetail.getRequiredSocialCost();
        if (socialCost <= 0) {
            socialCost = 1;
        }
        return (gamePlayer.getCurrentSocialPoints() == null ? 0 : gamePlayer.getCurrentSocialPoints()) >= socialCost;
    }

    private boolean matchesQuestConditions(GamePlayer gamePlayer, PlayerQuestDetail questDetail) {
        QuestConfig questConfig = questConfigMapper.selectById(questDetail.getQuestId());
        return questConfig != null
                && conditionChecker.checkQuest(
                gamePlayer,
                questConfig,
                gamePlayer.getCurrentSocialPoints()
        ).isPassed()
                && isAcceptedLongEnough(gamePlayer.getGameId(), questDetail);
    }

    private boolean isAcceptedLongEnough(Long gameId, PlayerQuestDetail questDetail) {
        int requiredTurns = questDetail.getRequiredMinTurnsAfterAccept() == null
                ? 0
                : questDetail.getRequiredMinTurnsAfterAccept();
        if (requiredTurns <= 0) {
            return true;
        }
        if (questDetail.getAcceptedTurnSeq() == null) {
            return false;
        }
        GameSession gameSession = gameSessionMapper.selectById(gameId);
        return gameSession != null
                && gameSession.getCurrentTurnSeq() != null
                && gameSession.getCurrentTurnSeq() - questDetail.getAcceptedTurnSeq() >= requiredTurns;
    }

    private PlayerQuestDetail matchingConditionalQuest(GamePlayer gamePlayer, String triggerType) {
        List<PlayerQuestDetail> questDetails = playerQuestMapper.selectAcceptedDetailsByGameAndPlayer(
                gamePlayer.getGameId(),
                gamePlayer.getId()
        );
        for (PlayerQuestDetail questDetail : questDetails) {
            if (triggerType.equals(questDetail.getTriggerType()) && matchesQuestConditions(gamePlayer, questDetail)) {
                return questDetail;
            }
        }
        return null;
    }

    private PlayerQuestDetail matchingExchangeQuest(GamePlayer gamePlayer, MapCell currentCell) {
        List<PlayerQuestDetail> questDetails = playerQuestMapper.selectAcceptedDetailsByGameAndPlayer(
                gamePlayer.getGameId(),
                gamePlayer.getId()
        );
        for (PlayerQuestDetail questDetail : questDetails) {
            if (!QuestTriggerTypes.QUEST_EXCHANGE.equals(questDetail.getTriggerType())) {
                continue;
            }
            if (!matchesQuestCell(gamePlayer, currentCell, questDetail)) {
                continue;
            }
            if (matchesQuestConditions(gamePlayer, questDetail)) {
                return questDetail;
            }
        }
        return null;
    }

    private boolean matchesQuestCell(GamePlayer gamePlayer, MapCell currentCell, PlayerQuestDetail questDetail) {
        if (questDetail.getRequiredCellId() != null
                && !questDetail.getRequiredCellId().equals(gamePlayer.getCurrentCellId())) {
            return false;
        }
        return questDetail.getRequiredCellTag() == null
                || questDetail.getRequiredCellTag().isBlank()
                || hasInteractionTag(currentCell, questDetail.getRequiredCellTag());
    }

    private boolean hasSameCellOpponent(Long gameId, GamePlayer gamePlayer) {
        if (gamePlayer.getCurrentCellId() == null) {
            return false;
        }
        List<Long> playerIds = gamePlayerMapper.selectPlayerIdsByGameIdAndCellId(gameId, gamePlayer.getCurrentCellId());
        for (Long playerId : playerIds) {
            if (!gamePlayer.getId().equals(playerId)) {
                return true;
            }
        }
        return false;
    }

    private boolean hasAvailableBossToRelease(Long gameId) {
        for (BossConfig bossConfig : bossConfigMapper.selectEnabled()) {
            if (gameBossMapper.selectByGameAndBoss(gameId, bossConfig.getId()) == null) {
                return true;
            }
        }
        return false;
    }

    private boolean hasMatchingFullSocialQuest(GamePlayer gamePlayer,
                                               QuestPointConfig questPointConfig,
                                               MapCell currentCell) {
        return matchingCheckQuest(gamePlayer, questPointConfig, currentCell, QuestTriggerTypes.FULL_SOCIAL_CHECK) != null;
    }

    private boolean isContinuingAlreadyPaidFullSocialCheck(PlayerQuestDetail questDetail) {
        return questDetail != null
                && hasText(questDetail.getAttemptedAttributes())
                && (QuestProgressModes.CHECK_ATTEMPT_COUNT.equals(questDetail.getProgressMode())
                || QuestProgressModes.CHECK_ATTEMPT_SUCCESS_THRESHOLD.equals(questDetail.getProgressMode())
                || QuestProgressModes.CHECK_DICE_SUM.equals(questDetail.getProgressMode()));
    }

    private PlayerQuestDetail matchingCheckQuest(GamePlayer gamePlayer,
                                                 QuestPointConfig questPointConfig,
                                                 MapCell currentCell,
                                                 String triggerType) {
        List<PlayerQuestDetail> questDetails = playerQuestMapper.selectAcceptedDetailsByGameAndPlayer(
                gamePlayer.getGameId(),
                gamePlayer.getId()
        );
        for (PlayerQuestDetail questDetail : questDetails) {
            if (!triggerType.equals(questDetail.getTriggerType())) {
                continue;
            }
            if (!matchesQuestPoint(gamePlayer, questPointConfig, currentCell, questDetail)) {
                continue;
            }
            if (matchesQuestConditions(gamePlayer, questDetail)) {
                return questDetail;
            }
        }
        return null;
    }

    private boolean matchesQuestPoint(GamePlayer gamePlayer,
                                      QuestPointConfig questPointConfig,
                                      MapCell currentCell,
                                      PlayerQuestDetail questDetail) {
        if (questPointConfig == null) {
            return false;
        }
        if (questDetail.getRequiredCellId() != null
                && !questDetail.getRequiredCellId().equals(gamePlayer.getCurrentCellId())) {
            return false;
        }
        if (questDetail.getRequiredCellTag() != null
                && !questDetail.getRequiredCellTag().isBlank()
                && !hasInteractionTag(currentCell, questDetail.getRequiredCellTag())) {
            return false;
        }
        return questDetail.getRequiredQuestPointCode() == null
                || questDetail.getRequiredQuestPointCode().isBlank()
                || (questPointConfig.getPointCode() != null
                && questPointConfig.getPointCode().equalsIgnoreCase(questDetail.getRequiredQuestPointCode().trim()));
    }

    private String resolveCurrentTurnUnavailableReason(AvailableActionContext context) {
        if (!context.isRunning()) {
            return "game is not running";
        }
        if (!context.isCurrentPlayer()) {
            return "not current turn";
        }
        return null;
    }

    private boolean isStartQuestCell(MapCell cell) {
        return cell != null
                && hasInteractionTag(cell, QUEST_BOARD_TAG);
    }

    private boolean hasInteractionTag(MapCell cell, String expectedTag) {
        if (cell == null || cell.getInteractionTags() == null || cell.getInteractionTags().isBlank()) {
            return false;
        }

        String[] tags = cell.getInteractionTags().split(",");
        for (String tag : tags) {
            if (expectedTag.equals(tag.trim())) {
                return true;
            }
        }
        return false;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
