package com.ariaplume.es.game.view;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.vo.EffectiveAttributesVO;
import com.ariaplume.es.game.vo.PlayerViewPlayerVO;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.rule.attribute.TeamAttributeService;
import com.ariaplume.es.rule.prestige.EquivalentPrestigeService;
import com.ariaplume.es.shop.mapper.ItemEffectStateMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import com.ariaplume.es.user.entity.AppUser;
import com.ariaplume.es.user.mapper.AppUserMapper;
import org.springframework.stereotype.Component;

@Component
public class PlayerViewPlayerAssembler {

    private static final String STRENGTH = "STRENGTH";
    private static final String SPEED = "SPEED";
    private static final String SOCIAL = "SOCIAL";
    private static final String CHARM = "CHARM";
    private static final String MAGIC = "MAGIC";
    private static final String MIND = "MIND";

    private final MapCellMapper mapCellMapper;
    private final CharacterConfigMapper characterConfigMapper;
    private final AppUserMapper appUserMapper;
    private final EquivalentPrestigeService equivalentPrestigeService;
    private final TeamAttributeService teamAttributeService;
    private final PlayerItemMapper playerItemMapper;
    private final ItemEffectStateMapper itemEffectStateMapper;

    public PlayerViewPlayerAssembler(MapCellMapper mapCellMapper,
                                     CharacterConfigMapper characterConfigMapper,
                                     AppUserMapper appUserMapper,
                                     EquivalentPrestigeService equivalentPrestigeService,
                                     TeamAttributeService teamAttributeService,
                                     PlayerItemMapper playerItemMapper,
                                     ItemEffectStateMapper itemEffectStateMapper) {
        this.mapCellMapper = mapCellMapper;
        this.characterConfigMapper = characterConfigMapper;
        this.appUserMapper = appUserMapper;
        this.equivalentPrestigeService = equivalentPrestigeService;
        this.teamAttributeService = teamAttributeService;
        this.playerItemMapper = playerItemMapper;
        this.itemEffectStateMapper = itemEffectStateMapper;
    }

    public PlayerViewPlayerVO assemble(GamePlayer gamePlayer) {
        MapCell currentCell = mapCellMapper.selectById(gamePlayer.getCurrentCellId());
        CharacterConfig characterConfig = characterConfigMapper.selectById(gamePlayer.getInitialCharacterId());
        if (characterConfig == null) {
            throw new BusinessException(ErrorCode.CHARACTER_NOT_FOUND);
        }
        AppUser appUser = appUserMapper.selectById(gamePlayer.getUserId());
        if (appUser == null) {
            throw new BusinessException(ErrorCode.USER_NOT_FOUND);
        }

        return new PlayerViewPlayerVO(
                gamePlayer.getId(),
                gamePlayer.getUserId(),
                gamePlayer.getInitialCharacterId(),
                characterConfig.getCode(),
                characterConfig.getName(),
                characterConfig.getTitle(),
                characterConfig.getSkillName(),
                characterConfig.getSkillText(),
                characterConfig.getSkillEffectId(),
                gamePlayer.getTurnOrder(),
                gamePlayer.getCurrentCellId(),
                currentCell == null ? null : currentCell.getCellCode(),
                currentCell == null ? null : currentCell.getCellName(),
                gamePlayer.getCoins(),
                gamePlayer.getPrestige(),
                equivalentPrestigeService.calculate(gamePlayer.getGameId(), gamePlayer.getId()).getTotalPrestige(),
                gamePlayer.getCurrentSpeedPoints(),
                gamePlayer.getCurrentSocialPoints(),
                gamePlayer.getIsConnected(),
                appUser.getNickname(),
                resolveEffectiveAttributes(gamePlayer)
        );
    }

    private EffectiveAttributesVO resolveEffectiveAttributes(GamePlayer gamePlayer) {
        return new EffectiveAttributesVO(
                resolveEffectiveAttribute(gamePlayer, STRENGTH),
                resolveEffectiveAttribute(gamePlayer, SPEED),
                resolveEffectiveAttribute(gamePlayer, SOCIAL),
                resolveEffectiveAttribute(gamePlayer, CHARM),
                resolveEffectiveAttribute(gamePlayer, MAGIC),
                resolveEffectiveAttribute(gamePlayer, MIND)
        );
    }

    private int resolveEffectiveAttribute(GamePlayer gamePlayer, String attributeType) {
        int teamValue = teamAttributeService.resolveBestAttribute(
                gamePlayer.getGameId(),
                gamePlayer.getId(),
                gamePlayer.getInitialCharacterId(),
                attributeType
        );
        Integer equipmentModifier = playerItemMapper.sumEquippedCheckModifier(
                gamePlayer.getGameId(),
                gamePlayer.getId(),
                attributeType
        );
        Integer turnModifier = itemEffectStateMapper.sumActiveTurnBonus(
                gamePlayer.getGameId(),
                gamePlayer.getId(),
                attributeType
        );
        return teamValue + safeInt(equipmentModifier) + safeInt(turnModifier);
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
