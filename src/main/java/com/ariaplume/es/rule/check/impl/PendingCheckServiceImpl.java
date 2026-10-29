package com.ariaplume.es.rule.check.impl;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.action.execution.GameActionSupport;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.idempotency.GameRequestIdempotencyService;
import com.ariaplume.es.game.idempotency.entity.GameRequestDedup;
import com.ariaplume.es.history.constant.GameEventTypes;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.quest.event.QuestRewardItemEventService;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.game.vo.CheckLogVO;
import com.ariaplume.es.quest.service.QuestCheckActionService;
import com.ariaplume.es.quest.service.PlayerQuestQueryService;
import com.ariaplume.es.quest.service.ContinuousQuestSettlementService;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.service.result.QuestCheckActionResult;
import com.ariaplume.es.quest.service.result.QuestRewardContext;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.quest.vo.QuestUpdateVO;
import com.ariaplume.es.rule.check.GameCheckService;
import com.ariaplume.es.rule.check.PendingCheckService;
import com.ariaplume.es.rule.check.constant.CheckConstants;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import com.ariaplume.es.rule.check.dto.SubmitCheckRollRequest;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import com.ariaplume.es.rule.check.vo.CheckRollResponse;
import com.ariaplume.es.rule.check.vo.GameCheckAttemptResult;
import com.ariaplume.es.rule.check.vo.GameCheckPreparation;
import com.ariaplume.es.rule.check.vo.GameCheckResult;
import com.ariaplume.es.rule.check.vo.PendingCheckVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

@Service
public class PendingCheckServiceImpl implements PendingCheckService {
    @org.springframework.beans.factory.annotation.Autowired
    private com.ariaplume.es.game.engine.check.EngineCheckFacade engine;

    private static final int REROLL_TIMEOUT_SECONDS = 120;

    private final SecureRandom secureRandom = new SecureRandom();
    private final CurrentUserProvider currentUserProvider;
    private final PendingGameCheckMapper pendingGameCheckMapper;
    private final GameSessionMapper gameSessionMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final GameCheckService gameCheckService;
    private final QuestCheckActionService questCheckActionService;
    private final QuestTriggerService questTriggerService;
    private final GameSettlementService gameSettlementService;
    private final GameActionSupport gameActionSupport;
    private final GameRequestIdempotencyService idempotencyService;
    private final StructuredGameEventService structuredEventService;
    private final PlayerQuestQueryService playerQuestQueryService;
    private final ContinuousQuestSettlementService continuousQuestService;
    private final QuestRewardItemEventService rewardItemEvents;

    public PendingCheckServiceImpl(CurrentUserProvider currentUserProvider,
                                   PendingGameCheckMapper pendingGameCheckMapper,
                                   GameSessionMapper gameSessionMapper,
                                   GamePlayerMapper gamePlayerMapper,
                                   GameCheckService gameCheckService,
                                   QuestCheckActionService questCheckActionService,
                                   QuestTriggerService questTriggerService,
                                   GameSettlementService gameSettlementService,
                                   GameActionSupport gameActionSupport,
                                   GameRequestIdempotencyService idempotencyService,
                                   StructuredGameEventService structuredEventService,
                                   PlayerQuestQueryService playerQuestQueryService,
                                   ContinuousQuestSettlementService continuousQuestService,
                                   QuestRewardItemEventService rewardItemEvents) {
        this.currentUserProvider = currentUserProvider;
        this.pendingGameCheckMapper = pendingGameCheckMapper;
        this.gameSessionMapper = gameSessionMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.gameCheckService = gameCheckService;
        this.questCheckActionService = questCheckActionService;
        this.questTriggerService = questTriggerService;
        this.gameSettlementService = gameSettlementService;
        this.gameActionSupport = gameActionSupport;
        this.idempotencyService = idempotencyService;
        this.structuredEventService = structuredEventService;
        this.playerQuestQueryService = playerQuestQueryService;
        this.continuousQuestService = continuousQuestService;
        this.rewardItemEvents = rewardItemEvents;
    }

    @Override
    public PendingCheckVO getPendingCheck(Long gameId, String authorizationHeader) {
        if(engine!=null)return engine.get(gameId,authorizationHeader);
        Long userId = currentUserProvider.getCurrentUserId(authorizationHeader);
        PendingGameCheck pendingCheck = pendingGameCheckMapper.selectActiveByGameAndUser(gameId, userId);
        if (pendingCheck != null) validatePreparationSnapshot(pendingCheck);
        return pendingCheck == null ? null : new PendingCheckVO(pendingCheck);
    }

