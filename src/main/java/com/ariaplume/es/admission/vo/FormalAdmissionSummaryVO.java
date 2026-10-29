package com.ariaplume.es.admission.vo;

public class FormalAdmissionSummaryVO {

    private String resourceType;
    private Integer totalCount;
    private Integer readyCount;
    private Integer blockedCount;
    private Integer warningCount;

    public FormalAdmissionSummaryVO() {
    }

    public FormalAdmissionSummaryVO(String resourceType,
                                    Integer totalCount,
                                    Integer readyCount,
                                    Integer blockedCount,
                                    Integer warningCount) {
        this.resourceType = resourceType;
        this.totalCount = totalCount;
        this.readyCount = readyCount;
        this.blockedCount = blockedCount;
        this.warningCount = warningCount;
    }

    public String getResourceType() {
        return resourceType;
    }

    public Integer getTotalCount() {
        return totalCount;
    }

    public Integer getReadyCount() {
        return readyCount;
    }

    public Integer getBlockedCount() {
        return blockedCount;
    }

    public Integer getWarningCount() {
        return warningCount;
    }
}
