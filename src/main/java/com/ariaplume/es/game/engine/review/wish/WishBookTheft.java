package com.ariaplume.es.game.engine.review.wish;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.resource.EngineItemRules;
import com.ariaplume.es.game.engine.resource.EngineItemState;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.Map;

import static com.ariaplume.es.game.engine.EngineStore.*;

// 本地未审核：原本的成功次数跟攻击者，额外一次跟局内书的实卡，不跟可重建的背包实例。
@Service
public class WishBookTheft {
    private static final long BOOK=1037L;
    private final EngineStore store;
    private final EngineItemState items;

    public WishBookTheft(EngineStore store,@Lazy EngineItemState items){
        this.store=store;
        this.items=items;
    }

    private record Quota(boolean available,long card,long instance){}
    private static final Quota BASE=new Quota(true,0,0);
    private static final Quota EXHAUSTED=new Quota(false,0,0);

    private String key(long card){return "WISH_BOOK:"+card;}

    private Quota quota(long game,long player){
        long successes=n(store.one("SELECT COUNT(*) AS total FROM game_theft WHERE game_id=? AND attacker_player_id=? "+
                "AND target_type='PLAYER_PARTNER' AND success=1",game,player),"total");
        if(successes==0)return BASE;
        if(successes>=2)return EXHAUSTED;

        // 复用装备资格，包括机器或博士真正激活的手牌；不在这里再改心灵。
        for(var book:items.equipped(game,player)){
            if(n(book,"item_id")!=BOOK)continue;
            long card=n(book,"item_card_id"),instance=n(book,"id");
            if(card<=0)continue;
            EngineItemRules.verifyRelic(store.admitted(game,ResourceKind.ITEM,BOOK));
            if(store.optional("SELECT id FROM game_item_card WHERE game_id=? AND id=? AND item_id=? AND owner_player_id=? "+
                    "AND player_item_id=? AND card_status=?",game,card,BOOK,player,instance,s(book,"location"))==null)continue;
            if(store.optional("SELECT id FROM game_phase_execution WHERE game_id=? AND personal_turn_no=0 "+
                    "AND phase='EVENT' AND effect_code=? AND status='DONE'",game,key(card))==null)
                return new Quota(true,card,instance);
        }
        return EXHAUSTED;
    }

    public boolean available(long game,long player){return quota(game,player).available();}

    // 双方确认后、当前偷窃写入 success=1 之前调用，沿用原对局锁，后续任一失败都一起回滚。
    public void claimSuccess(long game,long player,long theftId){
        var quota=quota(game,player);
        if(!quota.available())throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT,"偷取伙伴的可用次数已变化");
        if(quota.card()==0)return;
        var proof=Map.of("reviewStatus","UNREVIEWED_LOCAL","effectId",EngineItemRules.RELIC_EFFECTS.get(BOOK),"theftId",theftId,
                "gameItemCardId",quota.card(),"playerItemId",quota.instance(),"itemId",BOOK);
        store.insert("INSERT INTO game_phase_execution(game_id,player_id,personal_turn_no,phase,effect_code,priority,status,result_json) "+
                "VALUES(?,?,0,'EVENT',?,0,'DONE',?)",game,player,key(quota.card()),json(proof));
    }
}
