package com.ariaplume.es.investigation.service.impl;

import com.ariaplume.es.boss.service.BossRuntimeService;
import com.ariaplume.es.boss.service.result.BossReleaseResult;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.investigation.service.InvestigationRewardService;
import com.ariaplume.es.investigation.service.result.InvestigationRewardResult;
import com.ariaplume.es.investigation.vo.InvestigationCardVO;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.partner.constant.PartnerConstants;
import com.ariaplume.es.partner.entity.PlayerPartner;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import com.ariaplume.es.partner.service.PartnerSkillRuleService;
import com.ariaplume.es.quest.entity.PlayerQuest;
import com.ariaplume.es.quest.entity.QuestConfig;
import com.ariaplume.es.quest.mapper.PlayerQuestMapper;
import com.ariaplume.es.quest.mapper.QuestConfigMapper;
import com.ariaplume.es.quest.service.QuestLifecycleEffectService;
import com.ariaplume.es.shop.entity.PlayerItem;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import com.ariaplume.es.shop.service.PlayerInventoryService;
import org.springframework.stereotype.Service;
import com.ariaplume.es.investigation.action.InvestigationOperationEvents;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.quest.event.QuestOperationEvents;
import com.ariaplume.es.item.service.result.ItemCardChange;
import com.ariaplume.es.partner.service.result.PartnerActionChange;
import com.ariaplume.es.partner.mapper.PartnerConfigMapper;
import com.ariaplume.es.shop.mapper.ItemConfigMapper;

import java.util.ArrayList;
import java.util.List;

@Service
public class InvestigationRewardServiceImpl implements InvestigationRewardService {

    private static final String CARD_TYPE_ITEM = "ITEM";
    private static final String CARD_TYPE_PARTNER = "PARTNER";
    private static final String CARD_TYPE_TREASURE_QUEST = "TREASURE_QUEST";
    private static final String CARD_TYPE_BOSS = "BOSS";
    private static final String QUEST_STATUS_IN_PROGRESS = "IN_PROGRESS";

    private final PlayerInventoryService playerInventoryService;
    private final PlayerItemMapper playerItemMapper;
    private final PlayerQuestMapper playerQuestMapper;
    private final PlayerPartnerMapper playerPartnerMapper;
    private final PartnerSkillRuleService partnerSkillRuleService;
    private final BossRuntimeService bossRuntimeService;
    private final QuestConfigMapper questConfigMapper;
    private final QuestLifecycleEffectService questLifecycleEffectService;
    private final ItemConfigMapper itemConfigs;
    private final PartnerConfigMapper partnerConfigs;

    public InvestigationRewardServiceImpl(PlayerInventoryService playerInventoryService,
                                          PlayerItemMapper playerItemMapper,
                                          PlayerQuestMapper playerQuestMapper,
                                          PlayerPartnerMapper playerPartnerMapper,
                                          PartnerSkillRuleService partnerSkillRuleService,
                                          BossRuntimeService bossRuntimeService,
                                          QuestConfigMapper questConfigMapper,
                                          QuestLifecycleEffectService questLifecycleEffectService,
                                          ItemConfigMapper itemConfigs, PartnerConfigMapper partnerConfigs) {
        this.playerInventoryService = playerInventoryService;
        this.playerItemMapper = playerItemMapper;
        this.playerQuestMapper = playerQuestMapper;
        this.playerPartnerMapper = playerPartnerMapper;
        this.partnerSkillRuleService = partnerSkillRuleService;
        this.bossRuntimeService = bossRuntimeService;
        this.questConfigMapper = questConfigMapper;
        this.questLifecycleEffectService = questLifecycleEffectService;
        this.itemConfigs = itemConfigs;
        this.partnerConfigs = partnerConfigs;
    }

