package com.ariaplume.es.game.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

public class PlayerViewPlayerVO {

    private Long playerId;
    private Long userId;
    private String nickname;
    private Long initialCharacterId;
    private String initialCharacterCode;
    private String initialCharacterName;
    private String initialCharacterTitle;
    private String characterSkillName;
    private String characterSkillText;
    private String characterSkillEffectId;
    private Integer turnOrder;
    private Long currentCellId;
    private String currentCellCode;
    private String currentCellName;
    private String currentCellNameText;
    private Integer coins;
    private Integer prestige;
    private Integer equivalentPrestige;
    private Integer currentSpeedPoints;
    private Integer currentSocialPoints;
    private Integer isConnected;
    private EffectiveAttributesVO effectiveAttributes;
    private Integer highestMind;
    private Integer lowestMind;
    public Integer getHighestMind(){return highestMind;}
    public Integer getLowestMind(){return lowestMind;}
    public void setMindValues(int highest,int lowest){highestMind=highest;lowestMind=lowest;}
    private java.util.List<ItemAttributeEffectVO> activeItemEffects = java.util.List.of();
    public java.util.List<ItemAttributeEffectVO> getActiveItemEffects(){return activeItemEffects;}
    public void setActiveItemEffects(java.util.List<ItemAttributeEffectVO> effects){activeItemEffects=java.util.List.copyOf(effects);}

    public PlayerViewPlayerVO() {
    }

    public PlayerViewPlayerVO(Long playerId,
                              Long userId,
                              Long initialCharacterId,
                              Integer turnOrder,
                              Long currentCellId,
                              Integer coins,
                              Integer prestige,
                              Integer equivalentPrestige,
                              Integer currentSpeedPoints,
                              Integer currentSocialPoints,
                              Integer isConnected) {
        this(
                playerId,
                userId,
                initialCharacterId,
                null,
                null,
                null,
                null,
                null,
                null,
                turnOrder,
                currentCellId,
                null,
                null,
                coins,
                prestige,
                equivalentPrestige,
                currentSpeedPoints,
                currentSocialPoints,
                isConnected,
                null,
                null
        );
    }

    public PlayerViewPlayerVO(Long playerId,
                              Long userId,
                              Long initialCharacterId,
                              String initialCharacterCode,
                              String initialCharacterName,
                              String initialCharacterTitle,
                              String characterSkillName,
                              String characterSkillText,
                              String characterSkillEffectId,
                              Integer turnOrder,
                              Long currentCellId,
                              String currentCellCode,
                              String currentCellName,
                              Integer coins,
                              Integer prestige,
                              Integer equivalentPrestige,
                              Integer currentSpeedPoints,
                              Integer currentSocialPoints,
                              Integer isConnected) {
        this(
                playerId,
                userId,
                initialCharacterId,
                initialCharacterCode,
                initialCharacterName,
                initialCharacterTitle,
                characterSkillName,
                characterSkillText,
                characterSkillEffectId,
                turnOrder,
                currentCellId,
                currentCellCode,
                currentCellName,
                coins,
                prestige,
                equivalentPrestige,
                currentSpeedPoints,
                currentSocialPoints,
                isConnected,
                null,
                null
        );
    }

    public PlayerViewPlayerVO(Long playerId,
                              Long userId,
                              Long initialCharacterId,
                              String initialCharacterCode,
                              String initialCharacterName,
                              String initialCharacterTitle,
                              String characterSkillName,
                              String characterSkillText,
                              String characterSkillEffectId,
                              Integer turnOrder,
                              Long currentCellId,
                              String currentCellCode,
                              String currentCellName,
                              Integer coins,
                              Integer prestige,
                              Integer equivalentPrestige,
                              Integer currentSpeedPoints,
                              Integer currentSocialPoints,
                              Integer isConnected,
                              String nickname,
                              EffectiveAttributesVO effectiveAttributes) {
        this.playerId = playerId;
        this.userId = userId;
        this.nickname = nickname;
        this.initialCharacterId = initialCharacterId;
        this.initialCharacterCode = initialCharacterCode;
        this.initialCharacterName = initialCharacterName;
        this.initialCharacterTitle = initialCharacterTitle;
        this.characterSkillName = characterSkillName;
        this.characterSkillText = characterSkillText;
        this.characterSkillEffectId = characterSkillEffectId;
        this.turnOrder = turnOrder;
        this.currentCellId = currentCellId;
        this.currentCellCode = currentCellCode;
        this.currentCellName = currentCellName;
        this.currentCellNameText = ChineseTextMapper.mapCellNameText(currentCellName);
        this.coins = coins;
        this.prestige = prestige;
        this.equivalentPrestige = equivalentPrestige;
        this.currentSpeedPoints = currentSpeedPoints;
        this.currentSocialPoints = currentSocialPoints;
        this.isConnected = isConnected;
        this.effectiveAttributes = effectiveAttributes;
    }

    public Long getPlayerId() {
        return playerId;
    }

    public Long getUserId() {
        return userId;
    }

    public String getNickname() {
        return nickname;
    }

    public Long getInitialCharacterId() {
        return initialCharacterId;
    }

    public String getInitialCharacterCode() {
        return initialCharacterCode;
    }

    public String getInitialCharacterName() {
        return initialCharacterName;
    }

    public String getInitialCharacterTitle() {
        return initialCharacterTitle;
    }

    public String getCharacterSkillName() {
        return characterSkillName;
    }

    public String getCharacterSkillText() {
        return characterSkillText;
    }

    public String getCharacterSkillEffectId() {
        return characterSkillEffectId;
    }

    public Integer getTurnOrder() {
        return turnOrder;
    }

    public Long getCurrentCellId() {
        return currentCellId;
    }

    public String getCurrentCellCode() {
        return currentCellCode;
    }

    public String getCurrentCellName() {
        return currentCellName;
    }

    public String getCurrentCellNameText() {
        return currentCellNameText;
    }

    public Integer getCoins() {
        return coins;
    }

    public Integer getPrestige() {
        return prestige;
    }

    public Integer getEquivalentPrestige() {
        return equivalentPrestige;
    }

    public Integer getCurrentSpeedPoints() {
        return currentSpeedPoints;
    }

    public Integer getCurrentSocialPoints() {
        return currentSocialPoints;
    }

    public Integer getIsConnected() {
        return isConnected;
    }

    public EffectiveAttributesVO getEffectiveAttributes() {
        return effectiveAttributes;
    }
}
