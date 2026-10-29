package com.ariaplume.es.boss.action;

import com.ariaplume.es.boss.service.BossRuntimeService;
import com.ariaplume.es.boss.service.ChrysalisService;
import com.ariaplume.es.boss.service.SombraService;
import com.ariaplume.es.boss.service.StarlightBossService;
import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.game.action.AvailableActionContext;
import com.ariaplume.es.game.action.AvailableActionProvider;
import com.ariaplume.es.game.constant.GameConstants;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.vo.AvailableActionVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class BossAvailableActionProvider implements AvailableActionProvider {

    private final BossRuntimeService bossRuntimeService;
    private final CharacterConfigMapper characterConfigMapper;
    private final SombraService sombraService;
    private final ChrysalisService chrysalisService;
    private final StarlightBossService starlightBossService;

    public BossAvailableActionProvider(BossRuntimeService bossRuntimeService,
                                       CharacterConfigMapper characterConfigMapper,
                                       SombraService sombraService,
                                       ChrysalisService chrysalisService,
                                       StarlightBossService starlightBossService) {
        this.bossRuntimeService = bossRuntimeService;
        this.characterConfigMapper = characterConfigMapper;
        this.sombraService = sombraService;
        this.chrysalisService = chrysalisService;
        this.starlightBossService = starlightBossService;
    }

    @Override
    public List<AvailableActionVO> getAvailableActions(AvailableActionContext context) {
        GamePlayer gamePlayer = context.getGamePlayer();
        boolean hasActiveBoss = bossRuntimeService.hasActiveBoss(context.getGameSession().getId());
        boolean hasChallengeableActiveBoss = bossRuntimeService.hasChallengeableActiveBoss(
                context.getGameSession().getId(),
                gamePlayer.getId()
        );
        boolean requiresFullSocial = bossRuntimeService.activeBossProgressRequiresFullSocial(
                context.getGameSession().getId(),
                gamePlayer.getId()
        );
        CharacterConfig characterConfig = characterConfigMapper.selectById(gamePlayer.getInitialCharacterId());
        int maxSocial = characterConfig == null || characterConfig.getAttrSocial() == null
                ? 0
                : characterConfig.getAttrSocial();
        boolean hasFullSocial = gamePlayer.getCurrentSocialPoints() != null
                && gamePlayer.getCurrentSocialPoints().equals(maxSocial);

        List<AvailableActionVO> actions = new ArrayList<>();
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_SUBMIT_BOSS_PROGRESS,
                context.isRunning()
                        && context.isCurrentPlayer()
                        && hasChallengeableActiveBoss
                        && (!requiresFullSocial || hasFullSocial),
                resolveUnavailableReason(context, hasActiveBoss, hasChallengeableActiveBoss, hasFullSocial, requiresFullSocial)
        ));
        boolean canUseStormBlock = context.isRunning()
                && context.isCurrentPlayer()
                && sombraService.canUseStormBlock(context.getGameSession(), gamePlayer);
        boolean canBorrowStarlightSkills = context.isRunning()
                && context.isCurrentPlayer()
                && starlightBossService.canBorrowDisabledPartnerSkills(context.getGameSession(), gamePlayer);
        boolean canUseBossSkill = canUseStormBlock || canBorrowStarlightSkills;
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_USE_BOSS_SKILL,
                canUseBossSkill,
                canUseBossSkill ? null : "boss skill unavailable"
        ));
        boolean canClaimCrystalHeart = context.isRunning()
                && context.isCurrentPlayer()
                && sombraService.canClaimCrystalHeart(context.getGameSession(), gamePlayer);
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_CLAIM_SOMBRA_CRYSTAL_HEART,
                canClaimCrystalHeart,
                canClaimCrystalHeart ? null : "crystal heart unavailable"
        ));
        boolean canSetChrysalisInfiltration = context.isRunning()
                && context.isCurrentPlayer()
                && chrysalisService.canSetPartnerInfiltration(context.getGameSession(), gamePlayer);
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_SET_CHRYSALIS_INFILTRATION,
                canSetChrysalisInfiltration,
                canSetChrysalisInfiltration ? null : "chrysalis infiltration unavailable"
        ));
        boolean canSwapChrysalisRoyalPartner = context.isRunning()
                && context.isCurrentPlayer()
                && chrysalisService.canSwapRoyalPartner(context.getGameSession(), gamePlayer);
        actions.add(new AvailableActionVO(
                GameConstants.ACTION_TYPE_CHRYSALIS_SWAP_ROYAL_PARTNER,
                canSwapChrysalisRoyalPartner,
                canSwapChrysalisRoyalPartner ? null : "chrysalis royal partner swap unavailable"
        ));
        return actions;
    }

    private String resolveUnavailableReason(AvailableActionContext context,
                                            boolean hasActiveBoss,
                                            boolean hasChallengeableActiveBoss,
                                            boolean hasFullSocial,
                                            boolean requiresFullSocial) {
        if (!context.isRunning()) {
            return "游戏未开始";
        }
        if (!context.isCurrentPlayer()) {
            return "还没轮到你";
        }
        if (!hasActiveBoss) {
            return "当前没有可挑战的反派";
        }
        if (!hasChallengeableActiveBoss) {
            return "反派释放者不能挑战自己的反派";
        }
        if (requiresFullSocial && !hasFullSocial) {
            return "社交点必须为满";
        }
        return null;
    }
}
