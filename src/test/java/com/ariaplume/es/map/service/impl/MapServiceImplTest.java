package com.ariaplume.es.map.service.impl;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.entity.MapEdge;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.map.mapper.MapEdgeMapper;
import com.ariaplume.es.map.vo.MapResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.BadSqlGrammarException;

import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MapServiceImplTest {

    @Mock private MapCellMapper mapCellMapper;
    @Mock private MapEdgeMapper mapEdgeMapper;
    @Mock private GameSessionMapper gameSessionMapper;
    @Mock private GamePlayerMapper gamePlayerMapper;
    @Mock private CurrentUserProvider currentUserProvider;

    private MapServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new MapServiceImpl(mapCellMapper, mapEdgeMapper, gameSessionMapper,
                gamePlayerMapper, currentUserProvider);
    }

    @Test
    void gameMapUsesTheSessionMapId() {
        GameSession session = new GameSession();
        session.setMapConfigId(2L);
        when(gameSessionMapper.selectById(10L)).thenReturn(session);
        when(mapCellMapper.selectByMapId(2L)).thenReturn(List.of(cell(1L, 2L, "A1", 0, 0),
                cell(2L, 2L, "A2", 1, 0)));
        when(mapEdgeMapper.selectByMapId(2L)).thenReturn(List.of(edge(3L, 2L, 1L, 2L, "GAP")));

        MapResponse response = service.getGameMap(10L);

        assertEquals(2L, response.getMapId());
        assertEquals(2, response.getCells().size());
        assertEquals("GAP", response.getEdges().get(0).getEdgeType());
    }

    @Test
    void missingGameReturnsBusinessError() {
        assertError(ErrorCode.GAME_NOT_FOUND, () -> service.getGameMap(10L));
    }

    @Test
    void gameWithoutMapReturnsBusinessError() {
        when(gameSessionMapper.selectById(10L)).thenReturn(new GameSession());
        assertError(ErrorCode.MAP_CONFIG_MISSING, () -> service.getGameMap(10L));
    }

    @Test
    void missingMapReturnsBusinessError() {
        when(mapCellMapper.selectByMapId(1L)).thenReturn(List.of());
        when(mapEdgeMapper.selectByMapId(1L)).thenReturn(List.of());
        assertError(ErrorCode.MAP_NOT_FOUND, service::getMainMap);
    }

    @Test
    void missingCoordinatesReturnBusinessError() {
        when(mapCellMapper.selectByMapId(2L)).thenReturn(List.of(cell(1L, 2L, "A1", null, 0),
                cell(2L, 2L, "A2", 1, 0)));
        when(mapEdgeMapper.selectByMapId(2L)).thenReturn(List.of(edge(3L, 2L, 1L, 2L, "NORMAL")));
        GameSession session = new GameSession();
        session.setMapConfigId(2L);
        when(gameSessionMapper.selectById(10L)).thenReturn(session);

        assertError(ErrorCode.MAP_DATA_INVALID, () -> service.getGameMap(10L));
    }

    @Test
    void danglingEdgeReturnsBusinessError() {
        when(mapCellMapper.selectByMapId(2L)).thenReturn(List.of(cell(1L, 2L, "A1", 0, 0)));
        when(mapEdgeMapper.selectByMapId(2L)).thenReturn(List.of(edge(3L, 2L, 1L, 99L, "NORMAL")));
        GameSession session = new GameSession();
        session.setMapConfigId(2L);
        when(gameSessionMapper.selectById(10L)).thenReturn(session);

        assertError(ErrorCode.MAP_DATA_INVALID, () -> service.getGameMap(10L));
    }

    @Test
    void schemaMismatchReturnsBusinessError() {
        when(mapCellMapper.selectByMapId(1L)).thenThrow(new BadSqlGrammarException(
                "select map", "SELECT cell_code FROM map_cell", new SQLException("Unknown column")));

        assertError(ErrorCode.MAP_SCHEMA_MISMATCH, service::getMainMap);
    }

    private void assertError(ErrorCode expected, Runnable operation) {
        BusinessException exception = assertThrows(BusinessException.class, operation::run);
        assertEquals(expected, exception.getErrorCode());
    }

    private MapCell cell(Long id, Long mapId, String code, Integer q, Integer r) {
        MapCell cell = new MapCell();
        cell.setId(id);
        cell.setMapId(mapId);
        cell.setCellCode(code);
        cell.setCellName(code);
        cell.setQ(q);
        cell.setR(r);
        return cell;
    }

    private MapEdge edge(Long id, Long mapId, Long from, Long to, String type) {
        MapEdge edge = new MapEdge();
        edge.setId(id);
        edge.setMapId(mapId);
        edge.setFromCellId(from);
        edge.setToCellId(to);
        edge.setEdgeType(type);
        edge.setPassable(0);
        return edge;
    }
}
