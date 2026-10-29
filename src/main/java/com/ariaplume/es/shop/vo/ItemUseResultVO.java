package com.ariaplume.es.shop.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

public class ItemUseResultVO {

    public ItemUseResultVO() {
    }

    private Long playerItemId;
    private Long itemId;
    private String itemName;
    private String itemType;
    private String itemTypeText;
    private String locationAfter;
    private String locationAfterText;
    private Long replacedPlayerItemId;
    private Integer speedDelta;
    private Integer speedAfter;
    private Integer socialDelta;
    private Integer socialAfter;
    private Long fromCellId;
    private Long toCellId;

    public ItemUseResultVO(Long playerItemId,
                           Long itemId,
                           String itemName,
                           String itemType,
                           String locationAfter,
                           Long replacedPlayerItemId,
                           Integer speedDelta,
                           Integer speedAfter) {
        this(
                playerItemId,
                itemId,
                itemName,
                itemType,
                locationAfter,
                replacedPlayerItemId,
                speedDelta,
                speedAfter,
                null,
                null,
                null,
                null
        );
    }

    public ItemUseResultVO(Long playerItemId,
                           Long itemId,
                           String itemName,
                           String itemType,
                           String locationAfter,
                           Long replacedPlayerItemId,
                           Integer speedDelta,
                           Integer speedAfter,
                           Integer socialDelta,
                           Integer socialAfter,
                           Long fromCellId,
                           Long toCellId) {
        this.playerItemId = playerItemId;
        this.itemId = itemId;
        this.itemName = itemName;
        this.itemType = itemType;
        this.itemTypeText = ChineseTextMapper.itemTypeText(itemType);
        this.locationAfter = locationAfter;
        this.locationAfterText = ChineseTextMapper.locationText(locationAfter);
        this.replacedPlayerItemId = replacedPlayerItemId;
        this.speedDelta = speedDelta;
        this.speedAfter = speedAfter;
        this.socialDelta = socialDelta;
        this.socialAfter = socialAfter;
        this.fromCellId = fromCellId;
        this.toCellId = toCellId;
    }

    public Long getPlayerItemId() {
        return playerItemId;
    }

    public Long getItemId() {
        return itemId;
    }

    public String getItemName() {
        return itemName;
    }

    public String getItemType() {
        return itemType;
    }

    public String getItemTypeText() {
        return itemTypeText;
    }

    public String getLocationAfter() {
        return locationAfter;
    }

    public String getLocationAfterText() {
        return locationAfterText;
    }

    public Long getReplacedPlayerItemId() {
        return replacedPlayerItemId;
    }

    public Integer getSpeedDelta() {
        return speedDelta;
    }

    public Integer getSpeedAfter() {
        return speedAfter;
    }

    public Integer getSocialDelta() {
        return socialDelta;
    }

    public Integer getSocialAfter() {
        return socialAfter;
    }

    public Long getFromCellId() {
        return fromCellId;
    }

    public Long getToCellId() {
        return toCellId;
    }
}
