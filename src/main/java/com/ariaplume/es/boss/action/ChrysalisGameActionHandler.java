package com.ariaplume.es.boss.action;

import com.ariaplume.es.boss.service.ChrysalisService;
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
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ChrysalisGameActionHandler implements GameActionHandler {

    private static final String PAYLOAD_PARTNER_IDS = "partnerIds";
    private static final String PAYLOAD_TARGET_BOSS_PLAYER_PARTNER_ID = "targetBossPlayerPartnerId";
    private static final String PAYLOAD_OFFERED_PLAYER_PARTNER_ID = "offeredPlayerPartnerId";

    private final GameActionSupport gameActionSupport;
    private final ChrysalisService chrysalisService;

    public ChrysalisGameActionHandler(GameActionSupport gameActionSupport,
                                      ChrysalisService chrysalisService) {
        this.gameActionSupport = gameActionSupport;
        this.chrysalisService = chrysalisService;
    }

    @Override
    public Set<String> supportedActionTypes() {
        return Set.of(
                GameConstants.ACTION_TYPE_SET_CHRYSALIS_INFILTRATION,
                GameConstants.ACTION_TYPE_CHRYSALIS_SWAP_ROYAL_PARTNER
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
        if (GameConstants.ACTION_TYPE_SET_CHRYSALIS_INFILTRATION.equals(request.getActionType())) {
            message = chrysalisService.setPartnerInfiltration(
                    gameSession,
                    gamePlayer,
                    resolvePartnerIds(request.getPayload())
            );
            resultType = GameConstants.RESULT_TYPE_SET_CHRYSALIS_INFILTRATION;
        } else {
            message = chrysalisService.swapRoyalPartner(
                    gameSession,
                    gamePlayer,
                    resolveRequiredLong(request.getPayload(), PAYLOAD_TARGET_BOSS_PLAYER_PARTNER_ID),
                    resolveRequiredLong(request.getPayload(), PAYLOAD_OFFERED_PLAYER_PARTNER_ID)
            );
            resultType = GameConstants.RESULT_TYPE_CHRYSALIS_SWAP_ROYAL_PARTNER;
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

    private List<Long> resolvePartnerIds(Map<String, Object> payload) {
        if (payload == null || !payload.containsKey(PAYLOAD_PARTNER_IDS)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "partnerIds is required");
        }
        Object rawPartnerIds = payload.get(PAYLOAD_PARTNER_IDS);
        if (!(rawPartnerIds instanceof List<?> rawList)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "partnerIds must be an array");
        }

        List<Long> partnerIds = new ArrayList<>();
        for (Object rawValue : rawList) {
            if (rawValue instanceof Number number) {
                partnerIds.add(number.longValue());
            } else if (rawValue instanceof String text && !text.isBlank()) {
                try {
                    partnerIds.add(Long.valueOf(text));
                } catch (NumberFormatException e) {
                    throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid partnerId: " + text);
                }
            }
        }
        return partnerIds;
    }

    private Long resolveRequiredLong(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key) || payload.get(key) == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, key + " is required");
        }
        Object rawValue = payload.get(key);
        if (rawValue instanceof Number number) {
            return number.longValue();
        }
        if (rawValue instanceof String text && !text.isBlank()) {
            try {
                return Long.valueOf(text);
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid " + key + ": " + text);
            }
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid " + key);
    }
}
