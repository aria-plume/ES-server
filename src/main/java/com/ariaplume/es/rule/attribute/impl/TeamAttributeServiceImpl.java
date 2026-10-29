package com.ariaplume.es.rule.attribute.impl;

import com.ariaplume.es.character.constant.CharacterSkillEffectIds;
import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.boss.constant.DiscordChaosEffectIds;
import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.boss.mapper.GameBossMapper;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.partner.constant.PartnerSkillEffectIds;
import com.ariaplume.es.partner.entity.PlayerPartnerDetail;
import com.ariaplume.es.partner.mapper.PartnerSkillMapper;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import com.ariaplume.es.quest.constant.QuestLifecycleEffectIds;
import com.ariaplume.es.rule.attribute.TeamAttributeService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
public class TeamAttributeServiceImpl implements TeamAttributeService {

    private static final String ATTRIBUTE_STRENGTH = "STRENGTH";
    private static final String ATTRIBUTE_SPEED = "SPEED";
    private static final String ATTRIBUTE_SOCIAL = "SOCIAL";
    private static final String ATTRIBUTE_CHARM = "CHARM";
    private static final String ATTRIBUTE_MAGIC = "MAGIC";
    private static final String ATTRIBUTE_MIND = "MIND";
    private static final String PARTNER_CODE_DJ = "DJ_PON3";
    private static final String PARTNER_CODE_OCTAVIA = "OCTAVIA";
    private static final String PARTNER_CODE_GRANNY = "GRANNY_SMITH";
    private static final String PARTNER_CODE_DERPY = "DERPY";
    private static final String PARTNER_CODE_TRIXIE = "TRIXIE";
    private static final String PARTNER_CODE_FLUTTERSHY = "FLUTTERSHY";
    private static final String PARTNER_CODE_APPLEJACK = "APPLEJACK";
    private static final String PARTNER_CODE_STARSWIRL = "STARSWIRL";
    private static final String PARTNER_CODE_AUTUMN = "AUTUMN_BLAZE";
    private static final String PARTNER_CODE_SPIKE = "SPIKE";
    private static final String PARTNER_CODE_TWILIGHT = "TWILIGHT_SPARKLE";
    private static final int SPIKE_TWILIGHT_BOND_SPEED = 4;
    private static final int BIG_BRIAN_ATTRIBUTE_MODIFIER = 1;
    private static final String BOSS_CODE_TIREK = "LORD_TIREK";
    private static final Set<String> CMC_CODES = Set.of("APPLE_BLOOM", "SCOOTALOO", "SWEETIE_BELLE");
    private static final Set<String> UNICORN_OR_ALICORN_CODES = Set.of(
            "TWILIGHT_SPARKLE",
            "RARITY",
            "PRINCESS_CELESTIA",
            "PRINCESS_LUNA",
            "PRINCESS_CADANCE",
            "LYRA",
            "STARLIGHT_GLIMMER",
            "SPIKE",
            "SUNSET_SHIMMER",
            "SWEETIE_BELLE",
            "SHINING_ARMOR",
            "STARSWIRL",
            "FLURRY_HEART"
    );

    private final CharacterConfigMapper characterConfigMapper;
    private final PlayerPartnerMapper playerPartnerMapper;
    private final PartnerSkillMapper partnerSkillMapper;
    private final PlayerEffectStateMapper playerEffectStateMapper;
    private final GameBossMapper gameBossMapper;
    private final GamePlayerMapper gamePlayerMapper;

    public TeamAttributeServiceImpl(CharacterConfigMapper characterConfigMapper,
                                    PlayerPartnerMapper playerPartnerMapper,
                                    PartnerSkillMapper partnerSkillMapper,
                                    PlayerEffectStateMapper playerEffectStateMapper,
                                    GameBossMapper gameBossMapper,
                                    GamePlayerMapper gamePlayerMapper) {
        this.characterConfigMapper = characterConfigMapper;
        this.playerPartnerMapper = playerPartnerMapper;
        this.partnerSkillMapper = partnerSkillMapper;
        this.playerEffectStateMapper = playerEffectStateMapper;
        this.gameBossMapper = gameBossMapper;
        this.gamePlayerMapper = gamePlayerMapper;
    }

