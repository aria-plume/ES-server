package com.ariaplume.es.map.service.impl;

import com.ariaplume.es.map.entity.MapEdge;
import com.ariaplume.es.map.mapper.MapEdgeMapper;
import com.ariaplume.es.map.service.MapDistanceService;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

@Service
public class MapDistanceServiceImpl implements MapDistanceService {

    private final MapEdgeMapper mapEdgeMapper;

    public MapDistanceServiceImpl(MapEdgeMapper mapEdgeMapper) {
        this.mapEdgeMapper = mapEdgeMapper;
    }

    @Override
    public int shortestDistance(Long mapId, Long fromCellId, Long toCellId, int maxDistance) {
        if (fromCellId == null || toCellId == null) {
            return -1;
        }
        if (fromCellId.equals(toCellId)) {
            return 0;
        }

        Map<Long, List<Long>> graph = buildGraph(mapId);
        Queue<Long> queue = new ArrayDeque<>();
        Map<Long, Integer> distances = new HashMap<>();
        Set<Long> visited = new HashSet<>();

        queue.add(fromCellId);
        distances.put(fromCellId, 0);
        visited.add(fromCellId);

        while (!queue.isEmpty()) {
            Long current = queue.poll();
            int currentDistance = distances.get(current);
            if (currentDistance >= maxDistance) {
                continue;
            }

            for (Long next : graph.getOrDefault(current, List.of())) {
                if (!visited.add(next)) {
                    continue;
                }
                int nextDistance = currentDistance + 1;
                if (next.equals(toCellId)) {
                    return nextDistance;
                }
                distances.put(next, nextDistance);
                queue.add(next);
            }
        }

        return -1;
    }

    private Map<Long, List<Long>> buildGraph(Long mapId) {
        List<MapEdge> edges = mapEdgeMapper.selectByMapId(mapId);
        Map<Long, List<Long>> graph = new HashMap<>();
        for (MapEdge edge : edges) {
            if (edge.getPassable() != null && edge.getPassable() == 0) {
                continue;
            }
            graph.computeIfAbsent(edge.getFromCellId(), key -> new ArrayList<>()).add(edge.getToCellId());
            graph.computeIfAbsent(edge.getToCellId(), key -> new ArrayList<>()).add(edge.getFromCellId());
        }
        return graph;
    }
}
