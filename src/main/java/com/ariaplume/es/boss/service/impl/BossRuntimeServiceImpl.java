package com.ariaplume.es.boss.service.impl;

import com.ariaplume.es.boss.constant.BossConstants;
import com.ariaplume.es.boss.effect.BossEffectService;
import com.ariaplume.es.boss.entity.BossConfig;
import com.ariaplume.es.boss.entity.GameBoss;
import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.boss.faction.BossFactionService;
import com.ariaplume.es.boss.mainquest.BossMainQuestContext;
import com.ariaplume.es.boss.mainquest.BossMainQuestRegistry;
import com.ariaplume.es.boss.mainquest.BossMainQuestRule;
import com.ariaplume.es.boss.mapper.BossConfigMapper;
import com.ariaplume.es.boss.mapper.GameBossMapper;
import com.ariaplume.es.boss.service.BossRuntimeService;
import com.ariaplume.es.boss.service.BossRewardChoiceService;
import com.ariaplume.es.boss.service.ChrysalisService;
import com.ariaplume.es.boss.service.SombraService;
import com.ariaplume.es.boss.service.StarlightBossService;
import com.ariaplume.es.boss.service.TirekService;
import com.ariaplume.es.boss.service.result.BossProgressActionResult;
import com.ariaplume.es.boss.service.result.BossReleaseResult;
import com.ariaplume.es.boss.service.result.SombraDefeatRewardResult;
import com.ariaplume.es.boss.vo.BossProgressResultVO;
import com.ariaplume.es.boss.vo.GameBossListResponse;
import com.ariaplume.es.boss.vo.GameBossVO;
import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.rule.check.GameCheckService;
import com.ariaplume.es.rule.check.constant.CheckConstants;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import com.ariaplume.es.rule.check.util.CheckPayloadOptions;
import com.ariaplume.es.rule.check.vo.GameCheckResult;
import com.ariaplume.es.game.vo.CheckLogVO;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.shop.entity.PlayerItem;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class BossRuntimeServiceImpl implements BossRuntimeService {

    private static final int DEFAULT_BOSS_REQUIRED_PROGRESS = 1;
    private static final int DEFAULT_BOSS_CHECK_DIFFICULTY = 7;
    private static final String DEFAULT_BOSS_CHECK_ATTRIBUTE = "SOCIAL";
    private static final String PROGRESS_MARKER_TYPE_ATTRIBUTE = "ATTRIBUTE";
    private static final String PROGRESS_MARKER_TYPE_ITEM = "ITEM";
    private static final String PROGRESS_MARKER_TYPE_PLAYER = "PLAYER";
    private static final String PAYLOAD_PLAYER_ITEM_ID = "playerItemId";
    private static final String BOSS_CODE_NIGHTMARE_MOON = "NIGHTMARE_MOON";
    private static final String BOSS_CODE_DISCORD = "DISCORD";
    private static final String BOSS_CODE_SOMBRA = "KING_SOMBRA";
    private static final String BOSS_CODE_CHRYSALIS = "QUEEN_CHRYSALIS";
    private static final String BOSS_CODE_TIREK = "LORD_TIREK";
    private static final String BOSS_CODE_SHADOW_LOCK = "SHADOW_LOCK";
    private static final String BOSS_CODE_STARLIGHT = "STARLIGHT_GLIMMER_BOSS";
    private static final int NIGHTMARE_ALL_RIGHTEOUS_PRESTIGE_REWARD = 3;
    private static final int NIGHTMARE_TOP_PROGRESS_PRESTIGE_REWARD = 0;
    private static final int DISCORD_ALL_RIGHTEOUS_PRESTIGE_REWARD = 3;
    private static final int SHADOW_LOCK_ALL_RIGHTEOUS_PRESTIGE_REWARD = 3;
    private static final Set<String> ALLOWED_ATTRIBUTES = Set.of(
            "STRENGTH",
            "SPEED",
            "SOCIAL",
            "MAGIC",
            "CHARM",
            "MIND"
    );

    private final SecureRandom secureRandom = new SecureRandom();
    private final BossConfigMapper bossConfigMapper;
    private final GameBossMapper gameBossMapper;
    private final GameSessionMapper gameSessionMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final CharacterConfigMapper characterConfigMapper;
    private final GameCheckService gameCheckService;
    private final BossEffectService bossEffectService;
    private final BossMainQuestRegistry bossMainQuestRegistry;
    private final BossFactionService bossFactionService;
    private final PlayerItemMapper playerItemMapper;
    private final SombraService sombraService;
    private final ChrysalisService chrysalisService;
    private final TirekService tirekService;
    private final StarlightBossService starlightBossService;
    private final BossRewardChoiceService bossRewardChoiceService;

    public BossRuntimeServiceImpl(BossConfigMapper bossConfigMapper,
                                  GameBossMapper gameBossMapper,
                                  GameSessionMapper gameSessionMapper,
                                  GamePlayerMapper gamePlayerMapper,
                                  CharacterConfigMapper characterConfigMapper,
                                  GameCheckService gameCheckService,
                                  BossEffectService bossEffectService,
                                  BossMainQuestRegistry bossMainQuestRegistry,
                                  BossFactionService bossFactionService,
                                  PlayerItemMapper playerItemMapper,
                                  SombraService sombraService,
                                  ChrysalisService chrysalisService,
                                  TirekService tirekService,
                                  StarlightBossService starlightBossService,
                                  BossRewardChoiceService bossRewardChoiceService) {
        this.bossConfigMapper = bossConfigMapper;
        this.gameBossMapper = gameBossMapper;
        this.gameSessionMapper = gameSessionMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.characterConfigMapper = characterConfigMapper;
        this.gameCheckService = gameCheckService;
        this.bossEffectService = bossEffectService;
        this.bossMainQuestRegistry = bossMainQuestRegistry;
        this.bossFactionService = bossFactionService;
        this.playerItemMapper = playerItemMapper;
        this.sombraService = sombraService;
        this.chrysalisService = chrysalisService;
        this.tirekService = tirekService;
        this.starlightBossService = starlightBossService;
        this.bossRewardChoiceService = bossRewardChoiceService;
    }

    @Override
    @Transactional
    public GameBossVO releaseBoss(Long gameId,
                                  Long bossId,
                                  Long releasedByPlayerId,
                                  Long sourceInvestigationCardId) {
        GameSession gameSession = gameSessionMapper.selectById(gameId);
        GamePlayer gamePlayer = gamePlayerMapper.selectById(releasedByPlayerId);
        return releaseBoss(gameSession, gamePlayer, bossId, sourceInvestigationCardId, new ArrayList<>());
    }

    @Override
    @Transactional
    public GameBossVO releaseBoss(GameSession gameSession,
                                  GamePlayer gamePlayer,
                                  Long bossId,
                                  Long sourceInvestigationCardId,
                                  List<String> logs) {
        return releaseBossResult(gameSession, gamePlayer, bossId, sourceInvestigationCardId, logs).boss();
    }

    @Override
    @Transactional
    public BossReleaseResult releaseBossResult(
            GameSession gameSession, GamePlayer gamePlayer, Long bossId,
            Long sourceInvestigationCardId, List<String> logs) {
        BossConfig bossConfig = bossConfigMapper.selectById(bossId);
        if (bossConfig == null || bossConfig.getEnabled() == null || bossConfig.getEnabled() != 1) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "反派配置无效");
        }

        GameBoss existingBoss = gameBossMapper.selectByGameAndBoss(gameSession.getId(), bossId);
        if (existingBoss != null) {
            GameBossDetail existingDetail = gameBossMapper.selectDetailById(existingBoss.getId());
            if (existingDetail == null) throw new IllegalStateException("已有反派实例详情缺失");
            return new BossReleaseResult(toVO(existingDetail), false);
        }

        BossMainQuestRule mainQuestRule = bossMainQuestRegistry.resolveRule(
                bossConfig.getMainQuestType(),
                new BossMainQuestContext(gameSession, gamePlayer, bossConfig, null, null, logs),
                new BossMainQuestRule(DEFAULT_BOSS_CHECK_DIFFICULTY, DEFAULT_BOSS_REQUIRED_PROGRESS)
        );
        GameBoss gameBoss = new GameBoss();
        gameBoss.setGameId(gameSession.getId());
        gameBoss.setBossId(bossId);
        gameBoss.setReleasedByPlayerId(gamePlayer == null ? null : gamePlayer.getId());
        gameBoss.setSourceInvestigationCardId(sourceInvestigationCardId);
        gameBoss.setStatus(BossConstants.BOSS_STATUS_ACTIVE);
        gameBoss.setRequiredProgress(mainQuestRule.getRequiredProgress());
        if (gameBossMapper.insert(gameBoss) != 1 || gameBoss.getId() == null) {
            throw new IllegalStateException("反派释放插入失败或未生成实例身份");
        }

        GameBossDetail releasedBoss = gameBossMapper.selectDetailById(gameBoss.getId());
        if (releasedBoss == null || !gameSession.getId().equals(releasedBoss.getGameId())
                || !bossId.equals(releasedBoss.getBossId())) {
            throw new IllegalStateException("反派释放实例未正确落库");
        }
        if (gameSession != null && gamePlayer != null && releasedBoss != null) {
            bossEffectService.executeReleaseEffects(gameSession, gamePlayer, releasedBoss, logs);
        }
        GameBossDetail finalBoss = gameBossMapper.selectDetailById(gameBoss.getId());
        if (finalBoss == null) throw new IllegalStateException("反派即时效果执行后实例缺失");
        return new BossReleaseResult(toVO(finalBoss), true);
    }

    @Override
    public GameBossListResponse getGameBosses(Long gameId, Long currentUserId) {
        if (gameSessionMapper.selectById(gameId) == null) {
            throw new BusinessException(ErrorCode.GAME_NOT_FOUND);
        }
        if (gamePlayerMapper.selectByGameIdAndUserId(gameId, currentUserId) == null) {
            throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED, "无权查看当前游戏的反派");
        }

        List<GameBossVO> bossViews = new ArrayList<>();
        for (GameBossDetail detail : gameBossMapper.selectDetailsByGame(gameId)) {
            bossViews.add(toVO(detail));
        }
        return new GameBossListResponse(gameId, bossViews);
    }

    @Override
    public boolean hasActiveBoss(Long gameId) {
        return gameBossMapper.countActiveByGame(gameId) > 0;
    }

    @Override
    public boolean hasChallengeableActiveBoss(Long gameId, Long playerId) {
        return gameBossMapper.countActiveChallengeableByGameAndPlayer(gameId, playerId) > 0;
    }

    @Override
    public boolean activeBossProgressRequiresFullSocial(Long gameId, Long playerId) {
        GameSession gameSession = gameSessionMapper.selectById(gameId);
        GamePlayer gamePlayer = gamePlayerMapper.selectById(playerId);
        if (gameSession == null || gamePlayer == null) {
            return true;
        }
        GameBossDetail activeBoss = gameBossMapper.selectActiveDetailForGame(gameId, null);
        if (activeBoss == null || bossFactionService.isBossOwner(activeBoss, gamePlayer)) {
            return true;
        }
        BossConfig bossConfig = bossConfigMapper.selectById(activeBoss.getBossId());
        BossMainQuestRule mainQuestRule = bossMainQuestRegistry.resolveRule(
                activeBoss.getMainQuestType(),
                new BossMainQuestContext(gameSession, gamePlayer, bossConfig, null, null, null),
                new BossMainQuestRule(DEFAULT_BOSS_CHECK_DIFFICULTY, resolveRequiredProgress(activeBoss))
        );
        return mainQuestRule.isRequireFullSocial();
    }

    @Override
    @Transactional
    public BossProgressActionResult submitBossProgress(GameSession gameSession,
                                                       GamePlayer gamePlayer,
                                                       Long stateVersion,
                                                       Map<String, Object> payload) {
        List<String> effectLogs = new ArrayList<>();
        GameBossDetail activeBoss = gameBossMapper.selectActiveDetailForGame(
                gameSession.getId(),
                resolveOptionalGameBossId(payload)
        );
        if (activeBoss == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "当前没有可挑战的反派");
        }
        bossFactionService.requireBossChallenger(activeBoss, gamePlayer);

        CharacterConfig characterConfig = characterConfigMapper.selectById(gamePlayer.getInitialCharacterId());
        if (characterConfig == null) {
            throw new BusinessException(ErrorCode.CHARACTER_NOT_FOUND);
        }

        String attributeType = resolveAttributeType(payload);
        BossConfig bossConfig = bossConfigMapper.selectById(activeBoss.getBossId());
        BossMainQuestRule mainQuestRule = bossMainQuestRegistry.resolveRule(
                activeBoss.getMainQuestType(),
                new BossMainQuestContext(gameSession, gamePlayer, bossConfig, activeBoss, payload, effectLogs),
                new BossMainQuestRule(DEFAULT_BOSS_CHECK_DIFFICULTY, resolveRequiredProgress(activeBoss))
        );
        int maxSocial = characterConfig.getAttrSocial() == null ? 0 : characterConfig.getAttrSocial();
        if (mainQuestRule.isRequireFullSocial()
                && (gamePlayer.getCurrentSocialPoints() == null || !gamePlayer.getCurrentSocialPoints().equals(maxSocial))) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "社交点必须为满值");
        }
        int socialCost = resolveBossSocialCost(maxSocial, mainQuestRule);
        int currentSocial = gamePlayer.getCurrentSocialPoints() == null ? 0 : gamePlayer.getCurrentSocialPoints();
        if (!mainQuestRule.isRequireFullSocial() && socialCost > currentSocial) {
            throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH, "社交点不足");
        }
        String progressMarkerType = resolveProgressMarkerType(mainQuestRule);
        String progressMarkerValue = resolveProgressMarkerValue(mainQuestRule, attributeType, gamePlayer, payload);
        if (progressMarkerType != null
                && gameBossMapper.countProgressMarker(activeBoss.getId(), progressMarkerType, progressMarkerValue) > 0) {
            throw new BusinessException(
                    ErrorCode.ACTION_NOT_AVAILABLE,
                    "该反派进度条件已完成：" + progressMarkerValue
            );
        }
        PlayerItem requiredHandItem = resolveRequiredHandItem(gameSession, gamePlayer, mainQuestRule);
        CheckLogVO bossCheckLog = null;
        if (isTirek(activeBoss)) {
            tirekService.validateAndConsumeSubmittedItem(gameSession, gamePlayer, activeBoss, payload, effectLogs);
        }
        GameCheckResult checkResult = null;
        boolean success = true;
        if (!mainQuestRule.isAutoSuccessWithoutCheck()) {
            boolean sweetiePaidRerollIfNeeded = CheckPayloadOptions.sweetiePaidRerollIfNeeded(payload)
                    && currentSocial >= socialCost + 1;
            checkResult = gameCheckService.performCheck(new GameCheckCommand(
                    gameSession.getId(),
                    gamePlayer.getId(),
                    gamePlayer.getInitialCharacterId(),
                    gamePlayer.getCurrentCellId(),
                    stateVersion,
                    CheckConstants.CHECK_SOURCE_BOSS_MAIN_QUEST,
                    attributeType,
                    mainQuestRule.getDifficulty(),
                    0
            ).withSweetiePaidRerollIfNeeded(sweetiePaidRerollIfNeeded));
            success = Boolean.TRUE.equals(checkResult.getCheckLog().getSuccess());
        }
        if (mainQuestRule.isOpposedCheck()) {
            bossCheckLog = performBossOpposedCheck(activeBoss, attributeType, checkResult.getCheckLog(), mainQuestRule);
            success = checkResult.getCheckLog().getFinalValue() > bossCheckLog.getFinalValue();
        }
        GamePlayer latestAfterCheck = gamePlayerMapper.selectById(gamePlayer.getId());
        int currentSocialAfterCheck = latestAfterCheck == null
                ? safeInt(gamePlayer.getCurrentSocialPoints())
                : safeInt(latestAfterCheck.getCurrentSocialPoints());
        int socialAfterAction = resolveSocialAfterBossAction(currentSocialAfterCheck, mainQuestRule, success);
        gamePlayerMapper.updateSocialPoints(gamePlayer.getId(), socialAfterAction);
        boolean defeated = false;
        int rewardPrestige = 0;
        int rewardCoins = 0;
        int prestigeBefore = gamePlayer.getPrestige() == null ? 0 : gamePlayer.getPrestige();
        int prestigeAfter = prestigeBefore;
        int coinsBefore = gamePlayer.getCoins() == null ? 0 : gamePlayer.getCoins();
        int coinsAfter = coinsBefore;
        int prestigeTransferAmount = 0;
        GameBossDetail latestBoss = activeBoss;
        List<Long> topProgressPlayerIds = List.of();

        if (mainQuestRule.isOpposedCheck()) {
            prestigeTransferAmount = transferOpposedPrestige(
                    activeBoss,
                    gamePlayer,
                    success,
                    mainQuestRule.getPrestigeTransferAmount()
            );
            prestigeAfter = success
                    ? prestigeBefore + prestigeTransferAmount
                    : prestigeBefore - prestigeTransferAmount;
        }

        if (success) {
            consumeRequiredItemIfNeeded(requiredHandItem, mainQuestRule, effectLogs);
            if (isStarlight(activeBoss)) {
                starlightBossService.recoverIdentityAfterSuccess(gameSession, gamePlayer, effectLogs);
            }
            if (progressMarkerType == null
                    || gameBossMapper.insertProgressMarker(
                    activeBoss.getId(),
                    gamePlayer.getId(),
                    progressMarkerType,
                    progressMarkerValue
            ) > 0) {
                gameBossMapper.incrementProgress(activeBoss.getId());
            }
            latestBoss = gameBossMapper.selectDetailById(activeBoss.getId());
            if (isProgressComplete(latestBoss)) {
                topProgressPlayerIds = gameBossMapper.selectTopProgressPlayerIds(activeBoss.getId());
                gameBossMapper.markDefeated(activeBoss.getId());
                latestBoss = gameBossMapper.selectDetailById(activeBoss.getId());
                defeated = true;
                if (isNightmareMoon(latestBoss)) {
                    rewardPrestige = applyNightmareMoonDefeatRewards(
                            gameSession,
                            gamePlayer,
                            latestBoss,
                            topProgressPlayerIds,
                            effectLogs
                    );
                    createTopProgressRewardChoices(gameSession, latestBoss, topProgressPlayerIds, effectLogs);
                    rewardCoins = 0;
                } else if (isSombra(latestBoss)) {
                    SombraDefeatRewardResult sombraRewards = sombraService.applyDefeatRewards(
                            gameSession,
                            gamePlayer,
                            latestBoss
                    );
                    rewardPrestige = sombraRewards.getChallengerPrestigeReward();
                    rewardCoins = sombraRewards.getChallengerCoinsReward();
                    if (sombraRewards.getLogs() != null) {
                        effectLogs.addAll(sombraRewards.getLogs());
                    }
                } else if (isDiscord(latestBoss)) {
                    rewardPrestige = applySharedRighteousBaseRewards(
                            gameSession,
                            gamePlayer,
                            latestBoss,
                            DISCORD_ALL_RIGHTEOUS_PRESTIGE_REWARD,
                            "无序",
                            effectLogs
                    );
                    rewardCoins = 0;
                } else if (isChrysalis(latestBoss)) {
                    rewardPrestige = chrysalisService.applyDefeatRewards(
                            gameSession,
                            gamePlayer,
                            latestBoss,
                            effectLogs
                    );
                    rewardCoins = 0;
                } else if (isTirek(latestBoss)) {
                    rewardPrestige = tirekService.applyDefeatRewards(
                            gameSession,
                            gamePlayer,
                            latestBoss,
                            topProgressPlayerIds,
                            effectLogs
                    );
                    rewardCoins = 0;
                } else if (isShadowLock(latestBoss)) {
                    rewardPrestige = applySharedRighteousProgressRewards(
                            gameSession,
                            gamePlayer,
                            latestBoss,
                            topProgressPlayerIds,
                            SHADOW_LOCK_ALL_RIGHTEOUS_PRESTIGE_REWARD,
                            "冥影",
                            effectLogs
                    );
                    rewardCoins = 0;
                } else if (isStarlight(latestBoss)) {
                    rewardPrestige = starlightBossService.applyDefeatRewards(
                            gameSession,
                            gamePlayer,
                            latestBoss,
                            topProgressPlayerIds,
                            effectLogs
                    );
                    rewardCoins = 0;
                } else {
                    rewardPrestige = resolveRewardPrestige(latestBoss);
                    rewardCoins = resolveRewardCoins(latestBoss);
                }
                prestigeAfter += rewardPrestige;
                coinsAfter = coinsBefore + rewardCoins;
                bossEffectService.executeDefeatEffects(gameSession, gamePlayer, latestBoss, payload, effectLogs);
            }
        }
        gamePlayerMapper.updateCoinsPrestigeAndSocialPoints(
                gamePlayer.getId(),
                coinsAfter,
                prestigeAfter,
                socialAfterAction
        );

        GameBossVO bossView = toVO(latestBoss);
        BossProgressResultVO bossProgress = new BossProgressResultVO(
                bossView,
                socialCost,
                socialAfterAction,
                success,
                defeated,
                rewardPrestige,
                rewardCoins,
                prestigeBefore,
                prestigeAfter,
                coinsBefore,
                coinsAfter,
                bossCheckLog,
                prestigeTransferAmount,
                effectLogs,
                checkResult == null ? null : checkResult.getCheckLog()
        );
        String resultType = defeated
                ? GameConstants.RESULT_TYPE_BOSS_DEFEATED
                : success
                ? GameConstants.RESULT_TYPE_BOSS_PROGRESS_SUCCESS
                : GameConstants.RESULT_TYPE_BOSS_PROGRESS_FAIL;
        String message = defeated
                ? buildBossDefeatedMessage(latestBoss.getBossName(), rewardPrestige, rewardCoins)
                : success
                ? buildBossProgressSuccessMessage(latestBoss.getBossName(), prestigeTransferAmount)
                : buildBossProgressFailMessage(latestBoss.getBossName(), prestigeTransferAmount);
        return new BossProgressActionResult(bossProgress, resultType, message, prestigeAfter, effectLogs);
    }

    private GameBossVO toVO(GameBossDetail detail) {
        if (detail == null) {
            return null;
        }
        return new GameBossVO(
                detail.getId(),
                detail.getBossId(),
                detail.getBossCode(),
                detail.getBossName(),
                detail.getReleasedByPlayerId(),
                detail.getSourceInvestigationCardId(),
                detail.getStatus(),
                detail.getProgressCount(),
                detail.getRequiredProgress(),
                detail.getConvertedPartnerId(),
                detail.getReleasedAt(),
                detail.getResolvedAt(),
                detail.getSuppressionSkill(),
                detail.getBenefitSkill(),
                detail.getAttrStrength(),
                detail.getAttrSpeed(),
                detail.getAttrSocial(),
                detail.getAttrMagic(),
                detail.getAttrCharm(),
                detail.getAttrMind(),
                detail.getMainQuestName(),
                detail.getMainQuestDescription(),
                detail.getRewardDescription(),
                detail.getReleaseCondition(),
                detail.getSuppressionEffectId(),
                detail.getBenefitEffectId(),
                detail.getMainQuestType(),
                detail.getDefeatRewardPrestige(),
                detail.getDefeatRewardCoins()
        );
    }

    private Long resolveOptionalGameBossId(Map<String, Object> payload) {
        if (payload == null || !payload.containsKey("gameBossId")) {
            return null;
        }

        Object rawGameBossId = payload.get("gameBossId");
        if (rawGameBossId instanceof Number number) {
            return number.longValue();
        }
        if (rawGameBossId instanceof String text && !text.isBlank()) {
            try {
                return Long.valueOf(text);
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "反派实例ID无效");
            }
        }
        return null;
    }

    private String resolveAttributeType(Map<String, Object> payload) {
        if (payload == null || !payload.containsKey("attributeType")) {
            return DEFAULT_BOSS_CHECK_ATTRIBUTE;
        }
        Object rawAttributeType = payload.get("attributeType");
        if (rawAttributeType instanceof String text && !text.isBlank()) {
            String attributeType = text.trim().toUpperCase();
            if (ALLOWED_ATTRIBUTES.contains(attributeType)) {
                return attributeType;
            }
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "判定属性无效");
    }

    private boolean isProgressComplete(GameBossDetail detail) {
        int progressCount = detail.getProgressCount() == null ? 0 : detail.getProgressCount();
        return progressCount >= resolveRequiredProgress(detail);
    }

    private int resolveRequiredProgress(GameBossDetail detail) {
        return detail.getRequiredProgress() == null
                ? DEFAULT_BOSS_REQUIRED_PROGRESS
                : detail.getRequiredProgress();
    }

    private int resolveRewardPrestige(GameBossDetail bossDetail) {
        return bossDetail.getDefeatRewardPrestige() == null ? 0 : bossDetail.getDefeatRewardPrestige();
    }

    private int resolveRewardCoins(GameBossDetail bossDetail) {
        return bossDetail.getDefeatRewardCoins() == null ? 0 : bossDetail.getDefeatRewardCoins();
    }

    private boolean isNightmareMoon(GameBossDetail bossDetail) {
        return bossDetail != null && BOSS_CODE_NIGHTMARE_MOON.equals(bossDetail.getBossCode());
    }

    private boolean isSombra(GameBossDetail bossDetail) {
        return bossDetail != null && BOSS_CODE_SOMBRA.equals(bossDetail.getBossCode());
    }

    private boolean isDiscord(GameBossDetail bossDetail) {
        return bossDetail != null && BOSS_CODE_DISCORD.equals(bossDetail.getBossCode());
    }

    private boolean isChrysalis(GameBossDetail bossDetail) {
        return bossDetail != null && BOSS_CODE_CHRYSALIS.equals(bossDetail.getBossCode());
    }

    private boolean isTirek(GameBossDetail bossDetail) {
        return bossDetail != null && BOSS_CODE_TIREK.equals(bossDetail.getBossCode());
    }

    private boolean isShadowLock(GameBossDetail bossDetail) {
        return bossDetail != null && BOSS_CODE_SHADOW_LOCK.equals(bossDetail.getBossCode());
    }

    private boolean isStarlight(GameBossDetail bossDetail) {
        return bossDetail != null && BOSS_CODE_STARLIGHT.equals(bossDetail.getBossCode());
    }

    private int applyNightmareMoonDefeatRewards(GameSession gameSession,
                                                GamePlayer challenger,
                                                GameBossDetail bossDetail,
                                                List<Long> topProgressPlayerIds,
                                                List<String> effectLogs) {
        int challengerReward = 0;
        for (GamePlayer player : gamePlayerMapper.selectByGameId(gameSession.getId())) {
            if (isBossOwner(bossDetail, player)) {
                continue;
            }

            int reward = NIGHTMARE_ALL_RIGHTEOUS_PRESTIGE_REWARD;
            if (topProgressPlayerIds.contains(player.getId())) {
                reward += NIGHTMARE_TOP_PROGRESS_PRESTIGE_REWARD;
            }

            if (player.getId().equals(challenger.getId())) {
                challengerReward += reward;
            } else {
                int prestigeBefore = player.getPrestige() == null ? 0 : player.getPrestige();
                gamePlayerMapper.updatePrestige(player.getId(), prestigeBefore + reward);
            }
            effectLogs.add("梦魇之月击败奖励：玩家" + player.getId() + "获得" + reward + "声望");
        }

        if (!topProgressPlayerIds.isEmpty()) {
            effectLogs.add("梦魇之月最多判定奖励：最高贡献者获得随机伙伴或4声望选择");
        }
        return challengerReward;
    }

    private int applySharedRighteousProgressRewards(GameSession gameSession,
                                                    GamePlayer challenger,
                                                    GameBossDetail bossDetail,
                                                    List<Long> topProgressPlayerIds,
                                                    int baseReward,
                                                    String bossName,
                                                    List<String> effectLogs) {
        int challengerReward = applySharedRighteousBaseRewards(
                gameSession,
                challenger,
                bossDetail,
                baseReward,
                bossName,
                effectLogs
        );
        createTopProgressRewardChoices(gameSession, bossDetail, topProgressPlayerIds, effectLogs);
        return challengerReward;
    }

    private int applySharedRighteousProgressRewards(GameSession gameSession,
                                                    GamePlayer challenger,
                                                    GameBossDetail bossDetail,
                                                    List<Long> topProgressPlayerIds,
                                                    int baseReward,
                                                    int topReward,
                                                    String bossName,
                                                    List<String> effectLogs) {
        int challengerReward = 0;
        for (GamePlayer player : gamePlayerMapper.selectByGameId(gameSession.getId())) {
            if (isBossOwner(bossDetail, player)) {
                continue;
            }

            int reward = baseReward;
            if (topProgressPlayerIds.contains(player.getId())) {
                reward += topReward;
            }
            if (player.getId().equals(challenger.getId())) {
                challengerReward += reward;
            } else {
                int prestigeBefore = player.getPrestige() == null ? 0 : player.getPrestige();
                gamePlayerMapper.updatePrestige(player.getId(), prestigeBefore + reward);
            }
            effectLogs.add(bossName + "击败奖励：玩家" + player.getId() + "获得" + reward + "声望");
        }
        return challengerReward;
    }

    private int applySharedRighteousBaseRewards(GameSession gameSession,
                                                GamePlayer challenger,
                                                GameBossDetail bossDetail,
                                                int baseReward,
                                                String bossName,
                                                List<String> effectLogs) {
        int challengerReward = 0;
        for (GamePlayer player : gamePlayerMapper.selectByGameId(gameSession.getId())) {
            if (isBossOwner(bossDetail, player)) {
                continue;
            }
            if (player.getId().equals(challenger.getId())) {
                challengerReward += baseReward;
            } else {
                int prestigeBefore = player.getPrestige() == null ? 0 : player.getPrestige();
                gamePlayerMapper.updatePrestige(player.getId(), prestigeBefore + baseReward);
            }
            effectLogs.add(bossName + "击败奖励：玩家" + player.getId() + "获得" + baseReward + "声望");
        }
        return challengerReward;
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

    private boolean isBossOwner(GameBossDetail bossDetail, GamePlayer player) {
        return bossDetail.getReleasedByPlayerId() != null
                && bossDetail.getReleasedByPlayerId().equals(player.getId());
    }

    private boolean isBossOwnerId(GameBossDetail bossDetail, Long playerId) {
        return bossDetail.getReleasedByPlayerId() != null
                && bossDetail.getReleasedByPlayerId().equals(playerId);
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private int resolveSocialAfterBossAction(int currentSocialPoints,
                                             BossMainQuestRule mainQuestRule,
                                             boolean success) {
        if (mainQuestRule.isConsumeFullSocialOnSubmit()
                || (mainQuestRule.isConsumeFullSocialOnFailure() && !success)) {
            return 0;
        }
        return Math.max(0, currentSocialPoints - mainQuestRule.getFixedSocialCost());
    }

    private int resolveBossSocialCost(int maxSocial, BossMainQuestRule mainQuestRule) {
        if (mainQuestRule.isRequireFullSocial() || mainQuestRule.isConsumeFullSocialOnSubmit()) {
            return maxSocial;
        }
        return mainQuestRule.getFixedSocialCost();
    }

    private String resolveProgressMarkerType(BossMainQuestRule mainQuestRule) {
        String markerType = mainQuestRule.getProgressMarkerType();
        if (markerType == null || markerType.isBlank()) {
            return null;
        }
        return markerType.trim().toUpperCase();
    }

    private String resolveProgressMarkerValue(BossMainQuestRule mainQuestRule,
                                              String attributeType,
                                              GamePlayer gamePlayer,
                                              Map<String, Object> payload) {
        String markerType = resolveProgressMarkerType(mainQuestRule);
        if (markerType == null) {
            return null;
        }

        if (PROGRESS_MARKER_TYPE_ATTRIBUTE.equals(markerType)) {
            return attributeType;
        }
        if (PROGRESS_MARKER_TYPE_PLAYER.equals(markerType)) {
            return String.valueOf(gamePlayer.getId());
        }
        if (PROGRESS_MARKER_TYPE_ITEM.equals(markerType)) {
            return String.valueOf(resolveRequiredLong(payload, PAYLOAD_PLAYER_ITEM_ID));
        }

        String markerValue = mainQuestRule.getProgressMarkerValue();
        if (markerValue == null || markerValue.isBlank()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "反派进度标记值不能为空");
        }
        return markerValue.trim().toUpperCase();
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
                throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid " + key);
            }
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid " + key);
    }

    private PlayerItem resolveRequiredHandItem(GameSession gameSession,
                                               GamePlayer gamePlayer,
                                               BossMainQuestRule mainQuestRule) {
        String requiredEffectId = mainQuestRule.getRequiredHandItemSpecialEffectId();
        if (requiredEffectId == null || requiredEffectId.isBlank()) {
            return null;
        }
        PlayerItem playerItem = playerItemMapper.selectHandItemBySpecialEffect(
                gameSession.getId(),
                gamePlayer.getId(),
                requiredEffectId.trim(),
                null
        );
        if (playerItem == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "需要先持有对应道具才能挑战该反派");
        }
        return playerItem;
    }

    private void consumeRequiredItemIfNeeded(PlayerItem requiredHandItem,
                                             BossMainQuestRule mainQuestRule,
                                             List<String> effectLogs) {
        if (requiredHandItem == null || !mainQuestRule.isConsumeRequiredItemOnSuccess()) {
            return;
        }
        playerItemMapper.updateLocation(requiredHandItem.getId(), ItemConstants.ITEM_LOCATION_USED);
        effectLogs.add("已消耗挑战所需道具");
    }

    private CheckLogVO performBossOpposedCheck(GameBossDetail boss,
                                               String attributeType,
                                               CheckLogVO playerCheckLog,
                                               BossMainQuestRule mainQuestRule) {
        int dice = secureRandom.nextInt(6) + 1;
        int attributeValue = resolveBossAttributeValue(boss, attributeType, mainQuestRule.getBossAttributeFallbackValue());
        int finalValue = dice + attributeValue;
        boolean bossWins = finalValue >= playerCheckLog.getFinalValue();
        return new CheckLogVO(
                dice,
                attributeType,
                attributeValue,
                0,
                finalValue,
                playerCheckLog.getFinalValue(),
                bossWins
        );
    }

    private int resolveBossAttributeValue(GameBossDetail boss, String attributeType, int fallbackValue) {
        String rawValue = switch (attributeType) {
            case "STRENGTH" -> boss.getAttrStrength();
            case "SPEED" -> boss.getAttrSpeed();
            case "SOCIAL" -> boss.getAttrSocial();
            case "MAGIC" -> boss.getAttrMagic();
            case "CHARM" -> boss.getAttrCharm();
            case "MIND" -> boss.getAttrMind();
            default -> null;
        };
        if (rawValue == null || rawValue.isBlank()) {
            return fallbackValue;
        }
        try {
            return Integer.parseInt(rawValue.trim());
        } catch (NumberFormatException e) {
            return fallbackValue;
        }
    }

    private int transferOpposedPrestige(GameBossDetail boss,
                                        GamePlayer challenger,
                                        boolean challengerWon,
                                        int requestedAmount) {
        if (requestedAmount <= 0 || boss.getReleasedByPlayerId() == null) {
            return 0;
        }
        if (boss.getReleasedByPlayerId().equals(challenger.getId())) {
            return 0;
        }

        GamePlayer bossOwner = gamePlayerMapper.selectById(boss.getReleasedByPlayerId());
        if (bossOwner == null || !challenger.getGameId().equals(bossOwner.getGameId())) {
            return 0;
        }

        int ownerPrestige = bossOwner.getPrestige() == null ? 0 : bossOwner.getPrestige();
        int challengerPrestige = challenger.getPrestige() == null ? 0 : challenger.getPrestige();
        if (challengerWon) {
            int transferAmount = Math.min(ownerPrestige, requestedAmount);
            if (transferAmount > 0) {
                gamePlayerMapper.updatePrestige(bossOwner.getId(), ownerPrestige - transferAmount);
            }
            return transferAmount;
        }

        int transferAmount = Math.min(challengerPrestige, requestedAmount);
        if (transferAmount > 0) {
            gamePlayerMapper.updatePrestige(bossOwner.getId(), ownerPrestige + transferAmount);
        }
        return transferAmount;
    }

    private String buildBossDefeatedMessage(String bossName, int rewardPrestige, int rewardCoins) {
        StringBuilder message = new StringBuilder("已击败反派：").append(bossName);
        if (rewardPrestige > 0) {
            message.append("，获得").append(rewardPrestige).append("声望");
        }
        if (rewardCoins > 0) {
            message.append("，获得").append(rewardCoins).append("金币");
        }
        if (rewardPrestige <= 0 && rewardCoins <= 0) {
            message.append("，暂无数值奖励");
        }
        return message.toString();
    }

    private String buildBossProgressSuccessMessage(String bossName, int prestigeTransferAmount) {
        StringBuilder message = new StringBuilder("挑战成功，反派进度推进：").append(bossName);
        if (prestigeTransferAmount > 0) {
            message.append("，从反派阵营获得").append(prestigeTransferAmount).append("声望");
        }
        return message.toString();
    }

    private String buildBossProgressFailMessage(String bossName, int prestigeTransferAmount) {
        StringBuilder message = new StringBuilder("挑战失败：").append(bossName);
        if (prestigeTransferAmount > 0) {
            message.append("，失去").append(prestigeTransferAmount).append("声望给反派阵营");
        }
        return message.toString();
    }
}
