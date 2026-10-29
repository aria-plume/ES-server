package com.ariaplume.es.map.service.impl;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.entity.MapEdge;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.map.mapper.MapEdgeMapper;
import com.ariaplume.es.map.service.MapService;
import com.ariaplume.es.map.vo.CellDetailResponse;
import com.ariaplume.es.map.vo.MapCellVO;
import com.ariaplume.es.map.vo.MapEdgeVO;
import com.ariaplume.es.map.vo.MapResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

@Service
public class MapServiceImpl implements MapService {
    @org.springframework.beans.factory.annotation.Autowired
    private com.ariaplume.es.game.engine.EngineQueries engineQueries;

    private static final Logger log = LoggerFactory.getLogger(MapServiceImpl.class);
    private static final Long MAIN_MAP_ID = 1L;
    private static final String MAIN_MAP_NAME = "正式地图";
    private static final int MAIN_MAP_CELL_COUNT = 138;
    private static final int MAIN_MAP_EDGE_COUNT = 385;

    private final MapCellMapper mapCellMapper;
    private final MapEdgeMapper mapEdgeMapper;
    private final GameSessionMapper gameSessionMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final CurrentUserProvider currentUserProvider;

    public MapServiceImpl(MapCellMapper mapCellMapper,
                          MapEdgeMapper mapEdgeMapper,
                          GameSessionMapper gameSessionMapper,
                          GamePlayerMapper gamePlayerMapper,
                          CurrentUserProvider currentUserProvider) {
        this.mapCellMapper = mapCellMapper;
        this.mapEdgeMapper = mapEdgeMapper;
        this.gameSessionMapper = gameSessionMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.currentUserProvider = currentUserProvider;
    }

    @Override
    public MapResponse getMainMap() {
        return buildMapResponse(MAIN_MAP_ID);
    }

    @Override
    public MapResponse getGameMap(Long gameId) {
        if(engineQueries!=null)return engineQueries.map(gameId);
        GameSession gameSession = gameSessionMapper.selectById(gameId);

        if (gameSession == null) {
            throw new BusinessException(ErrorCode.GAME_NOT_FOUND);
        }

        if (gameSession.getMapConfigId() == null) {
            throw new BusinessException(ErrorCode.MAP_CONFIG_MISSING);
        }

        return buildMapResponse(gameSession.getMapConfigId());
    }

    @Override
    public CellDetailResponse getCellDetail(Long gameId, Long cellId, String authorizationHeader) {
        if(engineQueries!=null){engineQueries.authorize(gameId,authorizationHeader);return engineQueries.cellDetail(gameId,cellId);}
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);

        GameSession gameSession = gameSessionMapper.selectById(gameId);

        if (gameSession == null) {
            throw new BusinessException(ErrorCode.GAME_NOT_FOUND);
        }

        if (gameSession.getMapConfigId() == null) {
            throw new BusinessException(ErrorCode.MAP_CONFIG_MISSING);
        }

        GamePlayer currentPlayer = gamePlayerMapper.selectByGameIdAndUserId(gameId, currentUserId);

