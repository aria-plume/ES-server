package com.ariaplume.es.game.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

import java.time.LocalDateTime;

public class CheckLogDetailVO {

    private Long checkLogId;
    private Long gameId;
    private Long playerId;
    private Long stateVersion;
    private String sourceType;
    private String sourceTypeText;
    private Integer dice;
    private String attributeType;
    private String attributeTypeText;
    private Integer attributeValue;
    private Integer modifier;
    private Integer finalValue;
    private Integer difficulty;
    private String resultType;
    private String resultTypeText;
    private LocalDateTime createdAt;

    public CheckLogDetailVO(Long checkLogId,
                            Long gameId,
                            Long playerId,
                            Long stateVersion,
                            String sourceType,
                            Integer dice,
                            String attributeType,
                            Integer attributeValue,
                            Integer modifier,
                            Integer finalValue,
                            Integer difficulty,
                            String resultType,
                            LocalDateTime createdAt) {
        this.checkLogId = checkLogId;
        this.gameId = gameId;
        this.playerId = playerId;
        this.stateVersion = stateVersion;
        this.sourceType = sourceType;
        this.sourceTypeText = ChineseTextMapper.sourceTypeText(sourceType);
        this.dice = dice;
        this.attributeType = attributeType;
        this.attributeTypeText = ChineseTextMapper.attributeText(attributeType);
        this.attributeValue = attributeValue;
        this.modifier = modifier;
        this.finalValue = finalValue;
        this.difficulty = difficulty;
        this.resultType = resultType;
        this.resultTypeText = ChineseTextMapper.checkResultText(resultType);
        this.createdAt = createdAt;
    }

    public Long getCheckLogId() {
        return checkLogId;
    }

    public Long getGameId() {
        return gameId;
    }

    public Long getPlayerId() {
        return playerId;
    }

    public Long getStateVersion() {
        return stateVersion;
    }

    public String getSourceType() {
        return sourceType;
    }

    public String getSourceTypeText() {
        return sourceTypeText;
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

    public String getResultType() {
        return resultType;
    }

    public String getResultTypeText() {
        return resultTypeText;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
