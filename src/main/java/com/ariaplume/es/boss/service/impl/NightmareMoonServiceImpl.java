package com.ariaplume.es.boss.service.impl;

import com.ariaplume.es.boss.constant.BossConstants;
import com.ariaplume.es.boss.constant.NightmareMoonEffectIds;
import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.boss.entity.GameBossPendingEffect;
import com.ariaplume.es.boss.mapper.GameBossMapper;
import com.ariaplume.es.boss.mapper.GameBossPendingEffectMapper;
import com.ariaplume.es.boss.service.NightmareMoonService;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.effect.entity.PlayerEffectState;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.List;

@Service
public class NightmareMoonServiceImpl implements NightmareMoonService {

    private static final String BOSS_CODE_NIGHTMARE_MOON = "NIGHTMARE_MOON";
    private static final int FEAR_SKIP_DICE_MAX = 2;
    private static final int ETERNAL_NIGHT_BASE_SUCCESS = 4;
    private static final int ETERNAL_NIGHT_MIN_SUCCESS = 2;
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_RESOLVED = "RESOLVED";

    private final SecureRandom secureRandom = new SecureRandom();
    private final GameBossMapper gameBossMapper;
    private final GameBossPendingEffectMapper gameBossPendingEffectMapper;
    private final PlayerEffectStateMapper playerEffectStateMapper;

    public NightmareMoonServiceImpl(GameBossMapper gameBossMapper,
                                    GameBossPendingEffectMapper gameBossPendingEffectMapper,
                                    PlayerEffectStateMapper playerEffectStateMapper) {
        this.gameBossMapper = gameBossMapper;
        this.gameBossPendingEffectMapper = gameBossPendingEffectMapper;
        this.playerEffectStateMapper = playerEffectStateMapper;
    }

    @Override
    public boolean hasPendingExtraTurn(GameSession gameSession, GamePlayer currentPlayer) {
        return !playerEffectStateMapper.selectActiveByTargetAndEffect(
                gameSession.getId(),
                currentPlayer.getId(),
                NightmareMoonEffectIds.EXTRA_TURN_PENDING
        ).isEmpty();
    }

    @Override
    public void consumePendingExtraTurnAndMarkInProgress(GameSession gameSession,
                                                         GamePlayer currentPlayer,
                                                         List<String> logs) {
        List<PlayerEffectState> pendingEffects = playerEffectStateMapper.selectActiveByTargetAndEffect(
                gameSession.getId(),
                currentPlayer.getId(),
                NightmareMoonEffectIds.EXTRA_TURN_PENDING
        );
        if (pendingEffects.isEmpty()) {
            return;
        }
        playerEffectStateMapper.consumeOneTrigger(pendingEffects.get(0).getId());
        insertEffect(gameSession, currentPlayer.getId(), currentPlayer.getId(), NightmareMoonEffectIds.EXTRA_TURN_IN_PROGRESS, 1);
        addLog(logs, "永夜生效：梦魇之月释放者获得一个额外回合");
    }

    @Override
    public boolean hasPendingEternalNight(GameSession gameSession, GamePlayer currentPlayer) {
        return gameBossPendingEffectMapper.countActiveByGamePlayerEffect(
                gameSession.getId(),
                currentPlayer.getId(),
                NightmareMoonEffectIds.ETERNAL_NIGHT_EXTRA_TURN
        ) > 0;
    }

    @Override
    public String resolveEternalNight(GameSession gameSession,
                                      GamePlayer currentPlayer,
                                      Long pendingEffectId,
                                      boolean execute) {
        GameBossPendingEffect pending = pendingEffectId == null
                ? gameBossPendingEffectMapper.selectFirstActiveByGamePlayer(gameSession.getId(), currentPlayer.getId())
                : gameBossPendingEffectMapper.selectActiveById(pendingEffectId, gameSession.getId(), currentPlayer.getId());
        if (pending == null || !NightmareMoonEffectIds.ETERNAL_NIGHT_EXTRA_TURN.equals(pending.getEffectId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "没有可处理的永夜效果");
        }

        String message;
        if (!execute) {
            message = "永夜：玩家选择不进行判定";
        } else {
            int successThreshold = pending.getEffectValue() == null
                    ? ETERNAL_NIGHT_BASE_SUCCESS
                    : pending.getEffectValue();
            int dice = secureRandom.nextInt(6) + 1;
            boolean success = dice >= successThreshold;
            if (success) {
                insertEffect(
                        gameSession,
                        currentPlayer.getId(),
                        currentPlayer.getId(),
                        NightmareMoonEffectIds.EXTRA_TURN_PENDING,
                        1
                );
            }
            message = "永夜判定：骰点" + dice + "，成功阈值>=" + successThreshold
                    + (success ? "，成功，回合结束后获得额外回合" : "，失败");
        }
        gameBossPendingEffectMapper.updateStatus(pending.getId(), STATUS_RESOLVED, message);
        return message;
    }

