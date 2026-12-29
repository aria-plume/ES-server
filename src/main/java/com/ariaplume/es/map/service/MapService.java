package com.ariaplume.es.map.service;

import com.ariaplume.es.map.vo.CellDetailResponse;
import com.ariaplume.es.map.vo.MapResponse;

public interface MapService {

    MapResponse getMainMap();

    // 按公共地图编号读取并复用既有完整性校验，不依赖游戏引擎或卡牌准入。
    MapResponse buildMapResponse(Long mapId);

    MapResponse getGameMap(Long gameId);

    CellDetailResponse getCellDetail(Long gameId, Long cellId, String authorizationHeader);
}
