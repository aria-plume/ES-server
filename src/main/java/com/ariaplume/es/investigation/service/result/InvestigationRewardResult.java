package com.ariaplume.es.investigation.service.result;

public class InvestigationRewardResult {

    private final boolean resolved;
    private final String message;

    public InvestigationRewardResult(boolean resolved, String message) {
        this.resolved = resolved;
        this.message = message;
    }

    public boolean isResolved() {
        return resolved;
    }

    public String getMessage() {
        return message;
    }
}
