package com.ariaplume.es.game.engine.action;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.vo.ResourceExchangeResultVO;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 交换复用原行动事务与资源事实，所有余额及整数边界先核验，绝不静默少换。
@Service
public class EngineResourceExchange {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.investigation.TreasureQuests treasureQuests;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.economy.EconomyReviewService economy;
    private final EngineStore store;private final EngineFacts facts;
    public EngineResourceExchange(EngineStore store,EngineFacts facts){this.store=store;this.facts=facts;}
    private boolean atExchange(long game,long player){return tag(store.config(game,ResourceKind.CELL,n(store.player(game,player),"current_cell_id")),"EXCHANGE");}
    public String reason(long game,long player){
        if(!atExchange(game,player))return "请先到交换处";
        int cost=economy.exchangeCost(game,player),coinCost=treasureQuests.exchangeCoinsCost(game,player);
        var p=store.player(game,player);if(n(p,"current_social_points")<cost)return "每组兑换需要"+cost+"社交点";
        if(n(p,"coins")<coinCost && n(p,"prestige")<1)return "至少需要"+coinCost+"金币或1声望";
        // 资格表示至少一个方向的一组可执行，不承诺任意方向或组数可用。
        if((n(p,"coins")>=coinCost && n(p,"prestige")<Integer.MAX_VALUE) || (n(p,"prestige")>=1 && n(p,"coins")<=Integer.MAX_VALUE-3))return null;
        return "兑换后资源超出数值范围";
    }
    public ResourceExchangeResultVO execute(long game,long player,Map<String,Object> payload){
        if(!payload.keySet().equals(Set.of("direction","groups")) || !(payload.get("direction") instanceof String direction)
                || !Set.of("COINS_TO_PRESTIGE","PRESTIGE_TO_COINS").contains(direction)
                || !(payload.get("groups") instanceof Integer || payload.get("groups") instanceof Long))throw new BusinessException(ErrorCode.PARAM_INVALID,"兑换只接收direction及正整数组数groups");
        long raw=((Number)payload.get("groups")).longValue();
        if(raw<=0 || raw>Integer.MAX_VALUE/3)throw new BusinessException(ErrorCode.PARAM_INVALID,"兑换组数超出正整数安全范围");
        if(!atExchange(game,player))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"请先到交换处");
        int groups=(int)raw,coins=(direction.equals("COINS_TO_PRESTIGE")?-treasureQuests.exchangeCoinsCost(game,player):3)*groups,
                prestige=(direction.equals("COINS_TO_PRESTIGE")?1:-1)*groups,social=-economy.exchangeCost(game,player)*groups;
        var p=store.player(game,player);int coinsAfter,prestigeAfter,socialAfter;
        try{coinsAfter=Math.addExact((int)n(p,"coins"),coins);prestigeAfter=Math.addExact((int)n(p,"prestige"),prestige);socialAfter=Math.addExact((int)n(p,"current_social_points"),social);}
        catch(ArithmeticException overflow){throw new BusinessException(ErrorCode.PARAM_INVALID,"兑换后资源超出数值范围");}
        if(coinsAfter<0 || prestigeAfter<0 || socialAfter<0)throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH,"兑换来源余额或社交点不足，整笔未执行");
        var details=Map.<String,Object>of("direction",direction,"groups",groups);
        facts.resource(game,player,"SOCIAL",social,"RESOURCE_EXCHANGE",details);
        facts.resource(game,player,"COINS",coins,"RESOURCE_EXCHANGE",details);
        facts.resource(game,player,"PRESTIGE",prestige,"RESOURCE_EXCHANGE",details);
        facts.event(game,player,"RESOURCE_EXCHANGED","PLAYER",player,"EXCHANGE",null,"SUCCESS",null,null,Map.of("reviewStatus","UNREVIEWED_LOCAL","direction",direction,"groups",groups,"coinsChange",coins,"prestigeChange",prestige,"socialChange",social,"coinsAfter",coinsAfter,"prestigeAfter",prestigeAfter,"socialAfter",socialAfter));
        return new ResourceExchangeResultVO(direction,groups,coins,prestige,social,coinsAfter,prestigeAfter,socialAfter);
    }
    public Map<String,Object> quote(long game,long player){return Map.of("reviewStatus","UNREVIEWED_LOCAL","coinsToPrestigeCoinsPerGroup",treasureQuests.exchangeCoinsCost(game,player),"coinsToPrestigePrestigePerGroup",1,"prestigeToCoinsPrestigePerGroup",1,"prestigeToCoinsCoinsPerGroup",3,"socialPerGroup",economy.exchangeCost(game,player));}
}
