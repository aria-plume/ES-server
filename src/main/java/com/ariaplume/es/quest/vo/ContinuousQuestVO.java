package com.ariaplume.es.quest.vo;

/** 次数仅统计新版本已持久化的最终结算；不推测旧记录的保留费用。 */
public record ContinuousQuestVO(boolean continuous, int recordedSuccessCount, int recordedRetentionCount,
                                int recordedFinalCheckCount, int unclassifiedFinalCheckCount,
                                boolean historyComplete, String lastResolution) { }