    @Override
    public int resolveBestAttribute(Long gameId,
                                    Long playerId,
                                    Long characterId,
                                    String attributeType) {
        CharacterConfig characterConfig = requireCharacter(characterId);
        int bestValue = resolveCharacterAttribute(characterConfig, attributeType);
        for (PlayerPartnerDetail partner : activePartners(gameId, playerId)) {
            bestValue = Math.max(bestValue, resolvePartnerAttribute(gameId, playerId, partner, attributeType));
        }
        if (ATTRIBUTE_SOCIAL.equals(attributeType)
                && hasActiveEffectWithPartner(
                gameId,
                playerId,
                PartnerSkillEffectIds.BOND_MAYOR_GRANNY_SOCIAL_6_SLOT_PLUS_1,
                PARTNER_CODE_GRANNY
        )) {
            bestValue = Math.max(bestValue, 6);
        }
        if (ATTRIBUTE_SOCIAL.equals(attributeType)
                && hasActiveEffectWithPartner(
                gameId,
                playerId,
                PartnerSkillEffectIds.BOND_DOCTOR_DERPY_SOCIAL_SET_4,
                PARTNER_CODE_DERPY
        )) {
            bestValue = Math.max(bestValue, 4);
        }
        bestValue += resolvePassiveAttributeBonus(gameId, playerId, attributeType);
        bestValue = applyTirekPowerDrain(gameId, playerId, attributeType, bestValue);
        return bestValue;
    }

    @Override
    public int resolveLowestMind(Long gameId,
                                 Long playerId,
                                 Long characterId) {
        CharacterConfig characterConfig = requireCharacter(characterId);
        int lowestMind = safeInt(characterConfig.getAttrMind());
        for (PlayerPartnerDetail partner : activePartners(gameId, playerId)) {
            lowestMind = Math.min(lowestMind, resolvePartnerAttribute(gameId, playerId, partner, ATTRIBUTE_MIND));
        }
        lowestMind += resolvePassiveAttributeBonus(gameId, playerId, ATTRIBUTE_MIND);
        return lowestMind;
    }

    private int applyTirekPowerDrain(Long gameId, Long playerId, String attributeType, int value) {
        if (ATTRIBUTE_MIND.equals(attributeType)) {
            return value;
        }
        GameBossDetail activeBoss = gameBossMapper.selectActiveDetailForGame(gameId, null);
        if (activeBoss == null || !BOSS_CODE_TIREK.equals(activeBoss.getBossCode())) {
            return value;
        }
        if (activeBoss.getReleasedByPlayerId() != null && activeBoss.getReleasedByPlayerId().equals(playerId)) {
            GamePlayer player = gamePlayerMapper.selectById(playerId);
            int prestige = player == null || player.getPrestige() == null ? 0 : player.getPrestige();
            return value + (prestige / 5) * 2;
        }
        return Math.max(2, value - 1);
    }

    private CharacterConfig requireCharacter(Long characterId) {
        CharacterConfig characterConfig = characterConfigMapper.selectById(characterId);
        if (characterConfig == null) {
            throw new BusinessException(ErrorCode.CHARACTER_NOT_FOUND);
        }
        return characterConfig;
    }

    private List<PlayerPartnerDetail> activePartners(Long gameId, Long playerId) {
        return playerPartnerMapper.selectActiveDetailsByGameAndPlayer(gameId, playerId);
    }

    private int resolveCharacterAttribute(CharacterConfig characterConfig, String attributeType) {
        return switch (attributeType) {
            case ATTRIBUTE_STRENGTH -> safeInt(characterConfig.getAttrStrength());
            case ATTRIBUTE_SPEED -> safeInt(characterConfig.getAttrSpeed());
            case ATTRIBUTE_SOCIAL -> safeInt(characterConfig.getAttrSocial());
            case ATTRIBUTE_CHARM -> safeInt(characterConfig.getAttrCharm());
            case ATTRIBUTE_MAGIC -> safeInt(characterConfig.getAttrMagic());
            case ATTRIBUTE_MIND -> safeInt(characterConfig.getAttrMind());
            default -> throw new BusinessException(ErrorCode.PARAM_INVALID, "Unknown attribute type");
        };
    }