        if (currentPlayer == null) {
            throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED, "你不是该对局玩家");
        }

        MapCell cell = mapCellMapper.selectById(cellId);

        if (cell == null || !gameSession.getMapConfigId().equals(cell.getMapId())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "格子不存在");
        }

        List<Long> playersOnCell = gamePlayerMapper.selectPlayerIdsByGameIdAndCellId(gameId, cellId);

        return new CellDetailResponse(
                cell.getId(),
                cell.getCellCode(),
                cell.getCellName(),
                cell.getQ(),
                cell.getR(),
                splitInteractionTags(cell.getInteractionTags()),
                playersOnCell
        );
    }

    private MapResponse buildMapResponse(Long mapId) {
        List<MapCell> cells;
        List<MapEdge> edges;
        try {
            cells = mapCellMapper.selectByMapId(mapId);
            edges = mapEdgeMapper.selectByMapId(mapId);
        } catch (BadSqlGrammarException exception) {
            log.error("地图查询与数据库结构不匹配，mapId={}", mapId, exception);
            throw new BusinessException(ErrorCode.MAP_SCHEMA_MISMATCH);
        }

        validateMap(mapId, cells, edges);

        List<MapCellVO> cellViews = new ArrayList<>();
        for (MapCell cell : cells) {
            cellViews.add(toCellView(cell));
        }

        List<MapEdgeVO> edgeViews = new ArrayList<>();
        for (MapEdge edge : edges) {
            edgeViews.add(new MapEdgeVO(
                    edge.getId(),
                    edge.getFromCellId(),
                    edge.getToCellId(),
                    edge.getEdgeType(),
                    Integer.valueOf(1).equals(edge.getPassable()),
                    edge.getRequiredAbility()
            ));
        }

        String mapName = MAIN_MAP_ID.equals(mapId) ? MAIN_MAP_NAME : "地图 " + mapId;
        return new MapResponse(mapId, mapName, cellViews, edgeViews);
    }

    private void validateMap(Long mapId, List<MapCell> cells, List<MapEdge> edges) {
        if (cells == null || cells.isEmpty()) {
            throw new BusinessException(ErrorCode.MAP_NOT_FOUND);
        }
        if (edges == null || edges.isEmpty()
                || (MAIN_MAP_ID.equals(mapId)
                && (cells.size() != MAIN_MAP_CELL_COUNT || edges.size() != MAIN_MAP_EDGE_COUNT))) {
            invalidMap(mapId, "格子或边数量不符合预期");
        }

        Set<Long> cellIds = new HashSet<>();
        Set<String> cellCodes = new HashSet<>();
        Set<String> coordinates = new HashSet<>();
        for (MapCell cell : cells) {
            if (cell.getId() == null || !mapId.equals(cell.getMapId())
                    || cell.getCellCode() == null || cell.getCellCode().isBlank()
                    || cell.getCellName() == null || cell.getCellName().isBlank()
                    || cell.getQ() == null || cell.getR() == null
                    || !cellIds.add(cell.getId())
                    || !cellCodes.add(cell.getCellCode())
                    || !coordinates.add(cell.getQ() + "," + cell.getR())) {
                invalidMap(mapId, "格子缺字段或存在重复，cellId=" + cell.getId());
            }
            if (MAIN_MAP_ID.equals(mapId)
                    && (cell.getCellCode().equals("B34")
                    || !cell.getCellCode().matches("[A-L][1-9][0-9]*"))) {
                invalidMap(mapId, "正式地图格子编号无效，cellId=" + cell.getId());
            }
        }

        Set<Long> edgeIds = new HashSet<>();
        Set<String> edgePairs = new HashSet<>();
        for (MapEdge edge : edges) {
            if (edge.getId() == null || !mapId.equals(edge.getMapId())
                    || edge.getFromCellId() == null || edge.getToCellId() == null
                    || edge.getEdgeType() == null || edge.getEdgeType().isBlank()
                    || edge.getPassable() == null
                    || !edgeIds.add(edge.getId())
                    || !cellIds.contains(edge.getFromCellId())
                    || !cellIds.contains(edge.getToCellId())
                    || edge.getFromCellId().equals(edge.getToCellId())) {
                invalidMap(mapId, "边缺字段、悬空或自连接，edgeId=" + edge.getId());
            }
            long first = Math.min(edge.getFromCellId(), edge.getToCellId());
            long second = Math.max(edge.getFromCellId(), edge.getToCellId());
            if (!edgePairs.add(first + ":" + second)) {
                invalidMap(mapId, "存在重复边，edgeId=" + edge.getId());
            }
        }
    }

    private void invalidMap(Long mapId, String reason) {
        log.error("地图数据校验失败，mapId={}，原因={}", mapId, reason);
        throw new BusinessException(ErrorCode.MAP_DATA_INVALID);
    }

    private MapCellVO toCellView(MapCell cell) {
        return new MapCellVO(
                cell.getId(),
                cell.getCellCode(),
                cell.getCellName(),
                cell.getQ(),
                cell.getR(),
                splitInteractionTags(cell.getInteractionTags())
        );
    }

    private List<String> splitInteractionTags(String interactionTags) {
        if (interactionTags == null || interactionTags.isBlank()) {
            return Collections.emptyList();
        }

        String[] parts = interactionTags.split(",");
        List<String> tags = new ArrayList<>();

        for (String part : parts) {
            String tag = part.trim();
            if (!tag.isEmpty()) {
                tags.add(tag);
            }
        }

        return tags;
    }
}
