package com.ariaplume.es.boss.action;

import com.ariaplume.es.boss.constant.NightmareMoonEffectIds;
import com.ariaplume.es.boss.constant.BossRewardEffectIds;
import com.ariaplume.es.boss.entity.GameBossPendingEffect;
import com.ariaplume.es.boss.mapper.GameBossPendingEffectMapper;
import com.ariaplume.es.boss.service.BossRewardChoiceService;
import com.ariaplume.es.boss.service.ChrysalisService;
import com.ariaplume.es.boss.service.DiscordHarmonySourceService;
import com.ariaplume.es.boss.service.NightmareMoonService;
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

import java.util.Collections;
import java.util.Set;

@Service
public class BossPendingEffectGameActionHandler implements GameActionHandler {

    private static final String PAYLOAD_PENDING_EFFECT_ID = "pendingEffectId";
    private static final String PAYLOAD_TARGET_CELL_ID = "targetCellId";
    private static final String PAYLOAD_DECISION = "decision";
    private static final String DECISION_SKIP = "SKIP";
    private static final String EFFECT_ID_DISCORD_HIDE_HARMONY_SOURCE = "DISCORD_HIDE_HARMONY_SOURCE";

    private final GameActionSupport gameActionSupport;
    private final GameBossPendingEffectMapper gameBossPendingEffectMapper;
    private final DiscordHarmonySourceService discordHarmonySourceService;
    private final NightmareMoonService nightmareMoonService;
    private final BossRewardChoiceService bossRewardChoiceService;
    private final ChrysalisService chrysalisService;

    public BossPendingEffectGameActionHandler(GameActionSupport gameActionSupport,
                                              GameBossPendingEffectMapper gameBossPendingEffectMapper,
                                              DiscordHarmonySourceService discordHarmonySourceService,
                                              NightmareMoonService nightmareMoonService,
                                              BossRewardChoiceService bossRewardChoiceService,
                                              ChrysalisService chrysalisService) {
        this.gameActionSupport = gameActionSupport;
        this.gameBossPendingEffectMapper = gameBossPendingEffectMapper;
        this.discordHarmonySourceService = discordHarmonySourceService;
        this.nightmareMoonService = nightmareMoonService;
        this.bossRewardChoiceService = bossRewardChoiceService;
        this.chrysalisService = chrysalisService;
    }

    @Override
    public Set<String> supportedActionTypes() {
        return Set.of(GameConstants.ACTION_TYPE_RESOLVE_BOSS_PENDING_EFFECT);
    }

    @Override
    public GameActionResponse execute(Long gameId, GameActionRequest request, String authorizationHeader) {
        GameActionExecutionContext context = gameActionSupport.loadCurrentTurnContext(
                gameId,
                request,
                authorizationHeader
        );
        GameSession gameSession = context.getGameSession();
        GamePlayer gamePlayer = context.getGamePlayer();
        Long newStateVersion = gameActionSupport.incrementStateVersion(gameId, request.getStateVersion());

        Long pendingEffectId = resolveOptionalLong(request);
        GameBossPendingEffect pendingEffect = pendingEffectId == null
                ? gameBossPendingEffectMapper.selectFirstActiveByGamePlayer(gameSession.getId(), gamePlayer.getId())
                : gameBossPendingEffectMapper.selectActiveById(pendingEffectId, gameSession.getId(), gamePlayer.getId());
        if (pendingEffect == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "没有待处理的Boss效果");
        }

        String message;
        if (EFFECT_ID_DISCORD_HIDE_HARMONY_SOURCE.equals(pendingEffect.getEffectId())) {
            Long targetCellId = gameActionSupport.resolveRequiredLong(request.getPayload(), PAYLOAD_TARGET_CELL_ID);
            message = discordHarmonySourceService.resolveHideHarmonySource(
                    gameSession,
                    gamePlayer,
                    pendingEffect.getId(),
                    targetCellId
            );
        } else if (NightmareMoonEffectIds.ETERNAL_NIGHT_EXTRA_TURN.equals(pendingEffect.getEffectId())) {
            message = nightmareMoonService.resolveEternalNight(
                    gameSession,
                    gamePlayer,
                    pendingEffect.getId(),
                    !DECISION_SKIP.equalsIgnoreCase(resolveOptionalText(request, PAYLOAD_DECISION))
            );
        } else if (BossRewardEffectIds.RANDOM_PARTNER_OR_PRESTIGE.equals(pendingEffect.getEffectId())) {
            message = bossRewardChoiceService.resolveRandomPartnerOrPrestigeChoice(
                    gameSession,
                    gamePlayer,
                    pendingEffect,
                    resolveOptionalText(request, PAYLOAD_DECISION)
            );
        } else if (BossRewardEffectIds.CHRYSALIS_INTERCEPTION_CHOICE.equals(pendingEffect.getEffectId())) {
            message = chrysalisService.resolveInterceptionChoice(
                    gameSession,
                    gamePlayer,
                    pendingEffect,
                    resolveOptionalText(request, PAYLOAD_DECISION)
            );
        } else {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "未知的Boss待处理效果");
        }

        gameActionSupport.insertActionLog(
                gameId,
                newStateVersion,
                gamePlayer.getId(),
                GameConstants.ACTION_TYPE_RESOLVE_BOSS_PENDING_EFFECT,
                message
        );

        PlayerViewResponse playerViewState = gameActionSupport.buildPlayerView(gameId);
        return new GameActionResponse(
                gameId,
                request.getStateVersion(),
                newStateVersion,
                GameConstants.ACTION_TYPE_RESOLVE_BOSS_PENDING_EFFECT,
                GameConstants.RESULT_TYPE_BOSS_PENDING_EFFECT_RESOLVED,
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

    private Long resolveOptionalLong(GameActionRequest request) {
        if (request.getPayload() == null || !request.getPayload().containsKey(PAYLOAD_PENDING_EFFECT_ID)) {
            return null;
        }
        return gameActionSupport.resolveRequiredLong(request.getPayload(), PAYLOAD_PENDING_EFFECT_ID);
    }

    private String resolveOptionalText(GameActionRequest request, String key) {
        if (request.getPayload() == null || !request.getPayload().containsKey(key)) {
            return "";
        }
        Object rawValue = request.getPayload().get(key);
        return rawValue == null ? "" : String.valueOf(rawValue).trim();
    }
}
