package com.ariaplume.es.partner.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

public class PlayerPartnerVO {
    private java.util.Map<String,Object> identity;
    public java.util.Map<String,Object> getIdentity(){return identity;}
    public void setIdentity(java.util.Map<String,Object> value){identity=value;}

    private Long playerPartnerId;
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
    private String status;
    private String statusText;
    private java.util.List<java.util.Map<String,Object>> skills=java.util.List.of();
    public java.util.List<java.util.Map<String,Object>> getSkills(){return skills;}
    public void setSkills(java.util.List<java.util.Map<String,Object>> value){skills=value;}
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private PartnerDismissalAvailabilityVO dismissal;

    public PartnerDismissalAvailabilityVO getDismissal(){return dismissal;}
    public void setDismissal(PartnerDismissalAvailabilityVO dismissal){this.dismissal=dismissal;}

    public PlayerPartnerVO(Long playerPartnerId,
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
                           String bondSkill,
                           String status) {
        this.playerPartnerId = playerPartnerId;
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
        this.status = status;
        this.statusText = ChineseTextMapper.statusText(status);
    }

    public Long getPlayerPartnerId() {
        return playerPartnerId;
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

    public String getStatus() {
        return status;
    }

    public String getStatusText() {
        return statusText;
    }
}
