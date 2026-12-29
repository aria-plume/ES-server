package com.ariaplume.es.character.entity;

import java.time.LocalDateTime;

public class CharacterConfig {

    private Long id;
    private String code;
    private String name;
    private String characterType;
    private String title;
    private Integer attrStrength;
    private Integer attrSpeed;
    private Integer attrSocial;
    private Integer attrCharm;
    private Integer attrMagic;
    private Integer attrMind;
    private String description;
    private String background;
    private String skillName;
    private String skillText;
    private String skillEffectId;
    private String implementationStatus;
    private Integer sourceRow;
    private Integer enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCharacterType() {
        return characterType;
    }

    public void setCharacterType(String characterType) {
        this.characterType = characterType;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public Integer getAttrStrength() {
        return attrStrength;
    }

    public void setAttrStrength(Integer attrStrength) {
        this.attrStrength = attrStrength;
    }

    public Integer getAttrSpeed() {
        return attrSpeed;
    }

    public void setAttrSpeed(Integer attrSpeed) {
        this.attrSpeed = attrSpeed;
    }

    public Integer getAttrSocial() {
        return attrSocial;
    }

    public void setAttrSocial(Integer attrSocial) {
        this.attrSocial = attrSocial;
    }

    public Integer getAttrCharm() {
        return attrCharm;
    }

    public void setAttrCharm(Integer attrCharm) {
        this.attrCharm = attrCharm;
    }

    public Integer getAttrMagic() {
        return attrMagic;
    }

    public void setAttrMagic(Integer attrMagic) {
        this.attrMagic = attrMagic;
    }

    public Integer getAttrMind() {
        return attrMind;
    }

    public void setAttrMind(Integer attrMind) {
        this.attrMind = attrMind;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getBackground() {
        return background;
    }

    public void setBackground(String background) {
        this.background = background;
    }

    public String getSkillName() {
        return skillName;
    }

    public void setSkillName(String skillName) {
        this.skillName = skillName;
    }

    public String getSkillText() {
        return skillText;
    }

    public void setSkillText(String skillText) {
        this.skillText = skillText;
    }

    public String getSkillEffectId() {
        return skillEffectId;
    }

    public void setSkillEffectId(String skillEffectId) {
        this.skillEffectId = skillEffectId;
    }

    public String getImplementationStatus() {
        return implementationStatus;
    }

    public void setImplementationStatus(String implementationStatus) {
        this.implementationStatus = implementationStatus;
    }

    public Integer getSourceRow() {
        return sourceRow;
    }

    public void setSourceRow(Integer sourceRow) {
        this.sourceRow = sourceRow;
    }

    public Integer getEnabled() {
        return enabled;
    }

    public void setEnabled(Integer enabled) {
        this.enabled = enabled;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
