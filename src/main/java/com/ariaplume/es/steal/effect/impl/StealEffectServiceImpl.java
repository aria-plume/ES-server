package com.ariaplume.es.steal.effect.impl;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.effect.entity.PlayerEffectState;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.item.effect.check.ItemCheckModifierResult;
import com.ariaplume.es.item.effect.check.ItemCheckModifierService;
import com.ariaplume.es.partner.constant.PartnerConstants;
import com.ariaplume.es.partner.entity.PlayerPartner;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import com.ariaplume.es.shop.entity.PlayerItem;
import com.ariaplume.es.shop.mapper.GameItemCardMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import com.ariaplume.es.steal.effect.StealEffectService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class StealEffectServiceImpl implements StealEffectService {

    public static final String EFFECT_BLACK_STONE = "BLACK_STONE_STEAL_DISABLE_TARGET";
    public static final String EFFECT_BOW = "BOW_MIND_GTE_5_UNTARGETABLE";
    public static final String EFFECT_MASK = "MASK_STEAL_FAIL_CANCEL_PENALTY";
    private static final String DISABLE_TARGET_EQUIPMENT = "EQUIPMENT";
    private static final String DISABLE_TARGET_PARTNER = "PARTNER";

    private final CharacterConfigMapper characterConfigMapper;
    private final ItemCheckModifierService itemCheckModifierService;
    private final PlayerItemMapper playerItemMapper;
    private final PlayerPartnerMapper playerPartnerMapper;
    private final PlayerEffectStateMapper playerEffectStateMapper;
    private final GameItemCardMapper gameItemCardMapper;

    public StealEffectServiceImpl(CharacterConfigMapper characterConfigMapper,
                                  ItemCheckModifierService itemCheckModifierService,
                                  PlayerItemMapper playerItemMapper,
                                  PlayerPartnerMapper playerPartnerMapper,
                                  PlayerEffectStateMapper playerEffectStateMapper,
                                  GameItemCardMapper gameItemCardMapper) {
        this.characterConfigMapper = characterConfigMapper;
        this.itemCheckModifierService = itemCheckModifierService;
        this.playerItemMapper = playerItemMapper;
        this.playerPartnerMapper = playerPartnerMapper;
        this.playerEffectStateMapper = playerEffectStateMapper;
        this.gameItemCardMapper = gameItemCardMapper;
    }

    @Override
    public Set<String> implementedEffectIds() {
        return Set.of(EFFECT_BLACK_STONE, EFFECT_BOW, EFFECT_MASK);
    }

    @Override
    public void applyBeforePlayerStealCheck(GameSession gameSession,
                                            GamePlayer thief,
                                            GamePlayer targetPlayer,
                                            Long stateVersion,
                                            Map<String, Object> payload,
                                            List<String> logs) {
        applyBlackStoneDisableIfRequested(gameSession, thief, targetPlayer, payload, logs);
        validateBowTargetProtection(gameSession, thief, targetPlayer, stateVersion);
    }

    @Override
    public boolean cancelFailurePenaltyIfRequested(GameSession gameSession,
                                                   GamePlayer thief,
                                                   Map<String, Object> payload,
                                                   List<String> logs) {
        boolean requested = resolveBoolean(payload, "useMask")
                || resolveOptionalLong(payload, "maskPlayerItemId") != null;
        if (!requested) {
            return false;
        }

        Long maskPlayerItemId = resolveOptionalLong(payload, "maskPlayerItemId");
        PlayerItem mask = playerItemMapper.selectHandItemBySpecialEffect(
                gameSession.getId(),
                thief.getId(),
                EFFECT_MASK,
                maskPlayerItemId
        );
        if (mask == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "mask item is not available");
        }

        playerItemMapper.updateLocation(mask.getId(), ItemConstants.ITEM_LOCATION_USED);
        if (mask.getItemCardId() != null) {
            gameItemCardMapper.discardCard(mask.getItemCardId(), "USED");
        }
        logs.add("偷窃失败，但弃掉面具免除了监狱惩罚");
        return true;
    }

    private void applyBlackStoneDisableIfRequested(GameSession gameSession,
                                                   GamePlayer thief,
                                                   GamePlayer targetPlayer,
                                                   Map<String, Object> payload,
                                                   List<String> logs) {
        String disableType = resolveOptionalText(payload, "disableTargetType");
        if (disableType == null) {
            return;
        }
        if (playerItemMapper.countEquippedSpecialEffect(gameSession.getId(), thief.getId(), EFFECT_BLACK_STONE) <= 0) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "black stone is not equipped");
        }

        if (DISABLE_TARGET_EQUIPMENT.equals(disableType)) {
            PlayerItem equipment = resolveTargetEquipment(gameSession, targetPlayer, payload);
            insertTemporaryDisableEffect(gameSession, thief, targetPlayer, equipment.getId());
            logs.add("黑色玄石使目标的一件装备暂时失效");
            return;
        }
        if (DISABLE_TARGET_PARTNER.equals(disableType)) {
            PlayerPartner partner = resolveTargetPartner(gameSession, targetPlayer, payload);
            insertTemporaryDisableEffect(gameSession, thief, targetPlayer, partner.getId());
            logs.add("黑色玄石使目标的一个伙伴暂时失效");
            return;
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "unknown disable target type");
    }

    private PlayerItem resolveTargetEquipment(GameSession gameSession,
                                              GamePlayer targetPlayer,
                                              Map<String, Object> payload) {
        Long targetPlayerItemId = resolveOptionalLong(payload, "disablePlayerItemId");
        PlayerItem equipment = targetPlayerItemId == null
                ? playerItemMapper.selectEquippedItem(gameSession.getId(), targetPlayer.getId())
                : playerItemMapper.selectEquippedPlayerItem(gameSession.getId(), targetPlayer.getId(), targetPlayerItemId);
        if (equipment == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target has no equipment to disable");
        }
        return equipment;
    }

    private PlayerPartner resolveTargetPartner(GameSession gameSession,
                                               GamePlayer targetPlayer,
                                               Map<String, Object> payload) {
        Long targetPlayerPartnerId = resolveOptionalLong(payload, "disablePlayerPartnerId");
        PlayerPartner partner = playerPartnerMapper.selectStealablePartner(
                gameSession.getId(),
                targetPlayer.getId(),
                targetPlayerPartnerId
        );
        if (partner == null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target has no partner to disable");
        }
        return partner;
    }

    private void insertTemporaryDisableEffect(GameSession gameSession,
                                              GamePlayer thief,
                                              GamePlayer targetPlayer,
                                              Long disabledRuntimeObjectId) {
        PlayerEffectState effectState = new PlayerEffectState();
        effectState.setGameId(gameSession.getId());
        effectState.setSourcePlayerId(thief.getId());
        effectState.setTargetPlayerId(targetPlayer.getId());
        effectState.setSourceItemId(disabledRuntimeObjectId);
        effectState.setSpecialEffectId(EFFECT_BLACK_STONE);
        effectState.setStatus("ACTIVE");
        effectState.setStartRound(gameSession.getCurrentRound());
        effectState.setStartTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        effectState.setExpireTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        playerEffectStateMapper.insert(effectState);
    }

    private void validateBowTargetProtection(GameSession gameSession,
                                             GamePlayer thief,
                                             GamePlayer targetPlayer,
                                             Long stateVersion) {
        if (playerItemMapper.countEquippedSpecialEffect(gameSession.getId(), targetPlayer.getId(), EFFECT_BOW) <= 0) {
            return;
        }
        if (playerPartnerMapper.countActiveByGamePlayerAndType(
                gameSession.getId(),
                thief.getId(),
                PartnerConstants.PARTNER_TYPE_VILLAIN
        ) > 0) {
            return;
        }
        CharacterConfig characterConfig = characterConfigMapper.selectById(targetPlayer.getInitialCharacterId());
        if (characterConfig == null) {
            throw new BusinessException(ErrorCode.CHARACTER_NOT_FOUND);
        }
        int baseMind = characterConfig.getAttrMind() == null ? 0 : characterConfig.getAttrMind();
        ItemCheckModifierResult modifierResult = itemCheckModifierService.resolveModifiers(new GameCheckCommand(
                gameSession.getId(),
                targetPlayer.getId(),
                targetPlayer.getInitialCharacterId(),
                targetPlayer.getCurrentCellId(),
                stateVersion,
                "ATTRIBUTE_TOTAL",
                "MIND",
                0,
                0
        ), characterConfig);
        if (baseMind + modifierResult.getAttributeModifier() >= 5) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "target is protected by bow");
        }
    }

    private String resolveOptionalText(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            return null;
        }
        Object rawValue = payload.get(key);
        if (rawValue == null) {
            return null;
        }
        String value = rawValue.toString().trim();
        return value.isEmpty() ? null : value.toUpperCase(Locale.ROOT);
    }

    private boolean resolveBoolean(Map<String, Object> payload, String key) {
        if (payload == null || !payload.containsKey(key)) {
            return false;
        }
        Object rawValue = payload.get(key);
        if (rawValue instanceof Boolean booleanValue) {
            return booleanValue;
        }
        if (rawValue instanceof String text) {
            return Boolean.parseBoolean(text);
        }
        return false;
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
                return Long.valueOf(text);
            } catch (NumberFormatException e) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "invalid " + key);
            }
        }
        return null;
    }

    private long safeTurnSeq(Long currentTurnSeq) {
        return currentTurnSeq == null || currentTurnSeq < 1 ? 1L : currentTurnSeq;
    }
}
