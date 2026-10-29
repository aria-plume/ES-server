package com.ariaplume.es.rule.check.vo;

import com.ariaplume.es.game.vo.CheckLogVO;

public record GameCheckAttemptResult(
        CheckLogVO checkLog,
        String resultType,
        String nextRollType,
        boolean finalResult
) {
}
