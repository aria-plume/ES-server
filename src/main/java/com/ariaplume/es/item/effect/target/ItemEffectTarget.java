package com.ariaplume.es.item.effect.target;

import com.ariaplume.es.game.entity.GamePlayer;

public class ItemEffectTarget {

    private final GamePlayer targetPlayer;
    private final Long targetCellId;
    private final int distance;

    private ItemEffectTarget(GamePlayer targetPlayer, Long targetCellId, int distance) {
        this.targetPlayer = targetPlayer;
        this.targetCellId = targetCellId;
        this.distance = distance;
    }

    public static ItemEffectTarget player(GamePlayer targetPlayer, int distance) {
        return new ItemEffectTarget(targetPlayer, targetPlayer.getCurrentCellId(), distance);
    }

    public static ItemEffectTarget cell(Long targetCellId, int distance) {
        return new ItemEffectTarget(null, targetCellId, distance);
    }

    public GamePlayer getTargetPlayer() {
        return targetPlayer;
    }

    public Long getTargetCellId() {
        return targetCellId;
    }

    public int getDistance() {
        return distance;
    }
}
