package com.ariaplume.es.admission.vo;

import java.util.List;

public class FormalAdmissionEntryVO {

    private String resourceType;
    private Long resourceId;
    private String resourceCode;
    private String resourceName;
    private String deckType;
    private String status;
    private Boolean ready;
    private List<String> blockers;
    private List<String> warnings;

    public FormalAdmissionEntryVO() {
    }

    public FormalAdmissionEntryVO(String resourceType,
                                  Long resourceId,
                                  String resourceCode,
                                  String resourceName,
                                  String deckType,
                                  String status,
                                  Boolean ready,
                                  List<String> blockers,
                                  List<String> warnings) {
        this.resourceType = resourceType;
        this.resourceId = resourceId;
        this.resourceCode = resourceCode;
        this.resourceName = resourceName;
        this.deckType = deckType;
        this.status = status;
        this.ready = ready;
        this.blockers = blockers;
        this.warnings = warnings;
    }

    public String getResourceType() {
        return resourceType;
    }

    public Long getResourceId() {
        return resourceId;
    }

    public String getResourceCode() {
        return resourceCode;
    }

    public String getResourceName() {
        return resourceName;
    }

    public String getDeckType() {
        return deckType;
    }

    public String getStatus() {
        return status;
    }

    public Boolean getReady() {
        return ready;
    }

    public List<String> getBlockers() {
        return blockers;
    }

    public List<String> getWarnings() {
        return warnings;
    }
}
