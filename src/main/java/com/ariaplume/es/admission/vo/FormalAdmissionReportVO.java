package com.ariaplume.es.admission.vo;

import java.util.List;

public class FormalAdmissionReportVO {
    private java.util.Map<String,Object> runtimeAdmission;
    public java.util.Map<String,Object> getRuntimeAdmission(){return runtimeAdmission;}
    public void setRuntimeAdmission(java.util.Map<String,Object> admission){this.runtimeAdmission=admission;}

    private Boolean ready;
    private List<FormalAdmissionSummaryVO> summaries;
    private List<FormalAdmissionEntryVO> entries;

    public FormalAdmissionReportVO() {
    }

    public FormalAdmissionReportVO(Boolean ready,
                                   List<FormalAdmissionSummaryVO> summaries,
                                   List<FormalAdmissionEntryVO> entries) {
        this.ready = ready;
        this.summaries = summaries;
        this.entries = entries;
    }

    public Boolean getReady() {
        return ready;
    }

    public List<FormalAdmissionSummaryVO> getSummaries() {
        return summaries;
    }

    public List<FormalAdmissionEntryVO> getEntries() {
        return entries;
    }
}
