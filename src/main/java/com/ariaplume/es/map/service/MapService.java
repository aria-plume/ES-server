package com.ariaplume.es.map.service;

import com.ariaplume.es.map.vo.CellDetailResponse;
import com.ariaplume.es.map.vo.MapResponse;

public interface MapService {

    MapResponse getMainMap();

    MapResponse getGameMap(Long gameId);

    CellDetailResponse getCellDetail(Long gameId, Long cellId, String authorizationHeader);
}
