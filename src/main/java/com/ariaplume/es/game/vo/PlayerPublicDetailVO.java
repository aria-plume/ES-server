package com.ariaplume.es.game.vo;

import java.util.List;

// 公共详情独立白名单：不继承私人任务、背包或伙伴响应，不能附带操作资格与奖励快照。
public record PlayerPublicDetailVO(long gameId, long playerId, long stateVersion,
                                  List<Quest> quests, List<Item> items, List<Partner> partners) {
    public record Quest(long playerQuestId, long questId, String questCode, String questName,
                        String description, String locationText, String status, int progress, int targetCount,
                        String objectivesStatus, List<Objective> objectives, List<Condition> conditions,
                        List<CheckAttribute> checkAttributes) { }
    public record Objective(String objectiveKey, String text, boolean completed,
                            Integer currentValue, Integer requiredValue, String unit,
                            Boolean successful, boolean stateAvailable) { }
    public record Condition(String conditionKey, String text, boolean satisfied) { }
    public record CheckAttribute(String attributeType, boolean completed) { }
    public record Item(long playerItemId, long itemId, String itemName, String itemType,
                       String itemCategory, String description, String location, EquipmentState equipmentState) { }
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    public record EquipmentState(boolean effectActive, String effectActivationSource, List<Long> machinePlayerItemIds,
                                 Integer state, Integer speedDelta, Integer loadDelta, Integer baseLoadBonus) { }
    public record Partner(long playerPartnerId, long partnerId, String partnerCode, String partnerName,
                          String description, Attributes attributes, String skillOne, String skillTwo,
                          String bondSkill, String status) { }
    // 伙伴卡面的“-”与缺失值保留原语义，不替换为数值0或团队最高属性。
    public record Attributes(String strength, String speed, String social, String charm, String magic, String mind) { }
}
