package com.ariaplume.es.boss.effect;

import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;

import java.util.List;
import java.util.Map;

public class BossEffectContext {

    private final BossEffectTrigger trigger;
    private final GameSession gameSession;
    private final GamePlayer gamePlayer;
    private final GameBossDetail boss;
    private final Map<String, Object> payload;
    private final List<String> logs;

    public BossEffectContext(BossEffectTrigger trigger,
                             GameSession gameSession,
                             GamePlayer gamePlayer,
                             GameBossDetail boss,
                             Map<String, Object> payload,
                             List<String> logs) {
        this.trigger = trigger;
        this.gameSession = gameSession;
        this.gamePlayer = gamePlayer;
        this.boss = boss;
        this.payload = payload;
        this.logs = logs;
    }

    public BossEffectTrigger getTrigger() {
        return trigger;
    }

    public GameSession getGameSession() {
        return gameSession;
    }

    public GamePlayer getGamePlayer() {
        return gamePlayer;
    }

    public GameBossDetail getBoss() {
        return boss;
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
