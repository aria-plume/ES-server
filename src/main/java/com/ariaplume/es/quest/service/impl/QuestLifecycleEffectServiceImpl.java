package com.ariaplume.es.quest.service.impl;

import com.ariaplume.es.effect.entity.PlayerEffectState;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.quest.constant.QuestLifecycleEffectIds;
import com.ariaplume.es.quest.entity.QuestConfig;
import com.ariaplume.es.quest.service.QuestLifecycleEffectService;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

@Service
public class QuestLifecycleEffectServiceImpl implements QuestLifecycleEffectService {

    private static final String STATUS_ACTIVE = "ACTIVE";

    private final PlayerEffectStateMapper playerEffectStateMapper;

    public QuestLifecycleEffectServiceImpl(PlayerEffectStateMapper playerEffectStateMapper) {
        this.playerEffectStateMapper = playerEffectStateMapper;
    }

    @Override
    public List<String> applyOnAccept(GameSession gameSession,
                                      GamePlayer gamePlayer,
                                      QuestConfig questConfig) {
        if (gameSession == null || gamePlayer == null || questConfig == null
                || !hasText(questConfig.getOnAcceptSpecialEffectId())) {
            return Collections.emptyList();
        }
        String effectId = questConfig.getOnAcceptSpecialEffectId();
        if (!isSupportedLifecycleEffect(effectId)) {
            return Collections.singletonList("quest accept effect not implemented: "
                    + effectId);
        }
        if (playerEffectStateMapper.countActiveByTargetAndEffect(
                gameSession.getId(),
                gamePlayer.getId(),
                effectId
        ) > 0) {
            return Collections.emptyList();
        }

        PlayerEffectState effectState = new PlayerEffectState();
        effectState.setGameId(gameSession.getId());
        effectState.setSourcePlayerId(gamePlayer.getId());
        effectState.setTargetPlayerId(gamePlayer.getId());
        effectState.setSourceItemId(null);
        effectState.setSpecialEffectId(effectId);
        effectState.setStatus(STATUS_ACTIVE);
        effectState.setStartRound(gameSession.getCurrentRound());
        effectState.setStartTurnSeq(safeTurnSeq(gameSession.getCurrentTurnSeq()));
        effectState.setExpireRound(null);
        effectState.setExpireTurnSeq(null);
        effectState.setRemainingTriggerCount(null);
        playerEffectStateMapper.insert(effectState);

        return Collections.singletonList(effectMessage(effectId));
    }

    @Override
    public List<String> clearOnComplete(GamePlayer gamePlayer,
                                        QuestConfig questConfig) {
        if (gamePlayer == null || questConfig == null || !hasText(questConfig.getOnAcceptSpecialEffectId())) {
            return Collections.emptyList();
        }
        int updatedRows = playerEffectStateMapper.consumeActiveByTargetAndEffect(
                gamePlayer.getGameId(),
                gamePlayer.getId(),
                questConfig.getOnAcceptSpecialEffectId()
        );
        if (updatedRows <= 0) {
            return Collections.emptyList();
        }
        return Collections.singletonList("quest effect cleared: " + questConfig.getOnAcceptSpecialEffectId());
    }

    private Long safeTurnSeq(Long turnSeq) {
        return turnSeq == null || turnSeq < 1 ? 1L : turnSeq;
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private boolean isSupportedLifecycleEffect(String effectId) {
        return QuestLifecycleEffectIds.BOTTLED_ANGER_MIND_MINUS_2_CHECK_DIFFICULTY_PLUS_1.equals(effectId)
                || QuestLifecycleEffectIds.WINTER_WRAP_UP_CHECK_DIFFICULTY_PLUS_1.equals(effectId)
                || QuestLifecycleEffectIds.IRON_WILL_TRAINING_MIND_MINUS_1.equals(effectId)
                || QuestLifecycleEffectIds.UNFINISHED_MAGIC_PARTNER_MAGIC_PLUS_2.equals(effectId)
                || QuestLifecycleEffectIds.ALICORN_RECRUIT_PRESTIGE_COST_MINUS_3.equals(effectId);
    }

    private String effectMessage(String effectId) {
        if (QuestLifecycleEffectIds.BOTTLED_ANGER_MIND_MINUS_2_CHECK_DIFFICULTY_PLUS_1.equals(effectId)) {
            return "quest effect active: team mind -2 and check difficulty +1";
        }
        if (QuestLifecycleEffectIds.WINTER_WRAP_UP_CHECK_DIFFICULTY_PLUS_1.equals(effectId)) {
            return "quest effect active: check difficulty +1";
        }
        if (QuestLifecycleEffectIds.IRON_WILL_TRAINING_MIND_MINUS_1.equals(effectId)) {
            return "quest effect active: team mind -1";
        }
        if (QuestLifecycleEffectIds.UNFINISHED_MAGIC_PARTNER_MAGIC_PLUS_2.equals(effectId)) {
            return "quest effect active: partners with magic panels gain magic +2";
        }
        if (QuestLifecycleEffectIds.ALICORN_RECRUIT_PRESTIGE_COST_MINUS_3.equals(effectId)) {
            return "quest effect active: alicorn recruit prestige cost -3";
        }
        return "quest effect active: " + effectId;
    }
}
