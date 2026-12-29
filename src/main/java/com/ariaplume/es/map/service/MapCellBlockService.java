package com.ariaplume.es.map.service;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.effect.mapper.GameMapEffectStateMapper;
import org.springframework.stereotype.Service;

@Service
public class MapCellBlockService {
    public static final String BLOCK_CELL_EFFECT = "SOMBRA_STORM_BLOCK_CELL";
    private final GameMapEffectStateMapper effects;
    public MapCellBlockService(GameMapEffectStateMapper effects){this.effects=effects;}

    // 只保留地图封锁的读取语义，不开放任何封锁技能或首领行动。
    public boolean isCellBlockedForPlayer(GameSession game, GamePlayer player, Long target) {
        return effects.selectActiveByGameAndEffect(game.getId(),BLOCK_CELL_EFFECT).stream()
                .anyMatch(effect->target.equals(effect.getTargetCellId())
                        && (effect.getSourcePlayerId()==null || !effect.getSourcePlayerId().equals(player.getId())));
    }
}
