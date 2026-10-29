package com.ariaplume.es.game.action.execution;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.action.AvailableActionService;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GameActionLog;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GameActionLogMapper;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.vo.AvailableActionVO;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import com.ariaplume.es.game.view.PlayerViewPlayerAssembler;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class GameActionSupport {

    private final CurrentUserProvider currentUserProvider;
    private final GameSessionMapper gameSessionMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final MapCellMapper mapCellMapper;
    private final GameActionLogMapper gameActionLogMapper;
    private final AvailableActionService availableActionService;
    private final PlayerViewPlayerAssembler playerViewPlayerAssembler;
    private final PendingGameCheckMapper pendingGameCheckMapper;

    public GameActionSupport(CurrentUserProvider currentUserProvider,
                             GameSessionMapper gameSessionMapper,
                             GamePlayerMapper gamePlayerMapper,
                             MapCellMapper mapCellMapper,
                             GameActionLogMapper gameActionLogMapper,
                             AvailableActionService availableActionService,
                             PlayerViewPlayerAssembler playerViewPlayerAssembler,
                             PendingGameCheckMapper pendingGameCheckMapper) {
        this.currentUserProvider = currentUserProvider;
        this.gameSessionMapper = gameSessionMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.mapCellMapper = mapCellMapper;
        this.gameActionLogMapper = gameActionLogMapper;
        this.availableActionService = availableActionService;
        this.playerViewPlayerAssembler = playerViewPlayerAssembler;
        this.pendingGameCheckMapper = pendingGameCheckMapper;
    }

    public GameActionExecutionContext loadCurrentTurnContext(Long gameId,
                                                             GameActionRequest request,
                                                             String authorizationHeader) {
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);
        GameSession gameSession = getExistingGameSession(gameId);
        GamePlayer gamePlayer = getAuthorizedGamePlayer(gameId, request.getPlayerId(), currentUserId);
        validateCurrentTurnAction(gameSession, currentUserId, request.getStateVersion());
        if (pendingGameCheckMapper.countActiveByGameAndPlayer(gameId, gamePlayer.getId()) > 0) {
            throw new BusinessException(ErrorCode.CHECK_ROLL_PENDING);
        }
        return new GameActionExecutionContext(currentUserId, gameSession, gamePlayer);
    }

    public GameSession getExistingGameSession(Long gameId) {
        GameSession gameSession = gameSessionMapper.selectById(gameId);
        if (gameSession == null) {
            throw new BusinessException(ErrorCode.GAME_NOT_FOUND);
        }
        return gameSession;
    }

    public GamePlayer getAuthorizedGamePlayer(Long gameId, Long playerId, Long currentUserId) {
        GamePlayer gamePlayer = gamePlayerMapper.selectById(playerId);
        if (gamePlayer == null || !gameId.equals(gamePlayer.getGameId())) {
            throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED, "invalid action");
        }
        if (!currentUserId.equals(gamePlayer.getUserId())) {
            throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED, "invalid action");
        }
        return gamePlayer;
    }

    public void validateCurrentTurnAction(GameSession gameSession, Long currentUserId, Long stateVersion) {
        if (GameConstants.GAME_STATUS_FINISHED.equals(gameSession.getStatus())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "invalid action");
        }
        if (!GameConstants.GAME_STATUS_RUNNING.equals(gameSession.getStatus())) {
            throw new BusinessException(ErrorCode.GAME_NOT_IN_PLAYER_TURN);
        }
        if (!currentUserId.equals(gameSession.getCurrentTurnUserId())) {
            throw new BusinessException(ErrorCode.GAME_NOT_CURRENT_PLAYER);
        }
        if (!stateVersion.equals(gameSession.getStateVersion())) {
            throw new BusinessException(ErrorCode.GAME_STATE_VERSION_EXPIRED);
        }
    }

    public Long incrementStateVersion(Long gameId, Long stateVersion) {
        int updatedVersionRows = gameSessionMapper.incrementStateVersion(gameId, stateVersion);
        if (updatedVersionRows != 1) {
            throw new BusinessException(ErrorCode.GAME_STATE_VERSION_EXPIRED);
        }
        return stateVersion + 1;
    }

    public MapCell requireCurrentCell(GamePlayer gamePlayer) {
        MapCell currentCell = mapCellMapper.selectById(gamePlayer.getCurrentCellId());
        if (currentCell == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid action");
        }
        return currentCell;
    }

    public void requireInteractionTag(MapCell cell, String expectedTag) {
        if (!hasInteractionTag(cell, expectedTag)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "invalid action");
        }
    }

    public Long resolveRequiredLong(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid action");
        }

        Object rawValue = payload.get(key);
        if (rawValue instanceof Number number) {
            return number.longValue();
        }
        if (rawValue instanceof String text && !text.isBlank()) {
            try {
                return Long.valueOf(text);
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid action");
            }
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid action");
    }

    public void insertActionLog(Long gameId,
                                Long stateVersion,
                                Long playerId,
                                String actionType,
                                String message) {
        GameActionLog actionLog = new GameActionLog();
        actionLog.setGameId(gameId);
        actionLog.setStateVersion(stateVersion);
        actionLog.setPlayerId(playerId);
        actionLog.setActionType(actionType);
        actionLog.setMessage(message);
        gameActionLogMapper.insert(actionLog);
    }

    public PlayerViewResponse buildPlayerView(Long gameId) {
        GameSession gameSession = getExistingGameSession(gameId);
        List<GamePlayer> gamePlayers = gamePlayerMapper.selectByGameId(gameId);
        var playerViews = gamePlayers.stream()
                .map(playerViewPlayerAssembler::assemble)
                .toList();

        return new PlayerViewResponse(
                gameSession.getId(),
                gameSession.getMapConfigId(),
                gameSession.getStatus(),
                gameSession.getCurrentRound(),
                gameSession.getCurrentTurnUserId(),
                gameSession.getCurrentTurnSeq(),
                gameSession.getStateVersion(),
                gameSession.getWinnerUserId(),
                playerViews
        );
    }

    public List<AvailableActionVO> buildAvailableActions(Long gameId, Long playerId, Long currentUserId) {
        GameSession latestSession = getExistingGameSession(gameId);
        GamePlayer latestPlayer = gamePlayerMapper.selectById(playerId);
        if (latestPlayer == null || !gameId.equals(latestPlayer.getGameId())) {
            throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED, "invalid action");
        }
        if (pendingGameCheckMapper.countActiveByGameAndPlayer(gameId, playerId) > 0) {
            return List.of();
        }
        return availableActionService.getAvailableActions(latestSession, latestPlayer, currentUserId);
    }

    public void updateSocialPoints(Long playerId, Integer socialPoints) {
        gamePlayerMapper.updateSocialPoints(playerId, socialPoints);
    }

    private boolean hasInteractionTag(MapCell cell, String expectedTag) {
        if (cell == null || cell.getInteractionTags() == null || cell.getInteractionTags().isBlank()) {
            return false;
        }

        String[] tags = cell.getInteractionTags().split(",");
        for (String tag : tags) {
            if (expectedTag.equals(tag.trim())) {
                return true;
            }
        }
        return false;
    }
}
