package com.ariaplume.es.boss.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

import java.time.LocalDateTime;

public class GameBossVO {

    private final Long gameBossId;
    private final Long bossId;
    private final String bossCode;
    private final String bossName;
    private final Long releasedByPlayerId;
    private final Long sourceInvestigationCardId;
    private final String status;
    private final String statusText;
    private final Integer progressCount;
    private final Integer requiredProgress;
    private final Long convertedPartnerId;
    private final LocalDateTime releasedAt;
    private final LocalDateTime resolvedAt;
    private final String suppressionSkill;
    private final String benefitSkill;
    private final String attrStrength;
    private final String attrSpeed;
    private final String attrSocial;
    private final String attrMagic;
    private final String attrCharm;
    private final String attrMind;
    private final String mainQuestName;
    private final String mainQuestDescription;
    private final String rewardDescription;
    private final String releaseCondition;
    private final String suppressionEffectId;
    private final String benefitEffectId;
    private final String mainQuestType;
    private final String mainQuestTypeText;
    private final Integer defeatRewardPrestige;
    private final Integer defeatRewardCoins;

    public GameBossVO(Long gameBossId,
                      Long bossId,
                      String bossCode,
                      String bossName,
                      Long releasedByPlayerId,
                      Long sourceInvestigationCardId,
                      String status,
                      Integer progressCount,
                      Integer requiredProgress,
                      Long convertedPartnerId,
                      LocalDateTime releasedAt,
                      LocalDateTime resolvedAt,
                      String suppressionSkill,
                      String benefitSkill,
                      String attrStrength,
                      String attrSpeed,
                      String attrSocial,
                      String attrMagic,
                      String attrCharm,
                      String attrMind,
                      String mainQuestName,
                      String mainQuestDescription,
                      String rewardDescription,
                      String releaseCondition,
                      String suppressionEffectId,
                      String benefitEffectId,
                      String mainQuestType,
                      Integer defeatRewardPrestige,
                      Integer defeatRewardCoins) {
        this.gameBossId = gameBossId;
        this.bossId = bossId;
        this.bossCode = bossCode;
        this.bossName = bossName;
        this.releasedByPlayerId = releasedByPlayerId;
        this.sourceInvestigationCardId = sourceInvestigationCardId;
        this.status = status;
        this.statusText = ChineseTextMapper.statusText(status);
        this.progressCount = progressCount;
        this.requiredProgress = requiredProgress;
        this.convertedPartnerId = convertedPartnerId;
        this.releasedAt = releasedAt;
        this.resolvedAt = resolvedAt;
        this.suppressionSkill = suppressionSkill;
        this.benefitSkill = benefitSkill;
        this.attrStrength = attrStrength;
        this.attrSpeed = attrSpeed;
        this.attrSocial = attrSocial;
        this.attrMagic = attrMagic;
        this.attrCharm = attrCharm;
        this.attrMind = attrMind;
        this.mainQuestName = mainQuestName;
        this.mainQuestDescription = mainQuestDescription;
        this.rewardDescription = rewardDescription;
        this.releaseCondition = releaseCondition;
        this.suppressionEffectId = suppressionEffectId;
        this.benefitEffectId = benefitEffectId;
        this.mainQuestType = mainQuestType;
        this.mainQuestTypeText = ChineseTextMapper.triggerTypeText(mainQuestType);
        this.defeatRewardPrestige = defeatRewardPrestige;
        this.defeatRewardCoins = defeatRewardCoins;
    }

    public Long getGameBossId() {
        return gameBossId;
    }

    public Long getBossId() {
        return bossId;
    }

    public String getBossCode() {
        return bossCode;
    }

    public String getBossName() {
        return bossName;
    }

    public Long getReleasedByPlayerId() {
        return releasedByPlayerId;
    }

    public Long getSourceInvestigationCardId() {
        return sourceInvestigationCardId;
    }

    public String getStatus() {
        return status;
    }

    public String getStatusText() {
        return statusText;
    }

    public Integer getProgressCount() {
        return progressCount;
    }

    public Integer getRequiredProgress() {
        return requiredProgress;
    }

    public Long getConvertedPartnerId() {
        return convertedPartnerId;
    }

    public LocalDateTime getReleasedAt() {
        return releasedAt;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }

    public String getSuppressionSkill() {
        return suppressionSkill;
    }

    public String getBenefitSkill() {
        return benefitSkill;
    }

    public String getAttrStrength() {
        return attrStrength;
    }

    public String getAttrSpeed() {
        return attrSpeed;
    }

    public String getAttrSocial() {
        return attrSocial;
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

    public String getMainQuestName() {
        return mainQuestName;
    }

    public String getMainQuestDescription() {
        return mainQuestDescription;
    }

    public String getRewardDescription() {
        return rewardDescription;
    }

    public String getReleaseCondition() {
        return releaseCondition;
    }

    public String getSuppressionEffectId() {
        return suppressionEffectId;
    }

    public String getBenefitEffectId() {
        return benefitEffectId;
    }

    public String getMainQuestType() {
        return mainQuestType;
    }

    public String getMainQuestTypeText() {
        return mainQuestTypeText;
    }

    public Integer getDefeatRewardPrestige() {
        return defeatRewardPrestige;
    }

    public Integer getDefeatRewardCoins() {
        return defeatRewardCoins;
    }
}
