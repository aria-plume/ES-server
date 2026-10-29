package com.ariaplume.es.partner.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

public class PartnerOfferCardVO {

    private Long partnerCardId;
    private Integer slotNo;
    private Long partnerId;
    private String partnerCode;
    private String partnerName;
    private String partnerType;
    private String partnerTypeText;
    private String description;
    private String attrStrength;
    private String attrSpeed;
    private String attrMagic;
    private String attrCharm;
    private String attrMind;
    private String attrSocial;
    private String recruitCondition;
    private String skillOne;
    private String skillTwo;
    private String bondSkill;

    public PartnerOfferCardVO() { }

    public PartnerOfferCardVO(Long partnerCardId,
                              Integer slotNo,
                              Long partnerId,
                              String partnerCode,
                              String partnerName,
                              String partnerType,
                              String description,
                              String attrStrength,
                              String attrSpeed,
                              String attrMagic,
                              String attrCharm,
                              String attrMind,
                              String attrSocial,
                              String recruitCondition,
                              String skillOne,
                              String skillTwo,
                              String bondSkill) {
        this.partnerCardId = partnerCardId;
        this.slotNo = slotNo;
        this.partnerId = partnerId;
        this.partnerCode = partnerCode;
        this.partnerName = partnerName;
        this.partnerType = partnerType;
        this.partnerTypeText = ChineseTextMapper.partnerTypeText(partnerType);
        this.description = description;
        this.attrStrength = attrStrength;
        this.attrSpeed = attrSpeed;
        this.attrMagic = attrMagic;
        this.attrCharm = attrCharm;
        this.attrMind = attrMind;
        this.attrSocial = attrSocial;
        this.recruitCondition = recruitCondition;
        this.skillOne = skillOne;
        this.skillTwo = skillTwo;
        this.bondSkill = bondSkill;
    }

    public Long getPartnerCardId() {
        return partnerCardId;
    }

    public Integer getSlotNo() {
        return slotNo;
    }

    public Long getPartnerId() {
        return partnerId;
    }

    public String getPartnerCode() {
        return partnerCode;
    }

    public String getPartnerName() {
        return partnerName;
    }

    public String getPartnerType() {
        return partnerType;
    }

    public String getPartnerTypeText() {
        return partnerTypeText;
    }

    public String getDescription() {
        return description;
    }

    public String getAttrStrength() {
        return attrStrength;
    }

    public String getAttrSpeed() {
        return attrSpeed;
    }

    public String getAttrMagic() {
        return attrMagic;
    }

    public String getAttrCharm() {
        return attrCharm;
    }

    public String getAttrMind() {
        return attrMind;
    }

    public String getAttrSocial() {
        return attrSocial;
    }

    public String getRecruitCondition() {
        return recruitCondition;
    }

    public String getSkillOne() {
        return skillOne;
    }

    public String getSkillTwo() {
        return skillTwo;
    }

    public String getBondSkill() {
        return bondSkill;
    }
}
