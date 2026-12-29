package com.ariaplume.es.game.engine.check;

import com.ariaplume.es.rule.check.entity.PendingGameCheck;

// 成组业务只提供真实绑定与取消收尾，随机、锁、版本和单条终态仍归判定引擎。
public interface CoordinatedCheck {
    boolean ownsCheck(PendingGameCheck check);
    boolean validCheck(PendingGameCheck check);
    default java.util.Set<String> checkPhases(){return java.util.Set.of("MIDDLE");}
    void checkCancelled(PendingGameCheck check);
}
