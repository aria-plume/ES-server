package com.ariaplume.es.work.service.result;

import com.ariaplume.es.work.vo.WorkResultVO;

public class WorkActionResult {

    private final WorkResultVO work;
    private final String resultType;
    private final int coinsAfter;
    private final int prestigeAfter;
    private final int remainingSocial;
    private final boolean success;
    private final String message;

    public WorkActionResult(WorkResultVO work,
                            String resultType,
                            int coinsAfter,
                            int prestigeAfter,
                            int remainingSocial,
                            boolean success,
                            String message) {
        this.work = work;
        this.resultType = resultType;
        this.coinsAfter = coinsAfter;
        this.prestigeAfter = prestigeAfter;
        this.remainingSocial = remainingSocial;
        this.success = success;
        this.message = message;
    }

    public WorkResultVO getWork() {
        return work;
    }

    public String getResultType() {
        return resultType;
    }

    public int getCoinsAfter() {
        return coinsAfter;
    }

    public int getPrestigeAfter() {
        return prestigeAfter;
    }

    public int getRemainingSocial() {
        return remainingSocial;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getMessage() {
        return message;
    }
}