    private int resolvePartnerAttribute(Long gameId,
                                        Long playerId,
                                        PlayerPartnerDetail partner,
                                        String attributeType) {
        if (ATTRIBUTE_MIND.equals(attributeType)
                && PARTNER_CODE_TRIXIE.equals(partner.getPartnerCode())
                && hasActiveEffectWithPartner(
                gameId,
                playerId,
                PartnerSkillEffectIds.BOND_STARLIGHT_TRIXIE_REFORM_GAIN_PRESTIGE_5,
                PARTNER_CODE_TRIXIE
        )) {
            return 0;
        }
        int value = switch (attributeType) {
            case ATTRIBUTE_STRENGTH -> parseAttribute(partner.getAttrStrength());
            case ATTRIBUTE_SPEED -> parseAttribute(partner.getAttrSpeed());
            case ATTRIBUTE_SOCIAL -> parseAttribute(partner.getAttrSocial());
            case ATTRIBUTE_CHARM -> parseAttribute(partner.getAttrCharm());
            case ATTRIBUTE_MAGIC -> parseAttribute(partner.getAttrMagic());
            case ATTRIBUTE_MIND -> parseAttribute(partner.getAttrMind());
            default -> throw new BusinessException(ErrorCode.PARAM_INVALID, "Unknown attribute type");
        };
        if (ATTRIBUTE_SOCIAL.equals(attributeType)
                && PARTNER_CODE_AUTUMN.equals(partner.getPartnerCode())
                && hasAutumnSocialBond(gameId, playerId)) {
            value++;
        }
        if (ATTRIBUTE_SPEED.equals(attributeType)
                && PARTNER_CODE_TWILIGHT.equals(partner.getPartnerCode())
                && hasActiveEffectWithPartner(
                gameId,
                playerId,
                PartnerSkillEffectIds.BOND_SPIKE_TWILIGHT_ACCEPT_QUEST_SOCIAL_2_SPEED_4,
                PARTNER_CODE_SPIKE
        )) {
            value = Math.max(value, SPIKE_TWILIGHT_BOND_SPEED);
        }
        if (ATTRIBUTE_MAGIC.equals(attributeType)
                && value > 0
                && hasPlayerEffect(
                gameId,
                playerId,
                QuestLifecycleEffectIds.UNFINISHED_MAGIC_PARTNER_MAGIC_PLUS_2
        )) {
            value += 2;
        }
        return value;
    }

