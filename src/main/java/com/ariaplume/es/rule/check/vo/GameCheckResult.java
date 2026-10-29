package com.ariaplume.es.rule.check.vo;

import com.ariaplume.es.game.vo.CheckLogVO;

public class GameCheckResult {

    private CheckLogVO checkLog;
    private String resultType;

    public GameCheckResult(CheckLogVO checkLog, String resultType) {
        this.checkLog = checkLog;
        this.resultType = resultType;
    }

    public CheckLogVO getCheckLog() {
        return checkLog;
    }

    public String getResultType() {
        return resultType;
    }
}
