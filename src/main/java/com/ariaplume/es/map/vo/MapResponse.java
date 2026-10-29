package com.ariaplume.es.map.vo;

import java.util.List;

public class MapResponse {

    private Long mapId;
    private String mapName;
    private List<MapCellVO> cells;
    private List<MapEdgeVO> edges;

    public MapResponse(Long mapId, String mapName, List<MapCellVO> cells, List<MapEdgeVO> edges) {
        this.mapId = mapId;
        this.mapName = mapName;
        this.cells = cells;
        this.edges = edges;
    }

    public Long getMapId() {
        return mapId;
    }

    public String getMapName() {
        return mapName;
    }

    public List<MapCellVO> getCells() {
        return cells;
    }

    public List<MapEdgeVO> getEdges() {
        return edges;
    }
}
