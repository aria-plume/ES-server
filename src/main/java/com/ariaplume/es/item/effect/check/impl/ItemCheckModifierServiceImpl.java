package com.ariaplume.es.item.effect.check.impl;

import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.item.effect.check.ItemCheckModifierContext;
import com.ariaplume.es.item.effect.check.ItemCheckModifierProvider;
import com.ariaplume.es.item.effect.check.ItemCheckModifierResult;
import com.ariaplume.es.item.effect.check.ItemCheckModifierService;
import com.ariaplume.es.partner.constant.PartnerSkillEffectIds;
import com.ariaplume.es.partner.mapper.PartnerSkillMapper;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import com.ariaplume.es.rule.attribute.TeamAttributeService;
import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import com.ariaplume.es.shop.entity.ItemConfig;
import com.ariaplume.es.shop.mapper.ItemEffectStateMapper;
import com.ariaplume.es.shop.mapper.PlayerItemMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ItemCheckModifierServiceImpl implements ItemCheckModifierService {

    private static final String ATTRIBUTE_CHARM = "CHARM";

    private final PlayerItemMapper playerItemMapper;
    private final ItemEffectStateMapper itemEffectStateMapper;
    private final PlayerPartnerMapper playerPartnerMapper;
    private final PartnerSkillMapper partnerSkillMapper;
    private final TeamAttributeService teamAttributeService;
    private final List<ItemCheckModifierProvider> providers;

    public ItemCheckModifierServiceImpl(PlayerItemMapper playerItemMapper,
                                        ItemEffectStateMapper itemEffectStateMapper,
                                        PlayerPartnerMapper playerPartnerMapper,
                                        PartnerSkillMapper partnerSkillMapper,
                                        TeamAttributeService teamAttributeService,
                                        List<ItemCheckModifierProvider> providers) {
        this.playerItemMapper = playerItemMapper;
        this.itemEffectStateMapper = itemEffectStateMapper;
        this.playerPartnerMapper = playerPartnerMapper;
        this.partnerSkillMapper = partnerSkillMapper;
        this.teamAttributeService = teamAttributeService;
        this.providers = providers;
    }

    @Override
    public ItemCheckModifierResult resolveModifiers(GameCheckCommand command, CharacterConfig characterConfig) {
        boolean noActivePartner = playerPartnerMapper.countActiveConsideredByGameAndPlayer(
                command.getGameId(),
                command.getPlayerId()
        ) <= 0;
        List<ItemConfig> equippedItems = playerItemMapper.selectEquippedItemConfigs(
                command.getGameId(),
                command.getPlayerId()
        );
        ItemCheckModifierContext equippedContext = new ItemCheckModifierContext(
                command,
                characterConfig,
                equippedItems,
                noActivePartner,
                0
        );

        List<ItemConfig> activeEquipmentItems = new ArrayList<>(equippedItems);
        if (shouldActivateHandEquipment(equippedContext)) {
            activeEquipmentItems.addAll(playerItemMapper.selectHandEquipmentItemConfigs(
                    command.getGameId(),
                    command.getPlayerId()
            ));
        }

        int teamCharm = teamAttributeService.resolveBestAttribute(
                        command.getGameId(),
                        command.getPlayerId(),
                        command.getCharacterId(),
                        ATTRIBUTE_CHARM
                )
                + resolveEquipmentAttributeModifier(command, activeEquipmentItems, ATTRIBUTE_CHARM)
                + resolveTurnBonus(command, ATTRIBUTE_CHARM)
                + resolveTeamAttributeModifier(command, characterConfig, activeEquipmentItems, noActivePartner, ATTRIBUTE_CHARM);
        ItemCheckModifierContext context = new ItemCheckModifierContext(
                command,
                characterConfig,
                activeEquipmentItems,
                noActivePartner,
                teamCharm
        );

        int attributeModifier = resolveEquipmentAttributeModifier(
                command,
                activeEquipmentItems,
                command.getAttributeType()
        ) + resolveTurnBonus(command, command.getAttributeType());
        int difficultyModifier = 0;
        for (ItemCheckModifierProvider provider : providers) {
            attributeModifier += provider.resolveAttributeModifier(context, command.getAttributeType());
            difficultyModifier += provider.resolveDifficultyModifier(context);
        }

        return new ItemCheckModifierResult(attributeModifier, difficultyModifier);
    }

    private boolean shouldActivateHandEquipment(ItemCheckModifierContext context) {
        for (ItemCheckModifierProvider provider : providers) {
            if (provider.activatesHandEquipment(context)) {
                return true;
            }
        }
        return context.isNoActivePartner()
                && partnerSkillMapper.countActivePlayerEffect(
                context.getCommand().getGameId(),
                context.getCommand().getPlayerId(),
                PartnerSkillEffectIds.DOCTOR_NOT_CONSIDERED_PARTNER_HAND_EQUIPMENT_IF_SOLO
        ) > 0;
    }

    private int resolveTeamAttributeModifier(GameCheckCommand command,
                                             CharacterConfig characterConfig,
                                             List<ItemConfig> activeEquipmentItems,
                                             boolean noActivePartner,
                                             String attributeType) {
        ItemCheckModifierContext context = new ItemCheckModifierContext(
                command,
                characterConfig,
                activeEquipmentItems,
                noActivePartner,
                0
        );
        int modifier = 0;
        for (ItemCheckModifierProvider provider : providers) {
            modifier += provider.resolveTeamAttributeModifier(context, attributeType);
        }
        return modifier;
    }

    private int resolveEquipmentAttributeModifier(GameCheckCommand command,
                                                  List<ItemConfig> activeEquipmentItems,
                                                  String attributeType) {
        int modifier = 0;
        int positiveModifier = 0;
        for (ItemConfig itemConfig : activeEquipmentItems) {
            int itemModifier = resolveItemAttributeModifier(itemConfig, attributeType);
            modifier += itemModifier;
            if (itemModifier > 0) {
                positiveModifier += itemModifier;
            }
        }

        ItemCheckModifierContext context = new ItemCheckModifierContext(
                command,
                null,
                activeEquipmentItems,
                false,
                0
        );
        for (ItemCheckModifierProvider provider : providers) {
            if (provider.doublesPositiveEquipmentAttributes(context)) {
                modifier += positiveModifier;
                break;
            }
        }
        return modifier;
    }

    private int resolveTurnBonus(GameCheckCommand command, String attributeType) {
        Integer turnBonus = itemEffectStateMapper.sumActiveTurnBonus(
                command.getGameId(),
                command.getPlayerId(),
                attributeType
        );
        return turnBonus == null ? 0 : turnBonus;
    }

    private int resolveItemAttributeModifier(ItemConfig itemConfig, String attributeType) {
        if ("STRENGTH".equals(attributeType)) {
            return safeInt(itemConfig.getAttrStrengthDelta());
        } else if ("SPEED".equals(attributeType)) {
            return safeInt(itemConfig.getAttrSpeedDelta());
        } else if ("SOCIAL".equals(attributeType)) {
            return safeInt(itemConfig.getAttrSocialDelta());
        } else if (ATTRIBUTE_CHARM.equals(attributeType)) {
            return safeInt(itemConfig.getAttrCharmDelta());
        } else if ("MAGIC".equals(attributeType)) {
            return safeInt(itemConfig.getAttrMagicDelta());
        } else if ("MIND".equals(attributeType)) {
            return safeInt(itemConfig.getAttrMindDelta());
        }
        return 0;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }
}
