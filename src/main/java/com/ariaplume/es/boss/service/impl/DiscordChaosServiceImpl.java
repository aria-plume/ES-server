package com.ariaplume.es.boss.service.impl;

import com.ariaplume.es.boss.constant.BossConstants;
import com.ariaplume.es.boss.constant.DiscordChaosEffectIds;
import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.boss.mapper.GameBossMapper;
import com.ariaplume.es.boss.service.DiscordChaosService;
import com.ariaplume.es.effect.entity.PlayerEffectState;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.item.turnstart.entity.PendingTurnStartEffect;
import com.ariaplume.es.item.turnstart.mapper.PendingTurnStartEffectMapper;
import com.ariaplume.es.partner.constant.PartnerSkillEffectIds;
import com.ariaplume.es.partner.mapper.PartnerSkillMapper;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.List;

@Service
public class DiscordChaosServiceImpl implements DiscordChaosService {

    private static final String BOSS_CODE_DISCORD = "DISCORD";
    private static final int CHAOS_REWARD_PRESTIGE = 3;
    private static final long SYSTEM_SOURCE_ITEM_ID = 0L;
    private static final long SYSTEM_ITEM_ID = 0L;
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final int FLUTTERSHY_BUFF_VALUE = 2;
    private static final String CHAOS_PENDING_NAME = "无序混沌之王";

    private final SecureRandom secureRandom = new SecureRandom();
    private final GameBossMapper gameBossMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final PlayerEffectStateMapper playerEffectStateMapper;
    private final PendingTurnStartEffectMapper pendingTurnStartEffectMapper;
    private final PartnerSkillMapper partnerSkillMapper;

    public DiscordChaosServiceImpl(GameBossMapper gameBossMapper,
                                   GamePlayerMapper gamePlayerMapper,
                                   PlayerEffectStateMapper playerEffectStateMapper,
                                   PendingTurnStartEffectMapper pendingTurnStartEffectMapper,
                                   PartnerSkillMapper partnerSkillMapper) {
        this.gameBossMapper = gameBossMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.playerEffectStateMapper = playerEffectStateMapper;
        this.pendingTurnStartEffectMapper = pendingTurnStartEffectMapper;
        this.partnerSkillMapper = partnerSkillMapper;
    }

    @Override
    public void applyOwnerTurnStartChaos(GameSession gameSession, GamePlayer turnPlayer, List<String> logs) {
        GameBossDetail discord = selectActiveDiscordOwnedBy(gameSession.getId(), turnPlayer.getId());
        if (discord == null) {
            return;
        }

        if (hasFluttershyDiscordBond(gameSession.getId(), turnPlayer.getId())) {
            applyFluttershyDiscordChaos(gameSession, turnPlayer, logs);
            return;
        }

        int dice = secureRandom.nextInt(6) + 1;
        addLog(logs, "无序的混沌之王触发，骰点：" + dice);
        if (dice >= 1 && dice <= 4) {
            String effectId = switch (dice) {
                case 1 -> DiscordChaosEffectIds.NO_MOVE;
                case 2 -> DiscordChaosEffectIds.NO_SOCIAL;
                case 3 -> DiscordChaosEffectIds.MIND_MINUS_2;
                default -> DiscordChaosEffectIds.CHECK_DIFFICULTY_PLUS_2;
            };
            applyEffectToOtherPlayers(gameSession, turnPlayer, effectId, dice);
            addLog(logs, describeAppliedEffect(dice));
            return;
        }

        if (dice == 5) {
            createMovePlayerPendingEffect(gameSession, turnPlayer, logs);
        } else {
            grantOwnerPrestige(turnPlayer, logs);
        }
    }

    @Override
    public void applyTargetTurnStartRestrictions(GameSession gameSession, GamePlayer turnPlayer, List<String> logs) {
        if (consumeEffect(gameSession, turnPlayer, DiscordChaosEffectIds.NO_MOVE)) {
            gamePlayerMapper.updateSpeedPoints(turnPlayer.getId(), 0);
            turnPlayer.setCurrentSpeedPoints(0);
            addLog(logs, "你受到无序混沌影响，本回合无法移动");
        }
        if (consumeEffect(gameSession, turnPlayer, DiscordChaosEffectIds.NO_SOCIAL)) {
            gamePlayerMapper.updateSocialPoints(turnPlayer.getId(), 0);
            turnPlayer.setCurrentSocialPoints(0);
            addLog(logs, "你受到无序混沌影响，本回合无法社交");
        }
    }

    private GameBossDetail selectActiveDiscordOwnedBy(Long gameId, Long playerId) {
        for (GameBossDetail boss : gameBossMapper.selectDetailsByGame(gameId)) {
            if (BOSS_CODE_DISCORD.equals(boss.getBossCode())
                    && BossConstants.BOSS_STATUS_ACTIVE.equals(boss.getStatus())
                    && playerId.equals(boss.getReleasedByPlayerId())) {
                return boss;
            }
        }
        return null;
    }

    private void applyEffectToOtherPlayers(GameSession gameSession,
                                           GamePlayer owner,
                                           String effectId,
                                           int dice) {
        List<GamePlayer> players = gamePlayerMapper.selectByGameId(gameSession.getId());
        long expireTurnSeq = safeTurnSeq(gameSession.getCurrentTurnSeq()) + Math.max(1, players.size());
        for (GamePlayer player : players) {
            if (owner.getId().equals(player.getId())) {
                continue;
            }
            PlayerEffectState effectState = new PlayerEffectState();
            effectState.setGameId(gameSession.getId());
            effectState.setSourcePlayerId(owner.getId());
            effectState.setTargetPlayerId(player.getId());
            effectState.setSourceItemId(null);
            effectState.setSpecialEffectId(effectId);
            effectState.setStatus(STATUS_ACTIVE);
            effectState.setStartRound(safeRound(gameSession));
            effectState.setStartTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
            effectState.setExpireRound(null);
            effectState.setExpireTurnSeq(expireTurnSeq);
            effectState.setRemainingTriggerCount(dice == 1 || dice == 2 ? 1 : null);
            playerEffectStateMapper.insert(effectState);
        }
    }

