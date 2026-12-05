package com.ariaplume.es.game.service.impl;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.boss.mapper.GameBossPendingEffectMapper;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.action.AvailableActionService;
import com.ariaplume.es.game.action.execution.GameActionHandlerRegistry;
import com.ariaplume.es.game.connection.GameConnectionTurnService;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GameActionLog;
import com.ariaplume.es.game.entity.GameCheckLog;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.log.GameActionLogLocalizer;
import com.ariaplume.es.game.mapper.GameActionLogMapper;
import com.ariaplume.es.game.mapper.GameCheckLogMapper;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.idempotency.GameRequestIdempotencyService;
import com.ariaplume.es.game.idempotency.entity.GameRequestDedup;
import com.ariaplume.es.game.movement.GameMovementService;
import com.ariaplume.es.game.service.GameService;
import com.ariaplume.es.game.vo.ActionLogVO;
import com.ariaplume.es.game.vo.AvailableActionVO;
import com.ariaplume.es.game.vo.CheckLogDetailVO;
import com.ariaplume.es.game.vo.CheckLogVO;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import com.ariaplume.es.game.view.PlayerViewPlayerAssembler;
import com.ariaplume.es.item.turnstart.TurnStartEffectService;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.map.vo.MapCellVO;
import com.ariaplume.es.partner.service.PlayerPartnerQueryService;
import com.ariaplume.es.partner.vo.PlayerPartnerListResponse;
import com.ariaplume.es.quest.service.PlayerQuestQueryService;
import com.ariaplume.es.quest.service.QuestActionService;
import com.ariaplume.es.quest.service.QuestOfferService;
import com.ariaplume.es.quest.vo.PlayerQuestListResponse;
import com.ariaplume.es.quest.vo.QuestOfferListResponse;
import com.ariaplume.es.shop.service.PlayerInventoryService;
import com.ariaplume.es.shop.service.ShopService;
import com.ariaplume.es.shop.vo.CurrentShopResponse;
import com.ariaplume.es.shop.vo.PlayerInventoryResponse;
import com.ariaplume.es.work.service.WorkActionService;
import com.ariaplume.es.work.vo.CurrentWorkResponse;
import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.quest.event.QuestRewardItemEventService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class GameServiceImpl implements GameService {
    @org.springframework.beans.factory.annotation.Autowired
    private com.ariaplume.es.game.engine.EngineGameFacade engine;
    @org.springframework.beans.factory.annotation.Autowired
    private com.ariaplume.es.game.engine.EngineQueries engineQueries;
    @org.springframework.beans.factory.annotation.Autowired
    private com.ariaplume.es.game.engine.action.EngineMovementActions engineMovement;

    private static final int DEFAULT_LOG_LIMIT = 50;
    private static final int MAX_LOG_LIMIT = 100;
    private static final int QUEST_REFRESH_SOCIAL_COST = 1;
    private final GameSessionMapper gameSessionMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final AvailableActionService availableActionService;
    private final GameActionHandlerRegistry gameActionHandlerRegistry;
    private final GameConnectionTurnService gameConnectionTurnService;
    private final GameMovementService gameMovementService;
    private final CurrentUserProvider currentUserProvider;
    private final MapCellMapper mapCellMapper;
    private final GameActionLogMapper gameActionLogMapper;
    private final GameCheckLogMapper gameCheckLogMapper;
    private final WorkActionService workActionService;
    private final PlayerPartnerQueryService playerPartnerQueryService;
    private final PlayerQuestQueryService playerQuestQueryService;
    private final QuestActionService questActionService;
    private final QuestOfferService questOfferService;
    private final ShopService shopService;
    private final PlayerInventoryService playerInventoryService;
    private final TurnStartEffectService turnStartEffectService;
    private final GameBossPendingEffectMapper gameBossPendingEffectMapper;
    private final GameActionLogLocalizer gameActionLogLocalizer;
    private final PlayerViewPlayerAssembler playerViewPlayerAssembler;
    private final PendingGameCheckMapper pendingGameCheckMapper;
    private final GameRequestIdempotencyService idempotencyService;
    private final QuestRewardItemEventService rewardItemEvents;

    public GameServiceImpl(GameSessionMapper gameSessionMapper,
                           GamePlayerMapper gamePlayerMapper,
                           AvailableActionService availableActionService,
                           GameActionHandlerRegistry gameActionHandlerRegistry,
                           GameConnectionTurnService gameConnectionTurnService,
                           GameMovementService gameMovementService,
                           CurrentUserProvider currentUserProvider,
                           MapCellMapper mapCellMapper,
                           GameActionLogMapper gameActionLogMapper,
                           GameCheckLogMapper gameCheckLogMapper,
                           WorkActionService workActionService,
                           PlayerPartnerQueryService playerPartnerQueryService,
                           PlayerQuestQueryService playerQuestQueryService,
                           QuestActionService questActionService,
                           QuestOfferService questOfferService,
                           ShopService shopService,
                           PlayerInventoryService playerInventoryService,
                           TurnStartEffectService turnStartEffectService,
                           GameBossPendingEffectMapper gameBossPendingEffectMapper,
                           GameActionLogLocalizer gameActionLogLocalizer,
                           PlayerViewPlayerAssembler playerViewPlayerAssembler,
                           PendingGameCheckMapper pendingGameCheckMapper,
                           GameRequestIdempotencyService idempotencyService,
                           QuestRewardItemEventService rewardItemEvents) {
        this.gameSessionMapper = gameSessionMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.availableActionService = availableActionService;
        this.gameActionHandlerRegistry = gameActionHandlerRegistry;
        this.gameConnectionTurnService = gameConnectionTurnService;
        this.gameMovementService = gameMovementService;
        this.currentUserProvider = currentUserProvider;
        this.mapCellMapper = mapCellMapper;
        this.gameActionLogMapper = gameActionLogMapper;
        this.gameCheckLogMapper = gameCheckLogMapper;
        this.workActionService = workActionService;
        this.playerPartnerQueryService = playerPartnerQueryService;
        this.playerQuestQueryService = playerQuestQueryService;
        this.questActionService = questActionService;
        this.questOfferService = questOfferService;
        this.shopService = shopService;
        this.playerInventoryService = playerInventoryService;
        this.turnStartEffectService = turnStartEffectService;
        this.gameBossPendingEffectMapper = gameBossPendingEffectMapper;
        this.gameActionLogLocalizer = gameActionLogLocalizer;
        this.playerViewPlayerAssembler = playerViewPlayerAssembler;
        this.pendingGameCheckMapper = pendingGameCheckMapper;
        this.idempotencyService = idempotencyService;
        this.rewardItemEvents = rewardItemEvents;
    }

    @Override
    public PlayerViewResponse getPlayerView(Long gameId, String authorizationHeader) {
        if(engine!=null)return engineQueries.view(gameId,engineQueries.authorize(gameId,authorizationHeader));

        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);

        GameSession gameSession = gameSessionMapper.selectById(gameId);

        if (gameSession == null) {
            throw new BusinessException(ErrorCode.GAME_NOT_FOUND);
        }

        GamePlayer currentPlayer = gamePlayerMapper.selectByGameIdAndUserId(gameId, currentUserId);

        if (currentPlayer == null) {
            throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED, "invalid action");
        }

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

    @Override
    public List<ActionLogVO> getActionLogs(Long gameId, Integer limit, String authorizationHeader) {
        if(engine!=null)engineQueries.authorize(gameId,authorizationHeader);
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);

        getExistingGameSession(gameId);
        GamePlayer currentPlayer = gamePlayerMapper.selectByGameIdAndUserId(gameId, currentUserId);

        if (currentPlayer == null) {
            throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED, "invalid action");
        }

        List<GameActionLog> actionLogs = gameActionLogMapper.selectRecentByGameId(
                gameId,
                resolveLogLimit(limit)
        );

        return gameActionLogLocalizer.toLocalizedViews(actionLogs);
    }

    @Override
    public List<CheckLogDetailVO> getCheckLogs(Long gameId, Integer limit, String authorizationHeader) {
        if(engine!=null)engineQueries.authorize(gameId,authorizationHeader);
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);

        getExistingGameSession(gameId);
        GamePlayer currentPlayer = gamePlayerMapper.selectByGameIdAndUserId(gameId, currentUserId);

        if (currentPlayer == null) {
            throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED, "invalid action");
        }

        List<GameCheckLog> checkLogs = gameCheckLogMapper.selectRecentByGameId(
                gameId,
                resolveLogLimit(limit)
        );

        List<CheckLogDetailVO> logViews = new ArrayList<>();
        for (GameCheckLog checkLog : checkLogs) {
            logViews.add(new CheckLogDetailVO(
                    checkLog.getId(),
                    checkLog.getGameId(),
                    checkLog.getPlayerId(),
                    checkLog.getStateVersion(),
                    checkLog.getSourceType(),
                    checkLog.getDice(),
                    checkLog.getAttributeType(),
                    checkLog.getAttributeValue(),
                    checkLog.getModifier(),
                    checkLog.getFinalValue(),
                    checkLog.getDifficulty(),
                    checkLog.getResultType(),
                    checkLog.getCreatedAt()
            ));
        }

        return logViews;
    }

    @Override
    public List<AvailableActionVO> getAvailableActions(Long gameId, Long playerId, String authorizationHeader) {
        if(engine!=null){engineQueries.own(gameId,playerId,authorizationHeader);return engineQueries.actions(gameId,playerId);}
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);

        GameSession gameSession = getExistingGameSession(gameId);
        GamePlayer gamePlayer = getAuthorizedGamePlayer(gameId, playerId, currentUserId);

        if (pendingGameCheckMapper.countActiveByGameAndPlayer(gameId, playerId) > 0) {
            return Collections.emptyList();
        }

        return availableActionService.getAvailableActions(gameSession, gamePlayer, currentUserId);
    }

    @Override
    public CurrentWorkResponse getCurrentWork(Long gameId, Long playerId, String authorizationHeader) {
        if(engine!=null){engineQueries.own(gameId,playerId,authorizationHeader);return engineQueries.work(gameId,playerId);}
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);

        getExistingGameSession(gameId);
        GamePlayer gamePlayer = getAuthorizedGamePlayer(gameId, playerId, currentUserId);
        MapCell currentCell = mapCellMapper.selectById(gamePlayer.getCurrentCellId());
        return workActionService.getCurrentWork(currentCell);
    }

    @Override
    public CurrentShopResponse getCurrentShop(Long gameId, Long playerId, String authorizationHeader) {
        if(engine!=null){engineQueries.own(gameId,playerId,authorizationHeader);return engineQueries.shop(gameId,playerId);}
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);

        GameSession gameSession = getExistingGameSession(gameId);
        getAuthorizedGamePlayer(gameId, playerId, currentUserId);

        return shopService.getCurrentShop(gameId, gameSession.getMapConfigId(), playerId);
    }

    @Override
    public PlayerInventoryResponse getPlayerInventory(Long gameId, Long playerId, String authorizationHeader) {
        if(engine!=null){engineQueries.own(gameId,playerId,authorizationHeader);return engineQueries.inventory(gameId,playerId);}
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);

        getExistingGameSession(gameId);
        GamePlayer gamePlayer = getAuthorizedGamePlayer(gameId, playerId, currentUserId);

        return playerInventoryService.getPlayerInventory(gameId, gamePlayer.getId());
    }

    @Override
    public PlayerQuestListResponse getPlayerQuests(Long gameId, Long playerId, String authorizationHeader) {
        if(engine!=null){engineQueries.own(gameId,playerId,authorizationHeader);return engineQueries.playerQuests(gameId,playerId);}
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);

        getExistingGameSession(gameId);
        GamePlayer gamePlayer = getAuthorizedGamePlayer(gameId, playerId, currentUserId);
        return playerQuestQueryService.getAcceptedPlayerQuests(gameId, gamePlayer.getId());
    }

    @Override
    public QuestOfferListResponse getQuestOffers(Long gameId, Long playerId, String authorizationHeader) {
        if(engine!=null){engineQueries.own(gameId,playerId,authorizationHeader);return engineQueries.offers(gameId,playerId);}
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);

        GameSession gameSession = getExistingGameSession(gameId);
        GamePlayer gamePlayer = getAuthorizedGamePlayer(gameId, playerId, currentUserId);
        MapCell currentCell = mapCellMapper.selectById(gamePlayer.getCurrentCellId());
        questActionService.validateQuestBoardCell(currentCell);

        questOfferService.ensureQuestOffers(gameSession.getId());

        return new QuestOfferListResponse(
                gameId,
                gamePlayer.getId(),
                QUEST_REFRESH_SOCIAL_COST,
                questOfferService.getQuestOfferViews(gameId)
        );
    }

    @Override
    public PlayerPartnerListResponse getPlayerPartners(Long gameId, Long playerId, String authorizationHeader) {
        if(engine!=null){engineQueries.own(gameId,playerId,authorizationHeader);return engineQueries.partners(gameId,playerId);}
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);

        getExistingGameSession(gameId);
        GamePlayer gamePlayer = getAuthorizedGamePlayer(gameId, playerId, currentUserId);
        return playerPartnerQueryService.getPlayerPartners(gameId, gamePlayer.getId());
    }

    @Override
    public List<MapCellVO> getMovableCells(Long gameId,Long playerId,String authorizationHeader,String actionType){
        if(engine!=null){engineQueries.own(gameId,playerId,authorizationHeader);return engineQueries.movable(gameId,playerId,actionType);}
        if(!"MOVE_ONE_STEP".equals(actionType))throw new BusinessException(ErrorCode.PARAM_INVALID);
        return getMovableCells(gameId,playerId,authorizationHeader);
    }
    @Override
    public List<MapCellVO> getMovableCells(Long gameId, Long playerId, String authorizationHeader) {
        if(engine!=null){engineQueries.own(gameId,playerId,authorizationHeader);return engineQueries.movable(gameId,playerId);}
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);

        GameSession gameSession = getExistingGameSession(gameId);
        GamePlayer gamePlayer = getAuthorizedGamePlayer(gameId, playerId, currentUserId);

        if (!GameConstants.GAME_STATUS_RUNNING.equals(gameSession.getStatus())) {
            return Collections.emptyList();
        }

        if (!currentUserId.equals(gameSession.getCurrentTurnUserId())) {
            return Collections.emptyList();
        }

        if (gamePlayer.getCurrentSpeedPoints() == null || gamePlayer.getCurrentSpeedPoints() <= 0) {
            return Collections.emptyList();
        }

        return gameMovementService.getMovableCells(gameSession, gamePlayer);
    }

    @Override
    @Transactional
    public PlayerViewResponse updatePlayerConnection(Long gameId,
                                                     Long playerId,
                                                     Boolean connected,
                                                     String authorizationHeader) {
        if(engine!=null)return engine.connection(gameId,playerId,Boolean.TRUE.equals(connected),null,authorizationHeader);
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);
        GameSession gameSession = getExistingGameSession(gameId);
        GamePlayer gamePlayer = getAuthorizedGamePlayer(gameId, playerId, currentUserId);

        gameConnectionTurnService.updatePlayerConnection(gameSession, gamePlayer, connected);

        return getPlayerView(gameId, authorizationHeader);
    }

    @Override
    @Transactional
    public PlayerViewResponse updatePlayerConnection(Long gameId,Long playerId,Boolean connected,com.ariaplume.es.game.dto.PlayerConnectionRequest request,String authorizationHeader) {
        return engine.connection(gameId,playerId,Boolean.TRUE.equals(connected),request,authorizationHeader);
    }

    @Override
    @Transactional
    public GameActionResponse submitAction(Long gameId,
                                           GameActionRequest request,
                                           String authorizationHeader) {
        if(engine!=null)return engine.submit(gameId,request,authorizationHeader);
        Long currentUserId = currentUserProvider.getCurrentUserId(authorizationHeader);
        GameSession gameSession = gameSessionMapper.selectByIdForUpdate(gameId);
        if (gameSession == null) {
            throw new BusinessException(ErrorCode.GAME_NOT_FOUND);
        }
        GamePlayer gamePlayer = getAuthorizedGamePlayer(gameId, request.getPlayerId(), currentUserId);
        String requestId = idempotencyService.normalizeRequestId(request.getRequestId());
        request.setRequestId(requestId);
        String requestHash = idempotencyService.hash(request);
        GameRequestDedup requestRecord = idempotencyService.begin(
                gameId, gamePlayer.getId(), requestId, "ACTION", requestHash
        );
        if ("COMPLETED".equals(requestRecord.getStatus())) {
            return idempotencyService.replay(requestRecord, GameActionResponse.class);
        }
        if (pendingGameCheckMapper.countActiveByGameAndPlayer(gameId, gamePlayer.getId()) > 0) {
            throw new BusinessException(ErrorCode.CHECK_ROLL_PENDING);
        }
        if (!GameConstants.ACTION_TYPE_RESOLVE_BOSS_PENDING_EFFECT.equals(request.getActionType())
                && currentUserId.equals(gameSession.getCurrentTurnUserId())
                && hasPendingBossEffect(gameSession, gamePlayer)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "pending boss effect");
        }
        if (!GameConstants.ACTION_TYPE_RESOLVE_TURN_START_EFFECT.equals(request.getActionType())
                && currentUserId.equals(gameSession.getCurrentTurnUserId())
                && turnStartEffectService.hasPendingEffects(gameSession, gamePlayer)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "pending turn start effect");
        }

        try (var eventScope = GameOperationEventScope.open(gameId, requestId, request.getActionType(), "PLAYER", currentUserId)) {
            var beforeQuests = playerQuestQueryService.captureQuestStates(gameId, gamePlayer.getId());
            GameActionResponse response = gameActionHandlerRegistry
                    .requireHandler(request.getActionType())
                    .execute(gameId, request, authorizationHeader);
            boolean hasRewardEvents = eventScope.hasDeferredEvents();
            if (hasRewardEvents) rewardItemEvents.flush(eventScope);
            var updates = new ArrayList<>(response.getQuestUpdates() == null
                    ? List.<com.ariaplume.es.quest.vo.QuestUpdateVO>of() : response.getQuestUpdates());
            for (var update : eventScope.questUpdates()) {
                updates.removeIf(existing -> java.util.Objects.equals(existing.getPlayerQuestId(), update.getPlayerQuestId()));
                updates.add(update);
            }
            if (hasRewardEvents || !eventScope.questUpdates().isEmpty() || !eventScope.logs().isEmpty()) {
                var logs = new ArrayList<>(response.getLogs());
                for (String log : eventScope.logs()) if (!logs.contains(log)) logs.add(log);
                response.refreshAfterEvents(logs, getPlayerView(gameId, authorizationHeader),
                        getAvailableActions(gameId, gamePlayer.getId(), authorizationHeader));
                var latest = gamePlayerMapper.selectById(gamePlayer.getId());
                if (response.getPartnerRecruit() != null) {
                    response.getPartnerRecruit().refreshResources(latest.getCoins(), latest.getPrestige(), latest.getCurrentSocialPoints());
                }
                if (response.getPartnerOffer() != null) response.getPartnerOffer().refreshSocial(latest.getCurrentSocialPoints());
                if (response.getInvestigation() != null) response.getInvestigation().refreshSocial(latest.getCurrentSocialPoints());
            }
            playerQuestQueryService.appendChangedQuestSnapshots(gameId, gamePlayer.getId(), beforeQuests, updates);
            response.replaceQuestUpdates(updates);
            playerQuestQueryService.populateQuestUpdates(gameId, gamePlayer.getId(), response.getQuestUpdates());
            idempotencyService.complete(requestRecord, response);
            return response;
        }
    }

    private GameSession getExistingGameSession(Long gameId) {
        GameSession gameSession = gameSessionMapper.selectById(gameId);

        if (gameSession == null) {
            throw new BusinessException(ErrorCode.GAME_NOT_FOUND);
        }

        return gameSession;
    }

    private GamePlayer getAuthorizedGamePlayer(Long gameId, Long playerId, Long currentUserId) {
        GamePlayer gamePlayer = gamePlayerMapper.selectById(playerId);

        if (gamePlayer == null || !gameId.equals(gamePlayer.getGameId())) {
            throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED, "invalid action");
        }

        if (!currentUserId.equals(gamePlayer.getUserId())) {
            throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED, "invalid action");
        }

        return gamePlayer;
    }

    private Integer resolveLogLimit(Integer limit) {
        if (limit == null || limit < 1) {
            return DEFAULT_LOG_LIMIT;
        }

        if (limit > MAX_LOG_LIMIT) {
            return MAX_LOG_LIMIT;
        }

        return limit;
    }

    private boolean hasPendingBossEffect(GameSession gameSession, GamePlayer gamePlayer) {
        return gameBossPendingEffectMapper.countActiveByGamePlayer(gameSession.getId(), gamePlayer.getId()) > 0;
    }

}
