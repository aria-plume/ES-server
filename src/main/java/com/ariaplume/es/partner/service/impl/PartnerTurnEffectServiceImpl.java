package com.ariaplume.es.partner.service.impl;

import com.ariaplume.es.effect.entity.PlayerEffectState;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.partner.constant.PartnerSkillEffectIds;
import com.ariaplume.es.partner.mapper.PartnerSkillMapper;
import com.ariaplume.es.partner.service.PartnerTurnEffectService;
import com.ariaplume.es.rule.attribute.TeamAttributeService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PartnerTurnEffectServiceImpl implements PartnerTurnEffectService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String ATTRIBUTE_SPEED = "SPEED";
    private static final String ATTRIBUTE_SOCIAL = "SOCIAL";

    private final GamePlayerMapper gamePlayerMapper;
    private final PartnerSkillMapper partnerSkillMapper;
    private final PlayerEffectStateMapper playerEffectStateMapper;
    private final TeamAttributeService teamAttributeService;

    public PartnerTurnEffectServiceImpl(GamePlayerMapper gamePlayerMapper,
                                        PartnerSkillMapper partnerSkillMapper,
                                        PlayerEffectStateMapper playerEffectStateMapper,
                                        TeamAttributeService teamAttributeService) {
        this.gamePlayerMapper = gamePlayerMapper;
        this.partnerSkillMapper = partnerSkillMapper;
        this.playerEffectStateMapper = playerEffectStateMapper;
        this.teamAttributeService = teamAttributeService;
    }

    @Override
    public void applyEndTurnEffects(GameSession gameSession,
                                    GamePlayer currentPlayer,
                                    Long nextTurnSeq,
                                    boolean grantExtraTurn,
                                    int activePlayerCount,
                                    List<String> logs) {
        if (gameSession == null
                || currentPlayer == null
                || partnerSkillMapper.countActivePlayerEffect(
                gameSession.getId(),
                currentPlayer.getId(),
                PartnerSkillEffectIds.SCOOTALOO_UNUSED_RESOURCE_NEXT_TURN_BONUS
        ) <= 0) {
            return;
        }

        GamePlayer latestPlayer = gamePlayerMapper.selectById(currentPlayer.getId());
        if (latestPlayer == null) {
            return;
        }

        Long expireTurnSeq = resolveNextOwnTurnSeq(gameSession, nextTurnSeq, grantExtraTurn, activePlayerCount);
        int maxSpeed = teamAttributeService.resolveBestAttribute(
                gameSession.getId(),
                latestPlayer.getId(),
                latestPlayer.getInitialCharacterId(),
                ATTRIBUTE_SPEED
        );
        int maxSocial = teamAttributeService.resolveBestAttribute(
                gameSession.getId(),
                latestPlayer.getId(),
                latestPlayer.getInitialCharacterId(),
                ATTRIBUTE_SOCIAL
        );

        if (safeInt(latestPlayer.getCurrentSpeedPoints()) >= maxSpeed) {
            insertNextTurnEffectIfAbsent(
                    gameSession,
                    latestPlayer,
                    PartnerSkillEffectIds.SCOOTALOO_NEXT_TURN_SPEED_PLUS_3,
                    expireTurnSeq,
                    logs,
                    "Scootaloo: unused speed, next turn team speed +3"
            );
        }
        if (safeInt(latestPlayer.getCurrentSocialPoints()) >= maxSocial) {
            insertNextTurnEffectIfAbsent(
                    gameSession,
                    latestPlayer,
                    PartnerSkillEffectIds.SCOOTALOO_NEXT_TURN_SOCIAL_PLUS_3,
                    expireTurnSeq,
                    logs,
                    "Scootaloo: unused social, next turn team social +3"
            );
        }
    }

    private Long resolveNextOwnTurnSeq(GameSession gameSession,
                                       Long nextTurnSeq,
                                       boolean grantExtraTurn,
                                       int activePlayerCount) {
        if (grantExtraTurn) {
            return nextTurnSeq;
        }
        int safeActivePlayerCount = activePlayerCount < 1 ? 1 : activePlayerCount;
        return safeTurnSeq(gameSession.getCurrentTurnSeq()) + safeActivePlayerCount;
    }

    private void insertNextTurnEffectIfAbsent(GameSession gameSession,
                                              GamePlayer gamePlayer,
                                              String effectId,
                                              Long expireTurnSeq,
                                              List<String> logs,
                                              String message) {
        if (playerEffectStateMapper.countActiveByTargetAndEffect(
                gameSession.getId(),
                gamePlayer.getId(),
                effectId
        ) > 0) {
            return;
        }

        PlayerEffectState effectState = new PlayerEffectState();
        effectState.setGameId(gameSession.getId());
        effectState.setSourcePlayerId(gamePlayer.getId());
        effectState.setTargetPlayerId(gamePlayer.getId());
        effectState.setSourceItemId(null);
        effectState.setSpecialEffectId(effectId);
        effectState.setStatus(STATUS_ACTIVE);
        effectState.setStartRound(gameSession.getCurrentRound());
        effectState.setStartTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        effectState.setExpireRound(null);
        effectState.setExpireTurnSeq(expireTurnSeq);
        effectState.setRemainingTriggerCount(null);
        playerEffectStateMapper.insert(effectState);
        if (logs != null) {
            logs.add(message);
        }
    }

    private Long safeTurnSeq(Long turnSeq) {
        return turnSeq == null || turnSeq < 1 ? 1L : turnSeq;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
