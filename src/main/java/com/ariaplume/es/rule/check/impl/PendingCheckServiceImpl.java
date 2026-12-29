package com.ariaplume.es.rule.check.impl;

import com.ariaplume.es.game.engine.check.EngineCheckFacade;
import com.ariaplume.es.rule.check.PendingCheckService;
import com.ariaplume.es.rule.check.dto.SubmitCheckRollRequest;
import com.ariaplume.es.rule.check.vo.CheckRollResponse;
import com.ariaplume.es.rule.check.vo.PendingCheckVO;
import org.springframework.stereotype.Service;

@Service
public class PendingCheckServiceImpl implements PendingCheckService {
    private final EngineCheckFacade checks;
    public PendingCheckServiceImpl(EngineCheckFacade checks){this.checks=checks;}
    @Override public PendingCheckVO getPendingCheck(Long game,String auth){return checks.get(game,auth);}
    @Override public CheckRollResponse submitRoll(Long game,Long check,SubmitCheckRollRequest request,String auth){
        return checks.roll(game,check,request,auth);
    }
    @Override public void processExpiredCheck(Long check){checks.maintain(check,false);}
    @Override public void cancelDamagedCheck(Long check){checks.maintain(check,true);}
}
