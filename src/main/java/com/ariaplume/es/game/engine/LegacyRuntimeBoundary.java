package com.ariaplume.es.game.engine;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;
import org.aopalliance.intercept.MethodInterceptor;

import java.util.Set;

// 旧实现保留作规则对照；生产容器不允许其运行入口被其他服务或定时器旁路调用。
@Component
public class LegacyRuntimeBoundary implements BeanPostProcessor {
    private static final Set<String> BLOCKED = Set.of(
            "GameTurnServiceImpl", "GameConnectionTurnServiceImpl", "GameSettlementServiceImpl",
            "QuestTriggerServiceImpl", "QuestRewardServiceImpl", "QuestActionServiceImpl", "QuestCheckActionServiceImpl",
            "QuestTerminationServiceImpl", "ContinuousQuestSettlementService", "QuestOfferServiceImpl",
            "PartnerOfferServiceImpl", "PartnerRecruitServiceImpl", "PartnerItemEffectServiceImpl",
            "PartnerTurnEffectServiceImpl", "PartnerBondEffectServiceImpl", "CharacterSkillServiceImpl",
            "ShopServiceImpl", "PlayerItemUseServiceImpl", "PlayerItemActionServiceImpl",
            "InvestigationActionServiceImpl", "InvestigationRewardServiceImpl", "InvestigationCardDeckServiceImpl");

    @Override
    public Object postProcessAfterInitialization(Object bean, String name) {
        Class<?> target = org.springframework.aop.support.AopUtils.getTargetClass(bean);
        if (!BLOCKED.contains(target.getSimpleName())) return bean;
        var factory = new ProxyFactory(bean);
        factory.setProxyTargetClass(true);
        factory.addAdvice((MethodInterceptor) invocation -> {
            if (invocation.getMethod().getDeclaringClass() == Object.class) return invocation.proceed();
            if (invocation.getMethod().getName().equals("implementedEffectIds")) return invocation.proceed();
            throw new BusinessException(ErrorCode.GAME_ENGINE_INCOMPATIBLE, "旧运行入口已停用：" + target.getSimpleName());
        });
        return factory.getProxy();
    }
}
