package com.ariaplume.es.game.vo;

public class EffectiveAttributesVO {

    private final Integer strength;
    private final Integer speed;
    private final Integer social;
    private final Integer charm;
    private final Integer magic;
    private final Integer mind;

    public EffectiveAttributesVO(Integer strength,
                                 Integer speed,
                                 Integer social,
                                 Integer charm,
                                 Integer magic,
                                 Integer mind) {
        this.strength = strength;
        this.speed = speed;
        this.social = social;
        this.charm = charm;
        this.magic = magic;
        this.mind = mind;
    }

    public Integer getStrength() {
        return strength;
    }

    public Integer getSpeed() {
        return speed;
    }

    public Integer getSocial() {
        return social;
    }

    public Integer getCharm() {
        return charm;
    }

    public Integer getMagic() {
        return magic;
    }

    public Integer getMind() {
        return mind;
    }
}
