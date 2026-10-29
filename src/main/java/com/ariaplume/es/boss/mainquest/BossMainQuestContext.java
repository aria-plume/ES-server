package com.ariaplume.es.boss.mainquest;

import com.ariaplume.es.boss.entity.BossConfig;
import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;

import java.util.List;
import java.util.Map;

public class BossMainQuestContext {

    private final GameSession gameSession;
    private final GamePlayer gamePlayer;
    private final BossConfig bossConfig;
    private final GameBossDetail gameBoss;
    private final Map<String, Object> payload;
    private final List<String> logs;

    public BossMainQuestContext(GameSession gameSession,
                                GamePlayer gamePlayer,
                                BossConfig bossConfig,
                                GameBossDetail gameBoss,
                                Map<String, Object> payload,
                                List<String> logs) {
        this.gameSession = gameSession;
        this.gamePlayer = gamePlayer;
        this.bossConfig = bossConfig;
        this.gameBoss = gameBoss;
        this.payload = payload;
        this.logs = logs;
    }

    public GameSession getGameSession() {
        return gameSession;
    }

    public GamePlayer getGamePlayer() {
        return gamePlayer;
    }

    public BossConfig getBossConfig() {
        return bossConfig;
    }

    public GameBossDetail getGameBoss() {
        return gameBoss;
    }

    public Map<String, Object> getPayload() {
        return payload;
    }

    public List<String> getLogs() {
        return logs;
    }

    public void addLog(String message) {
        if (message != null && !message.isBlank() && logs != null) {
            logs.add(message);
        }
    }
}
