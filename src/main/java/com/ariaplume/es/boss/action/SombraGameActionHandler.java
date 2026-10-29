package com.ariaplume.es.boss.action;

import com.ariaplume.es.boss.service.SombraService;
import com.ariaplume.es.boss.service.StarlightBossService;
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
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;

@Service
public class SombraGameActionHandler implements GameActionHandler {

    private static final String PAYLOAD_TARGET_CELL_ID = "targetCellId";
    private static final String PAYLOAD_TARGET_PLAYER_PARTNER_IDS = "targetPlayerPartnerIds";
    private static final String PAYLOAD_TARGET_PLAYER_PARTNER_ID = "targetPlayerPartnerId";

    private final GameActionSupport gameActionSupport;
    private final SombraService sombraService;
    private final StarlightBossService starlightBossService;

    public SombraGameActionHandler(GameActionSupport gameActionSupport,
                                   SombraService sombraService,
                                   StarlightBossService starlightBossService) {
        this.gameActionSupport = gameActionSupport;
        this.sombraService = sombraService;
        this.starlightBossService = starlightBossService;
    }

    @Override
    public Set<String> supportedActionTypes() {
        return Set.of(
                GameConstants.ACTION_TYPE_USE_BOSS_SKILL,
                GameConstants.ACTION_TYPE_CLAIM_SOMBRA_CRYSTAL_HEART
        );
    }

    @Override
    public GameActionResponse execute(Long gameId, GameActionRequest request, String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(gameId, request, authorizationHeader);
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        String message;
        String resultType;
        if (GameConstants.ACTION_TYPE_USE_BOSS_SKILL.equals(request.getActionType())) {
            if (sombraService.canUseStormBlock(gameSession, gamePlayer)) {
                Long targetCellId = gameActionSupport.resolveRequiredLong(request.getPayload(), PAYLOAD_TARGET_CELL_ID);
                message = sombraService.useStormBlock(gameSession, gamePlayer, targetCellId);
            } else if (starlightBossService.canBorrowDisabledPartnerSkills(gameSession, gamePlayer)) {
                message = starlightBossService.borrowDisabledPartnerSkills(
                        gameSession,
                        gamePlayer,
                        resolveTargetPlayerPartnerIds(request)
                );
            } else {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "boss skill unavailable");
            }
            resultType = GameConstants.RESULT_TYPE_USE_BOSS_SKILL;
        } else {
            message = sombraService.claimCrystalHeart(gameSession, gamePlayer);
            resultType = GameConstants.RESULT_TYPE_CLAIM_SOMBRA_CRYSTAL_HEART;
        }

        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                request.getActionType(),
                message
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                request.getActionType(),
                resultType,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.singletonList(message),
                playerViewState,
                gameActionSupport.buildAvailableActions(gameId, gamePlayer.getId(), context.getCurrentUserId())
        );
    }

    private List<Long> resolveTargetPlayerPartnerIds(GameActionRequest request) {
        Object rawValue = request.getPayload() == null
                ? null
                : request.getPayload().get(PAYLOAD_TARGET_PLAYER_PARTNER_IDS);
        if (rawValue == null && request.getPayload() != null) {
            rawValue = request.getPayload().get(PAYLOAD_TARGET_PLAYER_PARTNER_ID);
        }
        List<Long> ids = new ArrayList<>();
        if (rawValue instanceof Collection<?> values) {
            for (Object value : values) {
                ids.add(resolveLongValue(value));
            }
            return ids;
        }
        ids.add(resolveLongValue(rawValue));
        return ids;
    }

    private Long resolveLongValue(Object rawValue) {
        if (rawValue instanceof Number number) {
            return number.longValue();
        }
        if (rawValue instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "targetPlayerPartnerIds must be numbers");
            }
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "targetPlayerPartnerIds is required");
    }
}