    @Override
    public boolean applyFearBeforeTargetTurn(GameSession gameSession, GamePlayer turnPlayer, List<String> logs) {
        GameBossDetail nightmareMoon = selectActiveNightmareMoon(gameSession.getId());
        if (nightmareMoon == null || turnPlayer.getId().equals(nightmareMoon.getReleasedByPlayerId())) {
            return false;
        }
        int dice = secureRandom.nextInt(6) + 1;
        addLog(logs, "梦魇恐惧触发：玩家" + turnPlayer.getId() + "掷出" + dice);
        if (dice > FEAR_SKIP_DICE_MAX) {
            return false;
        }
        if (nightmareMoon.getReleasedByPlayerId() != null) {
            insertEffect(
                    gameSession,
                    turnPlayer.getId(),
                    nightmareMoon.getReleasedByPlayerId(),
                    NightmareMoonEffectIds.FEAR_FAILED_RECENT,
                    1
            );
        }
        addLog(logs, "梦魇恐惧失败：玩家" + turnPlayer.getId() + "跳过本回合");
        return true;
    }

    @Override
    public void applyOwnerTurnStartEternalNight(GameSession gameSession, GamePlayer turnPlayer, List<String> logs) {
        GameBossDetail nightmareMoon = selectActiveNightmareMoon(gameSession.getId());
        if (nightmareMoon == null || !turnPlayer.getId().equals(nightmareMoon.getReleasedByPlayerId())) {
            return;
        }
        if (consumeInProgressExtraTurn(gameSession, turnPlayer)) {
            addLog(logs, "当前是永夜额外回合，本回合不会再次触发永夜");
            return;
        }
        if (hasPendingEternalNight(gameSession, turnPlayer)) {
            return;
        }

        int fearFailures = playerEffectStateMapper.countActiveByTargetAndEffect(
                gameSession.getId(),
                turnPlayer.getId(),
                NightmareMoonEffectIds.FEAR_FAILED_RECENT
        );
        playerEffectStateMapper.consumeActiveByTargetAndEffect(
                gameSession.getId(),
                turnPlayer.getId(),
                NightmareMoonEffectIds.FEAR_FAILED_RECENT
        );
        int successThreshold = Math.max(ETERNAL_NIGHT_MIN_SUCCESS, ETERNAL_NIGHT_BASE_SUCCESS - fearFailures);

        GameBossPendingEffect pending = new GameBossPendingEffect();
        pending.setGameId(gameSession.getId());
        pending.setPlayerId(turnPlayer.getId());
        pending.setGameBossId(nightmareMoon.getId());
        pending.setEffectId(NightmareMoonEffectIds.ETERNAL_NIGHT_EXTRA_TURN);
        pending.setEffectValue(successThreshold);
        pending.setStatus(STATUS_ACTIVE);
        gameBossPendingEffectMapper.insertIgnore(pending);
        addLog(logs, "永夜待处理：可选择是否进行判定，成功阈值>=" + successThreshold);
    }

    private boolean consumeInProgressExtraTurn(GameSession gameSession, GamePlayer turnPlayer) {
        List<PlayerEffectState> inProgressEffects = playerEffectStateMapper.selectActiveByTargetAndEffect(
                gameSession.getId(),
                turnPlayer.getId(),
                NightmareMoonEffectIds.EXTRA_TURN_IN_PROGRESS
        );
        if (inProgressEffects.isEmpty()) {
            return false;
        }
        playerEffectStateMapper.consumeOneTrigger(inProgressEffects.get(0).getId());
        return true;
    }

    private GameBossDetail selectActiveNightmareMoon(Long gameId) {
        for (GameBossDetail boss : gameBossMapper.selectDetailsByGame(gameId)) {
            if (BOSS_CODE_NIGHTMARE_MOON.equals(boss.getBossCode())
                    && BossConstants.BOSS_STATUS_ACTIVE.equals(boss.getStatus())) {
                return boss;
            }
        }
        return null;
    }

    private void insertEffect(GameSession gameSession,
                              Long sourcePlayerId,
                              Long targetPlayerId,
                              String effectId,
                              Integer remainingTriggerCount) {
        PlayerEffectState effectState = new PlayerEffectState();
        effectState.setGameId(gameSession.getId());
        effectState.setSourcePlayerId(sourcePlayerId);
        effectState.setTargetPlayerId(targetPlayerId);
        effectState.setSourceItemId(null);
        effectState.setSpecialEffectId(effectId);
        effectState.setStatus(STATUS_ACTIVE);
        effectState.setStartRound(safeRound(gameSession));
        effectState.setStartTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        effectState.setExpireRound(null);
        effectState.setExpireTurnSeq(null);
        effectState.setRemainingTriggerCount(remainingTriggerCount);
        playerEffectStateMapper.insert(effectState);
    }

    private int safeRound(GameSession gameSession) {
        return gameSession.getCurrentRound() == null ? 1 : gameSession.getCurrentRound();
    }

    private long safeTurnSeq(Long turnSeq) {
        return turnSeq == null || turnSeq < 1 ? 1L : turnSeq;
    }

    private void addLog(List<String> logs, String message) {
        if (logs != null && message != null && !message.isBlank()) {
            logs.add(message);
        }
    }
}
