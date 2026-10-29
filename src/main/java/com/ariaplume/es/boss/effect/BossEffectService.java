package com.ariaplume.es.boss.effect;

import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class BossEffectService {

    private final BossEffectRegistry bossEffectRegistry;

    public BossEffectService(BossEffectRegistry bossEffectRegistry) {
        this.bossEffectRegistry = bossEffectRegistry;
    }

    public void executeReleaseEffects(GameSession gameSession,
                                      GamePlayer gamePlayer,
                                      GameBossDetail boss,
                                      List<String> logs) {
        bossEffectRegistry.execute(
                boss.getSuppressionEffectId(),
                BossEffectTrigger.ON_RELEASE_SUPPRESSION,
                new BossEffectContext(BossEffectTrigger.ON_RELEASE_SUPPRESSION, gameSession, gamePlayer, boss, null, logs)
        );
        bossEffectRegistry.execute(
                boss.getBenefitEffectId(),
                BossEffectTrigger.ON_RELEASE_BENEFIT,
                new BossEffectContext(BossEffectTrigger.ON_RELEASE_BENEFIT, gameSession, gamePlayer, boss, null, logs)
        );
    }

    public void executeDefeatEffects(GameSession gameSession,
                                     GamePlayer gamePlayer,
                                     GameBossDetail boss,
                                     Map<String, Object> payload,
                                     List<String> logs) {
        bossEffectRegistry.execute(
                boss.getSuppressionEffectId(),
                BossEffectTrigger.ON_DEFEAT,
                new BossEffectContext(BossEffectTrigger.ON_DEFEAT, gameSession, gamePlayer, boss, payload, logs)
        );
        bossEffectRegistry.execute(
                boss.getBenefitEffectId(),
                BossEffectTrigger.ON_DEFEAT,
                new BossEffectContext(BossEffectTrigger.ON_DEFEAT, gameSession, gamePlayer, boss, payload, logs)
        );
    }
}
