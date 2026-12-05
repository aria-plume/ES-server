package com.ariaplume.es.map.controller;

import com.ariaplume.es.common.result.Result;
import com.ariaplume.es.map.service.MapService;
import com.ariaplume.es.map.vo.CellDetailResponse;
import com.ariaplume.es.map.vo.MapResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MapController {

    private final MapService mapService;
    private final com.ariaplume.es.game.engine.EngineQueries queries;

    public MapController(MapService mapService,com.ariaplume.es.game.engine.EngineQueries queries) {
        this.mapService = mapService;
        this.queries = queries;
    }

    @GetMapping("/api/v1/maps/main")
    public Result<MapResponse> getMainMap() {
        return Result.success(mapService.getMainMap());
    }

    @GetMapping("/api/v1/games/{gameId}/map")
    public Result<MapResponse> getGameMap(@PathVariable Long gameId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader) {
        queries.authorize(gameId,authorizationHeader);
        return Result.success(queries.map(gameId));
    }

    @GetMapping("/api/v1/games/{gameId}/cells/{cellId}")
    public Result<CellDetailResponse> getCellDetail(
            @PathVariable Long gameId,
            @PathVariable Long cellId,
            @RequestHeader(value = "Authorization", required = false) String authorizationHeader
    ) {
        return Result.success(mapService.getCellDetail(gameId, cellId, authorizationHeader));
    }
}
