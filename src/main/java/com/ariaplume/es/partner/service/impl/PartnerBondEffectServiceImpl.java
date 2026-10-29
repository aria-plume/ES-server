package com.ariaplume.es.partner.service.impl;

import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.investigation.service.InvestigationCardDeckService;
import com.ariaplume.es.investigation.vo.InvestigationCardVO;
import com.ariaplume.es.partner.constant.PartnerSkillEffectIds;
import com.ariaplume.es.partner.entity.PartnerSkillEffect;
import com.ariaplume.es.partner.mapper.PartnerBondTriggerRecordMapper;
import com.ariaplume.es.partner.mapper.PartnerSkillMapper;
import com.ariaplume.es.partner.service.PartnerBondEffectService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PartnerBondEffectServiceImpl implements PartnerBondEffectService {

    private static final String PARTNER_CELESTIA = "PRINCESS_CELESTIA";
    private static final String PARTNER_SUNSET = "SUNSET_SHIMMER";
    private static final String PARTNER_STARLIGHT = "STARLIGHT_GLIMMER";
    private static final String PARTNER_LYRA = "LYRA";
    private static final String PARTNER_BON_BON = "BON_BON";
    private static final String PARTNER_PINKIE = "PINKIE_PIE";
    private static final String PARTNER_TWILIGHT = "TWILIGHT_SPARKLE";
    private static final String PARTNER_RAINBOW = "RAINBOW_DASH";
    private static final String PARTNER_APPLEJACK = "APPLEJACK";
    private static final String PARTNER_RARITY = "RARITY";
    private static final String PARTNER_FLUTTERSHY = "FLUTTERSHY";
    private static final String PARTNER_TRIXIE = "TRIXIE";
    private static final String PARTNER_SHINING_ARMOR = "SHINING_ARMOR";
    private static final String PARTNER_CADANCE = "PRINCESS_CADANCE";
    private static final String PARTNER_FLURRY = "FLURRY_HEART";
    private static final String PARTNER_APPLE_BLOOM = "APPLE_BLOOM";
    private static final String PARTNER_SCOOTALOO = "SCOOTALOO";
    private static final String PARTNER_SWEETIE_BELLE = "SWEETIE_BELLE";
    private static final int CADANCE_TREASURE_DRAW_COUNT = 3;

    private final PartnerSkillMapper partnerSkillMapper;
    private final PlayerEffectStateMapper playerEffectStateMapper;
    private final PartnerBondTriggerRecordMapper partnerBondTriggerRecordMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final GameSettlementService gameSettlementService;
    private final InvestigationCardDeckService investigationCardDeckService;

    public PartnerBondEffectServiceImpl(PartnerSkillMapper partnerSkillMapper,
                                        PlayerEffectStateMapper playerEffectStateMapper,
                                        PartnerBondTriggerRecordMapper partnerBondTriggerRecordMapper,
                                        GamePlayerMapper gamePlayerMapper,
                                        GameSettlementService gameSettlementService,
                                        InvestigationCardDeckService investigationCardDeckService) {
        this.partnerSkillMapper = partnerSkillMapper;
        this.playerEffectStateMapper = playerEffectStateMapper;
        this.partnerBondTriggerRecordMapper = partnerBondTriggerRecordMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.gameSettlementService = gameSettlementService;
        this.investigationCardDeckService = investigationCardDeckService;
    }

    @Override
    public void resolveBondEffects(GameSession gameSession,
                                   GamePlayer gamePlayer,
                                   Long stateVersion,
                                   List<String> logs) {
        resolveCadanceTreasureEffect(gameSession, gamePlayer, logs);
        List<PartnerSkillEffect> bondEffects = partnerSkillMapper.selectActivePlayerBondEffects(
                gameSession.getId(),
                gamePlayer.getId()
        );
        for (PartnerSkillEffect bondEffect : bondEffects) {
            resolveBondEffect(gameSession, gamePlayer, stateVersion, logs, bondEffect);
        }
    }

    private void resolveCadanceTreasureEffect(GameSession gameSession,
                                              GamePlayer gamePlayer,
                                              List<String> logs) {
        String effectId = PartnerSkillEffectIds.CADANCE_DRAW_3_TREASURE_CHOOSE_1;
        if (isTriggered(gameSession.getId(), gamePlayer.getId(), effectId)
                || !hasEffect(gameSession.getId(), gamePlayer.getId(), effectId)) {
            return;
        }

        List<InvestigationCardVO> drawnCards = investigationCardDeckService.drawCards(
                gameSession.getId(),
                gamePlayer.getId(),
                CADANCE_TREASURE_DRAW_COUNT
        );
        if (drawnCards.isEmpty()) {
            logs.add("Cadance treasure: investigation deck is empty");
        } else {
            logs.add("Cadance treasure: choose one pending investigation card with RESOLVE_INVESTIGATION_CARD");
            for (InvestigationCardVO card : drawnCards) {
                logs.add("Cadance treasure option: gameCardId=" + card.getGameCardId()
                        + ", name=" + card.getCardName()
                        + ", type=" + card.getCardType());
            }
        }
        partnerBondTriggerRecordMapper.insertTriggered(
                gameSession.getId(),
                gamePlayer.getId(),
                effectId,
                gameSession.getCurrentTurnSeq()
        );
    }

    private void resolveBondEffect(GameSession gameSession,
                                   GamePlayer gamePlayer,
                                   Long stateVersion,
                                   List<String> logs,
                                   PartnerSkillEffect bondEffect) {
        String effectId = bondEffect.getEffectId();
        if (isTriggered(gameSession.getId(), gamePlayer.getId(), effectId)) {
            return;
        }

        boolean triggered = switch (effectId) {
            case PartnerSkillEffectIds.BOND_LYRA_BON_BON_GAIN_PRESTIGE_2 ->
                    hasBondPartner(gameSession, gamePlayer, PARTNER_LYRA, PARTNER_BON_BON)
                            && gainPrestige(gameSession, gamePlayer, stateVersion, logs, 2, "天琴羁绊");
            case PartnerSkillEffectIds.BOND_BON_BON_LYRA_GAIN_COINS_3 ->
                    hasBondPartner(gameSession, gamePlayer, PARTNER_BON_BON, PARTNER_LYRA)
                            && gainCoins(gamePlayer, logs, 3, "糖糖羁绊");
            case PartnerSkillEffectIds.BOND_LIMESTONE_PINKIE_GAIN_PRESTIGE_3 ->
                    hasBondPartner(gameSession, gamePlayer, "LIMESTONE_PIE", PARTNER_PINKIE)
                            && gainPrestige(gameSession, gamePlayer, stateVersion, logs, 3, "石灰羁绊");
            case PartnerSkillEffectIds.BOND_CMC_GAIN_PRESTIGE_8 ->
                    hasAllBondPartners(gameSession, gamePlayer, bondEffect.getPartnerCode(),
                            PARTNER_APPLE_BLOOM, PARTNER_SCOOTALOO, PARTNER_SWEETIE_BELLE)
                            && gainPrestige(gameSession, gamePlayer, stateVersion, logs, 8, "可爱军团羁绊");
            case PartnerSkillEffectIds.BOND_LUNA_CELESTIA_MATCH_HIGHEST_PRESTIGE ->
                    hasBondPartner(gameSession, gamePlayer, "PRINCESS_LUNA", PARTNER_CELESTIA)
                            && matchHighestPrestige(gameSession, gamePlayer, stateVersion, logs, "日月同辉羁绊");
            case PartnerSkillEffectIds.BOND_CADANCE_FAMILY_MATCH_HIGHEST_PRESTIGE ->
                    hasAllBondPartners(gameSession, gamePlayer, PARTNER_CADANCE, PARTNER_SHINING_ARMOR, PARTNER_FLURRY)
                            && matchHighestPrestige(gameSession, gamePlayer, stateVersion, logs, "天角降生羁绊");
            case PartnerSkillEffectIds.BOND_FLURRY_FAMILY_MATCH_HIGHEST_PRESTIGE ->
                    hasAllBondPartners(gameSession, gamePlayer, PARTNER_FLURRY, PARTNER_SHINING_ARMOR, PARTNER_CADANCE)
                            && matchHighestPrestige(gameSession, gamePlayer, stateVersion, logs, "天角降生羁绊");
            case PartnerSkillEffectIds.BOND_TWILIGHT_M6_IMMEDIATE_WIN ->
                    hasAllBondPartners(
                            gameSession,
                            gamePlayer,
                            PARTNER_TWILIGHT,
                            PARTNER_TWILIGHT,
                            PARTNER_PINKIE,
                            PARTNER_RAINBOW,
                            PARTNER_APPLEJACK,
                            PARTNER_RARITY,
                            PARTNER_FLUTTERSHY
                    ) && finishGameImmediately(gameSession, gamePlayer, stateVersion, logs, "主角团");
            case PartnerSkillEffectIds.BOND_STARLIGHT_TRIXIE_REFORM_GAIN_PRESTIGE_5 ->
                    hasBondPartner(gameSession, gamePlayer, PARTNER_STARLIGHT, PARTNER_TRIXIE)
                            && gainPrestige(gameSession, gamePlayer, stateVersion, logs, 5, "改邪归正");
            default -> false;
        };

        if (triggered) {
            partnerBondTriggerRecordMapper.insertTriggered(
                    gameSession.getId(),
                    gamePlayer.getId(),
                    effectId,
                    gameSession.getCurrentTurnSeq()
            );
        }
    }

    private boolean hasPartner(GameSession gameSession, GamePlayer gamePlayer, String partnerCode) {
        return partnerSkillMapper.countActivePlayerPartnerByCode(
                gameSession.getId(),
                gamePlayer.getId(),
                partnerCode
        ) > 0;
    }

    private boolean hasBondPartner(GameSession gameSession,
                                   GamePlayer gamePlayer,
                                   String bondOwnerPartnerCode,
                                   String partnerCode) {
        return hasPartner(gameSession, gamePlayer, partnerCode)
                || canSubstituteMissingBondPartner(gameSession, gamePlayer, bondOwnerPartnerCode, partnerCode);
    }

    private boolean canCelestiaSubstitute(GameSession gameSession, GamePlayer gamePlayer, String partnerCode) {
        return !PARTNER_CELESTIA.equals(partnerCode)
                && hasPartner(gameSession, gamePlayer, PARTNER_CELESTIA)
                && hasEffect(
                gameSession.getId(),
                gamePlayer.getId(),
                PartnerSkillEffectIds.BOND_CELESTIA_ANY_BOND_PARTNER
        );
    }

    private boolean canSubstituteMissingBondPartner(GameSession gameSession,
                                                    GamePlayer gamePlayer,
                                                    String bondOwnerPartnerCode,
                                                    String missingPartnerCode) {
        return canCelestiaSubstitute(gameSession, gamePlayer, missingPartnerCode)
                || canStarlightSubstituteForBondOwner(gameSession, gamePlayer, bondOwnerPartnerCode)
                || canSunsetSubstituteM6(gameSession, gamePlayer, missingPartnerCode);
    }

    private boolean canStarlightSubstituteForBondOwner(GameSession gameSession,
                                                       GamePlayer gamePlayer,
                                                       String bondOwnerPartnerCode) {
        if (PARTNER_STARLIGHT.equals(bondOwnerPartnerCode)
                || !hasPartner(gameSession, gamePlayer, PARTNER_STARLIGHT)) {
            return false;
        }
        return playerEffectStateMapper.countActiveByTargetAndEffect(
                gameSession.getId(),
                gamePlayer.getId(),
                PartnerSkillEffectIds.STARLIGHT_REWRITE_HISTORY_BOND_OWNER_PREFIX + bondOwnerPartnerCode
        ) > 0;
    }

    private boolean canSunsetSubstituteM6(GameSession gameSession,
                                          GamePlayer gamePlayer,
                                          String missingPartnerCode) {
        return isM6Partner(missingPartnerCode)
                && !PARTNER_SUNSET.equals(missingPartnerCode)
                && hasPartner(gameSession, gamePlayer, PARTNER_SUNSET)
                && playerEffectStateMapper.countActiveByTargetAndEffect(
                gameSession.getId(),
                gamePlayer.getId(),
                PartnerSkillEffectIds.SUNSET_COUNTS_AS_M6_MEMBER
        ) > 0;
    }

    private boolean hasEffect(Long gameId, Long playerId, String effectId) {
        return partnerSkillMapper.countActivePlayerEffect(gameId, playerId, effectId) > 0;
    }

    private boolean hasAllPartners(GameSession gameSession, GamePlayer gamePlayer, String... partnerCodes) {
        for (String partnerCode : partnerCodes) {
            if (!hasPartner(gameSession, gamePlayer, partnerCode)) {
                return false;
            }
        }
        return true;
    }

    private boolean hasAllBondPartners(GameSession gameSession,
                                       GamePlayer gamePlayer,
                                       String bondOwnerPartnerCode,
                                       String... partnerCodes) {
        int missingCount = 0;
        String missingPartnerCode = null;
        for (String partnerCode : partnerCodes) {
            if (!hasPartner(gameSession, gamePlayer, partnerCode)) {
                missingCount++;
                missingPartnerCode = partnerCode;
            }
        }
        if (missingCount == 0) {
            return true;
        }
        return missingCount == 1
                && canSubstituteMissingBondPartner(gameSession, gamePlayer, bondOwnerPartnerCode, missingPartnerCode);
    }

    private boolean isM6Partner(String partnerCode) {
        return PARTNER_TWILIGHT.equals(partnerCode)
                || PARTNER_PINKIE.equals(partnerCode)
                || PARTNER_RAINBOW.equals(partnerCode)
                || PARTNER_APPLEJACK.equals(partnerCode)
                || PARTNER_RARITY.equals(partnerCode)
                || PARTNER_FLUTTERSHY.equals(partnerCode);
    }

    private boolean gainCoins(GamePlayer gamePlayer, List<String> logs, int coins, String sourceName) {
        GamePlayer latestPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        int coinsAfter = safeInt(latestPlayer.getCoins()) + coins;
        gamePlayerMapper.updateCoins(gamePlayer.getId(), coinsAfter);
        gamePlayer.setCoins(coinsAfter);
        logs.add(sourceName + "：获得 " + coins + " 金币");
        return true;
    }

    private boolean gainPrestige(GameSession gameSession,
                                 GamePlayer gamePlayer,
                                 Long stateVersion,
                                 List<String> logs,
                                 int prestige,
                                 String sourceName) {
        GamePlayer latestPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        int prestigeAfter = safeInt(latestPlayer.getPrestige()) + prestige;
        gamePlayerMapper.updatePrestige(gamePlayer.getId(), prestigeAfter);
        gamePlayer.setPrestige(prestigeAfter);
        logs.add(sourceName + "：获得 " + prestige + " 声望");
        appendFinishMessage(gameSession, gamePlayer, prestigeAfter, stateVersion, logs);
        return true;
    }

    private boolean matchHighestPrestige(GameSession gameSession,
                                         GamePlayer gamePlayer,
                                         Long stateVersion,
                                         List<String> logs,
                                         String sourceName) {
        int highestPrestige = 0;
        for (GamePlayer player : gamePlayerMapper.selectByGameId(gameSession.getId())) {
            highestPrestige = Math.max(highestPrestige, safeInt(player.getPrestige()));
        }
        GamePlayer latestPlayer = gamePlayerMapper.selectById(gamePlayer.getId());
        int currentPrestige = safeInt(latestPlayer.getPrestige());
        if (currentPrestige >= highestPrestige) {
            logs.add(sourceName + "：已是全场最高声望");
            return true;
        }
        gamePlayerMapper.updatePrestige(gamePlayer.getId(), highestPrestige);
        gamePlayer.setPrestige(highestPrestige);
        logs.add(sourceName + "：声望追平全场最高，当前为 " + highestPrestige);
        appendFinishMessage(gameSession, gamePlayer, highestPrestige, stateVersion, logs);
        return true;
    }

    private boolean finishGameImmediately(GameSession gameSession,
                                          GamePlayer gamePlayer,
                                          Long stateVersion,
                                          List<String> logs,
                                          String sourceName) {
        String finishMessage = gameSettlementService.finishGameImmediately(
                gameSession.getId(),
                gamePlayer,
                stateVersion,
                sourceName + "：立即获得胜利"
        );
        if (finishMessage != null) {
            logs.add(finishMessage);
        }
        return finishMessage != null;
    }

    private void appendFinishMessage(GameSession gameSession,
                                     GamePlayer gamePlayer,
                                     int prestigeAfter,
                                     Long stateVersion,
                                     List<String> logs) {
        String finishMessage = gameSettlementService.finishGameIfPrestigeReached(
                gameSession.getId(),
                gamePlayer,
                prestigeAfter,
                stateVersion
        );
        if (finishMessage != null) {
            logs.add(finishMessage);
        }
    }

    private boolean isTriggered(Long gameId, Long playerId, String effectId) {
        return partnerBondTriggerRecordMapper.countTriggered(gameId, playerId, effectId) > 0;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
