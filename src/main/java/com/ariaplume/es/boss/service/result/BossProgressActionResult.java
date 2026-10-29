package com.ariaplume.es.boss.service.result;

import com.ariaplume.es.boss.vo.BossProgressResultVO;

import java.util.List;

public class BossProgressActionResult {

    private final BossProgressResultVO bossProgress;
    private final String resultType;
    private final String message;
    private final Integer prestigeAfter;
    private final List<String> logs;

    public BossProgressActionResult(BossProgressResultVO bossProgress,
                                    String resultType,
                                    String message,
                                    Integer prestigeAfter,
                                    List<String> logs) {
        this.bossProgress = bossProgress;
        this.resultType = resultType;
        this.message = message;
        this.prestigeAfter = prestigeAfter;
        this.logs = logs;
    }

    public BossProgressResultVO getBossProgress() {
        return bossProgress;
    }

    public String getResultType() {
        return resultType;
    }

    public String getMessage() {
        return message;
    }

    public Integer getPrestigeAfter() {
        return prestigeAfter;
    }

    public List<String> getLogs() {
        return logs;
    }
}
