package com.ariaplume.es.rule.check.impl;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.action.execution.GameActionSupport;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.idempotency.GameRequestIdempotencyService;
import com.ariaplume.es.game.idempotency.entity.GameRequestDedup;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.game.vo.CheckLogVO;
import com.ariaplume.es.quest.service.QuestCheckActionService;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.service.result.QuestCheckActionResult;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.rule.check.GameCheckService;
import com.ariaplume.es.rule.check.dto.SubmitCheckRollRequest;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import com.ariaplume.es.rule.check.vo.CheckRollResponse;
import com.ariaplume.es.rule.check.vo.GameCheckAttemptResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PendingCheckServiceImplTest {

    @Mock private CurrentUserProvider currentUserProvider;
    @Mock private PendingGameCheckMapper pendingGameCheckMapper;
    @Mock private GameSessionMapper gameSessionMapper;
    @Mock private GamePlayerMapper gamePlayerMapper;
    @Mock private GameCheckService gameCheckService;
    @Mock private QuestCheckActionService questCheckActionService;
    @Mock private QuestTriggerService questTriggerService;
    @Mock private GameSettlementService gameSettlementService;
    @Mock private GameActionSupport gameActionSupport;
    @Mock private GameRequestIdempotencyService idempotencyService;
    @Mock private StructuredGameEventService structuredGameEventService;
    @Mock private com.ariaplume.es.quest.service.PlayerQuestQueryService playerQuestQueryService;
    @Mock private com.ariaplume.es.quest.service.ContinuousQuestSettlementService continuousQuestService;

    private PendingCheckServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PendingCheckServiceImpl(
                currentUserProvider, pendingGameCheckMapper, gameSessionMapper, gamePlayerMapper,
                gameCheckService, questCheckActionService, questTriggerService,
                gameSettlementService, gameActionSupport, idempotencyService, structuredGameEventService, playerQuestQueryService, continuousQuestService,
                new com.ariaplume.es.quest.event.QuestRewardItemEventService(structuredGameEventService, gamePlayerMapper, gameSettlementService)
        );
        GameRequestDedup dedup = new GameRequestDedup();
        dedup.setId(1L);
        dedup.setStatus("PROCESSING");
        org.mockito.Mockito.lenient().when(idempotencyService.normalizeRequestId(any())).thenReturn("test-request");
        org.mockito.Mockito.lenient().when(idempotencyService.hash(any())).thenReturn("hash");
        org.mockito.Mockito.lenient().when(idempotencyService.begin(any(), any(), any(), any(), any())).thenReturn(dedup);
        org.mockito.Mockito.lenient().when(playerQuestQueryService.getQuestUpdateSnapshot(any(), any(), any()))
                .thenReturn(new com.ariaplume.es.quest.vo.QuestUpdateVO(6L, 7L, "测试任务", 0, 1, "IN_PROGRESS", 0, 0));
    }

    @Test
    void 正常提交只结算一次任务并完成待判定() {
        PendingGameCheck pending = pending("WAITING_ROLL");
        GamePlayer player = player();
        when(currentUserProvider.getCurrentUserId("token")).thenReturn(11L);
        when(pendingGameCheckMapper.selectByIdForUpdate(30L)).thenReturn(pending);
        when(gameSessionMapper.selectByIdForUpdate(1L)).thenReturn(session());
        when(gamePlayerMapper.selectById(2L)).thenReturn(player);
        when(gameSessionMapper.incrementStateVersion(1L, 10L)).thenReturn(1);
        CheckLogVO log = new CheckLogVO(4, "SOCIAL", 3, 0, 7, 6, true);
        when(gameCheckService.submitPreparedRoll(any(), any(), org.mockito.ArgumentMatchers.eq(4)))
                .thenReturn(new GameCheckAttemptResult(log, "CHECK_SUCCESS", null, true));
        when(questCheckActionService.settlePendingCheck(any(), any(), any()))
                .thenReturn(new QuestCheckActionResult(null, 7L, "CHECK_SUCCESS", true, true, 1, "ok"));
        when(questTriggerService.triggerQuest(any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new QuestTriggerResult(0, 0, Collections.emptyList(), Collections.emptyList()));
        when(pendingGameCheckMapper.complete(pending)).thenReturn(1);

        CheckRollResponse response = service.submitRoll(1L, 30L, request(4, 10L), "token");

        assertEquals("COMPLETED", response.getPendingCheck().getStatus());
        assertTrue(response.getCheckResult().getSuccess());
        verify(questTriggerService).triggerQuest(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(pendingGameCheckMapper).complete(pending);
    }

    @Test
    void 重复提交已完成判定只返回历史结果不重复发奖() {
        PendingGameCheck pending = pending("COMPLETED");
        pending.setSubmittedDice(5);
        pending.setEffectiveDice(5);
        pending.setFinalValue(8);
        pending.setSuccess(true);
        when(currentUserProvider.getCurrentUserId("token")).thenReturn(11L);
        when(pendingGameCheckMapper.selectByIdForUpdate(30L)).thenReturn(pending);

        CheckRollResponse response = service.submitRoll(1L, 30L, request(5, 10L), "token");

        assertTrue(response.isIdempotentReplay());
        verify(questTriggerService, never()).triggerQuest(any(), any(), any(), any(), any(), any(), any(), any(), any());
        verify(pendingGameCheckMapper, never()).complete(any());
    }

    @Test
    void 伪造其他玩家的待判定会被拒绝() {
        PendingGameCheck pending = pending("WAITING_ROLL");
        when(currentUserProvider.getCurrentUserId("token")).thenReturn(99L);
        when(pendingGameCheckMapper.selectByIdForUpdate(30L)).thenReturn(pending);

        assertThrows(BusinessException.class,
                () -> service.submitRoll(1L, 30L, request(4, 10L), "token"));
        verify(gameSessionMapper, never()).incrementStateVersion(any(), any());
    }

    @Test
    void 旧状态版本不能提交骰点() {
        PendingGameCheck pending = pending("WAITING_ROLL");
        when(currentUserProvider.getCurrentUserId("token")).thenReturn(11L);
        when(pendingGameCheckMapper.selectByIdForUpdate(30L)).thenReturn(pending);

        assertThrows(BusinessException.class,
                () -> service.submitRoll(1L, 30L, request(4, 9L), "token"));
        verify(gameSessionMapper, never()).incrementStateVersion(any(), any());
    }

    @Test
    void 失败重掷只推进尝试状态不提前结算任务() {
        PendingGameCheck pending = pending("WAITING_ROLL");
        when(currentUserProvider.getCurrentUserId("token")).thenReturn(11L);
        when(pendingGameCheckMapper.selectByIdForUpdate(30L)).thenReturn(pending);
        when(gameSessionMapper.selectByIdForUpdate(1L)).thenReturn(session());
        when(gamePlayerMapper.selectById(2L)).thenReturn(player());
        when(gameSessionMapper.incrementStateVersion(1L, 10L)).thenReturn(1);
        CheckLogVO log = new CheckLogVO(1, "SOCIAL", 3, 0, 4, 6, false);
        when(gameCheckService.submitPreparedRoll(any(), any(), org.mockito.ArgumentMatchers.eq(1)))
                .thenReturn(new GameCheckAttemptResult(log, "WAITING_REROLL", "FREE_REROLL", false));
        when(pendingGameCheckMapper.updateWaitingReroll(pending)).thenReturn(1);

        CheckRollResponse response = service.submitRoll(1L, 30L, request(1, 10L), "token");

        assertEquals("FREE_REROLL", response.getPendingCheck().getRollType());
        assertEquals(2, response.getPendingCheck().getAttemptNo());
        verify(questCheckActionService, never()).settlePendingCheck(any(), any(), any());
        verify(pendingGameCheckMapper, never()).complete(any());
    }

    @Test
    void 同一请求内容用于不同判定时指纹包含checkId() {
        PendingGameCheck first = pending("WAITING_ROLL");
        PendingGameCheck second = pending("WAITING_ROLL");
        second.setId(31L);
        when(currentUserProvider.getCurrentUserId("token")).thenReturn(11L);
        when(pendingGameCheckMapper.selectByIdForUpdate(30L)).thenReturn(first);
        when(pendingGameCheckMapper.selectByIdForUpdate(31L)).thenReturn(second);
        List<String> fingerprints = new ArrayList<>();
        when(idempotencyService.hash(any())).thenAnswer(invocation -> {
            String fingerprint = invocation.getArgument(0).toString();
            fingerprints.add(fingerprint);
            return fingerprint;
        });
        when(idempotencyService.begin(any(), any(), any(), any(), any()))
                .thenThrow(new BusinessException(com.ariaplume.es.common.enums.ErrorCode.REQUEST_IN_PROGRESS));

        assertThrows(BusinessException.class,
                () -> service.submitRoll(1L, 30L, request(4, 10L), "token"));
        assertThrows(BusinessException.class,
                () -> service.submitRoll(1L, 31L, request(4, 10L), "token"));

        assertEquals(2, fingerprints.size());
        org.junit.jupiter.api.Assertions.assertNotEquals(fingerprints.get(0), fingerprints.get(1));
        assertTrue(fingerprints.get(0).contains("checkId=30"));
        assertTrue(fingerprints.get(1).contains("checkId=31"));
    }

    private SubmitCheckRollRequest request(int dice, long stateVersion) {
        SubmitCheckRollRequest request = new SubmitCheckRollRequest();
        request.setDice(dice);
        request.setStateVersion(stateVersion);
        return request;
    }

    private PendingGameCheck pending(String status) {
        PendingGameCheck pending = new PendingGameCheck();
        pending.setId(30L);
        pending.setGameId(1L);
        pending.setPlayerId(2L);
        pending.setUserId(11L);
        pending.setPlayerQuestId(6L);
        pending.setQuestId(7L);
        pending.setQuestPointId(8L);
        pending.setQuestPointCellId(9L);
        pending.setTurnSeq(2L);
        pending.setStateVersion(10L);
        pending.setActionType("QUEST_SOCIAL_CHECK");
        pending.setTriggerType("SOCIAL_CHECK");
        pending.setSourceType("QUEST_SOCIAL");
        pending.setAttributeType("SOCIAL");
        pending.setAttributeValue(3);
        pending.setModifier(0);
        pending.setDifficulty(6);
        pending.setSocialCost(1);
        pending.setRemainingSocial(1);
        pending.setAttemptNo(1);
        pending.setRollType("INITIAL");
        pending.setStatus(status);
        pending.setPaidRerollRequested(false);
        pending.setFallbackUsed(false);
        pending.setExpiresAt(LocalDateTime.now().plusMinutes(1));
        return pending;
    }

    private GameSession session() {
        GameSession session = new GameSession();
        session.setId(1L);
        session.setStatus(GameConstants.GAME_STATUS_RUNNING);
        session.setCurrentTurnUserId(11L);
        session.setCurrentTurnSeq(2L);
        session.setStateVersion(10L);
        return session;
    }

    private GamePlayer player() {
        GamePlayer player = new GamePlayer();
        player.setId(2L);
        player.setGameId(1L);
        player.setUserId(11L);
        player.setInitialCharacterId(3L);
        player.setCurrentCellId(9L);
        player.setCurrentSocialPoints(1);
        player.setCoins(0);
        player.setPrestige(0);
        return player;
    }
}
