package com.ariaplume.es.game.engine;

import com.ariaplume.es.game.engine.map.HexDirections;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class HexDirectionsTest {
    @ParameterizedTest @ValueSource(ints={0,1,2,3,4,5})
    void sixFacingDirectionsHaveIndependentLeftAndRight(int facing){
        int[][] clockwise={{1,0},{0,1},{-1,1},{-1,0},{0,-1},{1,-1}};
        assertEquals(facing,HexDirections.direction(clockwise[facing][0],clockwise[facing][1]));
        assertArrayEquals(clockwise[Math.floorMod(facing-1,6)],HexDirections.offset(facing,1));
        assertArrayEquals(clockwise[(facing+1)%6],HexDirections.offset(facing,6));
        for(int dice=2;dice<=5;dice++)assertArrayEquals(clockwise[facing],HexDirections.offset(facing,dice));
    }
}
