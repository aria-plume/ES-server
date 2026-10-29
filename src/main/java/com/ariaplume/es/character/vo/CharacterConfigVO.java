package com.ariaplume.es.character.vo;

public class CharacterConfigVO {

    private final Long characterId;
    private final String code;
    private final String name;
    private final String characterType;
    private final String title;
    private final Integer attrStrength;
    private final Integer attrSpeed;
    private final Integer attrSocial;
    private final Integer attrCharm;
    private final Integer attrMagic;
    private final Integer attrMind;
    private final String description;
    private final String background;
    private final String skillName;
    private final String skillText;
    private final String skillEffectId;

    public CharacterConfigVO(Long characterId,
                             String code,
                             String name,
                             String characterType,
                             String title,
                             Integer attrStrength,
                             Integer attrSpeed,
                             Integer attrSocial,
                             Integer attrCharm,
                             Integer attrMagic,
                             Integer attrMind,
                             String description,
                             String background,
                             String skillName,
                             String skillText,
                             String skillEffectId) {
        this.characterId = characterId;
        this.code = code;
        this.name = name;
        this.characterType = characterType;
        this.title = title;
        this.attrStrength = attrStrength;
        this.attrSpeed = attrSpeed;
        this.attrSocial = attrSocial;
        this.attrCharm = attrCharm;
        this.attrMagic = attrMagic;
        this.attrMind = attrMind;
        this.description = description;
        this.background = background;
        this.skillName = skillName;
        this.skillText = skillText;
        this.skillEffectId = skillEffectId;
    }

    public Long getCharacterId() {
        return characterId;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getCharacterType() {
        return characterType;
    }

    public String getTitle() {
        return title;
    }

    public Integer getAttrStrength() {
        return attrStrength;
    }

    public Integer getAttrSpeed() {
        return attrSpeed;
    }

    public Integer getAttrSocial() {
        return attrSocial;
    }

    public Integer getAttrCharm() {
        return attrCharm;
    }

    public Integer getAttrMagic() {
        return attrMagic;
    }

    public Integer getAttrMind() {
        return attrMind;
    }

    public String getDescription() {
        return description;
    }

    public String getBackground() {
        return background;
    }

    public String getSkillName() {
        return skillName;
    }

    public String getSkillText() {
        return skillText;
    }

    public String getSkillEffectId() {
        return skillEffectId;
    }
}
