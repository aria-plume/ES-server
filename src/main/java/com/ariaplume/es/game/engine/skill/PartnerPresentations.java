package com.ariaplume.es.game.engine.skill;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.reward.RewardPlan;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.publicoperation.GamePublicOperations;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 只投影已执行结果；不重新裁决技能，不按增量反猜伙伴身份。
@Service
public class PartnerPresentations {
    public static List<Map<String,Object>> frozenRewards(Map<String,Object> frozen){Object raw=frozen.get("partnerRewards");if(raw==null)return List.of();if(!(raw instanceof Collection<?> rows))throw new IllegalArgumentException("冻结伙伴奖励来源必须为数组");return rows.stream().map(com.ariaplume.es.game.engine.EngineStore::object).toList();}
    private final EngineStore store;private final GamePublicOperations operations;
    public PartnerPresentations(EngineStore store,GamePublicOperations operations){this.store=store;this.operations=operations;}
    public void effect(long game,long player,long instance,String effect,Map<String,Object> values){
        var held=store.one("SELECT partner_id FROM player_partner WHERE game_id=? AND id=?",game,instance);
        long partner=n(held,"partner_id");var rules=store.configs(game,ResourceKind.PARTNER_SKILL,true).stream().filter(rule->effect.equals(s(rule,"effect_id"))).toList();
        String ownedCode=s(store.admitted(game,ResourceKind.PARTNER,partner),"partner_code");
        if(rules.stream().noneMatch(rule->n(rule,"partner_id")==n(held,"partner_id")) && com.ariaplume.es.game.engine.review.team.TeamBorrowing.presentationRule(store,game,player,ownedCode,effect,instance).isEmpty()){if(rules.size()!=1)throw new IllegalArgumentException("复制技能公开来源不唯一");partner=n(rules.get(0),"partner_id");}
        String code=s(store.admitted(game,ResourceKind.PARTNER,partner),"partner_code");
        var data=new LinkedHashMap<>(values);data.put("playerPartnerId",instance);operations.partner(game,player,code,effect,data);
    }
    public List<Map<String,Object>> rewards(RewardPlan plan){
        var rows=new ArrayList<Map<String,Object>>();int remaining=plan.adjusted().getOrDefault("COINS",0);
        for(var a:plan.adjustments())if("PARTNER".equals(a.sourceType()) && "COINS".equals(a.targetResource()) && a.after()>a.before()){
            int actual=Math.min(remaining,a.after()-a.before());if(actual>0){rows.add(Map.of("playerPartnerId",a.sourceId(),"effectId",a.effectId(),"coinsGranted",actual));remaining-=actual;}}
        return rows;
    }
    public void rewards(long game,long player,List<Map<String,Object>> rows,Map<String,Object> context){for(var row:rows){var data=new LinkedHashMap<>(context);data.put("coinsGranted",n(row,"coinsGranted"));effect(game,player,n(row,"playerPartnerId"),s(row,"effectId"),data);}}
}
