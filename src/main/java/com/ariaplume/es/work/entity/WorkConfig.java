package com.ariaplume.es.work.entity;

public class WorkConfig {

    private Long id;
    private Long cellId;
    private String requiredCellTag;
    private String attributeType;
    private Integer difficulty;
    private Integer socialCost;
    private Integer rewardCoins;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCellId() {
        return cellId;
    }

    public void setCellId(Long cellId) {
        this.cellId = cellId;
    }

    public String getRequiredCellTag() {
        return requiredCellTag;
    }

    public void setRequiredCellTag(String requiredCellTag) {
        this.requiredCellTag = requiredCellTag;
    }

    public String getAttributeType() {
        return attributeType;
    }

    public void setAttributeType(String attributeType) {
        this.attributeType = attributeType;
    }

    public Integer getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(Integer difficulty) {
        this.difficulty = difficulty;
    }

    public Integer getSocialCost() {
        return socialCost;
    }

    public void setSocialCost(Integer socialCost) {
        this.socialCost = socialCost;
    }

    public Integer getRewardCoins() {
        return rewardCoins;
    }

    public void setRewardCoins(Integer rewardCoins) {
        this.rewardCoins = rewardCoins;
    }
}