    @Override
    @Transactional
    public CheckRollResponse submitRoll(Long gameId,
                                        Long checkId,
                                        SubmitCheckRollRequest request,
                                        String authorizationHeader) {
        if(engine!=null)return engine.roll(gameId,checkId,request,authorizationHeader);
        Long userId = currentUserProvider.getCurrentUserId(authorizationHeader);
        GameSession session = gameSessionMapper.selectByIdForUpdate(gameId);
        PendingGameCheck snapshot = pendingGameCheckMapper.selectByIdForUpdate(checkId);
        if (snapshot == null || !gameId.equals(snapshot.getGameId())) {
            throw new BusinessException(ErrorCode.CHECK_NOT_FOUND);
        }
        if (!userId.equals(snapshot.getUserId())) {
            throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED);
        }
        String requestId = idempotencyService.normalizeRequestId(request.getRequestId());
        request.setRequestId(requestId);
        GameRequestDedup requestRecord = idempotencyService.begin(
                gameId, snapshot.getPlayerId(), requestId, "CHECK_ROLL",
                idempotencyService.hash(new CheckRollFingerprint(checkId, request))
        );
        if ("COMPLETED".equals(requestRecord.getStatus())) {
            return idempotencyService.replay(requestRecord, CheckRollResponse.class);
        }
        CheckRollResponse response = submitRollInternal(
                session, snapshot, request.getDice(), request.getStateVersion(), userId, false, requestId
        );
        idempotencyService.complete(requestRecord, response);
        return response;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void processExpiredCheck(Long checkId) {
        if(engine!=null){engine.maintain(checkId,false);return;}
        LockedCheck locked = lockForMaintenance(checkId);
        if (locked == null || !"WAITING_ROLL".equals(locked.check().getStatus())) return;
        PendingGameCheck check = locked.check();
        String damage = damageReason(check);
        if (damage != null) {
            cancelLocked(locked, damage);
            return;
        }
        // 等待锁期间可能已经重掷并延长截止时间，只能使用加锁后的最新记录。
        if (check.getExpiresAt().isAfter(LocalDateTime.now())) {
            return;
        }
        GamePlayer player = gamePlayerMapper.selectById(check.getPlayerId());
        if (isNoLongerRecoverable(check, locked.session(), player)) {
            cancelLocked(locked, "CONTEXT_INVALIDATED");
            return;
        }
        submitRollInternal(
                locked.session(), check,
                secureRandom.nextInt(6) + 1,
                check.getStateVersion(),
                check.getUserId(),
                true,
                "fallback-check-" + check.getId() + "-" + check.getAttemptNo()
        );
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancelDamagedCheck(Long checkId) {
        if(engine!=null){engine.maintain(checkId,true);return;}
        LockedCheck locked = lockForMaintenance(checkId);
        if (locked == null || !"WAITING_ROLL".equals(locked.check().getStatus())) return;
        String reason = damageReason(locked.check());
        if (reason != null) cancelLocked(locked, reason);
    }

    private LockedCheck lockForMaintenance(Long checkId) {
        // 普通查询仅定位对局，不参与结算；所有写路径统一先锁对局，再锁判定。
        PendingGameCheck locator = pendingGameCheckMapper.selectById(checkId);
        if (locator == null) return null;
        GameSession session = gameSessionMapper.selectByIdForUpdate(locator.getGameId());
        PendingGameCheck check = pendingGameCheckMapper.selectByIdForUpdate(checkId);
        if (check == null) return null;
        if (session == null || !Objects.equals(session.getId(), check.getGameId())) {
            throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT, "待判定无法定位有效对局，需人工核定：" + checkId);
        }
        return new LockedCheck(session, check);
    }

