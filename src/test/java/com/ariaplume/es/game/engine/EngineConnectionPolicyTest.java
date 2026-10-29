package com.ariaplume.es.game.engine;

import com.ariaplume.es.game.engine.connection.EngineConnectionPolicy;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EngineConnectionPolicyTest {
    @Test void validatesIndependentTimersAndExposesDefaults(){var p=new EngineConnectionPolicy(5,15,10,45);assertEquals(10,p.reconnectSeconds);assertEquals(15,p.timeoutSeconds);assertEquals(5,p.view().get("heartbeatSeconds"));}
    @Test void rejectsInvalidTimingConfiguration(){for(var v:new int[][]{{0,15,10,45},{15,15,10,45},{5,15,0,45},{5,15,10,14},{5,3601,10,4000}})assertThrows(IllegalArgumentException.class,()->new EngineConnectionPolicy(v[0],v[1],v[2],v[3]));}
}
