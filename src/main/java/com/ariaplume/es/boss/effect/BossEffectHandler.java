package com.ariaplume.es.boss.effect;

public interface BossEffectHandler {

    String effectId();

    boolean supports(BossEffectTrigger trigger);

    void execute(BossEffectContext context);
}
