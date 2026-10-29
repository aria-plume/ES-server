package com.ariaplume.es.item.turnstart;

import com.ariaplume.es.game.vo.ActionAnimationVO;
import com.ariaplume.es.game.vo.MovementResultVO;

import java.util.Collections;
import java.util.List;

public class TurnStartEffectResolveResult {

    private final Long resolvedEffectId;
    private final String resultType;
    private final MovementResultVO movement;
    private final List<ActionAnimationVO> animations;
    private final List<String> logs;

    public TurnStartEffectResolveResult(Long resolvedEffectId,
                                        String resultType,
                                        MovementResultVO movement,
                                        List<ActionAnimationVO> animations,
                                        List<String> logs) {
        this.resolvedEffectId = resolvedEffectId;
        this.resultType = resultType;
        this.movement = movement;
        this.animations = animations == null ? Collections.emptyList() : animations;
        this.logs = logs == null ? Collections.emptyList() : logs;
    }

    public Long getResolvedEffectId() {
        return resolvedEffectId;
    }

    public String getResultType() {
        return resultType;
    }

    public MovementResultVO getMovement() {
        return movement;
    }

    public List<ActionAnimationVO> getAnimations() {
        return animations;
    }

    public List<String> getLogs() {
        return logs;
    }
}
