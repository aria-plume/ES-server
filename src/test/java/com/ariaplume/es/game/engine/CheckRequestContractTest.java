package com.ariaplume.es.game.engine;

import com.ariaplume.es.rule.check.dto.*;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

class CheckRequestContractTest {
    final JsonMapper json=JsonMapper.builder().build();
    @Test void diceRequiresIntegerOneThroughSix(){
        for(String value:new String[]{"0","7","1.5","6.0","\"6\"","true"})assertThrows(RuntimeException.class,()->json.readValue("{\"dice\":"+value+",\"stateVersion\":1,\"authorizationRound\":0}",SubmitCheckRollRequest.class));
        for(int dice=1;dice<=6;dice++)assertEquals(dice,json.readValue("{\"dice\":"+dice+",\"stateVersion\":1,\"authorizationRound\":0}",SubmitCheckRollRequest.class).getDice());
    }
    @Test void rerollRejectsDiceHistorySuccessAndOtherBusinessChoices(){
        for(String field:new String[]{"dice","history","success","questId","attributeType","finalValue"})assertThrows(RuntimeException.class,()->json.readValue("{\"requestId\":\"r\",\"stateVersion\":1,\"authorizationRound\":0,\""+field+"\":6}",RequestCheckReroll.class));
        for(String value:new String[]{"-1","3","1.5","\"1\""})assertThrows(RuntimeException.class,()->json.readValue("{\"requestId\":\"r\",\"stateVersion\":1,\"authorizationRound\":"+value+"}",RequestCheckReroll.class));
        assertEquals(0,json.readValue("{\"requestId\":\"r\",\"stateVersion\":1,\"authorizationRound\":0}",RequestCheckReroll.class).authorizationRound());
    }
}
