package com.ariaplume.es.partner.entity;

public class PartnerRecruitCondition {

    private Long id;
    private Long partnerId;
    private String conditionType;
    private Integer costPrestige;
    private Integer costCoins;
    private Integer costSocial;
    private Long requiredItemId;
    private String requiredItemCategory;
    private Integer requiredItemQuantity;
    private Integer consumeItem;
    private String attributeType;
    private Integer requiredAttributeValue;
    private String historyEventType;
    private String targetCellNameContains;
    private String targetCellTag;
    private String checkAttributeType;
    private Integer checkDifficulty;
    private Integer enabled;
    private Integer sortOrder;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getPartnerId() {
        return partnerId;
    }

    public void setPartnerId(Long partnerId) {
        this.partnerId = partnerId;
    }

    public String getConditionType() {
        return conditionType;
    }

    public void setConditionType(String conditionType) {
        this.conditionType = conditionType;
    }

    public Integer getCostPrestige() {
        return costPrestige;
    }

    public void setCostPrestige(Integer costPrestige) {
        this.costPrestige = costPrestige;
    }

    public Integer getCostCoins() {
        return costCoins;
    }

    public void setCostCoins(Integer costCoins) {
        this.costCoins = costCoins;
    }

    public Integer getCostSocial() {
        return costSocial;
    }

    public void setCostSocial(Integer costSocial) {
        this.costSocial = costSocial;
    }

    public Long getRequiredItemId() {
        return requiredItemId;
    }

    public void setRequiredItemId(Long requiredItemId) {
        this.requiredItemId = requiredItemId;
    }

    public String getRequiredItemCategory() {
        return requiredItemCategory;
    }

    public void setRequiredItemCategory(String requiredItemCategory) {
        this.requiredItemCategory = requiredItemCategory;
    }

    public Integer getRequiredItemQuantity() {
        return requiredItemQuantity;
    }

    public void setRequiredItemQuantity(Integer requiredItemQuantity) {
        this.requiredItemQuantity = requiredItemQuantity;
    }

    public Integer getConsumeItem() {
        return consumeItem;
    }

    public void setConsumeItem(Integer consumeItem) {
        this.consumeItem = consumeItem;
    }

    public String getAttributeType() {
        return attributeType;
    }

    public void setAttributeType(String attributeType) {
        this.attributeType = attributeType;
    }

    public Integer getRequiredAttributeValue() {
        return requiredAttributeValue;
    }

    public void setRequiredAttributeValue(Integer requiredAttributeValue) {
        this.requiredAttributeValue = requiredAttributeValue;
    }

    public String getHistoryEventType() {
        return historyEventType;
    }

    public void setHistoryEventType(String historyEventType) {
        this.historyEventType = historyEventType;
    }

    public String getTargetCellNameContains() {
        return targetCellNameContains;
    }

    public void setTargetCellNameContains(String targetCellNameContains) {
        this.targetCellNameContains = targetCellNameContains;
    }

    public String getTargetCellTag() {
        return targetCellTag;
    }

    public void setTargetCellTag(String targetCellTag) {
        this.targetCellTag = targetCellTag;
    }

    public String getCheckAttributeType() {
        return checkAttributeType;
    }

    public void setCheckAttributeType(String checkAttributeType) {
        this.checkAttributeType = checkAttributeType;
    }

    public Integer getCheckDifficulty() {
        return checkDifficulty;
    }

    public void setCheckDifficulty(Integer checkDifficulty) {
        this.checkDifficulty = checkDifficulty;
    }

    public Integer getEnabled() {
        return enabled;
    }

    public void setEnabled(Integer enabled) {
        this.enabled = enabled;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }
}
