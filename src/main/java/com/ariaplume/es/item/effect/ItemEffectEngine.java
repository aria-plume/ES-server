package com.ariaplume.es.item.effect;

import com.ariaplume.es.item.constant.ItemConstants;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.shop.entity.ItemConfig;
import com.ariaplume.es.shop.mapper.ItemEffectStateMapper;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class ItemEffectEngine {

    private static final String[] ATTRIBUTE_TYPES = {"STRENGTH", "SPEED", "SOCIAL", "CHARM", "MAGIC", "MIND"};

    private final ItemEffectStateMapper itemEffectStateMapper;
    private final GamePlayerMapper gamePlayerMapper;
    private final ItemSpecialEffectService itemSpecialEffectService;

    public ItemEffectEngine(ItemEffectStateMapper itemEffectStateMapper,
                            GamePlayerMapper gamePlayerMapper,
                            ItemSpecialEffectService itemSpecialEffectService) {
        this.itemEffectStateMapper = itemEffectStateMapper;
        this.gamePlayerMapper = gamePlayerMapper;
        this.itemSpecialEffectService = itemSpecialEffectService;
    }

    public ItemEffectExecutionResult executeUse(GameSession gameSession,
                                                GamePlayer gamePlayer,
                                                ItemConfig itemConfig,
                                                int currentSpeedAfter,
                                                Integer currentSocialAfter,
                                                Map<String, Object> payload) {
        ItemEffectExecutionResult result = new ItemEffectExecutionResult(currentSpeedAfter, currentSocialAfter);
        if (ItemConstants.ITEM_TYPE_CONSUMABLE.equals(itemConfig.getItemType())) {
            applyAttributeEffects(gameSession, gamePlayer, itemConfig, result);
        }
        itemSpecialEffectService.executeUse(gameSession, gamePlayer, itemConfig, payload, result);
        if (result.getPrestigeAfter() != null) {
            gamePlayerMapper.updatePrestige(gamePlayer.getId(), result.getPrestigeAfter());
        }
        return result;
    }

    public ItemEffectExecutionResult executeSell(GameSession gameSession,
                                                 GamePlayer gamePlayer,
                                                 ItemConfig itemConfig,
                                                 int coinsAfter,
                                                 int socialAfter,
                                                 Map<String, Object> payload) {
        ItemEffectExecutionResult result = new ItemEffectExecutionResult(coinsAfter);
        itemSpecialEffectService.executeSell(gameSession, gamePlayer, itemConfig, payload, result);

        boolean prestigeChanged = result.getPrestigeAfter() != null;
        boolean coinsChanged = result.getCoinsAfter() != coinsAfter;
        if (prestigeChanged) {
            gamePlayerMapper.updateCoinsPrestigeAndSocialPoints(
                    gamePlayer.getId(),
                    result.getCoinsAfter(),
                    result.getPrestigeAfter(),
                    socialAfter
            );
        } else if (coinsChanged) {
            gamePlayerMapper.updateCoinsAndSocialPoints(
                    gamePlayer.getId(),
                    result.getCoinsAfter(),
                    socialAfter
            );
        }
        return result;
    }

    public void executeTurnStart(GameSession gameSession,
                                 GamePlayer gamePlayer,
                                 List<String> logs) {
        itemSpecialEffectService.executeTurnStart(gameSession, gamePlayer, logs);
    }

    private void applyAttributeEffects(GameSession gameSession,
                                       GamePlayer gamePlayer,
                                       ItemConfig itemConfig,
                                       ItemEffectExecutionResult result) {
        int expiresRound = resolveExpiresRound(gameSession, itemConfig);
        applyAttributeBonus(gameSession, gamePlayer, "STRENGTH", safeInt(itemConfig.getAttrStrengthDelta()), expiresRound, result);
        applyAttributeBonus(gameSession, gamePlayer, "SPEED", safeInt(itemConfig.getAttrSpeedDelta()), expiresRound, result);
        applyAttributeBonus(gameSession, gamePlayer, "SOCIAL", safeInt(itemConfig.getAttrSocialDelta()), expiresRound, result);
        applyAttributeBonus(gameSession, gamePlayer, "CHARM", safeInt(itemConfig.getAttrCharmDelta()), expiresRound, result);
        applyAttributeBonus(gameSession, gamePlayer, "MAGIC", safeInt(itemConfig.getAttrMagicDelta()), expiresRound, result);
        applyAttributeBonus(gameSession, gamePlayer, "MIND", safeInt(itemConfig.getAttrMindDelta()), expiresRound, result);
    }

    private void applyAttributeBonus(GameSession gameSession,
                                     GamePlayer gamePlayer,
                                     String attributeType,
                                     int modifier,
                                     int expiresRound,
                                     ItemEffectExecutionResult result) {
        if (modifier == 0 || !isAttributeType(attributeType)) {
            return;
        }

        itemEffectStateMapper.insertTurnBonus(
                gameSession.getId(),
                gamePlayer.getId(),
                attributeType,
                modifier,
                expiresRound
        );

        if ("SPEED".equals(attributeType)) {
            int speedAfter = result.getSpeedAfter() + modifier;
            gamePlayerMapper.updateSpeedPoints(gamePlayer.getId(), speedAfter);
            result.addSpeedDelta(modifier, speedAfter);
        } else if ("SOCIAL".equals(attributeType)) {
            int currentSocial = result.getSocialAfter() == null
                    ? safeInt(gamePlayer.getCurrentSocialPoints())
                    : result.getSocialAfter();
            int socialAfter = currentSocial + modifier;
            gamePlayerMapper.updateSocialPoints(gamePlayer.getId(), socialAfter);
            result.addSocialDelta(modifier, socialAfter);
        }

        result.addMessage(attributeType + " +" + modifier + ", 持续到第 " + expiresRound + " 轮");
    }

    private int resolveExpiresRound(GameSession gameSession, ItemConfig itemConfig) {
        int durationValue = itemConfig.getAttributeDurationValue() == null
                || itemConfig.getAttributeDurationValue() < 1
                ? 1
                : itemConfig.getAttributeDurationValue();
        return gameSession.getCurrentRound() + durationValue - 1;
    }

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private boolean isAttributeType(String attributeType) {
        for (String validAttribute : ATTRIBUTE_TYPES) {
            if (validAttribute.equals(attributeType)) {
                return true;
            }
        }
        return false;
    }
}
