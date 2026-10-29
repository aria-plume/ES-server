package com.ariaplume.es.quest.entity;

public class QuestPointConfig {

    private Long id;
    private Long mapId;
    private Long cellId;
    private String requiredCellTag;
    private String pointCode;
    private String pointName;
    private Integer enabled;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getMapId() {
        return mapId;
    }

    public void setMapId(Long mapId) {
        this.mapId = mapId;
    }

    public Long getCellId() {
        return cellId;
    }

    public void setCellId(Long cellId) {
        this.cellId = cellId;
    }

    public String getRequiredCellTag() {
        return requiredCellTag;
    }

    public void setRequiredCellTag(String requiredCellTag) {
        this.requiredCellTag = requiredCellTag;
    }

    public String getPointCode() {
        return pointCode;
    }

    public void setPointCode(String pointCode) {
        this.pointCode = pointCode;
    }

    public String getPointName() {
        return pointName;
    }

    public void setPointName(String pointName) {
        this.pointName = pointName;
    }

    public Integer getEnabled() {
        return enabled;
    }

    public void setEnabled(Integer enabled) {
        this.enabled = enabled;
    }
}
