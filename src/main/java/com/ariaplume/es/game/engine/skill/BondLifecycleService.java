package com.ariaplume.es.game.engine.skill;

import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.reward.RewardSettlementService;
import org.springframework.stereotype.Service;
import java.util.Map;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 唯一写时机在本人START伙伴阶段；次数随奖励计划在原事务内提交。
@Service
public class BondLifecycleService {
    private final EngineStore store;
    private final RewardSettlementService rewards;
    public BondLifecycleService(EngineStore store,RewardSettlementService rewards){this.store=store;this.rewards=rewards;}
    public void start(long game,long player){
        var state=store.state(game);
        if(!"START".equals(s(state,"phase")) || n(state,"current_player_id")!=player || !"RUNNING".equals(s(store.one("SELECT status FROM game_session WHERE id=?",game),"status")))return;
        rewards.grant(game,player,"COINS",0,"PARTNER_SKILL_REWARD",Map.of("sourceId",player,"bondStart",true));
    }
}