    @Override
    public InvestigationRewardResult resolveReward(GameSession gameSession,
                                                   GamePlayer gamePlayer,
                                                   InvestigationCardVO card) {
        if (card == null || card.getCardType() == null) {
            return new InvestigationRewardResult(false, "no investigation card drawn");
        }
        return switch (card.getCardType()) {
            case CARD_TYPE_ITEM -> resolveItem(gameSession, gamePlayer, card);
            case CARD_TYPE_TREASURE_QUEST -> resolveTreasureQuest(gameSession, gamePlayer, card);
            case CARD_TYPE_PARTNER -> resolvePartner(gameSession, gamePlayer, card);
            case CARD_TYPE_BOSS -> resolveBoss(gameSession, gamePlayer, card);
            default -> new InvestigationRewardResult(
                    false,
                    "unsupported investigation card type: " + card.getCardType()
            );
        };
    }

    private InvestigationRewardResult resolveItem(GameSession gameSession, GamePlayer gamePlayer,
                                                  InvestigationCardVO card) {
        try {
            playerInventoryService.validateCanGainItem(gamePlayer, 1);
        } catch (BusinessException e) {
            if (e.getErrorCode() == ErrorCode.PLAYER_NEED_ORGANIZE_ITEMS) {
                return new InvestigationRewardResult(
                        false,
                        "load is full, drawn item is pending: " + card.getCardName()
                );
            }
            throw e;
        }

        PlayerItem playerItem = new PlayerItem();
        playerItem.setGameId(gamePlayer.getGameId());
        playerItem.setPlayerId(gamePlayer.getId());
        playerItem.setItemId(card.getTargetId());
        playerItem.setItemCardId(null);
        playerItem.setLocation(ItemConstants.ITEM_LOCATION_HAND);
        if (playerItemMapper.insert(playerItem) != 1 || playerItem.getId() == null)
            throw new IllegalStateException("调查奖励道具未落库");
        var item = itemConfigs.selectById(card.getTargetId());
        if (item == null) throw new IllegalStateException("调查奖励道具配置缺失");
        InvestigationOperationEvents.item(gameSession, gamePlayer, card,
                new ItemCardChange(GameEventTypes.ITEM_ACQUIRED, playerItem.getId(), playerItem.getItemCardId(),
                        item.getId(), item.getItemName(), null, ItemConstants.ITEM_LOCATION_HAND,
                        "INVESTIGATION_REWARD", null));

        return new InvestigationRewardResult(
                true,
                "gained investigation item: " + card.getCardName()
        );
    }

    private InvestigationRewardResult resolveTreasureQuest(GameSession gameSession,
                                                           GamePlayer gamePlayer,
                                                           InvestigationCardVO card) {
        PlayerQuest existingQuest = playerQuestMapper.selectByGamePlayerAndQuest(
                gamePlayer.getGameId(),
                gamePlayer.getId(),
                card.getTargetId()
        );
        if (existingQuest != null) {
            return new InvestigationRewardResult(
                    false,
                    "treasure quest already owned: " + card.getCardName()
            );
        }

        PlayerQuest playerQuest = new PlayerQuest();
        playerQuest.setGameId(gamePlayer.getGameId());
        playerQuest.setPlayerId(gamePlayer.getId());
        playerQuest.setQuestId(card.getTargetId());
        playerQuest.setProgress(0);
        playerQuest.setStatus(QUEST_STATUS_IN_PROGRESS);
        playerQuest.setAcceptedRound(gameSession.getCurrentRound());
        playerQuest.setAcceptedTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        playerQuest.setCompletedAt(null);
        if (playerQuestMapper.insert(playerQuest) != 1 || playerQuest.getId() == null)
            throw new IllegalStateException("调查宝藏任务未落库");

        List<String> logs = new ArrayList<>();
        logs.add("gained treasure quest: " + card.getCardName());
        QuestConfig questConfig = questConfigMapper.selectById(card.getTargetId());
        if (questConfig == null) throw new IllegalStateException("调查宝藏任务配置缺失");
        if (InvestigationOperationEvents.active()) {
            GameOperationEventScope.current().markQuestAccepted(playerQuest.getId());
            QuestOperationEvents.lifecycle(gameSession, gamePlayer, playerQuest.getId(), questConfig.getId(),
                    questConfig.getQuestCode(), questConfig.getQuestName(), gameSession.getStateVersion(),
                    GameEventTypes.QUEST_ACCEPTED, "SUCCESS", "INVESTIGATION_REWARD");
        }
        logs.addAll(questLifecycleEffectService.applyOnAccept(gameSession, gamePlayer, questConfig));

        return new InvestigationRewardResult(
                true,
                String.join("; ", logs)
        );
    }

