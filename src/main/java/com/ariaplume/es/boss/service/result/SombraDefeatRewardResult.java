package com.ariaplume.es.boss.service.result;

import java.util.List;

public class SombraDefeatRewardResult {

    private final int challengerCoinsReward;
    private final int challengerPrestigeReward;
    private final List<String> logs;

    public SombraDefeatRewardResult(int challengerCoinsReward,
                                    int challengerPrestigeReward,
                                    List<String> logs) {
        this.challengerCoinsReward = challengerCoinsReward;
        this.challengerPrestigeReward = challengerPrestigeReward;
        this.logs = logs;
    }

    public int getChallengerCoinsReward() {
        return challengerCoinsReward;
    }

    public int getChallengerPrestigeReward() {
        return challengerPrestigeReward;
    }

    public List<String> getLogs() {
        return logs;
    }
}
