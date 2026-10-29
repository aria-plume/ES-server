package com.ariaplume.es.boss.service.impl;

import com.ariaplume.es.boss.constant.ChrysalisEffectIds;
import com.ariaplume.es.boss.constant.BossRewardEffectIds;
import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.boss.entity.GameBossPendingEffect;
import com.ariaplume.es.boss.entity.GameBossRuntimeMarker;
import com.ariaplume.es.boss.mapper.GameBossMapper;
import com.ariaplume.es.boss.mapper.GameBossPendingEffectMapper;
import com.ariaplume.es.boss.service.BossRewardChoiceService;
import com.ariaplume.es.boss.service.ChrysalisService;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.partner.constant.PartnerConstants;
import com.ariaplume.es.partner.entity.GamePartnerCard;
import com.ariaplume.es.partner.entity.PartnerConfig;
import com.ariaplume.es.partner.entity.PlayerPartner;
import com.ariaplume.es.partner.mapper.GamePartnerCardMapper;
import com.ariaplume.es.partner.mapper.PartnerConfigMapper;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import com.ariaplume.es.partner.mapper.PlayerPartnerOfferMapper;
import com.ariaplume.es.partner.service.PartnerRecruitConditionService;
import com.ariaplume.es.partner.service.PartnerSkillRuleService;
import com.ariaplume.es.partner.service.intercept.PartnerRecruitInterceptionService;
import com.ariaplume.es.partner.service.result.PartnerOfferRecruitResult;
import com.ariaplume.es.partner.service.result.PartnerRecruitCostResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ChrysalisServiceImpl implements ChrysalisService, PartnerRecruitInterceptionService {

    private static final String BOSS_CODE = "QUEEN_CHRYSALIS";
    private static final String PARTNER_SHINING_ARMOR = "SHINING_ARMOR";
    private static final String PARTNER_CADANCE = "PRINCESS_CADANCE";
    private static final int MAX_INFILTRATED_PARTNERS = 3;
    private static final int ALL_RIGHTEOUS_PRESTIGE_REWARD = 2;
    private static final int INTERCEPTION_PRESTIGE_REWARD = 4;
    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_RESOLVED = "RESOLVED";
    private static final String DECISION_PARTNER = "PARTNER";

    private final GameBossMapper gameBossMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final PartnerConfigMapper partnerConfigMapper;
    private final PlayerPartnerMapper playerPartnerMapper;
    private final GamePartnerCardMapper gamePartnerCardMapper;
    private final PlayerPartnerOfferMapper playerPartnerOfferMapper;
    private final PartnerRecruitConditionService partnerRecruitConditionService;
    private final BossRewardChoiceService bossRewardChoiceService;
    private final GameBossPendingEffectMapper gameBossPendingEffectMapper;
    private final PartnerSkillRuleService partnerSkillRuleService;

    public ChrysalisServiceImpl(GameBossMapper gameBossMapper,
                                GamePlayerMapper gamePlayerMapper,
                                PartnerConfigMapper partnerConfigMapper,
                                PlayerPartnerMapper playerPartnerMapper,
                                GamePartnerCardMapper gamePartnerCardMapper,
                                PlayerPartnerOfferMapper playerPartnerOfferMapper,
                                PartnerRecruitConditionService partnerRecruitConditionService,
                                BossRewardChoiceService bossRewardChoiceService,
                                GameBossPendingEffectMapper gameBossPendingEffectMapper,
                                PartnerSkillRuleService partnerSkillRuleService) {
        this.gameBossMapper = gameBossMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.partnerConfigMapper = partnerConfigMapper;
        this.playerPartnerMapper = playerPartnerMapper;
        this.gamePartnerCardMapper = gamePartnerCardMapper;
        this.playerPartnerOfferMapper = playerPartnerOfferMapper;
        this.partnerRecruitConditionService = partnerRecruitConditionService;
        this.bossRewardChoiceService = bossRewardChoiceService;
        this.gameBossPendingEffectMapper = gameBossPendingEffectMapper;
        this.partnerSkillRuleService = partnerSkillRuleService;
    }

    @Override
    public boolean canSetPartnerInfiltration(GameSession gameSession, GamePlayer gamePlayer) {
        GameBossDetail chrysalis = selectActiveChrysalis(gameSession);
        return chrysalis != null
                && gamePlayer != null
                && chrysalis.getReleasedByPlayerId() != null
                && chrysalis.getReleasedByPlayerId().equals(gamePlayer.getId());
    }

    @Override
    @Transactional
    public String setPartnerInfiltration(GameSession gameSession, GamePlayer gamePlayer, List<Long> partnerIds) {
        GameBossDetail chrysalis = requireOwnedActiveChrysalis(gameSession, gamePlayer);
        Set<Long> uniquePartnerIds = normalizePartnerIds(partnerIds);
        if (uniquePartnerIds.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "至少需要指定一个渗透伙伴");
        }
        if (uniquePartnerIds.size() > MAX_INFILTRATED_PARTNERS) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "虫茧最多同时渗透三张伙伴卡");
        }

        List<String> partnerNames = new ArrayList<>();
        for (Long partnerId : uniquePartnerIds) {
            PartnerConfig partnerConfig = partnerConfigMapper.selectById(partnerId);
            if (partnerConfig == null || partnerConfig.getEnabled() == null || partnerConfig.getEnabled() != 1) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "无效的伙伴ID: " + partnerId);
            }
            if (isRoyalPartner(partnerConfig.getPartnerCode())) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "虫茧不能渗透音韵或银甲");
            }
            partnerNames.add(partnerConfig.getPartnerName());
        }

        gameBossMapper.clearActiveRuntimeMarkers(
                chrysalis.getId(),
                gamePlayer.getId(),
                ChrysalisEffectIds.INFILTRATED_PARTNER
        );
        for (Long partnerId : uniquePartnerIds) {
            gameBossMapper.insertRuntimeMarker(
                    gameSession.getId(),
                    chrysalis.getId(),
                    gamePlayer.getId(),
                    ChrysalisEffectIds.INFILTRATED_PARTNER,
                    String.valueOf(partnerId)
            );
        }
        return "虫茧已渗透伙伴：" + String.join("、", partnerNames);
    }

    @Override
    public boolean canSwapRoyalPartner(GameSession gameSession, GamePlayer gamePlayer) {
        GameBossDetail chrysalis = selectActiveChrysalis(gameSession);
        if (chrysalis == null || gamePlayer == null || chrysalis.getReleasedByPlayerId() == null) {
            return false;
        }
        if (chrysalis.getReleasedByPlayerId().equals(gamePlayer.getId())) {
            return false;
        }
        GamePlayer bossOwner = gamePlayerMapper.selectById(chrysalis.getReleasedByPlayerId());
        if (bossOwner == null || !safeEquals(bossOwner.getCurrentCellId(), gamePlayer.getCurrentCellId())) {
            return false;
        }
        return hasRoyalPartner(gameSession.getId(), bossOwner.getId(), PARTNER_SHINING_ARMOR)
                || hasRoyalPartner(gameSession.getId(), bossOwner.getId(), PARTNER_CADANCE);
    }

    @Override
    @Transactional
    public String swapRoyalPartner(GameSession gameSession,
                                   GamePlayer gamePlayer,
                                   Long targetBossPlayerPartnerId,
                                   Long offeredPlayerPartnerId) {
        GameBossDetail chrysalis = selectActiveChrysalis(gameSession);
        if (chrysalis == null || chrysalis.getReleasedByPlayerId() == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "当前没有已释放的虫茧");
        }
        if (chrysalis.getReleasedByPlayerId().equals(gamePlayer.getId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "虫茧玩家不能执行正派交换");
        }
        GamePlayer bossOwner = gamePlayerMapper.selectById(chrysalis.getReleasedByPlayerId());
        if (bossOwner == null || !safeEquals(bossOwner.getCurrentCellId(), gamePlayer.getCurrentCellId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "需要与虫茧玩家同格才能交换银甲或音韵");
        }

        PlayerPartner targetRoyalPartner = playerPartnerMapper.selectOwnedById(
                gameSession.getId(),
                bossOwner.getId(),
                targetBossPlayerPartnerId
        );
        if (targetRoyalPartner == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "无效的虫茧方伙伴");
        }
        PartnerConfig targetConfig = partnerConfigMapper.selectById(targetRoyalPartner.getPartnerId());
        if (targetConfig == null || !isRoyalPartner(targetConfig.getPartnerCode())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "只能从虫茧玩家处交换银甲或音韵");
        }

        PlayerPartner offeredPartner = playerPartnerMapper.selectOwnedById(
                gameSession.getId(),
                gamePlayer.getId(),
                offeredPlayerPartnerId
        );
        if (offeredPartner == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "无效的交换伙伴");
        }
        PartnerConfig offeredConfig = partnerConfigMapper.selectById(offeredPartner.getPartnerId());
        if (offeredConfig == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "无效的交换伙伴配置");
        }

        playerPartnerMapper.transferOwner(targetRoyalPartner.getId(), gamePlayer.getId());
        gamePartnerCardMapper.moveToPlayer(
                targetRoyalPartner.getPartnerCardId(),
                gamePlayer.getId(),
                targetRoyalPartner.getId()
        );
        playerPartnerMapper.transferOwner(offeredPartner.getId(), bossOwner.getId());
        gamePartnerCardMapper.moveToPlayer(
                offeredPartner.getPartnerCardId(),
                bossOwner.getId(),
                offeredPartner.getId()
        );
        return "虫茧交换完成：玩家" + gamePlayer.getId() + "用" + offeredConfig.getPartnerName()
                + "换回了" + targetConfig.getPartnerName();
    }

    @Override
    public void validateRoyalWeddingChallenge(GameSession gameSession, GamePlayer gamePlayer, GameBossDetail gameBoss) {
        if (!hasRoyalPartner(gameSession.getId(), gamePlayer.getId(), PARTNER_SHINING_ARMOR)
                || !hasRoyalPartner(gameSession.getId(), gamePlayer.getId(), PARTNER_CADANCE)) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "需要同一名正派玩家同时拥有银甲与音韵才能击败虫茧");
        }
    }

    @Override
    @Transactional
    public int applyDefeatRewards(GameSession gameSession,
                                  GamePlayer challenger,
                                  GameBossDetail bossDetail,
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
            effectLogs.add("虫茧击败奖励：玩家" + player.getId() + "获得" + reward + "声望");
        }
        createRoyalPartnerRewardChoices(gameSession, bossDetail, effectLogs);
        return challengerReward;
    }

    private void createRoyalPartnerRewardChoices(GameSession gameSession,
                                                 GameBossDetail bossDetail,
                                                 List<String> effectLogs) {
        for (GamePlayer player : gamePlayerMapper.selectByGameId(gameSession.getId())) {
            if (isBossOwner(bossDetail, player)) {
                continue;
            }
            bossRewardChoiceService.createRandomPartnerOrPrestigeChoice(
                    gameSession,
                    bossDetail.getId(),
                    player.getId(),
                    resolveRoyalPartnerRewardCount(gameSession.getId(), player.getId()),
                    effectLogs
            );
        }
    }

    @Override
    @Transactional
    public PartnerOfferRecruitResult interceptRecruitFromOffer(GameSession gameSession,
                                                               GamePlayer recruiter,
                                                               Long offerId,
                                                               GamePartnerCard selectedCard,
                                                               PartnerConfig partnerConfig,
                                                               Long stateVersion,
                                                               Map<String, Object> payload) {
        GameBossRuntimeMarker marker = gameBossMapper.selectActiveRuntimeMarkerByValue(
                gameSession.getId(),
                ChrysalisEffectIds.INFILTRATED_PARTNER,
                String.valueOf(partnerConfig.getId())
        );
        if (marker == null || marker.getSourcePlayerId().equals(recruiter.getId())) {
            return null;
        }

        GameBossDetail chrysalis = gameBossMapper.selectDetailById(marker.getGameBossId());
        if (chrysalis == null || !BOSS_CODE.equals(chrysalis.getBossCode()) || !"ACTIVE".equals(chrysalis.getStatus())) {
            return null;
        }

        int coinsBefore = recruiter.getCoins() == null ? 0 : recruiter.getCoins();
        int prestigeBefore = recruiter.getPrestige() == null ? 0 : recruiter.getPrestige();
        int socialBefore = recruiter.getCurrentSocialPoints() == null ? 0 : recruiter.getCurrentSocialPoints();
        PartnerRecruitCostResult costResult = partnerRecruitConditionService.payRecruitCost(
                gameSession,
                recruiter,
                partnerConfig,
                stateVersion,
                payload
        );
        if (!costResult.isPassed()) {
            return new PartnerOfferRecruitResult(
                    partnerConfig,
                    null,
                    costResult.getCoinsAfter(),
                    costResult.getPrestigeAfter(),
                    costResult.getSocialAfter(),
                    costResult.getPaymentDescription(),
                    null,
                    "玩家" + recruiter.getId() + "无法招募被虫茧渗透的伙伴" + partnerConfig.getPartnerName()
                            + "：" + costResult.getMessage()
            ).withChanges(costResult.getChanges(), costResult.getItemChanges());
        }

        if (gamePlayerMapper.updateCoinsPrestigeAndSocialPoints(recruiter.getId(), coinsBefore, prestigeBefore, socialBefore) != 1) {
            throw new IllegalStateException("招募拦截退款未成功写入");
        }
        // 仅补充原招募入口的支付与退款事实，渗透后续选择仍由原业务处理。
        var paymentChanges = new java.util.ArrayList<>(costResult.getChanges());
        if (coinsBefore != costResult.getCoinsAfter()) paymentChanges.add(
                com.ariaplume.es.partner.service.result.PartnerActionChange.resource(recruiter.getId(), "COINS",
                        coinsBefore - costResult.getCoinsAfter(), "RECRUIT_INTERCEPTION_REFUND"));
        if (prestigeBefore != costResult.getPrestigeAfter()) paymentChanges.add(
                com.ariaplume.es.partner.service.result.PartnerActionChange.resource(recruiter.getId(), "PRESTIGE",
                        prestigeBefore - costResult.getPrestigeAfter(), "RECRUIT_INTERCEPTION_REFUND"));
        if (socialBefore != costResult.getSocialAfter()) paymentChanges.add(
                com.ariaplume.es.partner.service.result.PartnerActionChange.resource(recruiter.getId(), "SOCIAL",
                        socialBefore - costResult.getSocialAfter(), "RECRUIT_INTERCEPTION_REFUND"));

        gamePartnerCardMapper.moveOfferCardsToDeckExcept(offerId, selectedCard.getId());
        playerPartnerOfferMapper.updateStatus(offerId, PartnerConstants.PARTNER_OFFER_STATUS_RECRUITED);
        createInterceptionPendingEffect(gameSession, marker, selectedCard);
        gameBossMapper.resolveRuntimeMarker(marker.getId());

        String message = "虫茧渗透生效：玩家" + recruiter.getId() + "招募的"
                + partnerConfig.getPartnerName() + "改由虫茧玩家" + marker.getSourcePlayerId()
                + "获得，招募花费已返还";
        return new PartnerOfferRecruitResult(
                partnerConfig,
                null,
                coinsBefore,
                prestigeBefore,
                socialBefore,
                "REFUNDED: " + costResult.getPaymentDescription(),
                null,
                message
        ).withChanges(paymentChanges, costResult.getItemChanges());
    }

    @Override
    @Transactional
    public String resolveInterceptionChoice(GameSession gameSession,
                                            GamePlayer gamePlayer,
                                            GameBossPendingEffect pendingEffect,
                                            String decision) {
        if (!BossRewardEffectIds.CHRYSALIS_INTERCEPTION_CHOICE.equals(pendingEffect.getEffectId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "不是虫茧女王渗透奖励");
        }
        Long partnerCardId = pendingEffect.getEffectValue() == null ? null : pendingEffect.getEffectValue().longValue();
        GamePartnerCard partnerCard = partnerCardId == null ? null : gamePartnerCardMapper.selectById(partnerCardId);
        PartnerConfig partnerConfig = partnerCard == null ? null : partnerConfigMapper.selectById(partnerCard.getPartnerId());
        String message;
        if (DECISION_PARTNER.equalsIgnoreCase(decision)
                && partnerCard != null
                && gameSession.getId().equals(partnerCard.getGameId())
                && partnerConfig != null
                && !partnerSkillRuleService.wouldExceedPartnerSlotLimit(
                gameSession.getId(),
                gamePlayer.getId(),
                partnerConfig.getId()
        )) {
            PlayerPartner playerPartner = new PlayerPartner();
            playerPartner.setGameId(gameSession.getId());
            playerPartner.setPlayerId(gamePlayer.getId());
            playerPartner.setPartnerId(partnerConfig.getId());
            playerPartner.setPartnerCardId(partnerCard.getId());
            playerPartner.setStatus(PartnerConstants.PARTNER_STATUS_PENDING_ACTIVE);
            playerPartner.setEffectiveTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()) + 1);
            playerPartnerMapper.insert(playerPartner);
            gamePartnerCardMapper.moveToPlayer(partnerCard.getId(), gamePlayer.getId(), playerPartner.getId());
            message = "虫茧女王渗透奖励：玩家" + gamePlayer.getId() + "选择获得伙伴" + partnerConfig.getPartnerName();
        } else {
            if (partnerCard != null && gameSession.getId().equals(partnerCard.getGameId())) {
                gamePartnerCardMapper.moveCardToDeck(partnerCard.getId());
            }
            int prestigeAfter = safeInt(gamePlayerMapper.selectById(gamePlayer.getId()).getPrestige())
                    + INTERCEPTION_PRESTIGE_REWARD;
            gamePlayerMapper.updatePrestige(gamePlayer.getId(), prestigeAfter);
            message = "虫茧女王渗透奖励：玩家" + gamePlayer.getId() + "选择获得"
                    + INTERCEPTION_PRESTIGE_REWARD + "声望";
        }
        gameBossPendingEffectMapper.updateStatus(pendingEffect.getId(), STATUS_RESOLVED, message);
        return message;
    }

    private void createInterceptionPendingEffect(GameSession gameSession,
                                                 GameBossRuntimeMarker marker,
                                                 GamePartnerCard selectedCard) {
        GameBossPendingEffect pendingEffect = new GameBossPendingEffect();
        pendingEffect.setGameId(gameSession.getId());
        pendingEffect.setPlayerId(marker.getSourcePlayerId());
        pendingEffect.setGameBossId(marker.getGameBossId());
        pendingEffect.setEffectId(BossRewardEffectIds.CHRYSALIS_INTERCEPTION_CHOICE);
        pendingEffect.setEffectValue(Math.toIntExact(selectedCard.getId()));
        pendingEffect.setStatus(STATUS_ACTIVE);
        gameBossPendingEffectMapper.insertIgnore(pendingEffect);
    }

    private GameBossDetail requireOwnedActiveChrysalis(GameSession gameSession, GamePlayer gamePlayer) {
        GameBossDetail chrysalis = selectActiveChrysalis(gameSession);
        if (chrysalis == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "当前没有已释放的虫茧");
        }
        if (gamePlayer == null
                || chrysalis.getReleasedByPlayerId() == null
                || !chrysalis.getReleasedByPlayerId().equals(gamePlayer.getId())) {
            throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED, "只有释放虫茧的玩家可以设置渗透");
        }
        return chrysalis;
    }

    private GameBossDetail selectActiveChrysalis(GameSession gameSession) {
        if (gameSession == null) {
            return null;
        }
        GameBossDetail activeBoss = gameBossMapper.selectActiveDetailForGame(gameSession.getId(), null);
        if (activeBoss == null || !BOSS_CODE.equals(activeBoss.getBossCode())) {
            return null;
        }
        return activeBoss;
    }

    private Set<Long> normalizePartnerIds(List<Long> partnerIds) {
        Set<Long> uniquePartnerIds = new LinkedHashSet<>();
        if (partnerIds == null) {
            return uniquePartnerIds;
        }
        for (Long partnerId : partnerIds) {
            if (partnerId != null) {
                uniquePartnerIds.add(partnerId);
            }
        }
        return uniquePartnerIds;
    }

    private boolean hasRoyalPartner(Long gameId, Long playerId, String partnerCode) {
        return playerPartnerMapper.countOwnedByPartnerCode(gameId, playerId, partnerCode) > 0;
    }

    private int resolveRoyalPartnerRewardCount(Long gameId, Long playerId) {
        int reward = 0;
        if (hasRoyalPartner(gameId, playerId, PARTNER_SHINING_ARMOR)) {
            reward++;
        }
        if (hasRoyalPartner(gameId, playerId, PARTNER_CADANCE)) {
            reward++;
        }
        return reward;
    }

    private boolean isRoyalPartner(String partnerCode) {
        return PARTNER_SHINING_ARMOR.equals(partnerCode) || PARTNER_CADANCE.equals(partnerCode);
    }

    private boolean safeEquals(Object first, Object second) {
        return first == null ? second == null : first.equals(second);
    }

    private boolean isBossOwner(GameBossDetail bossDetail, GamePlayer player) {
        return bossDetail.getReleasedByPlayerId() != null
                && bossDetail.getReleasedByPlayerId().equals(player.getId());
    }

    private Long safeTurnSeq(Long currentTurnSeq) {
        return currentTurnSeq == null || currentTurnSeq < 1 ? 1L : currentTurnSeq;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
