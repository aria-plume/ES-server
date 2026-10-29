package com.ariaplume.es.boss.service.impl;

import com.ariaplume.es.boss.constant.BossRewardEffectIds;
import com.ariaplume.es.boss.entity.GameBossPendingEffect;
import com.ariaplume.es.boss.mapper.GameBossPendingEffectMapper;
import com.ariaplume.es.boss.service.BossRewardChoiceService;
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
import com.ariaplume.es.partner.service.PartnerSkillRuleService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class BossRewardChoiceServiceImpl implements BossRewardChoiceService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_RESOLVED = "RESOLVED";
    private static final String DECISION_PARTNER = "PARTNER";
    private static final int PRESTIGE_REWARD = 4;

    private final GameBossPendingEffectMapper gameBossPendingEffectMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final GamePartnerCardMapper gamePartnerCardMapper;
    private final PartnerConfigMapper partnerConfigMapper;
    private final PlayerPartnerMapper playerPartnerMapper;
    private final PartnerSkillRuleService partnerSkillRuleService;

    public BossRewardChoiceServiceImpl(GameBossPendingEffectMapper gameBossPendingEffectMapper,
                                       GamePlayerMapper gamePlayerMapper,
                                       GamePartnerCardMapper gamePartnerCardMapper,
                                       PartnerConfigMapper partnerConfigMapper,
                                       PlayerPartnerMapper playerPartnerMapper,
                                       PartnerSkillRuleService partnerSkillRuleService) {
        this.gameBossPendingEffectMapper = gameBossPendingEffectMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.gamePartnerCardMapper = gamePartnerCardMapper;
        this.partnerConfigMapper = partnerConfigMapper;
        this.playerPartnerMapper = playerPartnerMapper;
        this.partnerSkillRuleService = partnerSkillRuleService;
    }

    @Override
    @Transactional
    public void createRandomPartnerOrPrestigeChoice(GameSession gameSession,
                                                    Long gameBossId,
                                                    Long playerId,
                                                    int rewardCount,
                                                    List<String> logs) {
        if (rewardCount <= 0 || gameSession == null || gameBossId == null || playerId == null) {
            return;
        }
        GameBossPendingEffect pendingEffect = new GameBossPendingEffect();
        pendingEffect.setGameId(gameSession.getId());
        pendingEffect.setPlayerId(playerId);
        pendingEffect.setGameBossId(gameBossId);
        pendingEffect.setEffectId(BossRewardEffectIds.RANDOM_PARTNER_OR_PRESTIGE);
        pendingEffect.setEffectValue(rewardCount);
        pendingEffect.setStatus(STATUS_ACTIVE);
        int affected = gameBossPendingEffectMapper.upsertActiveEffectValue(pendingEffect);
        if (affected > 0) {
            addLog(logs, "Boss奖励待选择：玩家" + playerId + "可领取" + rewardCount + "次随机伙伴或4声望奖励");
        }
    }

    @Override
    @Transactional
    public String resolveRandomPartnerOrPrestigeChoice(GameSession gameSession,
                                                       GamePlayer gamePlayer,
                                                       GameBossPendingEffect pendingEffect,
                                                       String decision) {
        int rewardCount = pendingEffect.getEffectValue() == null ? 1 : Math.max(1, pendingEffect.getEffectValue());
        if (!DECISION_PARTNER.equalsIgnoreCase(decision)) {
            int prestigeAfter = currentPrestige(gamePlayer) + rewardCount * PRESTIGE_REWARD;
            gamePlayerMapper.updatePrestige(gamePlayer.getId(), prestigeAfter);
            String message = "Boss奖励：玩家" + gamePlayer.getId() + "选择声望，获得"
                    + (rewardCount * PRESTIGE_REWARD) + "声望";
            gameBossPendingEffectMapper.updateStatus(pendingEffect.getId(), STATUS_RESOLVED, message);
            return message;
        }

        int partnerRewards = 0;
        int prestigeFallback = 0;
        List<String> partnerNames = new ArrayList<>();
        for (int i = 0; i < rewardCount; i++) {
            GamePartnerCard drawnCard = drawRandomPartnerCard(gameSession.getId());
            if (drawnCard == null) {
                prestigeFallback += PRESTIGE_REWARD;
                continue;
            }
            PartnerConfig partnerConfig = partnerConfigMapper.selectById(drawnCard.getPartnerId());
            if (partnerConfig == null
                    || partnerSkillRuleService.wouldExceedPartnerSlotLimit(
                    gameSession.getId(),
                    gamePlayer.getId(),
                    partnerConfig.getId()
            )) {
                prestigeFallback += PRESTIGE_REWARD;
                continue;
            }
            PlayerPartner playerPartner = new PlayerPartner();
            playerPartner.setGameId(gameSession.getId());
            playerPartner.setPlayerId(gamePlayer.getId());
            playerPartner.setPartnerId(partnerConfig.getId());
            playerPartner.setPartnerCardId(drawnCard.getId());
            playerPartner.setStatus(PartnerConstants.PARTNER_STATUS_PENDING_ACTIVE);
            playerPartner.setEffectiveTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()) + 1);
            playerPartnerMapper.insert(playerPartner);
            gamePartnerCardMapper.moveToPlayer(drawnCard.getId(), gamePlayer.getId(), playerPartner.getId());
            partnerRewards++;
            partnerNames.add(partnerConfig.getPartnerName());
        }

        if (prestigeFallback > 0) {
            gamePlayerMapper.updatePrestige(gamePlayer.getId(), currentPrestige(gamePlayer) + prestigeFallback);
        }
        String message = "Boss奖励：玩家" + gamePlayer.getId() + "选择随机伙伴";
        if (partnerRewards > 0) {
            message += "，获得伙伴" + String.join("、", partnerNames);
        }
        if (prestigeFallback > 0) {
            message += "，未能获得伙伴的奖励折算为" + prestigeFallback + "声望";
        }
        gameBossPendingEffectMapper.updateStatus(pendingEffect.getId(), STATUS_RESOLVED, message);
        return message;
    }

    private GamePartnerCard drawRandomPartnerCard(Long gameId) {
        gamePartnerCardMapper.insertDeckCardsForGame(gameId);
        List<GamePartnerCard> deckCards = gamePartnerCardMapper.selectDeckCardsRandom(gameId, 1);
        return deckCards.isEmpty() ? null : deckCards.get(0);
    }

    private int currentPrestige(GamePlayer fallbackPlayer) {
        GamePlayer latestPlayer = gamePlayerMapper.selectById(fallbackPlayer.getId());
        return safeInt(latestPlayer == null ? fallbackPlayer.getPrestige() : latestPlayer.getPrestige());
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