    private InvestigationRewardResult resolvePartner(GameSession gameSession,
                                                     GamePlayer gamePlayer,
                                                     InvestigationCardVO card) {
        PlayerPartner existingPartner = playerPartnerMapper.selectByGamePlayerAndPartner(
                gamePlayer.getGameId(),
                gamePlayer.getId(),
                card.getTargetId()
        );
        if (existingPartner != null) {
            return new InvestigationRewardResult(
                    false,
                    "investigation partner already owned: " + card.getCardName()
            );
        }

        if (partnerSkillRuleService.wouldExceedPartnerSlotLimit(
                gamePlayer.getGameId(),
                gamePlayer.getId(),
                card.getTargetId()
        )) {
            return new InvestigationRewardResult(
                    false,
                    "partner slots are full, drawn partner is pending: " + card.getCardName()
            );
        }

        PlayerPartner playerPartner = new PlayerPartner();
        playerPartner.setGameId(gamePlayer.getGameId());
        playerPartner.setPlayerId(gamePlayer.getId());
        playerPartner.setPartnerId(card.getTargetId());
        playerPartner.setPartnerCardId(null);
        playerPartner.setStatus(PartnerConstants.PARTNER_STATUS_PENDING_ACTIVE);
        playerPartner.setEffectiveTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()) + 1);
        if (playerPartnerMapper.insert(playerPartner) != 1 || playerPartner.getId() == null)
            throw new IllegalStateException("调查奖励伙伴未落库");
        var partner = partnerConfigs.selectById(card.getTargetId());
        if (partner == null) throw new IllegalStateException("调查奖励伙伴配置缺失");
        InvestigationOperationEvents.partner(gameSession, gamePlayer, card, new PartnerActionChange(
                GameEventTypes.PARTNER_RECRUITED, gamePlayer.getId(), playerPartner.getId(), partner.getId(),
                partner.getPartnerCode(), partner.getPartnerName(), null, playerPartner.getPartnerCardId(),
                null, playerPartner.getStatus(), null, null, "INVESTIGATION_REWARD"));

        return new InvestigationRewardResult(
                true,
                "gained investigation partner, effective next turn: " + card.getCardName()
        );
    }

    private InvestigationRewardResult resolveBoss(GameSession gameSession,
                                                  GamePlayer gamePlayer,
                                                  InvestigationCardVO card) {
        List<String> logs = new ArrayList<>();
        BossReleaseResult release = bossRuntimeService.releaseBossResult(
                gameSession,
                gamePlayer,
                card.getTargetId(),
                card.getGameCardId(),
                logs
        );
        if (release == null || release.boss() == null) throw new IllegalStateException("调查释放反派结果缺失");
        var gameBoss = release.boss();
        if (release.created()) {
            var data = InvestigationOperationEvents.cardIdentity(card);
            data.put("source", "INVESTIGATION_REWARD"); data.put("gameBossId", gameBoss.getGameBossId());
            data.put("bossId", gameBoss.getBossId()); data.put("releasedByPlayerId", gameBoss.getReleasedByPlayerId());
            data.put("fromStatus", null); data.put("toStatus", gameBoss.getStatus());
            InvestigationOperationEvents.record(gameSession, gamePlayer, gameSession.getStateVersion(),
                    GameEventTypes.INVESTIGATION_BOSS_RELEASED, "GAME_BOSS", gameBoss.getGameBossId(),
                    gameBoss.getBossCode(), gameBoss.getBossName(), "BOSS", gameBoss.getBossId(),
                    gameBoss.getBossCode(), "SUCCESS", "BOSS_STATUS", null, data);
        }

        String bossName = gameBoss == null ? card.getCardName() : gameBoss.getBossName();
        String suffix = logs.isEmpty() ? "" : "; " + String.join("; ", logs);
        return new InvestigationRewardResult(
                true,
                "released boss: " + bossName + suffix
        );
    }

    private Long safeTurnSeq(Long currentTurnSeq) {
        return currentTurnSeq == null || currentTurnSeq < 1 ? 1L : currentTurnSeq;
    }
}
