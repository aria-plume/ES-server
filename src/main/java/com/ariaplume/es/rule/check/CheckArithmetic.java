package com.ariaplume.es.rule.check;

import com.ariaplume.es.game.vo.CheckLogVO;

// 新旧实现复用同一纯判定公式，主动提交骰点仍为一至六。
public final class CheckArithmetic {
    private CheckArithmetic(){ }
    public static CheckLogVO resolve(String attribute,int value,int modifier,int difficulty,int dice) {
        if(dice<1 || dice>6)throw new IllegalArgumentException("骰点必须在1到6之间");
        int total=dice+value+modifier;
        return new CheckLogVO(dice,attribute,value,modifier,total,difficulty,total>=difficulty);
    }
}