    private boolean consumeEffect(GameSession gameSession, GamePlayer player, String effectId) {
        List<PlayerEffectState> effects = playerEffectStateMapper.selectActiveByTargetAndEffect(
                gameSession.getId(),
                player.getId(),
                effectId
        );
        if (effects.isEmpty()) {
            return false;
        }
        playerEffectStateMapper.consumeOneTrigger(effects.get(0).getId());
        return true;
    }

    private void createMovePlayerPendingEffect(GameSession gameSession, GamePlayer owner, List<String> logs) {
        PendingTurnStartEffect pending = new PendingTurnStartEffect();
        pending.setGameId(gameSession.getId());
        pending.setPlayerId(owner.getId());
        pending.setTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        pending.setSourcePlayerItemId(SYSTEM_SOURCE_ITEM_ID);
        pending.setItemId(SYSTEM_ITEM_ID);
        pending.setItemName(CHAOS_PENDING_NAME);
        pending.setEffectId(DiscordChaosEffectIds.MOVE_PLAYER_TO_PLAYER);
        pending.setStatus(STATUS_ACTIVE);
        pendingTurnStartEffectMapper.insertIgnore(pending);
        addLog(logs, "混沌结果5：请选择一个玩家移动到另一个玩家的位置");
    }

    private void grantOwnerPrestige(GamePlayer owner, List<String> logs) {
        int prestigeAfter = safeInt(owner.getPrestige()) + CHAOS_REWARD_PRESTIGE;
        gamePlayerMapper.updatePrestige(owner.getId(), prestigeAfter);
        owner.setPrestige(prestigeAfter);
        addLog(logs, "混沌结果6：无序释放者获得" + CHAOS_REWARD_PRESTIGE + "声望");
    }

    private boolean hasFluttershyDiscordBond(Long gameId, Long playerId) {
        return partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.BOND_FLUTTERSHY_DISCORD_CHAOS_AS_PARTNER_BUFF
        ) > 0;
    }

    private void applyFluttershyDiscordChaos(GameSession gameSession, GamePlayer owner, List<String> logs) {
        int dice = secureRandom.nextInt(4) + 1;
        addLog(logs, "Discord Fluttershy bond triggered, dice: " + dice);
        switch (dice) {
            case 1 -> {
                insertOwnerTurnEffect(gameSession, owner, DiscordChaosEffectIds.FLUTTERSHY_SPEED_PLUS_2);
                int speedAfter = safeInt(owner.getCurrentSpeedPoints()) + FLUTTERSHY_BUFF_VALUE;
                gamePlayerMapper.updateSpeedPoints(owner.getId(), speedAfter);
                owner.setCurrentSpeedPoints(speedAfter);
                addLog(logs, "Discord Fluttershy bond: team speed +2 this turn");
            }
            case 2 -> {
                insertOwnerTurnEffect(gameSession, owner, DiscordChaosEffectIds.FLUTTERSHY_SOCIAL_PLUS_2);
                int socialAfter = safeInt(owner.getCurrentSocialPoints()) + FLUTTERSHY_BUFF_VALUE;
                gamePlayerMapper.updateSocialPoints(owner.getId(), socialAfter);
                owner.setCurrentSocialPoints(socialAfter);
                addLog(logs, "Discord Fluttershy bond: team social +2 this turn");
            }
            case 3 -> {
                insertOwnerTurnEffect(gameSession, owner, DiscordChaosEffectIds.FLUTTERSHY_STRENGTH_PLUS_2);
                addLog(logs, "Discord Fluttershy bond: team strength +2 this turn");
            }
            case 4 -> {
                insertOwnerTurnEffect(gameSession, owner, DiscordChaosEffectIds.FLUTTERSHY_CHECK_DIFFICULTY_MINUS_2);
                addLog(logs, "Discord Fluttershy bond: check difficulty -2 this turn");
            }
            default -> {
            }
        }
    }

    private void insertOwnerTurnEffect(GameSession gameSession, GamePlayer owner, String effectId) {
        PlayerEffectState effectState = new PlayerEffectState();
        effectState.setGameId(gameSession.getId());
        effectState.setSourcePlayerId(owner.getId());
        effectState.setTargetPlayerId(owner.getId());
        effectState.setSourceItemId(null);
        effectState.setSpecialEffectId(effectId);
        effectState.setStatus(STATUS_ACTIVE);
        effectState.setStartRound(safeRound(gameSession));
        effectState.setStartTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        effectState.setExpireRound(null);
        effectState.setExpireTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        effectState.setRemainingTriggerCount(null);
        playerEffectStateMapper.insert(effectState);
    }

    private String describeAppliedEffect(int dice) {
        return switch (dice) {
            case 1 -> "其他玩家下个回合无法移动";
            case 2 -> "其他玩家下个回合无法社交";
            case 3 -> "其他玩家的团队心灵临时-2";
            case 4 -> "其他玩家的判定难度临时+2";
            default -> "混沌效果已登记";
        };
    }

    private int safeRound(GameSession gameSession) {
        return gameSession.getCurrentRound() == null ? 1 : gameSession.getCurrentRound();
    }

    private long safeTurnSeq(Long turnSeq) {
        return turnSeq == null || turnSeq < 1 ? 1L : turnSeq;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private void addLog(List<String> logs, String message) {
        if (logs != null && message != null && !message.isBlank()) {
            logs.add(message);
        }
    }
}