    private int parseAttribute(String rawValue) {
        if (rawValue == null || rawValue.isBlank() || "-".equals(rawValue.trim())) {
            return 0;
        }
        try {
            return Integer.parseInt(rawValue.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private int resolvePassiveAttributeBonus(Long gameId, Long playerId, String attributeType) {
        int bonus = 0;
        if (ATTRIBUTE_SOCIAL.equals(attributeType)
                && hasActiveEffectWithPartner(
                gameId,
                playerId,
                PartnerSkillEffectIds.BOND_DJ_OCTAVIA_SOCIAL_PLUS_1,
                PARTNER_CODE_OCTAVIA
        )) {
            bonus++;
        }
        if (ATTRIBUTE_MIND.equals(attributeType)
                && hasActiveEffectWithPartner(
                gameId,
                playerId,
                PartnerSkillEffectIds.BOND_OCTAVIA_DJ_MIND_PLUS_1,
                PARTNER_CODE_DJ
        )) {
            bonus++;
        }
        if (ATTRIBUTE_SOCIAL.equals(attributeType)
                && playerPartnerMapper.countActiveConsideredByGameAndPlayer(gameId, playerId) <= 0
                && partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.BOND_ZECORA_SOLO_SOCIAL_PLUS_2
        ) > 0) {
            bonus += 2;
        }
        if (ATTRIBUTE_MIND.equals(attributeType)
                && hasDiamondCmcMindPenalty(gameId, playerId)) {
            bonus -= 1;
        }
        if (ATTRIBUTE_MIND.equals(attributeType)
                && hasPlayerEffect(gameId, playerId, DiscordChaosEffectIds.MIND_MINUS_2)) {
            bonus -= 2;
        }
        if (ATTRIBUTE_STRENGTH.equals(attributeType)
                && hasPlayerEffect(gameId, playerId, DiscordChaosEffectIds.FLUTTERSHY_STRENGTH_PLUS_2)) {
            bonus += 2;
        }
        if (ATTRIBUTE_SPEED.equals(attributeType)
                && hasPlayerEffect(gameId, playerId, DiscordChaosEffectIds.FLUTTERSHY_SPEED_PLUS_2)) {
            bonus += 2;
        }
        if (ATTRIBUTE_SOCIAL.equals(attributeType)
                && hasPlayerEffect(gameId, playerId, DiscordChaosEffectIds.FLUTTERSHY_SOCIAL_PLUS_2)) {
            bonus += 2;
        }
        if (ATTRIBUTE_MIND.equals(attributeType)
                && hasPlayerEffect(
                gameId,
                playerId,
                QuestLifecycleEffectIds.BOTTLED_ANGER_MIND_MINUS_2_CHECK_DIFFICULTY_PLUS_1
        )) {
            bonus -= 2;
        }
        if (ATTRIBUTE_MIND.equals(attributeType)
                && hasPlayerEffect(
                gameId,
                playerId,
                QuestLifecycleEffectIds.IRON_WILL_TRAINING_MIND_MINUS_1
        )) {
            bonus -= 1;
        }
        if (ATTRIBUTE_MAGIC.equals(attributeType)
                && partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.BOND_STARSWIRL_UNICORN_ALICORN_MAGIC_PLUS_2
        ) > 0) {
            bonus += countExtraUnicornOrAlicornPartners(gameId, playerId) * 2;
        }
        if (ATTRIBUTE_SPEED.equals(attributeType)
                && hasPlayerEffect(gameId, playerId, PartnerSkillEffectIds.SCOOTALOO_NEXT_TURN_SPEED_PLUS_3)) {
            bonus += 3;
        }
        if (ATTRIBUTE_SOCIAL.equals(attributeType)
                && hasPlayerEffect(gameId, playerId, PartnerSkillEffectIds.SCOOTALOO_NEXT_TURN_SOCIAL_PLUS_3)) {
            bonus += 3;
        }
        if (hasPlayerEffect(gameId, playerId, bigBrianEffectId(attributeType))) {
            bonus += BIG_BRIAN_ATTRIBUTE_MODIFIER;
        }
        return bonus;
    }

    private String bigBrianEffectId(String attributeType) {
        return CharacterSkillEffectIds.BIG_BRIAN_SHAPESHIFT_ATTR_PLUS_1 + "_" + attributeType;
    }

    private boolean hasDiamondCmcMindPenalty(Long gameId, Long playerId) {
        if (partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.BOND_DIAMOND_CMC_MIND_MINUS_1
        ) <= 0) {
            return false;
        }
        for (String partnerCode : CMC_CODES) {
            if (partnerSkillMapper.countActivePlayerPartnerByCode(gameId, playerId, partnerCode) > 0) {
                return true;
            }
        }
        return false;
    }

    private boolean hasAutumnSocialBond(Long gameId, Long playerId) {
        return partnerSkillMapper.countActivePlayerEffect(
                gameId,
                playerId,
                PartnerSkillEffectIds.BOND_AUTUMN_FLUTTERSHY_APPLEJACK_SOCIAL_PLUS_1
        ) > 0 && (partnerSkillMapper.countActivePlayerPartnerByCode(gameId, playerId, PARTNER_CODE_FLUTTERSHY) > 0
                || partnerSkillMapper.countActivePlayerPartnerByCode(gameId, playerId, PARTNER_CODE_APPLEJACK) > 0);
    }

    private int countExtraUnicornOrAlicornPartners(Long gameId, Long playerId) {
        int count = 0;
        for (PlayerPartnerDetail partner : activePartners(gameId, playerId)) {
            if (!PARTNER_CODE_STARSWIRL.equals(partner.getPartnerCode())
                    && UNICORN_OR_ALICORN_CODES.contains(partner.getPartnerCode())) {
                count++;
            }
        }
        return count;
    }

    private boolean hasActiveEffectWithPartner(Long gameId, Long playerId, String effectId, String partnerCode) {
        return partnerSkillMapper.countActivePlayerEffect(gameId, playerId, effectId) > 0
                && partnerSkillMapper.countActivePlayerPartnerByCode(gameId, playerId, partnerCode) > 0;
    }

    private boolean hasPlayerEffect(Long gameId, Long playerId, String effectId) {
        return !playerEffectStateMapper.selectActiveByTargetAndEffect(gameId, playerId, effectId).isEmpty();
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
