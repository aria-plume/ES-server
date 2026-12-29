package com.ariaplume.es.game.engine.review.partnerquests;

import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.check.EngineSocialCosts;
import com.ariaplume.es.game.engine.partner.PartnerIdentity;
import com.ariaplume.es.game.engine.partner.PartnerSnapshot;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.review.partnerquests.PartnerQuestRules.*;

@Service
public class PartnerQuestContest {
    private final EngineStore store;
    private final PartnerIdentity identity;
    public PartnerQuestContest(EngineStore store,@Lazy PartnerIdentity identity) {
        this.store=store; this.identity=identity;
    }

    // 只使用同一任务实例最终确认的判定。重投中间轮、未确认、其他任务都不参与。
    public List<Map<String,Object>> attempts(long game,long player,Map<String,Object> q) {
        return store.rows("SELECT id,attribute_type,final_value,success FROM pending_game_check "
                +"WHERE game_id=? AND player_id=? AND player_quest_id=? AND quest_id=? "
                +"AND source_type='V2_QUEST' AND action_type='QUEST_FULL_SOCIAL_CHECK' AND status='COMPLETED' ORDER BY id",
                game,player,n(q,"id"),n(q,"quest_id"));
    }

    private boolean contest(long game,long player,Map<String,Object> q) {
        var config=store.admitted(game,ResourceKind.QUEST,n(q,"quest_id"));
        String code=s(config,"quest_code");
        if(!CONTESTS.contains(code))return false;
        validate(config);
        if(!inProgress(q) || n(q,"game_id")!=game || n(q,"player_id")!=player)throw unavailable("比赛任务已失效");
        if(RODEO.equals(code) && PartnerSnapshot.load(store,identity,game,player,Set.of()).members().stream()
                .anyMatch(m->m.identity().partner()))throw unavailable("牛仔竞技之星要求不携带伙伴");
        return true;
    }
    private void checkAttribute(List<Map<String,Object>> done,String attribute) {
        if(attribute!=null && (!ATTRIBUTES.contains(attribute) || done.stream().anyMatch(c->attribute.equals(s(c,"attribute_type")))))
            throw unavailable("请选择尚未判定的属性");
    }
    public void validateAttempt(long game,long player,Map<String,Object> q,String attribute) {
        if(contest(game,player,q))checkAttribute(attempts(game,player,q),attribute);
    }
    public int cost(long game,long player,Map<String,Object> q,String attribute) {
        if(contest(game,player,q)) {
            var done=attempts(game,player,q);
            checkAttribute(done,attribute);
            if(!done.isEmpty())return 0;
        }
        return EngineSocialCosts.fullCheckCost(store,game,player);
    }

    public Map<String,Object> finalResult(long game,long player,Map<String,Object> q,long checkId) {
        var done=attempts(game,player,q);
        if(done.size()<ATTRIBUTES.size())return null;
        Set<String> seen=new HashSet<>();
        int sum=0, successes=0;
        for(var row:done) {
            if(!seen.add(s(row,"attribute_type")) || row.get("final_value")==null || row.get("success")==null)
                throw unavailable("比赛判定重复或缺少最终结果");
            sum=Math.addExact(sum,Math.toIntExact(n(row,"final_value")));
            if(n(row,"success")==1)successes++;
        }
        if(!seen.equals(ATTRIBUTES) || checkId!=n(done.get(done.size()-1),"id"))throw unavailable("六项判定与当前确认不匹配");
        // 未审核：011 以卡面最终值总和 42 为胜，不使用模板旧骰面和 12。
        boolean win=BALL.equals(s(q,"quest_code"))?sum>=42:successes>=3;
        return Map.of("checkIds",done.stream().map(c->n(c,"id")).toList(),"finalSum",sum,"successCount",successes,"won",win);
    }
}
