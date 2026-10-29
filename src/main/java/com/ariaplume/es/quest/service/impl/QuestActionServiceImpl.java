package com.ariaplume.es.quest.service.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.character.service.CharacterSkillService;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.partner.service.PartnerSkillRuleService;
import com.ariaplume.es.quest.entity.PlayerQuest;
import com.ariaplume.es.quest.entity.PlayerQuestOffer;
import com.ariaplume.es.quest.entity.PlayerQuestOfferDetail;
import com.ariaplume.es.quest.entity.QuestConfig;
import com.ariaplume.es.quest.mapper.PlayerQuestMapper;
import com.ariaplume.es.quest.mapper.PlayerQuestOfferMapper;
import com.ariaplume.es.quest.mapper.QuestConfigMapper;
import com.ariaplume.es.quest.service.QuestActionService;
import com.ariaplume.es.quest.service.QuestLifecycleEffectService;
import com.ariaplume.es.quest.service.QuestOfferService;
import com.ariaplume.es.quest.service.result.QuestAcceptResult;
import com.ariaplume.es.quest.service.result.QuestRefreshResult;
import com.ariaplume.es.quest.vo.QuestUpdateVO;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class QuestActionServiceImpl implements QuestActionService {

    private static final String QUEST_BOARD_TAG = "QUEST_BOARD";
    private static final String QUEST_STATUS_IN_PROGRESS = "IN_PROGRESS";
    private static final String QUEST_DISCARD_REASON_REFRESHED = "REFRESHED";

    private final QuestOfferService questOfferService;
    private final PlayerQuestOfferMapper playerQuestOfferMapper;
    private final QuestConfigMapper questConfigMapper;
    private final PlayerQuestMapper playerQuestMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final GameSessionMapper gameSessionMapper;
    private final CharacterConfigMapper characterConfigMapper;
    private final PartnerSkillRuleService partnerSkillRuleService;
    private final QuestLifecycleEffectService questLifecycleEffectService;
    private final CharacterSkillService characterSkillService;

    public QuestActionServiceImpl(QuestOfferService questOfferService,
                                  PlayerQuestOfferMapper playerQuestOfferMapper,
                                  QuestConfigMapper questConfigMapper,
                                  PlayerQuestMapper playerQuestMapper,
                                  GamePlayerMapper gamePlayerMapper,
                                  GameSessionMapper gameSessionMapper,
                                  CharacterConfigMapper characterConfigMapper,
                                  PartnerSkillRuleService partnerSkillRuleService,
                                  QuestLifecycleEffectService questLifecycleEffectService,
                                  CharacterSkillService characterSkillService) {
        this.questOfferService = questOfferService;
        this.playerQuestOfferMapper = playerQuestOfferMapper;
        this.questConfigMapper = questConfigMapper;
        this.playerQuestMapper = playerQuestMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.gameSessionMapper = gameSessionMapper;
        this.characterConfigMapper = characterConfigMapper;
        this.partnerSkillRuleService = partnerSkillRuleService;
        this.questLifecycleEffectService = questLifecycleEffectService;
        this.characterSkillService = characterSkillService;
    }

    @Override
    public void validateQuestBoardCell(MapCell cell) {
        if (!isQuestBoardCell(cell)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "not at quest board");
        }
    }

    @Override
    public boolean canAcceptQuestAtCell(GamePlayer gamePlayer, MapCell cell) {
        if (isQuestBoardCell(cell)) {
            return true;
        }
        GameSession gameSession = gameSessionMapper.selectById(gamePlayer.getGameId());
        if (gameSession != null && characterSkillService.canAcceptQuestAnywhere(gameSession, gamePlayer)) {
            return true;
        }
        if (!partnerSkillRuleService.canAcceptQuestAnywhere(gamePlayer.getGameId(), gamePlayer.getId())) {
            return false;
        }
        Integer fixedSocialCost = partnerSkillRuleService.resolveAcceptQuestAnywhereSocialCost(
                gamePlayer.getGameId(),
                gamePlayer.getId()
        );
        return fixedSocialCost == null
                ? hasFullSocial(gamePlayer)
                : hasEnoughSocial(gamePlayer, fixedSocialCost);
    }

    @Override
    public boolean shouldConsumeFullSocialWhenAcceptingAtCell(GamePlayer gamePlayer, MapCell cell) {
        if (isQuestBoardCell(cell)) {
            return false;
        }
        GameSession gameSession = gameSessionMapper.selectById(gamePlayer.getGameId());
        if (gameSession != null && characterSkillService.canAcceptQuestAnywhere(gameSession, gamePlayer)) {
            return false;
        }
        return partnerSkillRuleService.canAcceptQuestAnywhere(gamePlayer.getGameId(), gamePlayer.getId());
    }

    @Override
    public void markAcceptQuestAnywhereUsedIfNeeded(GamePlayer gamePlayer, MapCell cell) {
        if (isQuestBoardCell(cell)) {
            return;
        }
        GameSession gameSession = gameSessionMapper.selectById(gamePlayer.getGameId());
        if (gameSession != null && characterSkillService.canAcceptQuestAnywhere(gameSession, gamePlayer)) {
            characterSkillService.markAcceptQuestAnywhereUsed(gameSession, gamePlayer);
        }
    }

    @Override
    public QuestAcceptResult acceptQuest(Long gameId,
                                         GamePlayer gamePlayer,
                                         Integer slotNo,
                                         boolean consumeFullSocial) {
        return acceptQuest(gameId, gamePlayer, slotNo, consumeFullSocial, "PLAYER_ACCEPT");
    }

    private QuestAcceptResult acceptQuest(Long gameId, GamePlayer gamePlayer, Integer slotNo,
                                          boolean consumeFullSocial, String source) {
        Integer fixedSocialCost = consumeFullSocial
                ? partnerSkillRuleService.resolveAcceptQuestAnywhereSocialCost(gameId, gamePlayer.getId())
                : null;
        if (consumeFullSocial) {
            if (fixedSocialCost == null && !hasFullSocial(gamePlayer)) {
                throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "social points must be full");
            }
            if (fixedSocialCost != null && !hasEnoughSocial(gamePlayer, fixedSocialCost)) {
                throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "not enough social points");
            }
        }
        questOfferService.ensureQuestOffers(gameId);
        PlayerQuestOffer offer = playerQuestOfferMapper.selectByGamePlayerAndSlot(
                gameId,
                QuestOfferService.PUBLIC_QUEST_BOARD_PLAYER_ID,
                slotNo
        );
        if (offer == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "quest offer not found");
        }

        QuestConfig questConfig = questConfigMapper.selectById(offer.getQuestId());
        if (questConfig == null || questConfig.getEnabled() == null || questConfig.getEnabled() != 1) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "quest config unavailable");
        }

        if (playerQuestMapper.selectByGamePlayerAndQuest(gameId, gamePlayer.getId(), questConfig.getId()) != null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "quest already accepted");
        }

        validateActiveQuestLimit(gameId, gamePlayer);

        PlayerQuest playerQuest = new PlayerQuest();
        playerQuest.setGameId(gameId);
        playerQuest.setPlayerId(gamePlayer.getId());
        playerQuest.setQuestId(questConfig.getId());
        playerQuest.setProgress(0);
        playerQuest.setStatus(QUEST_STATUS_IN_PROGRESS);
        GameSession gameSession = gameSessionMapper.selectById(gameId);
        if (gameSession != null) {
            playerQuest.setAcceptedRound(gameSession.getCurrentRound());
            playerQuest.setAcceptedTurnSeq(gameSession.getCurrentTurnSeq());
        }
        playerQuest.setCompletedAt(null);
        if (playerQuestMapper.insert(playerQuest) != 1 || playerQuest.getId() == null) {
            throw new IllegalStateException("任务接取实例写入失败");
        }
        var eventScope = com.ariaplume.es.history.service.GameOperationEventScope.current();
        if (eventScope != null) eventScope.markQuestAccepted(playerQuest.getId());
        List<String> effectLogs = questLifecycleEffectService.applyOnAccept(gameSession, gamePlayer, questConfig);

        int socialBefore = gamePlayer.getCurrentSocialPoints() == null ? 0 : gamePlayer.getCurrentSocialPoints();
        if (consumeFullSocial) {
            int socialAfter = fixedSocialCost == null
                    ? 0
                    : gamePlayer.getCurrentSocialPoints() - fixedSocialCost;
            if (gamePlayerMapper.updateSocialPoints(gamePlayer.getId(), socialAfter) != 1) {
                throw new IllegalStateException("任务接取社交费用写入失败");
            }
            gamePlayer.setCurrentSocialPoints(socialAfter);
        }

        if (playerQuestOfferMapper.deleteById(offer.getId()) != 1) {
            throw new IllegalStateException("任务接取候选移除失败");
        }
        questOfferService.ensureQuestOffers(gameId);

        com.ariaplume.es.quest.event.QuestOperationEvents.resource(gameSession, gamePlayer,
                playerQuest.getId(), questConfig.getId(), questConfig.getQuestCode(), questConfig.getQuestName(),
                gameSession.getStateVersion(), "SOCIAL", socialBefore,
                gamePlayer.getCurrentSocialPoints() == null ? 0 : gamePlayer.getCurrentSocialPoints(), source);
        com.ariaplume.es.quest.event.QuestOperationEvents.lifecycle(gameSession, gamePlayer,
                playerQuest.getId(), questConfig.getId(), questConfig.getQuestCode(), questConfig.getQuestName(),
                gameSession.getStateVersion(), com.ariaplume.es.history.constant.GameEventTypes.QUEST_ACCEPTED,
                "SUCCESS", source);

        QuestUpdateVO questUpdate = new QuestUpdateVO(
                playerQuest.getId(),
                questConfig.getId(),
                questConfig.getQuestName(),
                0,
                questConfig.getTargetCount(),
                QUEST_STATUS_IN_PROGRESS,
                0,
                0
        );
        String message = effectLogs.isEmpty()
                ? "quest accepted"
                : "quest accepted; " + String.join("; ", effectLogs);
        return new QuestAcceptResult(questUpdate, message);
    }

    @Override
    public QuestAcceptResult acceptFirstAvailableQuestIfPossible(Long gameId, GamePlayer gamePlayer) {
        return acceptFirstAvailableQuestIfPossible(gameId, gamePlayer, "AUTO_ACCEPT");
    }

    @Override
    public QuestAcceptResult acceptFirstAvailableQuestIfPossible(Long gameId, GamePlayer gamePlayer, String source) {
        if (!hasQuestCapacity(gameId, gamePlayer)) {
            return null;
        }
        questOfferService.ensureQuestOffers(gameId);
        List<PlayerQuestOfferDetail> offers = playerQuestOfferMapper.selectDetailsByGameAndPlayer(
                gameId,
                QuestOfferService.PUBLIC_QUEST_BOARD_PLAYER_ID
        );
        if (offers.isEmpty()) {
            return null;
        }
        return acceptQuest(gameId, gamePlayer, offers.get(0).getSlotNo(), false, source);
    }

    @Override
    public QuestRefreshResult refreshQuestOffers(Long gameId, GamePlayer gamePlayer, int refreshSocialCost) {
        gamePlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        if (gamePlayer == null || !gameId.equals(gamePlayer.getGameId())) {
            throw new IllegalStateException("任务刷新玩家状态缺失");
        }
        if (gamePlayer.getCurrentSocialPoints() == null || gamePlayer.getCurrentSocialPoints() < refreshSocialCost) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "not enough social points");
        }

        int socialBefore = gamePlayer.getCurrentSocialPoints();
        int socialAfter = socialBefore - refreshSocialCost;
        if (refreshSocialCost != 0 && gamePlayerMapper.updateSocialPoints(gamePlayer.getId(), socialAfter) != 1) {
            throw new IllegalStateException("任务刷新社交支付写入失败");
        }
        gamePlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        socialAfter = gamePlayer.getCurrentSocialPoints();
        var changes = new java.util.ArrayList<com.ariaplume.es.quest.service.result.QuestActionChange>();
        com.ariaplume.es.quest.event.QuestActionEvents.resource(changes, gamePlayer, null, "QUEST_BOARD_REFRESH",
                "SOCIAL", socialBefore, socialAfter);

        List<PlayerQuestOfferDetail> currentOffers = playerQuestOfferMapper.selectDetailsByGameAndPlayer(
                gameId,
                QuestOfferService.PUBLIC_QUEST_BOARD_PLAYER_ID
        );
        for (PlayerQuestOfferDetail currentOffer : currentOffers) {
            changes.add(com.ariaplume.es.quest.event.QuestActionEvents.offer(gamePlayer, currentOffer,
                    com.ariaplume.es.history.constant.GameEventTypes.QUEST_OFFER_REMOVED, "OFFER", "REMOVED"));
            int discarded = questConfigMapper.insertQuestDiscardIgnore(
                    gameId,
                    currentOffer.getQuestId(),
                    QUEST_DISCARD_REASON_REFRESHED
            );
            if (discarded == 1) {
                changes.add(com.ariaplume.es.quest.event.QuestActionEvents.offer(gamePlayer, currentOffer,
                        com.ariaplume.es.history.constant.GameEventTypes.QUEST_OFFER_DISCARDED, "REMOVED", "DISCARD"));
            } else if (discarded != 0) throw new IllegalStateException("任务刷新弃牌写入失败");
        }

        if (playerQuestOfferMapper.deleteByGameAndPlayer(gameId, QuestOfferService.PUBLIC_QUEST_BOARD_PLAYER_ID)
                != currentOffers.size()) throw new IllegalStateException("任务刷新候选移除不完整");
        questOfferService.ensureQuestOffers(gameId);
        var newOffers = playerQuestOfferMapper.selectDetailsByGameAndPlayer(gameId, QuestOfferService.PUBLIC_QUEST_BOARD_PLAYER_ID);
        for (var offer : newOffers) {
            changes.add(com.ariaplume.es.quest.event.QuestActionEvents.offer(gamePlayer, offer,
                    com.ariaplume.es.history.constant.GameEventTypes.QUEST_OFFER_REVEALED, "DECK", "OFFER"));
        }
        changes.add(new com.ariaplume.es.quest.service.result.QuestActionChange(
                com.ariaplume.es.history.constant.GameEventTypes.QUEST_OFFERS_REFRESHED, gamePlayer.getId(),
                "QUEST_BOARD", null, null, null, "QUEST_BOARD", null, null, "QUEST_OFFER_COUNT", newOffers.size() - currentOffers.size(),
                java.util.Map.of("source", "QUEST_BOARD_REFRESH", "boardPlayerId", 0L,
                        "beforeCount", currentOffers.size(), "afterCount", newOffers.size(),
                        "removedCount", currentOffers.size(), "revealedCount", newOffers.size())));
        var session = gameSessionMapper.selectById(gameId);
        com.ariaplume.es.quest.event.QuestActionEvents.record(session, gamePlayer, session.getStateVersion(), changes, gamePlayerMapper);
        return new QuestRefreshResult(socialAfter, "quest offers refreshed").withChanges(changes);
    }

    private boolean hasInteractionTag(MapCell cell, String tag) {
        if (cell.getInteractionTags() == null || cell.getInteractionTags().isBlank()) {
            return false;
        }

        String[] tags = cell.getInteractionTags().split(",");
        for (String item : tags) {
            if (tag.equals(item.trim())) {
                return true;
            }
        }

        return false;
    }

    private void validateActiveQuestLimit(Long gameId, GamePlayer gamePlayer) {
        if (!hasQuestCapacity(gameId, gamePlayer)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "active quest limit reached");
        }
    }

    private boolean hasQuestCapacity(Long gameId, GamePlayer gamePlayer) {
        int activeQuestCount = playerQuestMapper.countInProgressByGameAndPlayer(gameId, gamePlayer.getId());
        int questLimit = partnerSkillRuleService.resolveActiveQuestLimit(gameId, gamePlayer.getId());
        return activeQuestCount < questLimit;
    }

    private boolean isQuestBoardCell(MapCell cell) {
        return cell != null
                && hasInteractionTag(cell, QUEST_BOARD_TAG);
    }

    private boolean hasFullSocial(GamePlayer gamePlayer) {
        CharacterConfig characterConfig = characterConfigMapper.selectById(gamePlayer.getInitialCharacterId());
        int maxSocial = characterConfig == null || characterConfig.getAttrSocial() == null
                ? 0
                : characterConfig.getAttrSocial();
        return gamePlayer.getCurrentSocialPoints() != null
                && gamePlayer.getCurrentSocialPoints().equals(maxSocial);
    }

    private boolean hasEnoughSocial(GamePlayer gamePlayer, int socialCost) {
        return gamePlayer.getCurrentSocialPoints() != null
                && gamePlayer.getCurrentSocialPoints() >= socialCost;
    }
}
