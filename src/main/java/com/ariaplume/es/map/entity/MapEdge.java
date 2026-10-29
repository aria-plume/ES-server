package com.ariaplume.es.map.entity;

public class MapEdge {

    private Long id;
    private Long mapId;
    private Long fromCellId;
    private Long toCellId;
    private String edgeType;
    private Integer passable;
    private String requiredAbility;
    private Long requiredItemId;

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

    public Long getFromCellId() {
        return fromCellId;
    }

    public void setFromCellId(Long fromCellId) {
        this.fromCellId = fromCellId;
    }

    public Long getToCellId() {
        return toCellId;
    }

    public void setToCellId(Long toCellId) {
        this.toCellId = toCellId;
    }

    public String getEdgeType() {
        return edgeType;
    }

    public void setEdgeType(String edgeType) {
        this.edgeType = edgeType;
    }

    public Integer getPassable() {
        return passable;
    }

    public void setPassable(Integer passable) {
        this.passable = passable;
    }

    public String getRequiredAbility() {
        return requiredAbility;
    }

    public void setRequiredAbility(String requiredAbility) {
        this.requiredAbility = requiredAbility;
    }

    public Long getRequiredItemId() {
        return requiredItemId;
    }

    public void setRequiredItemId(Long requiredItemId) {
        this.requiredItemId = requiredItemId;
    }
}
