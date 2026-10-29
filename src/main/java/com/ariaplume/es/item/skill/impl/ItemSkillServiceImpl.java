package com.ariaplume.es.item.skill.impl;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.item.skill.ItemSkillCommand;
import com.ariaplume.es.item.skill.ItemSkillResult;
import com.ariaplume.es.item.skill.ItemSkillService;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.shop.entity.ItemConfig;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class ItemSkillServiceImpl implements ItemSkillService {

    private final GamePlayerMapper gamePlayerMapper;
    private final CharacterConfigMapper characterConfigMapper;
    private final MapCellMapper mapCellMapper;

    public ItemSkillServiceImpl(GamePlayerMapper gamePlayerMapper,
                                CharacterConfigMapper characterConfigMapper,
                                MapCellMapper mapCellMapper) {
        this.gamePlayerMapper = gamePlayerMapper;
        this.characterConfigMapper = characterConfigMapper;
        this.mapCellMapper = mapCellMapper;
    }

    @Override
    public ItemSkillResult execute(ItemSkillCommand command) {
        ItemConfig itemConfig = command.getItemConfig();
        if (ItemConstants.ITEM_EFFECT_RESTORE_SOCIAL.equals(itemConfig.getEffectType())) {
            return restoreSocial(command.getGamePlayer(), itemConfig);
        }

        if (ItemConstants.ITEM_EFFECT_TELEPORT_TO_CELL.equals(itemConfig.getEffectType())) {
            return teleport(command.getGamePlayer(), itemConfig, command.getPayload());
        }

        throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "该技能道具暂未配置可执行效果");
    }

    private ItemSkillResult restoreSocial(GamePlayer gamePlayer, ItemConfig itemConfig) {
        CharacterConfig characterConfig = characterConfigMapper.selectById(gamePlayer.getInitialCharacterId());
        if (characterConfig == null) {
            throw new BusinessException(ErrorCode.CHARACTER_NOT_FOUND);
        }

        int currentSocial = gamePlayer.getCurrentSocialPoints() == null ? 0 : gamePlayer.getCurrentSocialPoints();
        int maxSocial = characterConfig.getAttrSocial() == null ? currentSocial : characterConfig.getAttrSocial();
        int delta = itemConfig.getEffectValue() == null ? 0 : itemConfig.getEffectValue();
        int socialAfter = Math.min(maxSocial, currentSocial + delta);
        int actualDelta = socialAfter - currentSocial;
        gamePlayerMapper.updateSocialPoints(gamePlayer.getId(), socialAfter);

        return new ItemSkillResult(
                0,
                gamePlayer.getCurrentSpeedPoints(),
                actualDelta,
                socialAfter,
                null,
                null,
                "恢复社交点 " + actualDelta + " 点"
        );
    }

    private ItemSkillResult teleport(GamePlayer gamePlayer,
                                     ItemConfig itemConfig,
                                     Map<String, Object> payload) {
        Long targetCellId = resolveTargetCellId(itemConfig, payload);
        MapCell targetCell = mapCellMapper.selectById(targetCellId);
        if (targetCell == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "目标格子不存在");
        }

        Long fromCellId = gamePlayer.getCurrentCellId();
        int speedAfter = gamePlayer.getCurrentSpeedPoints() == null ? 0 : gamePlayer.getCurrentSpeedPoints();
        gamePlayerMapper.updateCurrentCellAndSpeedPoints(gamePlayer.getId(), targetCellId, speedAfter);

        return new ItemSkillResult(
                0,
                speedAfter,
                0,
                gamePlayer.getCurrentSocialPoints(),
                fromCellId,
                targetCellId,
                "传送到格子 " + targetCellId
        );
    }

    private Long resolveTargetCellId(ItemConfig itemConfig, Map<String, Object> payload) {
        if (payload != null && payload.containsKey("targetCellId")) {
            Object rawTargetCellId = payload.get("targetCellId");
            if (rawTargetCellId instanceof Number number) {
                return number.longValue();
            }
            if (rawTargetCellId instanceof String text && !text.isBlank()) {
                try {
                    return Long.parseLong(text);
                } catch (NumberFormatException exception) {
                    throw new BusinessException(ErrorCode.PARAM_INVALID, "targetCellId 必须是数字");
                }
            }
        }

        if (itemConfig.getEffectValue() == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "技能道具缺少目标格子配置");
        }

        return itemConfig.getEffectValue().longValue();
    }
}
