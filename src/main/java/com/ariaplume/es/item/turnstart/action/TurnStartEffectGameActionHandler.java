package com.ariaplume.es.item.turnstart.action;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.action.execution.GameActionExecutionContext;
import com.ariaplume.es.game.action.execution.GameActionHandler;
import com.ariaplume.es.game.action.execution.GameActionSupport;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import com.ariaplume.es.item.turnstart.TurnStartEffectDecision;
import com.ariaplume.es.item.turnstart.TurnStartEffectResolveResult;
import com.ariaplume.es.item.turnstart.TurnStartEffectService;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class TurnStartEffectGameActionHandler implements GameActionHandler {

    private static final String PAYLOAD_PENDING_EFFECT_ID = "pendingEffectId";
    private static final String PAYLOAD_DECISION = "decision";

    private final GameActionSupport gameActionSupport;
    private final TurnStartEffectService turnStartEffectService;

    public TurnStartEffectGameActionHandler(GameActionSupport gameActionSupport,
                                            TurnStartEffectService turnStartEffectService) {
        this.gameActionSupport = gameActionSupport;
        this.turnStartEffectService = turnStartEffectService;
    }

    @Override
    public Set<String> supportedActionTypes() {
        return Set.of(GameConstants.ACTION_TYPE_RESOLVE_TURN_START_EFFECT);
    }

    @Override
    public GameActionResponse execute(Long gameId, GameActionRequest request, String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        TurnStartEffectDecision decision = resolveDecision(request.getPayload());
        Long pendingEffectId = resolveOptionalLong(request.getPayload(), PAYLOAD_PENDING_EFFECT_ID);
        TurnStartEffectResolveResult result = turnStartEffectService.resolveNextEffect(
                gameSession,
                gamePlayer,
                pendingEffectId,
                decision,
                request.getPayload()
        );

        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_RESOLVE_TURN_START_EFFECT,
                result.getLogs().isEmpty() ? "turn start effect resolved" : result.getLogs().get(0)
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_RESOLVE_TURN_START_EFFECT,
                result.getResultType(),
                result.getMovement(),
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                Collections.emptyList(),
                result.getAnimations(),
                result.getLogs(),
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }

    private TurnStartEffectDecision resolveDecision(Map<String, Object> payload) {
        if (payload == null || !payload.containsKey(PAYLOAD_DECISION)) {
            return TurnStartEffectDecision.EXECUTE;
        }
        Object rawDecision = payload.get(PAYLOAD_DECISION);
        try {
            return TurnStartEffectDecision.from(rawDecision == null ? null : rawDecision.toString());
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "decision must be EXECUTE or SKIP");
        }
    }

    private Long resolveOptionalLong(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            return null;
        }
        Object rawValue = payload.get(key);
        if (rawValue instanceof Number number) {
            return number.longValue();
        }
        if (rawValue instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException exception) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, key + " must be a number");
            }
        }
        return null;
    }
}
