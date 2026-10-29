package com.ariaplume.es.quest.service.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.effect.entity.GameMapEffectState;
import com.ariaplume.es.effect.mapper.GameMapEffectStateMapper;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.item.service.result.ItemGrantResult;
import com.ariaplume.es.item.service.result.ItemCardChange;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.partner.constant.PartnerConstants;
import com.ariaplume.es.partner.entity.GamePartnerCard;
import com.ariaplume.es.partner.entity.PartnerOfferCardDetail;
import com.ariaplume.es.partner.entity.PlayerPartnerOffer;
import com.ariaplume.es.partner.mapper.GamePartnerCardMapper;
import com.ariaplume.es.partner.mapper.PlayerPartnerOfferMapper;
import com.ariaplume.es.quest.constant.QuestRewardEffectIds;
import com.ariaplume.es.quest.entity.QuestConfig;
import com.ariaplume.es.quest.service.QuestRewardService;
import com.ariaplume.es.quest.service.result.QuestRewardContext;
import com.ariaplume.es.quest.service.result.QuestSpecialRewardResult;
import com.ariaplume.es.shop.entity.GameItemCard;
import com.ariaplume.es.shop.entity.ItemConfig;
import com.ariaplume.es.shop.entity.PlayerItem;
import com.ariaplume.es.shop.mapper.GameItemCardMapper;
import com.ariaplume.es.shop.mapper.ItemConfigMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import com.ariaplume.es.shop.service.ItemDeckService;
import com.ariaplume.es.shop.service.PlayerInventoryService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class QuestRewardServiceImpl implements QuestRewardService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final int CURRENT_CELL_ONLY_RANGE = 0;
    private static final String REWARD_CHOICE_PRESTIGE = "PRESTIGE";
    private static final String REWARD_CHOICE_PARTNER = "PARTNER";
    private static final String REWARD_CHOICE_COINS = "COINS";
    private static final int CHOICE_PRESTIGE_REWARD = 4;
    private static final int CHOICE_PARTNER_OFFER_COUNT = 1;
    private static final int BABY_ALICORN_PRESTIGE_REWARD = 2;
    private static final int BABY_ALICORN_COINS_REWARD = 4;

    private final ItemDeckService itemDeckService;
    private final PlayerInventoryService playerInventoryService;
    private final PlayerItemMapper playerItemMapper;
    private final ItemConfigMapper itemConfigMapper;
    private final GameItemCardMapper gameItemCardMapper;
    private final GameMapEffectStateMapper gameMapEffectStateMapper;
    private final GamePartnerCardMapper gamePartnerCardMapper;
    private final PlayerPartnerOfferMapper playerPartnerOfferMapper;

    public QuestRewardServiceImpl(ItemDeckService itemDeckService,
                                  PlayerInventoryService playerInventoryService,
                                  PlayerItemMapper playerItemMapper,
                                  ItemConfigMapper itemConfigMapper,
                                  GameItemCardMapper gameItemCardMapper,
                                  GameMapEffectStateMapper gameMapEffectStateMapper,
                                  GamePartnerCardMapper gamePartnerCardMapper,
                                  PlayerPartnerOfferMapper playerPartnerOfferMapper) {
        this.itemDeckService = itemDeckService;
        this.playerInventoryService = playerInventoryService;
        this.playerItemMapper = playerItemMapper;
        this.itemConfigMapper = itemConfigMapper;
        this.gameItemCardMapper = gameItemCardMapper;
        this.gameMapEffectStateMapper = gameMapEffectStateMapper;
        this.gamePartnerCardMapper = gamePartnerCardMapper;
        this.playerPartnerOfferMapper = playerPartnerOfferMapper;
    }

    @Override
    public ItemGrantResult grantRandomItems(GamePlayer gamePlayer, int itemCount) {
        if (itemCount <= 0) {
            return ItemGrantResult.empty();
        }
        playerInventoryService.validateCanGainItem(gamePlayer, itemCount);

        List<String> itemNames = new ArrayList<>();
        List<ItemCardChange> changes = new ArrayList<>();
        for (int i = 0; i < itemCount; i++) {
            GameItemCard itemCard = itemDeckService.drawItemCard(gamePlayer.getGameId());
            if (itemCard == null) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "item deck is empty");
            }
            ItemConfig itemConfig = itemConfigMapper.selectById(itemCard.getItemId());
            if (itemConfig == null || !Integer.valueOf(1).equals(itemConfig.getEnabled())) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "drawn item config is not available");
            }

            PlayerItem playerItem = new PlayerItem();
            playerItem.setGameId(gamePlayer.getGameId());
            playerItem.setPlayerId(gamePlayer.getId());
            playerItem.setItemId(itemCard.getItemId());
            playerItem.setItemCardId(itemCard.getId());
            playerItem.setLocation(ItemConstants.ITEM_LOCATION_HAND);
            requireRewardWrite(playerItemMapper.insert(playerItem));
            if (playerItem.getId() == null) throw new IllegalStateException("任务奖励未生成道具实例");
            requireRewardWrite(gameItemCardMapper.moveToPlayer(
                    itemCard.getId(),
                    gamePlayer.getId(),
                    playerItem.getId(),
                    ItemConstants.ITEM_LOCATION_HAND
            ));
            itemNames.add(itemConfig.getItemName());
            changes.add(acquired(playerItem, itemConfig, "QUEST_REWARD"));
        }
        return new ItemGrantResult(itemNames, changes);
    }

    @Override
    public QuestSpecialRewardResult applySpecialRewards(GameSession gameSession,
                                                        GamePlayer gamePlayer,
                                                        QuestConfig questConfig,
                                                        QuestRewardContext rewardContext) {
        if (questConfig == null || questConfig.getRewardSpecialEffectId() == null) {
            return QuestSpecialRewardResult.empty();
        }
        if (QuestRewardEffectIds.CHOICE_PARTNER_OFFER_1_OR_PRESTIGE_4.equals(questConfig.getRewardSpecialEffectId())) {
            return applyPartnerOrPrestigeChoice(gameSession, gamePlayer, rewardContext);
        }
        if (QuestRewardEffectIds.DRAW_QUEST_FASHION_ITEM.equals(questConfig.getRewardSpecialEffectId())) {
            ItemGrantResult grant = grantTaggedRandomItem(
                    gamePlayer,
                    ItemConstants.ITEM_SOURCE_TAG_QUEST_FASHION,
                    "quest reward fashion item"
            );
            return new QuestSpecialRewardResult(0, 0, grant.messages(), grant.changes());
        }
        if (QuestRewardEffectIds.CHOICE_PRESTIGE_2_OR_COINS_4.equals(questConfig.getRewardSpecialEffectId())) {
            return applyPrestigeOrCoinsChoice(rewardContext);
        }
        if (QuestRewardEffectIds.QUEST_EXCHANGE_PRESTIGE_COIN_COST_MINUS_1.equals(questConfig.getRewardSpecialEffectId())) {
            return QuestSpecialRewardResult.logs(Collections.singletonList(
                    "quest effect active: exchange prestige coin cost -1"
            ));
        }
        if (QuestRewardEffectIds.IMMEDIATE_WIN.equals(questConfig.getRewardSpecialEffectId())) {
            return QuestSpecialRewardResult.logs(Collections.singletonList("quest reward: immediate win condition met"));
        }
        Integer difficultyModifier = resolveInvestigationDifficultyModifier(questConfig.getRewardSpecialEffectId());
        if (difficultyModifier != null) {
            return QuestSpecialRewardResult.logs(applyCurrentCellInvestigationDifficultyModifier(
                    gameSession,
                    gamePlayer,
                    questConfig,
                    difficultyModifier
            ));
        }
        return QuestSpecialRewardResult.logs(Collections.singletonList(
                "quest special reward not implemented: " + questConfig.getRewardSpecialEffectId()
        ));
    }

    private QuestSpecialRewardResult applyPartnerOrPrestigeChoice(GameSession gameSession,
                                                                  GamePlayer gamePlayer,
                                                                  QuestRewardContext rewardContext) {
        String rewardChoice = normalizeRewardChoice(rewardContext == null ? null : rewardContext.getRewardChoice());
        if (REWARD_CHOICE_PRESTIGE.equals(rewardChoice)) {
            return new QuestSpecialRewardResult(
                    0,
                    CHOICE_PRESTIGE_REWARD,
                    Collections.singletonList("quest reward choice: +" + CHOICE_PRESTIGE_REWARD + " prestige")
            );
        }
        if (REWARD_CHOICE_PARTNER.equals(rewardChoice)) {
            return openOnePartnerOffer(gameSession, gamePlayer);
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "rewardChoice must be PRESTIGE or PARTNER");
    }

    private QuestSpecialRewardResult applyPrestigeOrCoinsChoice(QuestRewardContext rewardContext) {
        String rewardChoice = normalizeRewardChoice(rewardContext == null ? null : rewardContext.getRewardChoice());
        if (REWARD_CHOICE_PRESTIGE.equals(rewardChoice)) {
            return new QuestSpecialRewardResult(
                    0,
                    BABY_ALICORN_PRESTIGE_REWARD,
                    Collections.singletonList("quest reward choice: +" + BABY_ALICORN_PRESTIGE_REWARD + " prestige")
            );
        }
        if (REWARD_CHOICE_COINS.equals(rewardChoice)) {
            return new QuestSpecialRewardResult(
                    BABY_ALICORN_COINS_REWARD,
                    0,
                    Collections.singletonList("quest reward choice: +" + BABY_ALICORN_COINS_REWARD + " coins")
            );
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "rewardChoice must be PRESTIGE or COINS");
    }

    private ItemGrantResult grantTaggedRandomItem(GamePlayer gamePlayer, String sourceTag, String logPrefix) {
        if (gamePlayer == null) {
            return ItemGrantResult.empty();
        }
        playerInventoryService.validateCanGainItem(gamePlayer, 1);

        GameItemCard itemCard = itemDeckService.drawItemCard(gamePlayer.getGameId());
        if (itemCard == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "item deck is empty");
        }
        ItemConfig itemConfig = itemConfigMapper.selectById(itemCard.getItemId());
        if (itemConfig == null || !Integer.valueOf(1).equals(itemConfig.getEnabled())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "drawn item config is not available");
        }

        PlayerItem playerItem = new PlayerItem();
        playerItem.setGameId(gamePlayer.getGameId());
        playerItem.setPlayerId(gamePlayer.getId());
        playerItem.setItemId(itemCard.getItemId());
        playerItem.setItemCardId(itemCard.getId());
        playerItem.setLocation(ItemConstants.ITEM_LOCATION_HAND);
        playerItem.setSourceTag(sourceTag);
        requireRewardWrite(playerItemMapper.insert(playerItem));
        if (playerItem.getId() == null) throw new IllegalStateException("任务奖励未生成道具实例");
        requireRewardWrite(gameItemCardMapper.moveToPlayer(
                itemCard.getId(),
                gamePlayer.getId(),
                playerItem.getId(),
                ItemConstants.ITEM_LOCATION_HAND
        ));
        return new ItemGrantResult(List.of(logPrefix + ": " + itemConfig.getItemName()),
                List.of(acquired(playerItem, itemConfig, "QUEST_SPECIAL_REWARD")));
    }

    private ItemCardChange acquired(PlayerItem item, ItemConfig config, String source) {
        return new ItemCardChange(GameEventTypes.ITEM_ACQUIRED, item.getId(), item.getItemCardId(),
                item.getItemId(), config.getItemName(), "DECK", ItemConstants.ITEM_LOCATION_HAND,
                source, null);
    }

    private void requireRewardWrite(int count) {
        if (count != 1) throw new IllegalStateException("任务奖励写入失败");
    }

    private QuestSpecialRewardResult openOnePartnerOffer(GameSession gameSession, GamePlayer gamePlayer) {
        if (gameSession == null || gamePlayer == null) {
            return QuestSpecialRewardResult.empty();
        }
        PlayerPartnerOffer openOffer = playerPartnerOfferMapper.selectOpenByGameAndPlayer(
                gameSession.getId(),
                gamePlayer.getId()
        );
        if (openOffer != null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "please resolve current partner offer first");
        }

        gamePartnerCardMapper.insertDeckCardsForGame(gameSession.getId());
        List<GamePartnerCard> deckCards = gamePartnerCardMapper.selectDeckCardsRandom(
                gameSession.getId(),
                CHOICE_PARTNER_OFFER_COUNT
        );
        if (deckCards.isEmpty()) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "partner deck has no available cards");
        }

        PlayerPartnerOffer offer = new PlayerPartnerOffer();
        offer.setGameId(gameSession.getId());
        offer.setPlayerId(gamePlayer.getId());
        offer.setStatus(PartnerConstants.PARTNER_OFFER_STATUS_OPEN);
        offer.setCheckResult(null);
        offer.setOfferedCount(deckCards.size());
        offer.setCreatedRound(gameSession.getCurrentRound());
        offer.setCreatedTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        requireRewardWrite(playerPartnerOfferMapper.insert(offer));
        if (offer.getId() == null) throw new IllegalStateException("任务奖励未生成伙伴候选实例");

        requireRewardWrite(gamePartnerCardMapper.moveToOffer(deckCards.get(0).getId(), offer.getId(), 1));
        List<PartnerOfferCardDetail> offerDetails = gamePartnerCardMapper.selectOfferDetails(offer.getId());
        if (offerDetails.size() != 1) throw new IllegalStateException("任务奖励伙伴候选身份不完整");
        var detail = offerDetails.get(0);
        var change = new com.ariaplume.es.partner.service.result.PartnerActionChange(
                GameEventTypes.PARTNER_OFFER_REVEALED, gamePlayer.getId(), null, detail.getPartnerId(),
                detail.getPartnerCode(), detail.getPartnerName(), offer.getId(), detail.getPartnerCardId(),
                "DECK", "OFFER", null, null, "QUEST_SPECIAL_REWARD");
        return new QuestSpecialRewardResult(0, 0,
                List.of("quest reward choice: revealed " + detail.getPartnerName() + " for recruitment"),
                List.of(), List.of(change));
    }

    private String normalizeRewardChoice(String rewardChoice) {
        if (rewardChoice == null || rewardChoice.isBlank()) {
            return null;
        }
        String normalized = rewardChoice.trim().toUpperCase();
        if ("PRESTIGE_4".equals(normalized) || "REPUTATION".equals(normalized)) {
            return REWARD_CHOICE_PRESTIGE;
        }
        if ("PRESTIGE_2".equals(normalized)) {
            return REWARD_CHOICE_PRESTIGE;
        }
        if ("COIN".equals(normalized) || "COINS_4".equals(normalized)) {
            return REWARD_CHOICE_COINS;
        }
        if ("PARTNER_OFFER_1".equals(normalized) || "PARTNER_CARD".equals(normalized)) {
            return REWARD_CHOICE_PARTNER;
        }
        return normalized;
    }

    private List<String> applyCurrentCellInvestigationDifficultyModifier(GameSession gameSession,
                                                                         GamePlayer gamePlayer,
                                                                         QuestConfig questConfig,
                                                                         int difficultyModifier) {
        if (gameSession == null || gamePlayer == null || gamePlayer.getCurrentCellId() == null) {
            return Collections.emptyList();
        }

        GameMapEffectState effectState = new GameMapEffectState();
        effectState.setGameId(gameSession.getId());
        effectState.setMapId(gameSession.getMapConfigId());
        effectState.setSourcePlayerId(gamePlayer.getId());
        effectState.setSourceItemId(null);
        effectState.setTargetCellId(gamePlayer.getCurrentCellId());
        effectState.setSpecialEffectId(questConfig.getRewardSpecialEffectId());
        effectState.setRangeDistance(CURRENT_CELL_ONLY_RANGE);
        effectState.setDifficultyModifier(difficultyModifier);
        effectState.setStatus(STATUS_ACTIVE);
        effectState.setStartRound(gameSession.getCurrentRound());
        effectState.setStartTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        effectState.setExpireRound(null);
        effectState.setExpireTurnSeq(null);
        gameMapEffectStateMapper.insert(effectState);

        return Collections.singletonList("quest effect: current cell investigation difficulty " + difficultyModifier);
    }

    private Integer resolveInvestigationDifficultyModifier(String effectId) {
        if (QuestRewardEffectIds.CELL_INVESTIGATION_DIFFICULTY_MINUS_2.equals(effectId)) {
            return -2;
        }
        if (QuestRewardEffectIds.CELL_INVESTIGATION_DIFFICULTY_MINUS_3.equals(effectId)) {
            return -3;
        }
        if (QuestRewardEffectIds.CELL_INVESTIGATION_DIFFICULTY_MINUS_4.equals(effectId)) {
            return -4;
        }
        return null;
    }

    private Long safeTurnSeq(Long turnSeq) {
        return turnSeq == null || turnSeq < 1 ? 1L : turnSeq;
    }
}
