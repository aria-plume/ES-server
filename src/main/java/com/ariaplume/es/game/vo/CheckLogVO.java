package com.ariaplume.es.game.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

public class CheckLogVO {

    private Integer dice;
    private String attributeType;
    private String attributeTypeText;
    private Integer attributeValue;
    private Integer modifier;
    private Integer finalValue;
    private Integer difficulty;
    private Boolean success;

    public CheckLogVO() { }

    public CheckLogVO(Integer dice,
                      String attributeType,
                      Integer attributeValue,
                      Integer modifier,
                      Integer finalValue,
                      Integer difficulty,
                      Boolean success) {
        this.dice = dice;
        this.attributeType = attributeType;
        this.attributeTypeText = ChineseTextMapper.attributeText(attributeType);
        this.attributeValue = attributeValue;
        this.modifier = modifier;
        this.finalValue = finalValue;
        this.difficulty = difficulty;
        this.success = success;
    }

    public Integer getDice() {
        return dice;
    }

    public String getAttributeType() {
        return attributeType;
    }

    public String getAttributeTypeText() {
        return attributeTypeText;
    }

    public Integer getAttributeValue() {
        return attributeValue;
    }

    public Integer getModifier() {
        return modifier;
    }

    public Integer getFinalValue() {
        return finalValue;
    }

    public Integer getDifficulty() {
        return difficulty;
    }

    public Boolean getSuccess() {
        return success;
    }
}
