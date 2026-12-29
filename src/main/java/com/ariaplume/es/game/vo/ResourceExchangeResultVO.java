package com.ariaplume.es.game.vo;

public record ResourceExchangeResultVO(String direction,int groups,int coinsChange,int prestigeChange,int socialChange,
                                       int coinsAfter,int prestigeAfter,int socialAfter) { }
