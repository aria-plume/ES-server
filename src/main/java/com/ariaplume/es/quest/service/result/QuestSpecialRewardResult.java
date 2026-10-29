package com.ariaplume.es.quest.service.result;

import java.util.Collections;
import java.util.List;

public class QuestSpecialRewardResult {

    private final int rewardCoins;
    private final int rewardPrestige;
    private final List<String> logs;
    private final List<com.ariaplume.es.item.service.result.ItemCardChange> itemChanges;
    private final List<com.ariaplume.es.partner.service.result.PartnerActionChange> partnerChanges;

    public QuestSpecialRewardResult(int rewardCoins, int rewardPrestige, List<String> logs) {
        this(rewardCoins, rewardPrestige, logs, List.of());
    }

    public QuestSpecialRewardResult(int rewardCoins, int rewardPrestige, List<String> logs,
                                   List<com.ariaplume.es.item.service.result.ItemCardChange> itemChanges) {
        this(rewardCoins, rewardPrestige, logs, itemChanges, List.of());
    }

    public QuestSpecialRewardResult(int rewardCoins, int rewardPrestige, List<String> logs,
                                   List<com.ariaplume.es.item.service.result.ItemCardChange> itemChanges,
                                   List<com.ariaplume.es.partner.service.result.PartnerActionChange> partnerChanges) {
        this.rewardCoins = rewardCoins;
        this.rewardPrestige = rewardPrestige;
        this.logs = logs == null ? Collections.emptyList() : logs;
        this.itemChanges = List.copyOf(itemChanges);
        this.partnerChanges = List.copyOf(partnerChanges);
    }

    public List<com.ariaplume.es.item.service.result.ItemCardChange> getItemChanges() { return itemChanges; }
    public List<com.ariaplume.es.partner.service.result.PartnerActionChange> getPartnerChanges() { return partnerChanges; }

    public static QuestSpecialRewardResult empty() {
        return new QuestSpecialRewardResult(0, 0, Collections.emptyList());
    }

    public static QuestSpecialRewardResult logs(List<String> logs) {
        return new QuestSpecialRewardResult(0, 0, logs);
    }

    public int getRewardCoins() {
        return rewardCoins;
    }

    public int getRewardPrestige() {
        return rewardPrestige;
    }

    public List<String> getLogs() {
        return logs;
    }
}
