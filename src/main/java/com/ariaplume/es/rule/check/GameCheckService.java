package com.ariaplume.es.rule.check;

import com.ariaplume.es.rule.check.dto.GameCheckCommand;
import com.ariaplume.es.rule.check.vo.GameCheckResult;
import com.ariaplume.es.rule.check.vo.GameCheckAttemptResult;
import com.ariaplume.es.rule.check.vo.GameCheckPreparation;

public interface GameCheckService {

    GameCheckResult performCheck(GameCheckCommand command);

    GameCheckPreparation prepareCheck(GameCheckCommand command);

    GameCheckAttemptResult submitPreparedRoll(GameCheckCommand command,
                                              GameCheckPreparation preparation,
                                              int submittedDice);
}
