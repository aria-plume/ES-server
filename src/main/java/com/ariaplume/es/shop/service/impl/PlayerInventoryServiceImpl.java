package com.ariaplume.es.shop.service.impl;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.shop.entity.GameItemCard;
import com.ariaplume.es.shop.entity.ItemConfig;
import com.ariaplume.es.shop.entity.PlayerItemDetail;
import com.ariaplume.es.shop.mapper.GameItemCardMapper;
import com.ariaplume.es.shop.mapper.ItemConfigMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import com.ariaplume.es.shop.service.PlayerInventoryService;
import com.ariaplume.es.shop.vo.PendingItemChoiceVO;
import com.ariaplume.es.shop.vo.PlayerInventoryResponse;
import com.ariaplume.es.shop.vo.PlayerItemVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class PlayerInventoryServiceImpl implements PlayerInventoryService {

    private static final String CARD_STATUS_CHARACTER_CHOICE = "CHARACTER_CHOICE";

    private final PlayerItemMapper playerItemMapper;
    private final CharacterConfigMapper characterConfigMapper;
    private final GameItemCardMapper gameItemCardMapper;
    private final ItemConfigMapper itemConfigMapper;

    public PlayerInventoryServiceImpl(PlayerItemMapper playerItemMapper,
                                      CharacterConfigMapper characterConfigMapper,
                                      GameItemCardMapper gameItemCardMapper,
                                      ItemConfigMapper itemConfigMapper) {
        this.playerItemMapper = playerItemMapper;
        this.characterConfigMapper = characterConfigMapper;
        this.gameItemCardMapper = gameItemCardMapper;
        this.itemConfigMapper = itemConfigMapper;
    }

    @Override
    public PlayerInventoryResponse getPlayerInventory(Long gameId, Long playerId) {
        List<PlayerItemDetail> playerItemDetails = playerItemMapper.selectDetailsByGameIdAndPlayerId(
                gameId,
                playerId
        );

        List<PlayerItemVO> items = new ArrayList<>();
        for (PlayerItemDetail playerItemDetail : playerItemDetails) {
            items.add(toPlayerItemVO(playerItemDetail));
        }

        return new PlayerInventoryResponse(
                gameId,
                playerId,
                items.size(),
                items,
                pendingChoices(gameId, playerId)
        );
    }

    @Override
    public void validateCanGainItem(GamePlayer gamePlayer, int incomingCount) {
        int usedLoad = playerItemMapper.countLoadItems(gamePlayer.getGameId(), gamePlayer.getId());
        int capacity = resolveItemLoadCapacity(gamePlayer);
        if (usedLoad + incomingCount > capacity) {
            throw new BusinessException(
                    ErrorCode.PLAYER_NEED_ORGANIZE_ITEMS,
                    "负重已满，请先丢弃旧道具"
            );
        }
    }

    private int resolveItemLoadCapacity(GamePlayer gamePlayer) {
        CharacterConfig characterConfig = characterConfigMapper.selectById(gamePlayer.getInitialCharacterId());
        int baseCapacity = characterConfig == null || characterConfig.getAttrStrength() == null
                ? 0
                : characterConfig.getAttrStrength();
        Integer loadBonus = playerItemMapper.sumEquippedLoadBonus(gamePlayer.getGameId(), gamePlayer.getId());
        Integer activeLoadDelta = playerItemMapper.sumActiveLoadDelta(gamePlayer.getGameId(), gamePlayer.getId());
        return baseCapacity
                + (loadBonus == null ? 0 : loadBonus)
                + (activeLoadDelta == null ? 0 : activeLoadDelta);
    }

    private PlayerItemVO toPlayerItemVO(PlayerItemDetail playerItemDetail) {
        return new PlayerItemVO(
                playerItemDetail.getPlayerItemId(),
                playerItemDetail.getItemId(),
                playerItemDetail.getItemName(),
                playerItemDetail.getItemType(),
                playerItemDetail.getItemCategory(),
                playerItemDetail.getBuyPrice(),
                playerItemDetail.getSellPrice(),
                playerItemDetail.getDescription(),
                playerItemDetail.getItemTag(),
                playerItemDetail.getLocation(),
                playerItemDetail.getCreatedAt()
        );
    }

    private List<PendingItemChoiceVO> pendingChoices(Long gameId, Long playerId) {
        List<GameItemCard> choiceCards = gameItemCardMapper.selectPlayerCardsByStatus(
                gameId,
                playerId,
                CARD_STATUS_CHARACTER_CHOICE
        );
        List<PendingItemChoiceVO> choices = new ArrayList<>();
        for (GameItemCard choiceCard : choiceCards) {
            ItemConfig itemConfig = itemConfigMapper.selectById(choiceCard.getItemId());
            if (itemConfig == null) {
                continue;
            }
            choices.add(new PendingItemChoiceVO(
                    choiceCard.getId(),
                    itemConfig.getId(),
                    itemConfig.getItemName(),
                    itemConfig.getItemType(),
                    itemConfig.getItemCategory(),
                    itemConfig.getBuyPrice(),
                    itemConfig.getSellPrice(),
                    itemConfig.getDescription(),
                    itemConfig.getItemTag()
            ));
        }
        return choices;
    }
}
