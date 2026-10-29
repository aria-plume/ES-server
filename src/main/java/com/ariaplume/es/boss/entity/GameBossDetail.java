package com.ariaplume.es.boss.entity;

import java.time.LocalDateTime;

public class GameBossDetail {

    private Long id;
    private Long gameId;
    private Long bossId;
    private String bossCode;
    private String bossName;
    private Long releasedByPlayerId;
    private Long sourceInvestigationCardId;
    private String status;
    private Integer progressCount;
    private Integer requiredProgress;
    private Long convertedPartnerId;
    private LocalDateTime releasedAt;
    private LocalDateTime resolvedAt;
    private String suppressionSkill;
    private String benefitSkill;
    private String attrStrength;
    private String attrSpeed;
    private String attrSocial;
    private String attrMagic;
    private String attrCharm;
    private String attrMind;
    private String mainQuestName;
    private String mainQuestDescription;
    private String rewardDescription;
    private String releaseCondition;
    private String suppressionEffectId;
    private String benefitEffectId;
    private String mainQuestType;
    private Integer defeatRewardPrestige;
    private Integer defeatRewardCoins;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getGameId() {
        return gameId;
    }

    public void setGameId(Long gameId) {
        this.gameId = gameId;
    }

    public Long getBossId() {
        return bossId;
    }

    public void setBossId(Long bossId) {
        this.bossId = bossId;
    }

    public String getBossCode() {
        return bossCode;
    }

    public void setBossCode(String bossCode) {
        this.bossCode = bossCode;
    }

    public String getBossName() {
        return bossName;
    }

    public void setBossName(String bossName) {
        this.bossName = bossName;
    }

    public Long getReleasedByPlayerId() {
        return releasedByPlayerId;
    }

    public void setReleasedByPlayerId(Long releasedByPlayerId) {
        this.releasedByPlayerId = releasedByPlayerId;
    }

    public Long getSourceInvestigationCardId() {
        return sourceInvestigationCardId;
    }

    public void setSourceInvestigationCardId(Long sourceInvestigationCardId) {
        this.sourceInvestigationCardId = sourceInvestigationCardId;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Integer getProgressCount() {
        return progressCount;
    }

    public void setProgressCount(Integer progressCount) {
        this.progressCount = progressCount;
    }

    public Integer getRequiredProgress() {
        return requiredProgress;
    }

    public void setRequiredProgress(Integer requiredProgress) {
        this.requiredProgress = requiredProgress;
    }

    public Long getConvertedPartnerId() {
        return convertedPartnerId;
    }

    public void setConvertedPartnerId(Long convertedPartnerId) {
        this.convertedPartnerId = convertedPartnerId;
    }

    public LocalDateTime getReleasedAt() {
        return releasedAt;
    }

    public void setReleasedAt(LocalDateTime releasedAt) {
        this.releasedAt = releasedAt;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(LocalDateTime resolvedAt) {
        this.resolvedAt = resolvedAt;
    }

    public String getSuppressionSkill() {
        return suppressionSkill;
    }

    public void setSuppressionSkill(String suppressionSkill) {
        this.suppressionSkill = suppressionSkill;
    }

    public String getBenefitSkill() {
        return benefitSkill;
    }

    public void setBenefitSkill(String benefitSkill) {
        this.benefitSkill = benefitSkill;
    }

    public String getAttrStrength() {
        return attrStrength;
    }

    public void setAttrStrength(String attrStrength) {
        this.attrStrength = attrStrength;
    }

    public String getAttrSpeed() {
        return attrSpeed;
    }

    public void setAttrSpeed(String attrSpeed) {
        this.attrSpeed = attrSpeed;
    }

    public String getAttrSocial() {
        return attrSocial;
    }

    public void setAttrSocial(String attrSocial) {
        this.attrSocial = attrSocial;
    }

    public String getAttrMagic() {
        return attrMagic;
    }

    public void setAttrMagic(String attrMagic) {
        this.attrMagic = attrMagic;
    }

    public String getAttrCharm() {
        return attrCharm;
    }

    public void setAttrCharm(String attrCharm) {
        this.attrCharm = attrCharm;
    }

    public String getAttrMind() {
        return attrMind;
    }

    public void setAttrMind(String attrMind) {
        this.attrMind = attrMind;
    }

    public String getMainQuestName() {
        return mainQuestName;
    }

    public void setMainQuestName(String mainQuestName) {
        this.mainQuestName = mainQuestName;
    }

    public String getMainQuestDescription() {
        return mainQuestDescription;
    }

    public void setMainQuestDescription(String mainQuestDescription) {
        this.mainQuestDescription = mainQuestDescription;
    }

    public String getRewardDescription() {
        return rewardDescription;
    }

    public void setRewardDescription(String rewardDescription) {
        this.rewardDescription = rewardDescription;
    }

    public String getReleaseCondition() {
        return releaseCondition;
    }

    public void setReleaseCondition(String releaseCondition) {
        this.releaseCondition = releaseCondition;
    }

    public String getSuppressionEffectId() {
        return suppressionEffectId;
    }

    public void setSuppressionEffectId(String suppressionEffectId) {
        this.suppressionEffectId = suppressionEffectId;
    }

    public String getBenefitEffectId() {
        return benefitEffectId;
    }

    public void setBenefitEffectId(String benefitEffectId) {
        this.benefitEffectId = benefitEffectId;
    }

    public String getMainQuestType() {
        return mainQuestType;
    }

    public void setMainQuestType(String mainQuestType) {
        this.mainQuestType = mainQuestType;
    }

    public Integer getDefeatRewardPrestige() {
        return defeatRewardPrestige;
    }

    public void setDefeatRewardPrestige(Integer defeatRewardPrestige) {
        this.defeatRewardPrestige = defeatRewardPrestige;
    }

    public Integer getDefeatRewardCoins() {
        return defeatRewardCoins;
    }

    public void setDefeatRewardCoins(Integer defeatRewardCoins) {
        this.defeatRewardCoins = defeatRewardCoins;
    }
}
