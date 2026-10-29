package com.ariaplume.es.boss.mainquest;

public class BossMainQuestRule {

    private final int difficulty;
    private final int requiredProgress;
    private final boolean opposedCheck;
    private final int bossAttributeFallbackValue;
    private final int prestigeTransferAmount;
    private final String progressMarkerType;
    private final String progressMarkerValue;
    private final String requiredHandItemSpecialEffectId;
    private final boolean consumeRequiredItemOnSuccess;
    private final boolean requireFullSocial;
    private final boolean consumeFullSocialOnSubmit;
    private final boolean consumeFullSocialOnFailure;
    private final boolean autoSuccessWithoutCheck;
    private final int fixedSocialCost;

    public BossMainQuestRule(int difficulty, int requiredProgress) {
        this(difficulty, requiredProgress, false, 0, 0, null, null, null, false, true, true);
    }

    public BossMainQuestRule(int difficulty,
                             int requiredProgress,
                             boolean opposedCheck,
                             int bossAttributeFallbackValue,
                             int prestigeTransferAmount) {
        this(difficulty, requiredProgress, opposedCheck, bossAttributeFallbackValue, prestigeTransferAmount, null, null);
    }

    public BossMainQuestRule(int difficulty,
                             int requiredProgress,
                             boolean opposedCheck,
                             int bossAttributeFallbackValue,
                             int prestigeTransferAmount,
                             String progressMarkerType,
                             String progressMarkerValue) {
        this(
                difficulty,
                requiredProgress,
                opposedCheck,
                bossAttributeFallbackValue,
                prestigeTransferAmount,
                progressMarkerType,
                progressMarkerValue,
                null,
                false,
                true,
                true
        );
    }

    public BossMainQuestRule(int difficulty,
                             int requiredProgress,
                             boolean opposedCheck,
                             int bossAttributeFallbackValue,
                             int prestigeTransferAmount,
                             String progressMarkerType,
                             String progressMarkerValue,
                             String requiredHandItemSpecialEffectId,
                             boolean consumeRequiredItemOnSuccess) {
        this(
                difficulty,
                requiredProgress,
                opposedCheck,
                bossAttributeFallbackValue,
                prestigeTransferAmount,
                progressMarkerType,
                progressMarkerValue,
                requiredHandItemSpecialEffectId,
                consumeRequiredItemOnSuccess,
                true,
                true
        );
    }

    public BossMainQuestRule(int difficulty,
                             int requiredProgress,
                             boolean opposedCheck,
                             int bossAttributeFallbackValue,
                             int prestigeTransferAmount,
                             String progressMarkerType,
                             String progressMarkerValue,
                             String requiredHandItemSpecialEffectId,
                             boolean consumeRequiredItemOnSuccess,
                             boolean requireFullSocial,
                             boolean consumeFullSocialOnSubmit) {
        this(
                difficulty,
                requiredProgress,
                opposedCheck,
                bossAttributeFallbackValue,
                prestigeTransferAmount,
                progressMarkerType,
                progressMarkerValue,
                requiredHandItemSpecialEffectId,
                consumeRequiredItemOnSuccess,
                requireFullSocial,
                consumeFullSocialOnSubmit,
                false
        );
    }

    public BossMainQuestRule(int difficulty,
                             int requiredProgress,
                             boolean opposedCheck,
                             int bossAttributeFallbackValue,
                             int prestigeTransferAmount,
                             String progressMarkerType,
                             String progressMarkerValue,
                             String requiredHandItemSpecialEffectId,
                             boolean consumeRequiredItemOnSuccess,
                             boolean requireFullSocial,
                             boolean consumeFullSocialOnSubmit,
                             boolean consumeFullSocialOnFailure) {
        this(
                difficulty,
                requiredProgress,
                opposedCheck,
                bossAttributeFallbackValue,
                prestigeTransferAmount,
                progressMarkerType,
                progressMarkerValue,
                requiredHandItemSpecialEffectId,
                consumeRequiredItemOnSuccess,
                requireFullSocial,
                consumeFullSocialOnSubmit,
                consumeFullSocialOnFailure,
                false,
                0
        );
    }

    public BossMainQuestRule(int difficulty,
                             int requiredProgress,
                             boolean opposedCheck,
                             int bossAttributeFallbackValue,
                             int prestigeTransferAmount,
                             String progressMarkerType,
                             String progressMarkerValue,
                             String requiredHandItemSpecialEffectId,
                             boolean consumeRequiredItemOnSuccess,
                             boolean requireFullSocial,
                             boolean consumeFullSocialOnSubmit,
                             boolean consumeFullSocialOnFailure,
                             boolean autoSuccessWithoutCheck,
                             int fixedSocialCost) {
        this.difficulty = difficulty;
        this.requiredProgress = requiredProgress;
        this.opposedCheck = opposedCheck;
        this.bossAttributeFallbackValue = bossAttributeFallbackValue;
        this.prestigeTransferAmount = prestigeTransferAmount;
        this.progressMarkerType = progressMarkerType;
        this.progressMarkerValue = progressMarkerValue;
        this.requiredHandItemSpecialEffectId = requiredHandItemSpecialEffectId;
        this.consumeRequiredItemOnSuccess = consumeRequiredItemOnSuccess;
        this.requireFullSocial = requireFullSocial;
        this.consumeFullSocialOnSubmit = consumeFullSocialOnSubmit;
        this.consumeFullSocialOnFailure = consumeFullSocialOnFailure;
        this.autoSuccessWithoutCheck = autoSuccessWithoutCheck;
        this.fixedSocialCost = Math.max(0, fixedSocialCost);
    }

    public int getDifficulty() {
        return difficulty;
    }

    public int getRequiredProgress() {
        return requiredProgress;
    }

    public boolean isOpposedCheck() {
        return opposedCheck;
    }

    public int getBossAttributeFallbackValue() {
        return bossAttributeFallbackValue;
    }

    public int getPrestigeTransferAmount() {
        return prestigeTransferAmount;
    }

    public String getProgressMarkerType() {
        return progressMarkerType;
    }

    public String getProgressMarkerValue() {
        return progressMarkerValue;
    }

    public String getRequiredHandItemSpecialEffectId() {
        return requiredHandItemSpecialEffectId;
    }

    public boolean isConsumeRequiredItemOnSuccess() {
        return consumeRequiredItemOnSuccess;
    }

    public boolean isRequireFullSocial() {
        return requireFullSocial;
    }

    public boolean isConsumeFullSocialOnSubmit() {
        return consumeFullSocialOnSubmit;
    }

    public boolean isConsumeFullSocialOnFailure() {
        return consumeFullSocialOnFailure;
    }

    public boolean isAutoSuccessWithoutCheck() {
        return autoSuccessWithoutCheck;
    }

    public int getFixedSocialCost() {
        return fixedSocialCost;
    }
}
