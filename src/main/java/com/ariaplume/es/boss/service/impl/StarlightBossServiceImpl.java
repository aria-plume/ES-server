package com.ariaplume.es.boss.service.impl;

import com.ariaplume.es.boss.constant.BossConstants;
import com.ariaplume.es.boss.constant.StarlightBossEffectIds;
import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.boss.mapper.GameBossMapper;
import com.ariaplume.es.boss.service.BossRewardChoiceService;
import com.ariaplume.es.boss.service.StarlightBossService;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.effect.entity.PlayerEffectState;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.partner.entity.PartnerSkillEffect;
import com.ariaplume.es.partner.entity.PlayerPartner;
import com.ariaplume.es.partner.entity.PlayerPartnerDetail;
import com.ariaplume.es.partner.mapper.PartnerSkillMapper;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class StarlightBossServiceImpl implements StarlightBossService {

    private static final String BOSS_CODE = "STARLIGHT_GLIMMER_BOSS";
    private static final String REQUIRED_CELL_TAG = "EQUALITY_TOWN";
    private static final int ALL_RIGHTEOUS_PRESTIGE_REWARD = 4;
    private static final int BORROW_PARTNER_LIMIT = 2;
    private static final String STATUS_ACTIVE = "ACTIVE";

    private final GamePlayerMapper gamePlayerMapper;
    private final GameBossMapper gameBossMapper;
    private final PlayerPartnerMapper playerPartnerMapper;
    private final PartnerSkillMapper partnerSkillMapper;
    private final PlayerEffectStateMapper playerEffectStateMapper;
    private final MapCellMapper mapCellMapper;
    private final BossRewardChoiceService bossRewardChoiceService;

    public StarlightBossServiceImpl(GamePlayerMapper gamePlayerMapper,
                                    GameBossMapper gameBossMapper,
                                    PlayerPartnerMapper playerPartnerMapper,
                                    PartnerSkillMapper partnerSkillMapper,
                                    PlayerEffectStateMapper playerEffectStateMapper,
                                    MapCellMapper mapCellMapper,
                                    BossRewardChoiceService bossRewardChoiceService) {
        this.gamePlayerMapper = gamePlayerMapper;
        this.gameBossMapper = gameBossMapper;
        this.playerPartnerMapper = playerPartnerMapper;
        this.partnerSkillMapper = partnerSkillMapper;
        this.playerEffectStateMapper = playerEffectStateMapper;
        this.mapCellMapper = mapCellMapper;
        this.bossRewardChoiceService = bossRewardChoiceService;
    }

    @Override
    @Transactional
    public void applyPartnerDisableOnRelease(GameSession gameSession,
                                             GamePlayer sourcePlayer,
                                             GameBossDetail boss,
                                             List<String> logs) {
        for (GamePlayer player : gamePlayerMapper.selectByGameId(gameSession.getId())) {
            if (sourcePlayer != null && sourcePlayer.getId().equals(player.getId())) {
                continue;
            }
            if (playerPartnerMapper.countOwnedConsideredByGameAndPlayer(gameSession.getId(), player.getId()) <= 0) {
                continue;
            }
            if (playerEffectStateMapper.countActiveByTargetAndEffect(
                    gameSession.getId(),
                    player.getId(),
                    StarlightBossEffectIds.PARTNERS_DISABLED_STATE
            ) > 0) {
                continue;
            }

            PlayerEffectState effectState = new PlayerEffectState();
            effectState.setGameId(gameSession.getId());
            effectState.setSourcePlayerId(sourcePlayer == null ? null : sourcePlayer.getId());
            effectState.setTargetPlayerId(player.getId());
            effectState.setSourceItemId(null);
            effectState.setSpecialEffectId(StarlightBossEffectIds.PARTNERS_DISABLED_STATE);
            effectState.setStatus(STATUS_ACTIVE);
            effectState.setStartRound(safeRound(gameSession));
            effectState.setStartTurnSeq(safeTurnSeq(gameSession));
            effectState.setExpireRound(null);
            effectState.setExpireTurnSeq(null);
            effectState.setRemainingTriggerCount(null);
            playerEffectStateMapper.insert(effectState);
            addLog(logs, "星光众生平等：玩家" + player.getId() + "的伙伴暂时失效");
        }
    }

    @Override
    public int resolveRequiredRecoveredPlayers(GameSession gameSession, Long excludedPlayerId) {
        int affectedPlayers = playerEffectStateMapper.countActiveByGameAndEffect(
                gameSession.getId(),
                StarlightBossEffectIds.PARTNERS_DISABLED_STATE
        );
        if (affectedPlayers <= 0) {
            for (GamePlayer player : gamePlayerMapper.selectByGameId(gameSession.getId())) {
                if (excludedPlayerId != null && excludedPlayerId.equals(player.getId())) {
                    continue;
                }
                if (playerPartnerMapper.countOwnedConsideredByGameAndPlayer(gameSession.getId(), player.getId()) > 0) {
                    affectedPlayers++;
                }
            }
        }
        return Math.max(1, affectedPlayers);
    }

    @Override
    public void validateRegainIdentityChallenge(GameSession gameSession, GamePlayer gamePlayer) {
        if (playerEffectStateMapper.countActiveByTargetAndEffect(
                gameSession.getId(),
                gamePlayer.getId(),
                StarlightBossEffectIds.PARTNERS_DISABLED_STATE
        ) <= 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "你当前没有被星光封锁的伙伴需要找回个性");
        }
        MapCell currentCell = mapCellMapper.selectById(gamePlayer.getCurrentCellId());
        if (!hasInteractionTag(currentCell, REQUIRED_CELL_TAG)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "星光主线需要在平等镇进行");
        }
    }

    @Override
    @Transactional
    public void recoverIdentityAfterSuccess(GameSession gameSession, GamePlayer gamePlayer, List<String> effectLogs) {
        playerEffectStateMapper.consumeActiveByTargetAndEffect(
                gameSession.getId(),
                gamePlayer.getId(),
                StarlightBossEffectIds.PARTNERS_DISABLED_STATE
        );
        addLog(effectLogs, "星光主线：玩家" + gamePlayer.getId() + "找回个性，伙伴恢复生效");
    }

    @Override
    public boolean canBorrowDisabledPartnerSkills(GameSession gameSession, GamePlayer gamePlayer) {
        if (!isStarlightOwner(gameSession, gamePlayer)) {
            return false;
        }
        if (playerEffectStateMapper.countActiveByTargetAndEffectPrefix(
                gameSession.getId(),
                gamePlayer.getId(),
                StarlightBossEffectIds.BORROWED_PARTNER_PREFIX
        ) > 0) {
            return false;
        }
        return !availableDisabledPartners(gameSession, gamePlayer).isEmpty();
    }

    @Override
    @Transactional
    public String borrowDisabledPartnerSkills(GameSession gameSession,
                                              GamePlayer gamePlayer,
                                              List<Long> targetPlayerPartnerIds) {
        requireStarlightOwner(gameSession, gamePlayer);
        if (playerEffectStateMapper.countActiveByTargetAndEffectPrefix(
                gameSession.getId(),
                gamePlayer.getId(),
                StarlightBossEffectIds.BORROWED_PARTNER_PREFIX
        ) > 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "星光本回合已经借用过伙伴技能");
        }

        List<Long> normalizedIds = normalizeTargetPartnerIds(targetPlayerPartnerIds);
        Map<Long, DisabledPartner> availablePartners = availableDisabledPartners(gameSession, gamePlayer);
        List<DisabledPartner> selectedPartners = new ArrayList<>();
        for (Long playerPartnerId : normalizedIds) {
            DisabledPartner selected = availablePartners.get(playerPartnerId);
            if (selected == null) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "只能选择被星光封锁玩家的有效伙伴");
            }
            selectedPartners.add(selected);
        }

        Set<String> borrowedEffectIds = new LinkedHashSet<>();
        List<String> borrowedPartnerNames = new ArrayList<>();
        for (DisabledPartner selected : selectedPartners) {
            borrowedPartnerNames.add(selected.detail().getPartnerName());
            insertBorrowedPartnerMarker(gameSession, gamePlayer, selected);
            for (PartnerSkillEffect skillEffect : partnerSkillMapper.selectEnabledEffectsByPartnerId(selected.detail().getPartnerId())) {
                if (isUsableEffectId(skillEffect.getEffectId())) {
                    borrowedEffectIds.add(skillEffect.getEffectId());
                    insertBorrowedSkillEffect(gameSession, gamePlayer, selected, skillEffect.getEffectId());
                }
            }
        }

        if (borrowedEffectIds.isEmpty()) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "选择的伙伴没有可借用的已实现技能");
        }

        return "星光剥夺可爱标志：从" + String.join("、", borrowedPartnerNames)
                + "借用了" + borrowedEffectIds.size() + "个技能，本回合有效";
    }

    @Override
    @Transactional
    public void clearBorrowedPartnerSkills(GameSession gameSession, GamePlayer gamePlayer) {
        if (gameSession == null || gamePlayer == null) {
            return;
        }
        playerEffectStateMapper.consumeActiveByTargetAndEffectPrefix(
                gameSession.getId(),
                gamePlayer.getId(),
                StarlightBossEffectIds.BORROWED_PARTNER_PREFIX
        );
        playerEffectStateMapper.consumeActiveByTargetAndEffectPrefix(
                gameSession.getId(),
                gamePlayer.getId(),
                StarlightBossEffectIds.BORROWED_PARTNER_SKILL_PREFIX
        );
    }

    @Override
    @Transactional
    public int applyDefeatRewards(GameSession gameSession,
                                  GamePlayer challenger,
                                  GameBossDetail bossDetail,
                                  List<Long> topProgressPlayerIds,
                                  List<String> effectLogs) {
        int challengerReward = 0;
        for (GamePlayer player : gamePlayerMapper.selectByGameId(gameSession.getId())) {
            if (isBossOwner(bossDetail, player)) {
                continue;
            }
            int reward = ALL_RIGHTEOUS_PRESTIGE_REWARD;
            if (player.getId().equals(challenger.getId())) {
                challengerReward += reward;
            } else {
                int prestigeBefore = player.getPrestige() == null ? 0 : player.getPrestige();
                gamePlayerMapper.updatePrestige(player.getId(), prestigeBefore + reward);
            }
            addLog(effectLogs, "星光击败奖励：玩家" + player.getId() + "获得" + reward + "声望");
        }
        createTopProgressRewardChoices(gameSession, bossDetail, topProgressPlayerIds, effectLogs);
        return challengerReward;
    }

    private GameBossDetail requireStarlightOwner(GameSession gameSession, GamePlayer gamePlayer) {
        GameBossDetail activeBoss = gameBossMapper.selectActiveDetailForGame(gameSession.getId(), null);
        if (activeBoss == null
                || !BOSS_CODE.equals(activeBoss.getBossCode())
                || !BossConstants.BOSS_STATUS_ACTIVE.equals(activeBoss.getStatus())
                || activeBoss.getReleasedByPlayerId() == null
                || !activeBoss.getReleasedByPlayerId().equals(gamePlayer.getId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "只有释放星光的玩家可以使用剥夺可爱标志");
        }
        return activeBoss;
    }

    private boolean isStarlightOwner(GameSession gameSession, GamePlayer gamePlayer) {
        if (gameSession == null || gamePlayer == null) {
            return false;
        }
        GameBossDetail activeBoss = gameBossMapper.selectActiveDetailForGame(gameSession.getId(), null);
        return activeBoss != null
                && BOSS_CODE.equals(activeBoss.getBossCode())
                && BossConstants.BOSS_STATUS_ACTIVE.equals(activeBoss.getStatus())
                && activeBoss.getReleasedByPlayerId() != null
                && activeBoss.getReleasedByPlayerId().equals(gamePlayer.getId());
    }

    private Map<Long, DisabledPartner> availableDisabledPartners(GameSession gameSession, GamePlayer bossOwner) {
        Map<Long, DisabledPartner> partners = new LinkedHashMap<>();
        for (GamePlayer player : gamePlayerMapper.selectByGameId(gameSession.getId())) {
            if (bossOwner.getId().equals(player.getId())) {
                continue;
            }
            if (playerEffectStateMapper.countActiveByTargetAndEffect(
                    gameSession.getId(),
                    player.getId(),
                    StarlightBossEffectIds.PARTNERS_DISABLED_STATE
            ) <= 0) {
                continue;
            }
            Map<Long, PlayerPartnerDetail> detailsById = detailsByPlayerPartnerId(
                    playerPartnerMapper.selectDetailsByGameAndPlayer(gameSession.getId(), player.getId())
            );
            for (PlayerPartnerDetail detail : detailsById.values()) {
                if (!STATUS_ACTIVE.equals(detail.getStatus())) {
                    continue;
                }
                PlayerPartner playerPartner = playerPartnerMapper.selectOwnedById(
                        gameSession.getId(),
                        player.getId(),
                        detail.getPlayerPartnerId()
                );
                if (playerPartner != null && STATUS_ACTIVE.equals(playerPartner.getStatus())) {
                    partners.put(detail.getPlayerPartnerId(), new DisabledPartner(player, playerPartner, detail));
                }
            }
        }
        return partners;
    }

    private Map<Long, PlayerPartnerDetail> detailsByPlayerPartnerId(List<PlayerPartnerDetail> details) {
        Map<Long, PlayerPartnerDetail> result = new LinkedHashMap<>();
        if (details == null) {
            return result;
        }
        for (PlayerPartnerDetail detail : details) {
            if (detail.getPlayerPartnerId() != null) {
                result.put(detail.getPlayerPartnerId(), detail);
            }
        }
        return result;
    }

    private List<Long> normalizeTargetPartnerIds(List<Long> targetPlayerPartnerIds) {
        if (targetPlayerPartnerIds == null || targetPlayerPartnerIds.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "targetPlayerPartnerIds is required");
        }
        LinkedHashSet<Long> uniqueIds = new LinkedHashSet<>();
        for (Long id : targetPlayerPartnerIds) {
            if (id == null) {
                continue;
            }
            uniqueIds.add(id);
        }
        if (uniqueIds.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "targetPlayerPartnerIds is required");
        }
        if (uniqueIds.size() > BORROW_PARTNER_LIMIT) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "星光一次最多选择两个失效伙伴");
        }
        return new ArrayList<>(uniqueIds);
    }

    private void insertBorrowedPartnerMarker(GameSession gameSession, GamePlayer gamePlayer, DisabledPartner selected) {
        PlayerEffectState effectState = baseBorrowedEffectState(
                gameSession,
                gamePlayer,
                selected,
                StarlightBossEffectIds.BORROWED_PARTNER_PREFIX + selected.detail().getPartnerCode()
        );
        playerEffectStateMapper.insert(effectState);
    }

    private void insertBorrowedSkillEffect(GameSession gameSession,
                                           GamePlayer gamePlayer,
                                           DisabledPartner selected,
                                           String effectId) {
        PlayerEffectState effectState = baseBorrowedEffectState(
                gameSession,
                gamePlayer,
                selected,
                StarlightBossEffectIds.BORROWED_PARTNER_SKILL_PREFIX + effectId
        );
        playerEffectStateMapper.insert(effectState);
    }

    private PlayerEffectState baseBorrowedEffectState(GameSession gameSession,
                                                      GamePlayer gamePlayer,
                                                      DisabledPartner selected,
                                                      String effectId) {
        PlayerEffectState effectState = new PlayerEffectState();
        effectState.setGameId(gameSession.getId());
        effectState.setSourcePlayerId(selected.owner().getId());
        effectState.setTargetPlayerId(gamePlayer.getId());
        effectState.setSourceItemId(selected.playerPartner().getId());
        effectState.setSpecialEffectId(effectId);
        effectState.setStatus(STATUS_ACTIVE);
        effectState.setStartRound(safeRound(gameSession));
        effectState.setStartTurnSeq(safeTurnSeq(gameSession));
        effectState.setExpireRound(null);
        effectState.setExpireTurnSeq(safeTurnSeq(gameSession));
        effectState.setRemainingTriggerCount(null);
        return effectState;
    }

    private boolean isUsableEffectId(String effectId) {
        return effectId != null && !effectId.isBlank() && !effectId.startsWith("TODO_PARTNER_SKILL_");
    }

    private void createTopProgressRewardChoices(GameSession gameSession,
                                                GameBossDetail bossDetail,
                                                List<Long> topProgressPlayerIds,
                                                List<String> effectLogs) {
        if (topProgressPlayerIds == null || topProgressPlayerIds.isEmpty()) {
            return;
        }
        for (Long playerId : topProgressPlayerIds) {
            if (playerId == null || isBossOwnerId(bossDetail, playerId)) {
                continue;
            }
            bossRewardChoiceService.createRandomPartnerOrPrestigeChoice(
                    gameSession,
                    bossDetail.getId(),
                    playerId,
                    1,
                    effectLogs
            );
        }
    }

    private boolean hasInteractionTag(MapCell cell, String expectedTag) {
        if (cell == null || cell.getInteractionTags() == null || cell.getInteractionTags().isBlank()) {
            return false;
        }
        String[] tags = cell.getInteractionTags().split(",");
        for (String tag : tags) {
            if (expectedTag.equals(tag.trim())) {
                return true;
            }
        }
        return false;
    }

    private boolean isBossOwner(GameBossDetail bossDetail, GamePlayer player) {
        return bossDetail.getReleasedByPlayerId() != null
                && bossDetail.getReleasedByPlayerId().equals(player.getId());
    }

    private boolean isBossOwnerId(GameBossDetail bossDetail, Long playerId) {
        return bossDetail.getReleasedByPlayerId() != null
                && bossDetail.getReleasedByPlayerId().equals(playerId);
    }

    private int safeRound(GameSession gameSession) {
        return gameSession.getCurrentRound() == null ? 1 : gameSession.getCurrentRound();
    }

    private long safeTurnSeq(GameSession gameSession) {
        return gameSession.getCurrentTurnSeq() == null ? 1L : gameSession.getCurrentTurnSeq();
    }

    private void addLog(List<String> logs, String message) {
        if (logs != null && message != null && !message.isBlank()) {
            logs.add(message);
        }
    }

    private record DisabledPartner(GamePlayer owner, PlayerPartner playerPartner, PlayerPartnerDetail detail) {
    }
}
