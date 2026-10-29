package com.ariaplume.es.item.effect.special.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectContext;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectHandler;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectTrigger;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.partner.constant.PartnerConstants;
import com.ariaplume.es.partner.entity.PartnerConfig;
import com.ariaplume.es.partner.entity.PlayerPartner;
import com.ariaplume.es.partner.mapper.PartnerConfigMapper;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class KeyRecruitVillainEffectHandler implements ItemSpecialEffectHandler {

    private static final String EFFECT_ID = "KEY_HELL_LOWEST_PRESTIGE_RECRUIT_VILLAIN";
    private static final String PAYLOAD_PARTNER_ID = "partnerId";
    private static final int HIGH_CONVERTED_PRESTIGE_THRESHOLD = 10;

    private final GamePlayerMapper gamePlayerMapper;
    private final MapCellMapper mapCellMapper;
    private final PartnerConfigMapper partnerConfigMapper;
    private final PlayerPartnerMapper playerPartnerMapper;

    public KeyRecruitVillainEffectHandler(GamePlayerMapper gamePlayerMapper,
                                          MapCellMapper mapCellMapper,
                                          PartnerConfigMapper partnerConfigMapper,
                                          PlayerPartnerMapper playerPartnerMapper) {
        this.gamePlayerMapper = gamePlayerMapper;
        this.mapCellMapper = mapCellMapper;
        this.partnerConfigMapper = partnerConfigMapper;
        this.playerPartnerMapper = playerPartnerMapper;
    }

    @Override
    public String effectId() {
        return EFFECT_ID;
    }

    @Override
    public boolean supports(ItemSpecialEffectTrigger trigger) {
        return ItemSpecialEffectTrigger.ON_PLAY.equals(trigger);
    }

    @Override
    public void execute(ItemSpecialEffectContext context) {
        requireHellCell(context);
        requirePrestigeCondition(context);

        PartnerConfig villain = resolveVillainPartner(context);
        PlayerPartner playerPartner = new PlayerPartner();
        playerPartner.setGameId(context.getGameSession().getId());
        playerPartner.setPlayerId(context.getGamePlayer().getId());
        playerPartner.setPartnerId(villain.getId());
        playerPartner.setStatus(PartnerConstants.PARTNER_STATUS_ACTIVE);
        playerPartnerMapper.insert(playerPartner);

        context.addMessage("Key effect: recruited villain partner " + villain.getPartnerName());
    }

    private void requireHellCell(ItemSpecialEffectContext context) {
        MapCell cell = mapCellMapper.selectById(context.getGamePlayer().getCurrentCellId());
        if (cell == null || !context.getGameSession().getMapConfigId().equals(cell.getMapId())) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "current cell is invalid");
        }
        String name = cell.getCellName() == null ? "" : cell.getCellName().toUpperCase(Locale.ROOT);
        String tags = cell.getInteractionTags() == null ? "" : cell.getInteractionTags().toUpperCase(Locale.ROOT);
        if (!name.contains("HELL") && !name.contains("地狱") && !containsTag(tags, "HELL")) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "key must be submitted at hell cell");
        }
    }

    private void requirePrestigeCondition(ItemSpecialEffectContext context) {
        List<GamePlayer> players = gamePlayerMapper.selectByGameId(context.getGameSession().getId());
        int ownConverted = convertedPrestige(context.getGamePlayer());
        boolean anyGreaterThanThreshold = false;
        int minConverted = ownConverted;
        for (GamePlayer player : players) {
            int converted = convertedPrestige(player);
            if (converted > HIGH_CONVERTED_PRESTIGE_THRESHOLD) {
                anyGreaterThanThreshold = true;
            }
            if (converted < minConverted) {
                minConverted = converted;
            }
        }
        if (!anyGreaterThanThreshold) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "no player has converted prestige greater than 10");
        }
        if (ownConverted > minConverted) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "player is not lowest converted prestige");
        }
    }

    private PartnerConfig resolveVillainPartner(ItemSpecialEffectContext context) {
        Long requestedPartnerId = resolveOptionalLong(context.getPayload(), PAYLOAD_PARTNER_ID);
        if (requestedPartnerId != null) {
            PartnerConfig requested = partnerConfigMapper.selectById(requestedPartnerId);
            if (!isEnabledVillain(requested)) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "partner is not an available villain");
            }
            requireNotRecruited(context, requested.getId());
            return requested;
        }

        List<PartnerConfig> villains = partnerConfigMapper.selectEnabledByType(PartnerConstants.PARTNER_TYPE_VILLAIN);
        for (PartnerConfig villain : villains) {
            if (playerPartnerMapper.selectByGamePlayerAndPartner(
                    context.getGameSession().getId(),
                    context.getGamePlayer().getId(),
                    villain.getId()
            ) == null) {
                return villain;
            }
        }
        throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "no villain partner is available");
    }

    private void requireNotRecruited(ItemSpecialEffectContext context, Long partnerId) {
        if (playerPartnerMapper.selectByGamePlayerAndPartner(
                context.getGameSession().getId(),
                context.getGamePlayer().getId(),
                partnerId
        ) != null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "villain partner already recruited");
        }
    }

    private boolean isEnabledVillain(PartnerConfig partnerConfig) {
        return partnerConfig != null
                && Integer.valueOf(1).equals(partnerConfig.getEnabled())
                && PartnerConstants.PARTNER_TYPE_VILLAIN.equals(partnerConfig.getPartnerType());
    }

    private boolean containsTag(String tags, String expectedTag) {
        for (String tag : tags.split(",")) {
            if (expectedTag.equals(tag.trim())) {
                return true;
            }
        }
        return false;
    }

    private int convertedPrestige(GamePlayer player) {
        return safeInt(player.getPrestige()) + safeInt(player.getCoins());
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private Long resolveOptionalLong(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            return null;
        }
        Object rawValue = payload.get(key);
        if (rawValue instanceof Number number) {
            return number.longValue();
        }
        if (rawValue instanceof String text && !text.isBlank()) {
            try {
                return Long.parseLong(text.trim());
            } catch (NumberFormatException exception) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, key + " must be a number");
            }
        }
        return null;
    }
}
