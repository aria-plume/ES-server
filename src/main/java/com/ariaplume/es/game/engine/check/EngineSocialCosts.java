package com.ariaplume.es.game.engine.check;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.EngineStore;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 满社交是本个人回合尚未实际支出，不是剩余点与当前面板相等。
public final class EngineSocialCosts {
    private EngineSocialCosts() { }

    public static int fullCheckCost(EngineStore store,long game,long player) {
        long turn=n(store.clock(game,player),"personal_turn_no");
        long sequence=n(store.one("SELECT current_turn_seq FROM game_session WHERE id=?",game),"current_turn_seq");
        for(var event:store.rows("SELECT metadata FROM game_event_log WHERE game_id=? AND player_id=? AND turn_seq=? AND event_type='SOCIAL_SPENT' AND change_type='SOCIAL' AND change_amount<0",game,player,sequence)) {
            var data=object(event.get("metadata"));
            if(n(data,"personalTurnNo")==turn && !"TURN_REFRESH".equals(s(data,"source")))
                throw new BusinessException(ErrorCode.RESOURCE_NOT_ENOUGH,"本个人回合已实际花过社交点，不能发起满社交判定");
        }
        return Math.toIntExact(n(store.player(game,player),"current_social_points"));
    }
}
