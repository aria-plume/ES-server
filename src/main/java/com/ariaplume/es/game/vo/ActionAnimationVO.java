package com.ariaplume.es.game.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

public class ActionAnimationVO {

    private String type;
    private String typeText;
    private Long playerId;
    private Long fromCellId;
    private Long toCellId;

    public ActionAnimationVO(String type, Long playerId, Long fromCellId, Long toCellId) {
        this.type = type;
        this.typeText = ChineseTextMapper.animationTypeText(type);
        this.playerId = playerId;
        this.fromCellId = fromCellId;
        this.toCellId = toCellId;
    }

    public String getType() {
        return type;
    }

    public String getTypeText() {
        return typeText;
    }

    public Long getPlayerId() {
        return playerId;
    }

    public Long getFromCellId() {
        return fromCellId;
    }

    public Long getToCellId() {
        return toCellId;
    }
}
