package com.ariaplume.es.map.service;

public interface MapDistanceService {

    int shortestDistance(Long mapId, Long fromCellId, Long toCellId, int maxDistance);
}
