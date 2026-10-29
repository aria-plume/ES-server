package com.ariaplume.es.boss.service;

import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;

import java.util.List;

public interface DiscordHarmonySourceService {

    String HIDDEN_HARMONY_SOURCE_EFFECT_ID = "DISCORD_HIDDEN_HARMONY_SOURCE";
    String HARMONY_SOURCE_ITEM_EFFECT_ID = "HARMONY_SOURCE_DEFEAT_VILLAIN_GAIN_PRESTIGE_10";
    String HIDE_HARMONY_SOURCE_PENDING_EFFECT_ID = "DISCORD_HIDE_HARMONY_SOURCE";

    void createHideHarmonySourcePendingEffect(GameSession gameSession,
                                              GamePlayer sourcePlayer,
                                              GameBossDetail boss,
                                              List<String> logs);

    boolean hasPendingHideHarmonySource(GameSession gameSession, GamePlayer gamePlayer);

    String resolveHideHarmonySource(GameSession gameSession,
                                    GamePlayer gamePlayer,
                                    Long pendingEffectId,
                                    Long targetCellId);

    void claimHarmonySourceIfPresent(GameSession gameSession,
                                     GamePlayer gamePlayer,
                                     Long arrivedCellId,
                                     List<String> logs);
}
