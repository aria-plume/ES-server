package com.ariaplume.es.game.engine.review.steal;

import com.ariaplume.es.game.engine.partner.PartnerActiveEffect;
import com.ariaplume.es.game.engine.theft.EngineTheftPenalty;
import com.ariaplume.es.game.vo.CheckLogVO;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.n;

// 只有偷窃失败的队首被本人确认后才可发动；判定走伙伴主动技能原有的准备、授权与确认流程。
@Service
public class TrixieEscape implements PartnerActiveEffect {
    private final EngineTheftPenalty penalties;
    public TrixieEscape(@Lazy EngineTheftPenalty penalties){this.penalties=penalties;}
    @Override public String effectId(){return StealReviewService.ESCAPE;}
    @Override public Frequency frequency(){return Frequency.UNLIMITED;}
    @Override public Set<String> parameterKeys(){return Set.of("theftId","rewardId");}
    @Override public Map<String,Integer> cost(Context c){return Map.of();}
    @Override public Map<String,Object> options(Context c){return Map.of("trigger","THEFT_PENALTY","attributeType","SPEED","baseDifficulty",6);}
    @Override public String reason(Context c,Map<String,Object> parameters){
        if(!(parameters.get("theftId") instanceof Number) || !(parameters.get("rewardId") instanceof Number)
                || !penalties.authorizedEscape(c.game(),c.player(),c.instance(),n(parameters,"theftId"),n(parameters,"rewardId")))
            return "THEFT_ESCAPE_CHOICE_REQUIRED";
        return null;
    }
    @Override public Check check(Context c,Map<String,Object> parameters){return new Check("SPEED",6);}
    @Override public Map<String,Object> execute(Context c,Map<String,Object> parameters){
        throw new IllegalStateException("遁走必须完成速度判定");
    }
    @Override public Map<String,Object> complete(Context c,Map<String,Object> parameters,CheckLogVO result){
        return penalties.escapeResolved(c.game(),c.player(),c.instance(),n(parameters,"theftId"),c.checkId(),result);
    }
}