    private void cancelLocked(LockedCheck locked, String reason) {
        GameSession session = locked.session();
        PendingGameCheck check = locked.check();
        Long version = session.getStateVersion();
        List<PendingGameCheck> validWaiting = Collections.emptyList();
        if (GameConstants.GAME_STATUS_RUNNING.equals(session.getStatus())) {
            if (version == null) throw new BusinessException(ErrorCode.GAME_STATE_VERSION_EXPIRED);
            // 在版本递增前核验，不能用新版本救活已经过期的上下文。
            validWaiting = findValidWaitingForVersionSync(session, check.getId());
            if (gameSessionMapper.incrementStateVersion(session.getId(), version) != 1) {
                throw new BusinessException(ErrorCode.GAME_STATE_VERSION_EXPIRED);
            }
            version++;
        }
        String operationId = "system-cancel-check-" + check.getId();
        if (pendingGameCheckMapper.cancelWithReason(check.getId(), version, operationId, reason) != 1) {
            throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
        }
        for (PendingGameCheck other : validWaiting) {
            if (pendingGameCheckMapper.synchronizeWaitingVersion(
                    other.getId(), session.getId(), session.getStateVersion(), version) != 1) {
                throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT,
                        "取消维护时同步有效判定版本失败，checkId=" + other.getId());
            }
        }
        GamePlayer player = gamePlayerMapper.selectById(check.getPlayerId());
        if (player != null && !Objects.equals(session.getId(), player.getGameId())) player = null;
        structuredEventService.publish(session, player, new StructuredGameEventService.EventDraft(
                operationId, check.getActionType(), GameEventTypes.CHECK_CANCELLED, "SYSTEM", 1,
                "CHECK", check.getId(), null, null, "PLAYER_QUEST", check.getPlayerQuestId(), null,
                "CANCELLED", "CHECK_STATUS", null, "reason=" + reason, version));
        // 正常返回才能提交取消；不补造判定结果、不退款、不调用任务结算或终止服务。
    }

    private List<PendingGameCheck> findValidWaitingForVersionSync(GameSession session, Long excludedId) {
        List<PendingGameCheck> valid = new java.util.ArrayList<>();
        for (PendingGameCheck candidate : pendingGameCheckMapper.selectOtherWaitingByGameForUpdate(session.getId(), excludedId)) {
            if (damageReason(candidate) != null || candidate.getUserId() == null || candidate.getTurnSeq() == null
                    || candidate.getQuestPointCellId() == null || candidate.getAttributeType() == null
                    || candidate.getAttributeType().isBlank()) continue;
            GamePlayer player = gamePlayerMapper.selectById(candidate.getPlayerId());
            if (isNoLongerRecoverable(candidate, session, player)
                    || !Objects.equals(candidate.getUserId(), player.getUserId())) continue;
            // 到期只决定何时兜底；完整且上下文有效的到期判定也必须同步。
            valid.add(candidate);
        }
        return valid;
    }

    private String damageReason(PendingGameCheck check) {
        if (check.getAttributeValue() == null || check.getModifier() == null || check.getDifficulty() == null) {
            return "MISSING_PREPARATION_SNAPSHOT";
        }
        return check.getExpiresAt() == null ? "MISSING_EXPIRY" : null;
    }

    private record LockedCheck(GameSession session, PendingGameCheck check) { }

    private CheckRollResponse submitRollInternal(GameSession gameSession,
                                                 PendingGameCheck pendingCheck,
                                                 int submittedDice,
                                                  Long requestedStateVersion,
                                                  Long userId,
                                                  boolean fallback,
                                                  String operationId) {
        try (var eventScope = GameOperationEventScope.open(pendingCheck.getGameId(), operationId,
                pendingCheck.getActionType(), fallback ? "SYSTEM" : "PLAYER", fallback ? null : userId)) {
            return submitRollScoped(gameSession, pendingCheck, submittedDice, requestedStateVersion, userId, fallback, operationId, eventScope);
        }
    }

    private CheckRollResponse submitRollScoped(GameSession gameSession, PendingGameCheck pendingCheck,
                                                Integer submittedDice, Long requestedStateVersion, Long userId,
                                                boolean fallback, String operationId, GameOperationEventScope eventScope) {
        if (submittedDice < 1 || submittedDice > 6) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "dice must be between 1 and 6");
        }
        Long gameId = pendingCheck.getGameId();
        if (!userId.equals(pendingCheck.getUserId())) {
            throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED);
        }
        if ("COMPLETED".equals(pendingCheck.getStatus())) {
            return completedReplay(pendingCheck);
        }
        if ("CANCELLED".equals(pendingCheck.getStatus())) {
            throw new BusinessException(ErrorCode.CHECK_CANCELLED,
                    "本次判定已取消（" + pendingCheck.getCancellationReason() + "），请刷新对局；任务未因此放弃，已消耗资源不自动退还");
        }
        if (!"WAITING_ROLL".equals(pendingCheck.getStatus())) {
            throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
        }
        if (!pendingCheck.getStateVersion().equals(requestedStateVersion)) {
            throw new BusinessException(ErrorCode.GAME_STATE_VERSION_EXPIRED);
        }

        GamePlayer gamePlayer = gamePlayerMapper.selectById(pendingCheck.getPlayerId());
        validateStillRollable(pendingCheck, gameSession, gamePlayer);

        int updated = gameSessionMapper.incrementStateVersion(gameId, requestedStateVersion);
        if (updated != 1) {
            throw new BusinessException(ErrorCode.GAME_STATE_VERSION_EXPIRED);
        }
        long newStateVersion = requestedStateVersion + 1;
        GameCheckCommand command = new GameCheckCommand(
                gameId,
                gamePlayer.getId(),
                gamePlayer.getInitialCharacterId(),
                gamePlayer.getCurrentCellId(),
                newStateVersion,
                pendingCheck.getSourceType(),
                pendingCheck.getAttributeType(),
                pendingCheck.getDifficulty(),
                0
        ).withSweetiePaidRerollIfNeeded(pendingCheck.getPaidRerollRequested());
        GameCheckPreparation preparation = new GameCheckPreparation(
                pendingCheck.getAttributeType(),
                pendingCheck.getAttributeValue(),
                pendingCheck.getModifier(),
                pendingCheck.getDifficulty(),
                pendingCheck.getDiceOverride()
        );
        var beforeQuests = playerQuestQueryService.captureQuestStates(gameId, gamePlayer.getId());
        GameCheckAttemptResult attempt = gameCheckService.submitPreparedRoll(command, preparation, submittedDice);
        CheckLogVO checkLog = attempt.checkLog();
        structuredEventService.publish(gameSession, gamePlayer,
                new StructuredGameEventService.EventDraft(
                        operationId, pendingCheck.getActionType(), GameEventTypes.CHECK_ROLLED,
                        fallback ? "SYSTEM" : "PLAYER", 1, "QUEST", pendingCheck.getQuestId(),
                        null, null, "CHECK", pendingCheck.getId(), pendingCheck.getRollType(),
                        Boolean.TRUE.equals(checkLog.getSuccess()) ? "SUCCESS" : "FAILURE",
                        "DICE", checkLog.getDice(), "attempt=" + pendingCheck.getAttemptNo(), newStateVersion
                ));
        pendingCheck.setStateVersion(newStateVersion);
        pendingCheck.setFallbackUsed(Boolean.TRUE.equals(pendingCheck.getFallbackUsed()) || fallback);
        pendingCheck.setAttemptHistory(appendAttemptHistory(pendingCheck, submittedDice, checkLog.getDice(), fallback));
        pendingCheck.setRemainingSocial(currentSocial(gamePlayer.getId(), pendingCheck.getRemainingSocial()));

        if (!attempt.finalResult()) {
            pendingCheck.setAttemptNo(pendingCheck.getAttemptNo() + 1);
            pendingCheck.setRollType(attempt.nextRollType());
            pendingCheck.setExpiresAt(LocalDateTime.now().plusSeconds(REROLL_TIMEOUT_SECONDS));
            if (pendingGameCheckMapper.updateWaitingReroll(pendingCheck) != 1) {
                throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
            }
            return new CheckRollResponse(
                    new PendingCheckVO(pendingCheck), submittedDice, checkLog.getDice(), checkLog,
                    pendingQuestUpdates(pendingCheck), gameActionSupport.buildPlayerView(gameId),
                    "本次判定失败，请进行" + rollTypeText(attempt.nextRollType()) + "。", false
            );
        }

        QuestCheckActionResult questResult = questCheckActionService.settlePendingCheck(
                pendingCheck,
                gamePlayer,
                new GameCheckResult(checkLog, attempt.resultType())
        );
        structuredEventService.publish(gameSession, gamePlayer,
                new StructuredGameEventService.EventDraft(
                        operationId, pendingCheck.getActionType(), GameEventTypes.CHECK_RESOLVED,
                        fallback ? "SYSTEM" : "PLAYER", 2, "QUEST", pendingCheck.getQuestId(),
                        null, null, "CHECK", pendingCheck.getId(), pendingCheck.getRollType(),
                        Boolean.TRUE.equals(checkLog.getSuccess()) ? "SUCCESS" : "FAILURE",
                        "FINAL_VALUE", checkLog.getFinalValue(), null, newStateVersion
                ));
        boolean continuous = continuousQuestService.supports(pendingCheck.getQuestId());
        QuestTriggerResult triggerResult = continuous
                ? continuousQuestService.settle(gameSession, pendingCheck, checkLog, operationId, fallback ? "SYSTEM" : "PLAYER")
                : settleQuestProgress(pendingCheck, gamePlayer, questResult, checkLog, newStateVersion);
        if (eventScope.hasDeferredEvents()) {
            rewardItemEvents.flush(eventScope);
        }
        var mergedUpdates = new java.util.ArrayList<>(triggerResult.getQuestUpdates());
        for (var update : eventScope.questUpdates()) {
            mergedUpdates.removeIf(existing -> java.util.Objects.equals(existing.getPlayerQuestId(), update.getPlayerQuestId()));
            mergedUpdates.add(update);
        }
        var mergedLogs = new java.util.ArrayList<>(triggerResult.getLogs());
        for (String log : eventScope.logs()) if (!mergedLogs.contains(log)) mergedLogs.add(log);
        GamePlayer finalPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        triggerResult = new QuestTriggerResult(finalPlayer.getCoins(), finalPlayer.getPrestige(), mergedUpdates, mergedLogs);
        String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                gameId, gamePlayer, triggerResult.getPrestigeAfter(), newStateVersion
        );
        // 最终结果与持续任务结果先持久化，后续只读展示才能看到本次次数；仍在同一事务内。
        pendingCheck.setStatus("COMPLETED");
        pendingCheck.setSubmittedDice(submittedDice);
        pendingCheck.setEffectiveDice(checkLog.getDice());
        pendingCheck.setFinalValue(checkLog.getFinalValue());
        pendingCheck.setSuccess(checkLog.getSuccess());
        pendingCheck.setCompletedAt(LocalDateTime.now());
        if (pendingGameCheckMapper.complete(pendingCheck) != 1) {
            throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
        }
        List<QuestUpdateVO> finalUpdates = new java.util.ArrayList<>(triggerResult.getQuestUpdates());
        playerQuestQueryService.appendChangedQuestSnapshots(gameId, gamePlayer.getId(), beforeQuests, finalUpdates);
        if (finalUpdates.stream().noneMatch(update -> pendingCheck.getPlayerQuestId().equals(update.getPlayerQuestId()))) {
            // 失败或系统终止也返回目标快照，不重复调用旧任务结算。
            QuestUpdateVO snapshot = playerQuestQueryService.getQuestUpdateSnapshot(
                    gameId, gamePlayer.getId(), pendingCheck.getPlayerQuestId());
            finalUpdates.add(snapshot);
        }
        playerQuestQueryService.populateQuestUpdates(gameId, gamePlayer.getId(), finalUpdates);
        String message = continuous ? String.join("", triggerResult.getLogs()) : questResult.getMessage();
        gameActionSupport.insertActionLog(
                gameId, newStateVersion, gamePlayer.getId(), pendingCheck.getActionType(), message
        );

        String playerMessage = continuous ? message : Boolean.TRUE.equals(checkLog.getSuccess())
                ? "任务判定成功。"
                : "任务判定失败。";
        if (finishMessage != null) {
            playerMessage += finishMessage;
        }
        if (!eventScope.logs().isEmpty()) playerMessage += eventScope.logs().stream()
                .map(com.ariaplume.es.common.localization.ChineseTextMapper::rawMessageText)
                .collect(java.util.stream.Collectors.joining(""));
        return new CheckRollResponse(
                new PendingCheckVO(pendingCheck), submittedDice, checkLog.getDice(), checkLog,
                finalUpdates, gameActionSupport.buildPlayerView(gameId),
                playerMessage, false
        );
    }

    private QuestTriggerResult settleQuestProgress(PendingGameCheck pendingCheck,
                                                   GamePlayer gamePlayer,
                                                   QuestCheckActionResult questResult,
                                                   CheckLogVO checkLog,
                                                   Long stateVersion) {
        GamePlayer latestPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        GamePlayer rewardBasePlayer = latestPlayer == null ? gamePlayer : latestPlayer;
        int coinsBefore = rewardBasePlayer.getCoins() == null ? 0 : rewardBasePlayer.getCoins();
        int prestigeBefore = rewardBasePlayer.getPrestige() == null ? 0 : rewardBasePlayer.getPrestige();
        QuestTriggerResult result = new QuestTriggerResult(
                coinsBefore, prestigeBefore, Collections.emptyList(), Collections.emptyList()
        );
        if (questResult.isProgressEligible()) {
            result = questTriggerService.triggerQuest(
                    pendingCheck.getGameId(), rewardBasePlayer, questResult.getQuestId(),
                    pendingCheck.getTriggerType(), coinsBefore, prestigeBefore,
                    questResult.getRemainingSocial(), stateVersion,
                    QuestRewardContext.fromCheckLog(checkLog, pendingCheck.getRewardChoice())
            );
        }
        if (result.getQuestUpdates().isEmpty()) {
            gameActionSupport.updateSocialPoints(gamePlayer.getId(), questResult.getRemainingSocial());
        }
        return result;
    }

    private void validateStillRollable(PendingGameCheck pendingCheck,
                                       GameSession gameSession,
                                       GamePlayer gamePlayer) {
        validatePreparationSnapshot(pendingCheck);
        if (gameSession == null || gamePlayer == null || !pendingCheck.getGameId().equals(gamePlayer.getGameId())) {
            throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
        }
        if (!GameConstants.GAME_STATUS_RUNNING.equals(gameSession.getStatus())
                || !Objects.equals(pendingCheck.getUserId(), gameSession.getCurrentTurnUserId())
                || !Objects.equals(pendingCheck.getTurnSeq(), gameSession.getCurrentTurnSeq())
                || !Objects.equals(pendingCheck.getStateVersion(), gameSession.getStateVersion())
                || !Objects.equals(pendingCheck.getQuestPointCellId(), gamePlayer.getCurrentCellId())) {
            throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
        }
    }

    private boolean isNoLongerRecoverable(PendingGameCheck pendingCheck,
                                           GameSession gameSession,
                                           GamePlayer gamePlayer) {
        return gameSession == null
                || gamePlayer == null
                || !GameConstants.GAME_STATUS_RUNNING.equals(gameSession.getStatus())
                || !pendingCheck.getGameId().equals(gamePlayer.getGameId())
                || !Objects.equals(pendingCheck.getUserId(), gameSession.getCurrentTurnUserId())
                || !Objects.equals(pendingCheck.getTurnSeq(), gameSession.getCurrentTurnSeq())
                || !Objects.equals(pendingCheck.getStateVersion(), gameSession.getStateVersion())
                || !Objects.equals(pendingCheck.getQuestPointCellId(), gamePlayer.getCurrentCellId());
    }

    private void validatePreparationSnapshot(PendingGameCheck check) {
        if (damageReason(check) != null) {
            // 消耗过的效果不能重新计算；旧损坏快照须明确报告，不能伪造可恢复判定。
            throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT,
                    "判定 " + check.getId() + " 缺少必要快照或截止时间，等待后台安全取消；请刷新对局");
        }
    }

    private int currentSocial(Long playerId, Integer fallback) {
        GamePlayer player = gamePlayerMapper.selectById(playerId);
        return player == null || player.getCurrentSocialPoints() == null
                ? (fallback == null ? 0 : fallback)
                : player.getCurrentSocialPoints();
    }

    private String appendAttemptHistory(PendingGameCheck check,
                                        int submittedDice,
                                        int effectiveDice,
                                        boolean fallback) {
        String entry = check.getAttemptNo() + ":" + check.getRollType() + ":"
                + submittedDice + ":" + effectiveDice + ":" + (fallback ? "SERVER_FALLBACK" : "PLAYER");
        return check.getAttemptHistory() == null || check.getAttemptHistory().isBlank()
                ? entry
                : check.getAttemptHistory() + "\n" + entry;
    }

    private String rollTypeText(String rollType) {
        return "FREE_REROLL".equals(rollType) ? "免费重掷" : "付费重掷";
    }

    private record CheckRollFingerprint(Long checkId, SubmitCheckRollRequest request) {
    }

    private List<QuestUpdateVO> pendingQuestUpdates(PendingGameCheck check) {
        QuestUpdateVO snapshot = playerQuestQueryService.getQuestUpdateSnapshot(
                check.getGameId(), check.getPlayerId(), check.getPlayerQuestId());
        return List.of(snapshot);
    }

    private CheckRollResponse completedReplay(PendingGameCheck check) {
        CheckLogVO log = new CheckLogVO(
                check.getEffectiveDice(), check.getAttributeType(), check.getAttributeValue(),
                check.getModifier(), check.getFinalValue(), check.getDifficulty(), check.getSuccess()
        );
        return new CheckRollResponse(
                new PendingCheckVO(check), check.getSubmittedDice(), check.getEffectiveDice(), log,
                pendingQuestUpdates(check), gameActionSupport.buildPlayerView(check.getGameId()),
                Boolean.TRUE.equals(check.getSuccess()) ? "任务判定已成功结算。" : "任务判定已失败结算。", true
        );
    }
}
