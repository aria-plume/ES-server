package com.ariaplume.es.map.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

public class MapEdgeVO {
    private Boolean admitted;
    public Boolean getAdmitted() { return admitted; }
    public void setAdmitted(Boolean admitted) { this.admitted = admitted; }

    private Long edgeId;
    private Long fromCellId;
    private Long toCellId;
    private String edgeType;
    private String edgeTypeText;
    private Boolean passable;
    private String requiredAbility;
    private String requiredAbilityText;

    public MapEdgeVO(Long edgeId,
                     Long fromCellId,
                     Long toCellId,
                     String edgeType,
                     Boolean passable,
                     String requiredAbility) {
        this.edgeId = edgeId;
        this.fromCellId = fromCellId;
        this.toCellId = toCellId;
        this.edgeType = edgeType;
        this.edgeTypeText = ChineseTextMapper.edgeTypeText(edgeType);
        this.passable = passable;
        this.requiredAbility = requiredAbility;
        this.requiredAbilityText = ChineseTextMapper.requiredAbilityText(requiredAbility);
    }

    public Long getEdgeId() {
        return edgeId;
    }

    public Long getFromCellId() {
        return fromCellId;
    }

    public Long getToCellId() {
        return toCellId;
    }

    public String getEdgeType() {
        return edgeType;
    }

    public String getEdgeTypeText() {
        return edgeTypeText;
    }

    public Boolean getPassable() {
        return passable;
    }

    public String getRequiredAbility() {
        return requiredAbility;
    }

    public String getRequiredAbilityText() {
        return requiredAbilityText;
    }
}
