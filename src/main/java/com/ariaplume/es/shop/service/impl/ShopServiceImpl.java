package com.ariaplume.es.shop.service.impl;

import com.ariaplume.es.item.service.result.ItemCardChange;
import com.ariaplume.es.history.constant.GameEventTypes;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.boss.service.SombraService;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.item.effect.ItemEffectEngine;
import com.ariaplume.es.item.effect.ItemEffectExecutionResult;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.partner.service.PartnerItemEffectService;
import com.ariaplume.es.partner.service.PartnerSkillRuleService;
import com.ariaplume.es.shop.entity.GameItemCard;
import com.ariaplume.es.shop.entity.ItemConfig;
import com.ariaplume.es.shop.entity.PlayerItem;
import com.ariaplume.es.shop.entity.ReservedShopItemDetail;
import com.ariaplume.es.shop.entity.ShopShelfItem;
import com.ariaplume.es.shop.mapper.GameItemCardMapper;
import com.ariaplume.es.shop.mapper.ItemEffectStateMapper;
import com.ariaplume.es.shop.mapper.ItemConfigMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import com.ariaplume.es.shop.mapper.PlayerReservedShopItemMapper;
import com.ariaplume.es.shop.mapper.ShopShelfMapper;
import com.ariaplume.es.shop.service.ItemDeckService;
import com.ariaplume.es.shop.service.PlayerInventoryService;
import com.ariaplume.es.shop.service.ShopService;
import com.ariaplume.es.shop.service.result.ShopBuyExecutionResult;
import com.ariaplume.es.shop.service.result.ShopSellExecutionResult;
import com.ariaplume.es.shop.vo.BoughtItemVO;
import com.ariaplume.es.shop.vo.CurrentShopResponse;
import com.ariaplume.es.shop.vo.ItemSellResultVO;
import com.ariaplume.es.shop.vo.ReservedShopItemVO;
import com.ariaplume.es.shop.vo.ShopBuyResultVO;
import com.ariaplume.es.shop.vo.ShopRefreshResultVO;
import com.ariaplume.es.shop.vo.ShopShelfItemVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class ShopServiceImpl implements ShopService {

    private static final int SHOP_REFRESH_SOCIAL_COST = 2;
    private static final int SHOP_BUY_SOCIAL_COST = 1;
    private static final int SHOP_SELL_SOCIAL_COST = 1;
    private static final String SHOP_CELL_TAG = "SHOP";
    private static final String ITEM_CARD_DISCARD_REASON_REFRESHED = "REFRESHED";
    private static final String ITEM_CARD_DISCARD_REASON_SOLD = "SOLD";
    private static final String RESERVED_ITEM_STATUS_BOUGHT = "BOUGHT";
    private static final String FASHION_REWARD_CHOICE_COIN = "COIN";
    private static final String FASHION_REWARD_CHOICE_PRESTIGE = "PRESTIGE";
    private static final String PAYLOAD_FASHION_REWARD_CHOICE = "fashionRewardChoice";
    private static final int QUEST_FASHION_SELL_PRESTIGE_REWARD = 1;
    private static final int QUEST_FASHION_SELL_COIN_REWARD = 3;
    private static final int PARTNER_RARITY_FASHION_SELL_PRESTIGE_REWARD = 2;
    private static final int PARTNER_RARITY_FASHION_SELL_COIN_REWARD = 4;

    private final MapCellMapper mapCellMapper;
    private final ShopShelfMapper shopShelfMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final GameItemCardMapper gameItemCardMapper;
    private final ItemEffectStateMapper itemEffectStateMapper;
    private final ItemConfigMapper itemConfigMapper;
    private final PlayerItemMapper playerItemMapper;
    private final PlayerReservedShopItemMapper playerReservedShopItemMapper;
    private final ItemDeckService itemDeckService;
    private final PlayerInventoryService playerInventoryService;
    private final ItemEffectEngine itemEffectEngine;
    private final PartnerSkillRuleService partnerSkillRuleService;
    private final PartnerItemEffectService partnerItemEffectService;
    private final SombraService sombraService;

    public ShopServiceImpl(MapCellMapper mapCellMapper,
                           ShopShelfMapper shopShelfMapper,
                           GamePlayerMapper gamePlayerMapper,
                           GameItemCardMapper gameItemCardMapper,
                           ItemEffectStateMapper itemEffectStateMapper,
                           ItemConfigMapper itemConfigMapper,
                           PlayerItemMapper playerItemMapper,
                           PlayerReservedShopItemMapper playerReservedShopItemMapper,
                           ItemDeckService itemDeckService,
                           PlayerInventoryService playerInventoryService,
                           ItemEffectEngine itemEffectEngine,
                           PartnerSkillRuleService partnerSkillRuleService,
                           PartnerItemEffectService partnerItemEffectService,
                           SombraService sombraService) {
        this.mapCellMapper = mapCellMapper;
        this.shopShelfMapper = shopShelfMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.gameItemCardMapper = gameItemCardMapper;
        this.itemEffectStateMapper = itemEffectStateMapper;
        this.itemConfigMapper = itemConfigMapper;
        this.playerItemMapper = playerItemMapper;
        this.playerReservedShopItemMapper = playerReservedShopItemMapper;
        this.itemDeckService = itemDeckService;
        this.playerInventoryService = playerInventoryService;
        this.itemEffectEngine = itemEffectEngine;
        this.partnerSkillRuleService = partnerSkillRuleService;
        this.partnerItemEffectService = partnerItemEffectService;
        this.sombraService = sombraService;
    }

    @Override
    public CurrentShopResponse getCurrentShop(Long gameId, Long mapConfigId, Long playerId) {
        MapCell shopCell = resolveShopCell(mapConfigId);
        List<ShopShelfItem> shelfItems = shopShelfMapper.selectShelfItems(gameId, shopCell.getId());
        List<ShopShelfItemVO> itemViews = new ArrayList<>();

        for (ShopShelfItem shelfItem : shelfItems) {
            itemViews.add(toShopShelfItemVO(shelfItem));
        }

        return new CurrentShopResponse(
                shopCell.getId(),
                shopCell.getCellName(),
                SHOP_REFRESH_SOCIAL_COST,
                itemViews.size(),
                itemViews,
                buildReservedItems(gameId, playerId)
        );
    }

    @Override
    public ShopBuyExecutionResult buyItem(GameSession gameSession, GamePlayer gamePlayer, Long currentCellId, Long shelfSlotId) {
        ShopShelfItem shelfItem = shopShelfMapper.selectById(shelfSlotId);

        if (shelfItem == null
                || !gamePlayer.getGameId().equals(shelfItem.getGameId())
                || !currentCellId.equals(shelfItem.getCellId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "货架槽位不存在");
        }

        if (gamePlayer.getCoins() == null || gamePlayer.getCoins() < shelfItem.getBuyPrice()) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH);
        }

        if (gamePlayer.getCurrentSocialPoints() == null
                || gamePlayer.getCurrentSocialPoints() < SHOP_BUY_SOCIAL_COST) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH);
        }

        playerInventoryService.validateCanGainItem(gamePlayer, 1);

        GameItemCard newItemCard = itemDeckService.drawItemCard(gamePlayer.getGameId());
        ItemConfig newItem = newItemCard == null ? null : itemConfigMapper.selectById(newItemCard.getItemId());

        int coinsAfter = gamePlayer.getCoins() - shelfItem.getBuyPrice();
        int socialAfter = gamePlayer.getCurrentSocialPoints() - SHOP_BUY_SOCIAL_COST;
        gamePlayerMapper.updateCoinsAndSocialPoints(gamePlayer.getId(), coinsAfter, socialAfter);

        PlayerItem playerItem = new PlayerItem();
        playerItem.setGameId(gamePlayer.getGameId());
        playerItem.setPlayerId(gamePlayer.getId());
        playerItem.setItemId(shelfItem.getItemId());
        playerItem.setItemCardId(shelfItem.getItemCardId());
        playerItem.setLocation(ItemConstants.ITEM_LOCATION_HAND);
        playerItemMapper.insert(playerItem);

        if (shelfItem.getItemCardId() != null) {
            gameItemCardMapper.moveToPlayer(
                    shelfItem.getItemCardId(),
                    gamePlayer.getId(),
                    playerItem.getId(),
                    ItemConstants.ITEM_LOCATION_HAND
            );
        }

        if (newItemCard == null || newItem == null) {
            shopShelfMapper.deleteById(shelfSlotId);
        } else {
            shopShelfMapper.updateItemId(shelfSlotId, newItem.getId(), newItemCard.getId());
            gameItemCardMapper.moveToShelf(newItemCard.getId(), shelfSlotId);
        }

        BoughtItemVO boughtItem = new BoughtItemVO(
                playerItem.getId(),
                shelfItem.getItemId(),
                shelfItem.getItemName(),
                ItemConstants.ITEM_LOCATION_HAND
        );
        ShopBuyResultVO shopBuy = new ShopBuyResultVO(
                boughtItem,
                coinsAfter,
                newItem == null ? null : toShopShelfItemVO(shelfSlotId, newItem)
        );

        return new ShopBuyExecutionResult(
                shopBuy,
                shelfItem.getItemName(),
                shelfItem.getBuyPrice(),
                sombraService.applyShopPurchaseTax(gameSession, gamePlayer, shelfItem.getBuyPrice())
        );
    }

    @Override
    public ShopBuyExecutionResult buyReservedItem(GameSession gameSession, GamePlayer gamePlayer, Long reservedItemId) {
        ReservedShopItemDetail reservedItem = playerReservedShopItemMapper.selectActiveById(
                reservedItemId,
                gamePlayer.getGameId(),
                gamePlayer.getId()
        );
        if (reservedItem == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "reserved shop item not found");
        }
        if (gamePlayer.getCoins() == null || gamePlayer.getCoins() < reservedItem.getBuyPrice()) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH);
        }
        if (gamePlayer.getCurrentSocialPoints() == null
                || gamePlayer.getCurrentSocialPoints() < SHOP_BUY_SOCIAL_COST) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH);
        }

        playerInventoryService.validateCanGainItem(gamePlayer, 1);

        int coinsAfter = gamePlayer.getCoins() - reservedItem.getBuyPrice();
        int socialAfter = gamePlayer.getCurrentSocialPoints() - SHOP_BUY_SOCIAL_COST;
        gamePlayerMapper.updateCoinsAndSocialPoints(gamePlayer.getId(), coinsAfter, socialAfter);

        PlayerItem playerItem = new PlayerItem();
        playerItem.setGameId(gamePlayer.getGameId());
        playerItem.setPlayerId(gamePlayer.getId());
        playerItem.setItemId(reservedItem.getItemId());
        playerItem.setItemCardId(reservedItem.getItemCardId());
        playerItem.setLocation(ItemConstants.ITEM_LOCATION_HAND);
        playerItemMapper.insert(playerItem);

        if (reservedItem.getItemCardId() != null) {
            gameItemCardMapper.moveToPlayer(
                    reservedItem.getItemCardId(),
                    gamePlayer.getId(),
                    playerItem.getId(),
                    ItemConstants.ITEM_LOCATION_HAND
            );
        }
        playerReservedShopItemMapper.updateStatus(reservedItem.getReservedItemId(), RESERVED_ITEM_STATUS_BOUGHT);

        BoughtItemVO boughtItem = new BoughtItemVO(
                playerItem.getId(),
                reservedItem.getItemId(),
                reservedItem.getItemName(),
                ItemConstants.ITEM_LOCATION_HAND
        );
        return new ShopBuyExecutionResult(
                new ShopBuyResultVO(boughtItem, coinsAfter, null),
                reservedItem.getItemName(),
                reservedItem.getBuyPrice(),
                sombraService.applyShopPurchaseTax(gameSession, gamePlayer, reservedItem.getBuyPrice())
        );
    }

    @Override
    public ShopRefreshResultVO refreshShop(GamePlayer gamePlayer, Long currentCellId, Map<String, Object> payload) {
        Integer refreshCredits = itemEffectStateMapper.selectShopRefreshCredits(
                gamePlayer.getGameId(),
                gamePlayer.getId()
        );
        boolean freeRefresh = refreshCredits != null && refreshCredits > 0;
        int refreshCost = freeRefresh ? 0 : SHOP_REFRESH_SOCIAL_COST;

        if (!freeRefresh
                && (gamePlayer.getCurrentSocialPoints() == null
                || gamePlayer.getCurrentSocialPoints() < SHOP_REFRESH_SOCIAL_COST)) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH);
        }

        List<ShopShelfItem> shelfItems = shopShelfMapper.selectShelfItems(gamePlayer.getGameId(), currentCellId);
        if (shelfItems.isEmpty()) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "当前商店没有可刷新货架");
        }

        int socialAfter = (gamePlayer.getCurrentSocialPoints() == null ? 0 : gamePlayer.getCurrentSocialPoints())
                - refreshCost;
        if (freeRefresh) {
            if (itemEffectStateMapper.consumeShopRefreshCredit(gamePlayer.getGameId(), gamePlayer.getId()) != 1) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "免费刷新额度已变化，请刷新状态后重试");
            }
        } else {
            gamePlayerMapper.updateSocialPoints(gamePlayer.getId(), socialAfter);
        }

        List<ShopShelfItemVO> refreshedItems = new ArrayList<>();
        List<String> messages = new ArrayList<>();
        List<ItemCardChange> itemChanges = new ArrayList<>();
        boolean rockhoofSwapApplied = false;
        for (ShopShelfItem shelfItem : shelfItems) {
            if (shelfItem.getItemCardId() != null) {
                gameItemCardMapper.discardCard(shelfItem.getItemCardId(), ITEM_CARD_DISCARD_REASON_REFRESHED);
                itemChanges.add(new ItemCardChange(GameEventTypes.ITEM_DISCARDED, null,
                        shelfItem.getItemCardId(), shelfItem.getItemId(), shelfItem.getItemName(),
                        "SHELF", "DISCARD", ITEM_CARD_DISCARD_REASON_REFRESHED));
                if (!rockhoofSwapApplied) {
                    List<ItemCardChange> swapChanges = partnerItemEffectService.applyRockhoofSwapIfRequested(
                            gamePlayer,
                            shelfItem.getItemCardId(),
                            payload,
                            messages
                    );
                    rockhoofSwapApplied = swapChanges != null && !swapChanges.isEmpty();
                    if (rockhoofSwapApplied) {
                        itemChanges.addAll(swapChanges);
                    }
                }
            }

            GameItemCard newItemCard = itemDeckService.drawItemCard(gamePlayer.getGameId());
            ItemConfig newItem = newItemCard == null ? null : itemConfigMapper.selectById(newItemCard.getItemId());
            if (newItem == null) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "没有可刷新商品");
            }

            shopShelfMapper.updateItemId(shelfItem.getShelfSlotId(), newItem.getId(), newItemCard.getId());
            gameItemCardMapper.moveToShelf(newItemCard.getId(), shelfItem.getShelfSlotId());
            itemChanges.add(new ItemCardChange(GameEventTypes.SHOP_ITEM_REPLENISHED, null,
                    newItemCard.getId(), newItem.getId(), newItem.getItemName(),
                    "DECK", "SHELF", ITEM_CARD_DISCARD_REASON_REFRESHED));
            refreshedItems.add(toShopShelfItemVO(shelfItem.getShelfSlotId(), newItem));
        }

        return new ShopRefreshResultVO(refreshCost, socialAfter, refreshedItems, messages,
                freeRefresh ? 1 : 0, itemChanges);
    }

    @Override
    public ShopSellExecutionResult sellItem(GameSession gameSession,
                                            GamePlayer gamePlayer,
                                            Long playerItemId,
                                            Map<String, Object> payload) {
        PlayerItem playerItem = playerItemMapper.selectById(playerItemId);

        if (playerItem == null
                || !gamePlayer.getGameId().equals(playerItem.getGameId())
                || !gamePlayer.getId().equals(playerItem.getPlayerId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "玩家道具不存在");
        }

        if (!isSellableItemLocation(playerItem.getLocation())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "该道具当前状态不能出售");
        }

        if (gamePlayer.getCurrentSocialPoints() == null
                || gamePlayer.getCurrentSocialPoints() < SHOP_SELL_SOCIAL_COST) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH);
        }

        ItemConfig itemConfig = itemConfigMapper.selectById(playerItem.getItemId());
        if (itemConfig == null || !Integer.valueOf(1).equals(itemConfig.getEnabled())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "道具配置不可用");
        }

        int sellPrice = itemConfig.getSellPrice() == null ? 0 : itemConfig.getSellPrice();
        int coinsAfter = (gamePlayer.getCoins() == null ? 0 : gamePlayer.getCoins()) + sellPrice;
        int socialAfter = gamePlayer.getCurrentSocialPoints() - SHOP_SELL_SOCIAL_COST;

        gamePlayerMapper.updateCoinsAndSocialPoints(gamePlayer.getId(), coinsAfter, socialAfter);
        playerItemMapper.updateLocation(playerItem.getId(), ItemConstants.ITEM_LOCATION_SOLD);
        if (playerItem.getItemCardId() != null) {
            gameItemCardMapper.discardCard(playerItem.getItemCardId(), ITEM_CARD_DISCARD_REASON_SOLD);
        }

        ItemEffectExecutionResult sellEffectOutcome = itemEffectEngine.executeSell(
                gameSession,
                gamePlayer,
                itemConfig,
                coinsAfter,
                socialAfter,
                payload
        );
        int prestigeAfter = sellEffectOutcome.getPrestigeAfter() == null
                ? safeInt(gamePlayer.getPrestige())
                : sellEffectOutcome.getPrestigeAfter();
        int resolvedCoinsAfter = sellEffectOutcome.getCoinsAfter() == null
                ? coinsAfter
                : sellEffectOutcome.getCoinsAfter();
        int partnerPrestigeBonus = partnerSkillRuleService.resolveShopSellPrestigeBonus(
                gameSession.getId(),
                gamePlayer.getId(),
                sellPrice
        );
        List<String> messages = new ArrayList<>(sellEffectOutcome.getMessages());
        if (partnerPrestigeBonus > 0) {
            prestigeAfter += partnerPrestigeBonus;
            gamePlayerMapper.updatePrestige(gamePlayer.getId(), prestigeAfter);
            messages.add("Partner effect: sell item gain " + partnerPrestigeBonus + " prestige");
        }
        boolean fashionRewardApplied = false;
        if (ItemConstants.ITEM_SOURCE_TAG_QUEST_FASHION.equals(playerItem.getSourceTag())) {
            String fashionRewardChoice = resolveFashionRewardChoice(payload);
            if (FASHION_REWARD_CHOICE_COIN.equals(fashionRewardChoice)) {
                resolvedCoinsAfter += QUEST_FASHION_SELL_COIN_REWARD;
                gamePlayerMapper.updateCoinsAndSocialPoints(gamePlayer.getId(), resolvedCoinsAfter, socialAfter);
                messages.add("Quest fashion sold: +" + QUEST_FASHION_SELL_COIN_REWARD + " coins");
            } else {
                prestigeAfter += QUEST_FASHION_SELL_PRESTIGE_REWARD;
                gamePlayerMapper.updatePrestige(gamePlayer.getId(), prestigeAfter);
                messages.add("Quest fashion sold: +" + QUEST_FASHION_SELL_PRESTIGE_REWARD + " prestige");
            }
            fashionRewardApplied = true;
        }
        if (ItemConstants.ITEM_SOURCE_TAG_PARTNER_RARITY_FASHION.equals(playerItem.getSourceTag())) {
            String fashionRewardChoice = resolveFashionRewardChoice(payload);
            if (FASHION_REWARD_CHOICE_COIN.equals(fashionRewardChoice)) {
                resolvedCoinsAfter += PARTNER_RARITY_FASHION_SELL_COIN_REWARD;
                gamePlayerMapper.updateCoinsAndSocialPoints(gamePlayer.getId(), resolvedCoinsAfter, socialAfter);
                messages.add("Rarity fashion sold: +" + PARTNER_RARITY_FASHION_SELL_COIN_REWARD + " coins");
            } else {
                prestigeAfter += PARTNER_RARITY_FASHION_SELL_PRESTIGE_REWARD;
                gamePlayerMapper.updatePrestige(gamePlayer.getId(), prestigeAfter);
                messages.add("Rarity fashion sold: +" + PARTNER_RARITY_FASHION_SELL_PRESTIGE_REWARD + " prestige");
            }
            fashionRewardApplied = true;
        }
        List<ItemCardChange> itemChanges = new ArrayList<>(sellEffectOutcome.getItemChanges());
        List<ItemCardChange> swapChanges = partnerItemEffectService.applyRockhoofSwapIfRequested(
                gamePlayer,
                playerItem.getItemCardId(),
                payload,
                messages
        );
        if (swapChanges != null) {
            itemChanges.addAll(swapChanges);
        }

        ItemSellResultVO itemSell = new ItemSellResultVO(
                playerItem.getId(),
                itemConfig.getId(),
                itemConfig.getItemName(),
                itemConfig.getItemType(),
                ItemConstants.ITEM_LOCATION_SOLD,
                sellPrice,
                resolvedCoinsAfter,
                partnerPrestigeBonus > 0 || fashionRewardApplied || sellEffectOutcome.getPrestigeAfter() != null
                        ? prestigeAfter
                        : null
        );

        return new ShopSellExecutionResult(
                itemSell,
                partnerPrestigeBonus > 0 || fashionRewardApplied || sellEffectOutcome.getPrestigeAfter() != null
                        ? prestigeAfter
                        : null,
                messages,
                itemChanges
        );
    }

    private String resolveFashionRewardChoice(Map<String, Object> payload) {
        if (payload == null) {
            return FASHION_REWARD_CHOICE_PRESTIGE;
        }
        Object rawChoice = payload.get(PAYLOAD_FASHION_REWARD_CHOICE);
        if (rawChoice == null) {
            rawChoice = payload.get("rewardChoice");
        }
        if (rawChoice == null) {
            return FASHION_REWARD_CHOICE_PRESTIGE;
        }
        String choice = rawChoice.toString().trim().toUpperCase();
        if ("COINS".equals(choice) || "GOLD".equals(choice)) {
            return FASHION_REWARD_CHOICE_COIN;
        }
        if (FASHION_REWARD_CHOICE_COIN.equals(choice)) {
            return FASHION_REWARD_CHOICE_COIN;
        }
        return FASHION_REWARD_CHOICE_PRESTIGE;
    }

    private MapCell resolveShopCell(Long mapConfigId) {
        List<MapCell> mapCells = mapCellMapper.selectByMapId(mapConfigId);
        for (MapCell mapCell : mapCells) {
            if (hasInteractionTag(mapCell, SHOP_CELL_TAG)) {
                return mapCell;
            }
        }

        throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "当前地图没有商店格子");
    }

    private boolean hasInteractionTag(MapCell cell, String expectedTag) {
        if (cell == null || cell.getInteractionTags() == null || cell.getInteractionTags().isBlank()) {
            return false;
        }

        String[] tags = cell.getInteractionTags().split(",");
        for (String tag : tags) {
            if (expectedTag.equalsIgnoreCase(tag.trim())) {
                return true;
            }
        }

        return false;
    }

    private boolean isSellableItemLocation(String location) {
        return ItemConstants.ITEM_LOCATION_HAND.equals(location)
                || ItemConstants.ITEM_LOCATION_EQUIPPED.equals(location);
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private ShopShelfItemVO toShopShelfItemVO(ShopShelfItem shelfItem) {
        return new ShopShelfItemVO(
                shelfItem.getShelfSlotId(),
                shelfItem.getItemId(),
                shelfItem.getItemName(),
                shelfItem.getItemType(),
                shelfItem.getItemCategory(),
                shelfItem.getBuyPrice(),
                shelfItem.getSellPrice(),
                shelfItem.getDescription(),
                shelfItem.getItemTag()
        );
    }

    private ShopShelfItemVO toShopShelfItemVO(Long shelfSlotId, ItemConfig itemConfig) {
        return new ShopShelfItemVO(
                shelfSlotId,
                itemConfig.getId(),
                itemConfig.getItemName(),
                itemConfig.getItemType(),
                itemConfig.getItemCategory(),
                itemConfig.getBuyPrice(),
                itemConfig.getSellPrice(),
                itemConfig.getDescription(),
                itemConfig.getItemTag()
        );
    }

    private List<ReservedShopItemVO> buildReservedItems(Long gameId, Long playerId) {
        List<ReservedShopItemVO> itemViews = new ArrayList<>();
        if (playerId == null) {
            return itemViews;
        }
        List<ReservedShopItemDetail> reservedItems = playerReservedShopItemMapper.selectActiveByGameAndPlayer(
                gameId,
                playerId
        );
        for (ReservedShopItemDetail reservedItem : reservedItems) {
            itemViews.add(toReservedShopItemVO(reservedItem));
        }
        return itemViews;
    }

    private ReservedShopItemVO toReservedShopItemVO(ReservedShopItemDetail reservedItem) {
        return new ReservedShopItemVO(
                reservedItem.getReservedItemId(),
                reservedItem.getItemId(),
                reservedItem.getItemName(),
                reservedItem.getItemType(),
                reservedItem.getItemCategory(),
                reservedItem.getBuyPrice(),
                reservedItem.getSellPrice(),
                reservedItem.getDescription(),
                reservedItem.getItemTag()
        );
    }
}
