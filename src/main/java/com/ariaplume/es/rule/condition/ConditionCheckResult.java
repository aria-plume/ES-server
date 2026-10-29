package com.ariaplume.es.rule.condition;

public class ConditionCheckResult {

    private final boolean passed;
    private final String reason;

    private ConditionCheckResult(boolean passed, String reason) {
        this.passed = passed;
        this.reason = reason;
    }

    public static ConditionCheckResult passed() {
        return new ConditionCheckResult(true, null);
    }

    public static ConditionCheckResult failed(String reason) {
        return new ConditionCheckResult(false, reason);
    }

    public boolean isPassed() {
        return passed;
    }

    public String getReason() {
        return reason;
    }
}
