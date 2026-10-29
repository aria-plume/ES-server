package com.ariaplume.es.game.turn.impl;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.character.service.CharacterSkillService;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.boss.service.DiscordChaosService;
import com.ariaplume.es.boss.service.NightmareMoonService;
import com.ariaplume.es.effect.mapper.GameMapEffectStateMapper;
import com.ariaplume.es.effect.entity.PlayerEffectState;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.item.effect.ItemEffectEngine;
import com.ariaplume.es.item.turnstart.TurnStartEffectService;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.game.turn.AdvanceTurnResult;
import com.ariaplume.es.game.turn.GameTurnService;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import com.ariaplume.es.partner.service.PartnerBondEffectService;
import com.ariaplume.es.partner.service.PartnerTurnEffectService;
import com.ariaplume.es.rule.attribute.TeamAttributeService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class GameTurnServiceImpl implements GameTurnService {

    private static final String EFFECT_APPLE_PIE_RANGE_SKIP_NEXT_TURN = "APPLE_PIE_RANGE_SKIP_NEXT_TURN";
    private static final String EFFECT_STEAL_JAIL_SKIP_TURN = "STEAL_JAIL_SKIP_TURN";

    private final GameSessionMapper gameSessionMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final CharacterConfigMapper characterConfigMapper;
    private final CharacterSkillService characterSkillService;
    private final PlayerEffectStateMapper playerEffectStateMapper;
    private final GameMapEffectStateMapper gameMapEffectStateMapper;
    private final ItemEffectEngine itemEffectEngine;
    private final TurnStartEffectService turnStartEffectService;
    private final PlayerPartnerMapper playerPartnerMapper;
    private final PartnerBondEffectService partnerBondEffectService;
    private final PartnerTurnEffectService partnerTurnEffectService;
    private final TeamAttributeService teamAttributeService;
    private final DiscordChaosService discordChaosService;
    private final NightmareMoonService nightmareMoonService;
    private final GameSettlementService gameSettlementService;

    public GameTurnServiceImpl(GameSessionMapper gameSessionMapper,
                               GamePlayerMapper gamePlayerMapper,
                               CharacterConfigMapper characterConfigMapper,
                               CharacterSkillService characterSkillService,
                               PlayerEffectStateMapper playerEffectStateMapper,
                               GameMapEffectStateMapper gameMapEffectStateMapper,
                               ItemEffectEngine itemEffectEngine,
                               TurnStartEffectService turnStartEffectService,
                               PlayerPartnerMapper playerPartnerMapper,
                               PartnerBondEffectService partnerBondEffectService,
                               PartnerTurnEffectService partnerTurnEffectService,
                               TeamAttributeService teamAttributeService,
                               DiscordChaosService discordChaosService,
                               NightmareMoonService nightmareMoonService,
                               GameSettlementService gameSettlementService) {
        this.gameSessionMapper = gameSessionMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.characterConfigMapper = characterConfigMapper;
        this.characterSkillService = characterSkillService;
        this.playerEffectStateMapper = playerEffectStateMapper;
        this.gameMapEffectStateMapper = gameMapEffectStateMapper;
        this.itemEffectEngine = itemEffectEngine;
        this.turnStartEffectService = turnStartEffectService;
        this.playerPartnerMapper = playerPartnerMapper;
        this.partnerBondEffectService = partnerBondEffectService;
        this.partnerTurnEffectService = partnerTurnEffectService;
        this.teamAttributeService = teamAttributeService;
        this.discordChaosService = discordChaosService;
        this.nightmareMoonService = nightmareMoonService;
        this.gameSettlementService = gameSettlementService;
    }

    @Override
    public AdvanceTurnResult advanceTurn(GameSession gameSession,
                                         GamePlayer currentPlayer,
                                         Long stateVersion,
                                         List<String> logs) {
        List<String> safeLogs = logs == null ? new ArrayList<>() : logs;
        List<GamePlayer> gamePlayers = gamePlayerMapper.selectByGameId(gameSession.getId());
        boolean grantNightmareExtraTurn = nightmareMoonService.hasPendingExtraTurn(gameSession, currentPlayer);
        boolean grantCharacterExtraTurn = !grantNightmareExtraTurn
                && characterSkillService.hasPendingExtraTurn(gameSession, currentPlayer);
        boolean grantExtraTurn = grantNightmareExtraTurn || grantCharacterExtraTurn;
        GamePlayer nextPlayer = grantExtraTurn ? currentPlayer : resolveNextPlayer(gamePlayers, currentPlayer);
        boolean wrappedToFirstPlayer = !grantExtraTurn && nextPlayer.getTurnOrder() <= currentPlayer.getTurnOrder();
        Integer nextRound = gameSession.getCurrentRound() + (wrappedToFirstPlayer ? 1 : 0);
        Long nextTurnSeq = safeTurnSeq(gameSession.getCurrentTurnSeq()) + 1;
        int activePlayerCount = countActivePlayers(gamePlayers);

        int updatedVersionRows = gameSessionMapper.updateTurnAndIncrementStateVersion(
                gameSession.getId(),
                stateVersion,
                nextRound,
                nextPlayer.getUserId(),
                nextTurnSeq
        );
        if (updatedVersionRows != 1) {
            throw new BusinessException(ErrorCode.GAME_STATE_VERSION_EXPIRED);
        }

        Long newStateVersion = stateVersion + 1;
        partnerTurnEffectService.applyEndTurnEffects(
                gameSession,
                currentPlayer,
                nextTurnSeq,
                grantExtraTurn,
                activePlayerCount,
                safeLogs
        );
        if (grantNightmareExtraTurn) {
            nightmareMoonService.consumePendingExtraTurnAndMarkInProgress(updatedSessionOrFallback(gameSession), currentPlayer, safeLogs);
        }
        if (grantCharacterExtraTurn) {
            characterSkillService.consumePendingExtraTurn(updatedSessionOrFallback(gameSession), currentPlayer, safeLogs);
        }
        playerEffectStateMapper.expireEndedEffects(gameSession.getId(), nextRound, nextTurnSeq);
        gameMapEffectStateMapper.expireEndedEffects(gameSession.getId(), nextRound, nextTurnSeq);

        GameSession updatedSession = gameSessionMapper.selectById(gameSession.getId());
        if (nightmareMoonService.applyFearBeforeTargetTurn(updatedSession, nextPlayer, safeLogs)) {
            return advanceTurn(updatedSession, nextPlayer, newStateVersion, safeLogs)
                    .withFirstStateVersion(newStateVersion);
        }
        if (consumeSkipTurnEffect(updatedSession, nextPlayer)) {
            safeLogs.add("玩家" + nextPlayer.getId() + " 受到效果影响，跳过本回合");
            return advanceTurn(updatedSession, nextPlayer, newStateVersion, safeLogs)
                    .withFirstStateVersion(newStateVersion);
        }

        CharacterConfig nextCharacter = characterConfigMapper.selectById(nextPlayer.getInitialCharacterId());
        if (nextCharacter == null) {
            throw new BusinessException(ErrorCode.CHARACTER_NOT_FOUND);
        }
        int nextSpeed = teamAttributeService.resolveBestAttribute(
                updatedSession.getId(),
                nextPlayer.getId(),
                nextPlayer.getInitialCharacterId(),
                "SPEED"
        );
        int nextSocial = teamAttributeService.resolveBestAttribute(
                updatedSession.getId(),
                nextPlayer.getId(),
                nextPlayer.getInitialCharacterId(),
                "SOCIAL"
        );
        gamePlayerMapper.updateTurnResourcePoints(nextPlayer.getId(), nextSpeed, nextSocial);
        nextPlayer.setCurrentSpeedPoints(nextSpeed);
        nextPlayer.setCurrentSocialPoints(nextSocial);
        nightmareMoonService.applyOwnerTurnStartEternalNight(updatedSession, nextPlayer, safeLogs);
        discordChaosService.applyOwnerTurnStartChaos(updatedSession, nextPlayer, safeLogs);
        String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                updatedSession.getId(),
                nextPlayer,
                nextPlayer.getPrestige(),
                newStateVersion
        );
        if (finishMessage != null) {
            safeLogs.add(finishMessage);
            return new AdvanceTurnResult(nextPlayer, newStateVersion, newStateVersion);
        }
        discordChaosService.applyTargetTurnStartRestrictions(updatedSession, nextPlayer, safeLogs);
        int activatedPartners = playerPartnerMapper.activatePendingByGamePlayer(
                updatedSession.getId(),
                nextPlayer.getId(),
                nextTurnSeq
        );
        if (activatedPartners > 0) {
            safeLogs.add("player " + nextPlayer.getId() + " activated " + activatedPartners + " pending partner(s)");
        }
        partnerBondEffectService.resolveBondEffects(updatedSession, nextPlayer, newStateVersion, safeLogs);
        itemEffectEngine.executeTurnStart(updatedSession, nextPlayer, safeLogs);
        turnStartEffectService.createPendingEffects(updatedSession, nextPlayer, safeLogs);

        return new AdvanceTurnResult(nextPlayer, newStateVersion, newStateVersion);
    }

    private boolean consumeSkipTurnEffect(GameSession gameSession, GamePlayer nextPlayer) {
        List<PlayerEffectState> skipEffects = playerEffectStateMapper.selectActiveByTargetAndEffect(
                gameSession.getId(),
                nextPlayer.getId(),
                EFFECT_APPLE_PIE_RANGE_SKIP_NEXT_TURN
        );
        if (!skipEffects.isEmpty()) {
            playerEffectStateMapper.consumeOneTrigger(skipEffects.get(0).getId());
            return true;
        }

        List<PlayerEffectState> jailEffects = playerEffectStateMapper.selectActiveByTargetAndEffect(
                gameSession.getId(),
                nextPlayer.getId(),
                EFFECT_STEAL_JAIL_SKIP_TURN
        );
        if (!jailEffects.isEmpty()) {
            playerEffectStateMapper.consumeOneTrigger(jailEffects.get(0).getId());
            return true;
        }
        return false;
    }

    private GamePlayer resolveNextPlayer(List<GamePlayer> gamePlayers, GamePlayer currentPlayer) {
        List<GamePlayer> activePlayers = new ArrayList<>();
        for (GamePlayer gamePlayer : gamePlayers) {
            if (gamePlayer.getIsConnected() == null || gamePlayer.getIsConnected() == 1) {
                activePlayers.add(gamePlayer);
            }
        }

        if (activePlayers.isEmpty()) {
            throw new BusinessException(ErrorCode.GAME_NOT_FOUND);
        }

        for (GamePlayer gamePlayer : activePlayers) {
            if (gamePlayer.getTurnOrder() > currentPlayer.getTurnOrder()) {
                return gamePlayer;
            }
        }

        return activePlayers.get(0);
    }

    private int countActivePlayers(List<GamePlayer> gamePlayers) {
        int count = 0;
        for (GamePlayer gamePlayer : gamePlayers) {
            if (gamePlayer.getIsConnected() == null || gamePlayer.getIsConnected() == 1) {
                count++;
            }
        }
        return count;
    }

    private Long safeTurnSeq(Long currentTurnSeq) {
        return currentTurnSeq == null || currentTurnSeq < 1 ? 1L : currentTurnSeq;
    }

    private GameSession updatedSessionOrFallback(GameSession gameSession) {
        GameSession updatedSession = gameSessionMapper.selectById(gameSession.getId());
        return updatedSession == null ? gameSession : updatedSession;
    }
}
