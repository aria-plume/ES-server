package com.ariaplume.es.rule.check;

import com.ariaplume.es.rule.check.dto.SubmitCheckRollRequest;
import com.ariaplume.es.rule.check.vo.CheckRollResponse;
import com.ariaplume.es.rule.check.vo.PendingCheckVO;

public interface PendingCheckService {

    PendingCheckVO getPendingCheck(Long gameId, String authorizationHeader);

    CheckRollResponse submitRoll(Long gameId,
                                 Long checkId,
                                 SubmitCheckRollRequest request,
                                 String authorizationHeader);

    void processExpiredCheck(Long checkId);

    void cancelDamagedCheck(Long checkId);
}
