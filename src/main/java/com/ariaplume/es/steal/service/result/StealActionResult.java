package com.ariaplume.es.steal.service.result;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class StealActionResult {

    private final boolean success;
    private final String resultType;
    private final int penaltyTurns;
    private final List<String> logs;

    public StealActionResult(boolean success,
                             String resultType,
                             int penaltyTurns,
                             List<String> logs) {
        this.success = success;
        this.resultType = resultType;
        this.penaltyTurns = penaltyTurns;
        this.logs = logs == null ? Collections.emptyList() : new ArrayList<>(logs);
    }

    public boolean isSuccess() {
        return success;
    }

    public String getResultType() {
        return resultType;
    }

    public int getPenaltyTurns() {
        return penaltyTurns;
    }

    public List<String> getLogs() {
        return logs;
    }
}
