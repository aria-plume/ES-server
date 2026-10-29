package com.ariaplume.es.work.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

public class CurrentWorkResponse {

    private Long cellId;
    private String cellName;
    private String cellNameText;
    private String attributeType;
    private String attributeTypeText;
    private Integer difficulty;
    private Integer socialCost;
    private Integer rewardCoins;

    public CurrentWorkResponse(Long cellId,
                               String cellName,
                               String attributeType,
                               Integer difficulty,
                               Integer socialCost,
                               Integer rewardCoins) {
        this.cellId = cellId;
        this.cellName = cellName;
        this.cellNameText = ChineseTextMapper.mapCellNameText(cellName);
        this.attributeType = attributeType;
        this.attributeTypeText = ChineseTextMapper.attributeText(attributeType);
        this.difficulty = difficulty;
        this.socialCost = socialCost;
        this.rewardCoins = rewardCoins;
    }

    public Long getCellId() {
        return cellId;
    }

    public String getCellName() {
        return cellName;
    }

    public String getCellNameText() {
        return cellNameText;
    }

    public String getAttributeType() {
        return attributeType;
    }

    public String getAttributeTypeText() {
        return attributeTypeText;
    }

    public Integer getDifficulty() {
        return difficulty;
    }

    public Integer getSocialCost() {
        return socialCost;
    }

    public Integer getRewardCoins() {
        return rewardCoins;
    }
}
