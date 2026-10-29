package com.ariaplume.es.railway.action;

import com.ariaplume.es.character.service.CharacterSkillService;
import com.ariaplume.es.game.action.AvailableActionContext;
import com.ariaplume.es.game.action.AvailableActionProvider;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.vo.AvailableActionVO;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.entity.MapEdge;
import com.ariaplume.es.map.mapper.MapEdgeMapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RailwayAvailableActionProvider implements AvailableActionProvider {

    private static final String STATION_TAG = "STATION";
    private static final String STATION_ROUTE_EDGE_TYPE = "STATION_ROUTE";
    private static final int RAILWAY_COIN_COST = 1;

    private final MapEdgeMapper mapEdgeMapper;
    private final CharacterSkillService characterSkillService;

    public RailwayAvailableActionProvider(MapEdgeMapper mapEdgeMapper,
                                          CharacterSkillService characterSkillService) {
        this.mapEdgeMapper = mapEdgeMapper;
        this.characterSkillService = characterSkillService;
    }

    @Override
    public List<AvailableActionVO> getAvailableActions(AvailableActionContext context) {
        GamePlayer gamePlayer = context.getGamePlayer();
        boolean atStation = hasInteractionTag(context.getCurrentCell(), STATION_TAG);
        boolean hasSpeed = gamePlayer.getCurrentSpeedPoints() != null
                && gamePlayer.getCurrentSpeedPoints() > 0;
        boolean hasStationRoute = atStation && hasStationRoute(context, gamePlayer.getCurrentCellId());
        boolean hasFreeRailway = characterSkillService.canUseFreeRailway(
                context.getGameSession(),
                gamePlayer
        );
        boolean hasCoins = gamePlayer.getCoins() != null
                && gamePlayer.getCoins() >= RAILWAY_COIN_COST;
        boolean available = context.isRunning()
                && context.isCurrentPlayer()
                && atStation
                && hasStationRoute
                && hasSpeed
                && (hasFreeRailway || hasCoins);

        return List.of(new AvailableActionVO(
                GameConstants.ACTION_TYPE_USE_RAILWAY,
                available,
                resolveUnavailableReason(context, atStation, hasStationRoute, hasSpeed, hasFreeRailway || hasCoins)
        ));
    }

    private boolean hasStationRoute(AvailableActionContext context, Long currentCellId) {
        for (MapEdge edge : mapEdgeMapper.selectByMapId(context.getGameSession().getMapConfigId())) {
            boolean touchesCurrent = currentCellId.equals(edge.getFromCellId())
                    || currentCellId.equals(edge.getToCellId());
            if (touchesCurrent && STATION_ROUTE_EDGE_TYPE.equals(edge.getEdgeType())) {
                return true;
            }
        }
        return false;
    }

    private String resolveUnavailableReason(AvailableActionContext context,
                                            boolean atStation,
                                            boolean hasStationRoute,
                                            boolean hasSpeed,
                                            boolean canPay) {
        if (!context.isRunning()) {
            return "game is not running";
        }
        if (!context.isCurrentPlayer()) {
            return "not current turn";
        }
        if (!atStation) {
            return "current cell is not a station";
        }
        if (!hasStationRoute) {
            return "no railway route from current station";
        }
        if (!hasSpeed) {
            return "not enough speed points";
        }
        if (!canPay) {
            return "not enough coins";
        }
        return null;
    }

    private boolean hasInteractionTag(MapCell cell, String expectedTag) {
        if (cell == null || cell.getInteractionTags() == null || cell.getInteractionTags().isBlank()) {
            return false;
        }
        String[] tags = cell.getInteractionTags().split(",");
        for (String tag : tags) {
            if (expectedTag.equalsIgnoreCase(tag.trim())) {
                return true;
            }
        }
        return false;
    }
}
