package com.ariaplume.es.game.engine.map;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;

// 与现有 x=√3(q+r/2)、z=1.5r 坐标一致；上视图顺时针排列，不受摄像机影响。
public final class HexDirections {
    private static final int[][] CLOCKWISE={{1,0},{0,1},{-1,1},{-1,0},{0,-1},{1,-1}};
    private HexDirections() { }
    public static int direction(int dq,int dr) {
        for(int i=0;i<6;i++)if(CLOCKWISE[i][0]==dq && CLOCKWISE[i][1]==dr)return i;
        throw new BusinessException(ErrorCode.MAP_DATA_INVALID,"森林目标的QR坐标不是直接相邻方向");
    }
    public static int[] offset(int direction,int dice) {
        if(direction<0 || direction>5 || dice<1 || dice>6)throw new IllegalArgumentException("方向或骰点超出范围");
        return CLOCKWISE[Math.floorMod(direction+(dice==1?-1:dice==6?1:0),6)].clone();
    }
}
