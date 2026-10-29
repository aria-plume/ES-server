package com.ariaplume.es.game.movement.result;

import com.ariaplume.es.game.vo.ActionAnimationVO;
import com.ariaplume.es.game.vo.MovementResultVO;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class GameMovementResult {

    private final Long newStateVersion;
    private final Long targetCellId;
    private final MovementResultVO movement;
    private final List<ActionAnimationVO> animations;

    public GameMovementResult(Long newStateVersion,
                              Long targetCellId,
                              MovementResultVO movement,
                              List<ActionAnimationVO> animations) {
        this.newStateVersion = newStateVersion;
        this.targetCellId = targetCellId;
        this.movement = movement;
        this.animations = animations == null ? Collections.emptyList() : new ArrayList<>(animations);
    }

    public Long getNewStateVersion() {
        return newStateVersion;
    }

    public Long getTargetCellId() {
        return targetCellId;
    }

    public MovementResultVO getMovement() {
        return movement;
    }

    public List<ActionAnimationVO> getAnimations() {
        return Collections.unmodifiableList(animations);
    }
}
