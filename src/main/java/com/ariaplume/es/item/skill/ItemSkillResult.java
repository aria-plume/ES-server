package com.ariaplume.es.item.skill;

public class ItemSkillResult {

    private final Integer speedDelta;
    private final Integer speedAfter;
    private final Integer socialDelta;
    private final Integer socialAfter;
    private final Long fromCellId;
    private final Long toCellId;
    private final String message;

    public ItemSkillResult(Integer speedDelta,
                           Integer speedAfter,
                           Integer socialDelta,
                           Integer socialAfter,
                           Long fromCellId,
                           Long toCellId,
                           String message) {
        this.speedDelta = speedDelta;
        this.speedAfter = speedAfter;
        this.socialDelta = socialDelta;
        this.socialAfter = socialAfter;
        this.fromCellId = fromCellId;
        this.toCellId = toCellId;
        this.message = message;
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

    public String getMessage() {
        return message;
    }
}
