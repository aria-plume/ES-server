package com.ariaplume.es.rule.check.dto;

public class GameCheckCommand {

    private Long gameId;
    private Long playerId;
    private Long characterId;
    private Long currentCellId;
    private Long stateVersion;
    private String sourceType;
    private String attributeType;
    private Integer difficulty;
    private Integer extraModifier;
    private Boolean sweetiePaidRerollIfNeeded;

    public GameCheckCommand(Long gameId,
                            Long playerId,
                            Long characterId,
                            Long stateVersion,
                            String sourceType,
                            String attributeType,
                            Integer difficulty,
                            Integer extraModifier) {
        this(gameId, playerId, characterId, null, stateVersion, sourceType, attributeType, difficulty, extraModifier);
    }

    public GameCheckCommand(Long gameId,
                            Long playerId,
                            Long characterId,
                            Long currentCellId,
                            Long stateVersion,
                            String sourceType,
                            String attributeType,
                            Integer difficulty,
                            Integer extraModifier) {
        this.gameId = gameId;
        this.playerId = playerId;
        this.characterId = characterId;
        this.currentCellId = currentCellId;
        this.stateVersion = stateVersion;
        this.sourceType = sourceType;
        this.attributeType = attributeType;
        this.difficulty = difficulty;
        this.extraModifier = extraModifier;
    }

    public Long getGameId() {
        return gameId;
    }

    public Long getPlayerId() {
        return playerId;
    }

    public Long getCharacterId() {
        return characterId;
    }

    public Long getCurrentCellId() {
        return currentCellId;
    }

    public Long getStateVersion() {
        return stateVersion;
    }

    public String getSourceType() {
        return sourceType;
    }

    public String getAttributeType() {
        return attributeType;
    }

    public Integer getDifficulty() {
        return difficulty;
    }

    public Integer getExtraModifier() {
        return extraModifier;
    }

    public Boolean getSweetiePaidRerollIfNeeded() {
        return sweetiePaidRerollIfNeeded;
    }

    public GameCheckCommand withSweetiePaidRerollIfNeeded(Boolean sweetiePaidRerollIfNeeded) {
        this.sweetiePaidRerollIfNeeded = sweetiePaidRerollIfNeeded;
        return this;
    }
}
