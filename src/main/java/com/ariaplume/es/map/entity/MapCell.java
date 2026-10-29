package com.ariaplume.es.map.entity;

public class MapCell {

    private Long id;
    private Long mapId;
    private String cellCode;
    private String cellName;
    private Integer q;
    private Integer r;
    private String interactionTags;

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

    public String getCellCode() {
        return cellCode;
    }

    public void setCellCode(String cellCode) {
        this.cellCode = cellCode;
    }

    public String getCellName() {
        return cellName;
    }

    public void setCellName(String cellName) {
        this.cellName = cellName;
    }

    public Integer getQ() {
        return q;
    }

    public void setQ(Integer q) {
        this.q = q;
    }

    public Integer getR() {
        return r;
    }

    public void setR(Integer r) {
        this.r = r;
    }

    public String getInteractionTags() {
        return interactionTags;
    }

    public void setInteractionTags(String interactionTags) {
        this.interactionTags = interactionTags;
    }
}
