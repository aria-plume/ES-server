package com.ariaplume.es.game.engine.resource;

import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.pending.PendingQueue;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 被动丢失不回滚对手行动；整理仍排入原FIFO且只归受影响玩家。
@Service
public class EngineEquipmentChanges {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.resource.EngineInventory inventory;

    private final EngineStore store;private final EngineEquipmentEligibility eligibility;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineItemState states;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private PendingQueue rewards;
    public EngineEquipmentChanges(EngineStore store,EngineEquipmentEligibility eligibility){this.store=store;this.eligibility=eligibility;}
    public Set<Long> snapshot(long game,long player){var result=new LinkedHashSet<Long>();eligibility.effective(game,player).forEach(item->result.add(n(item,"id")));return result;}
    public boolean overloaded(long game,long player){return inventory.itemCount(game,player)>states.capacity(game,player) || states.partnerSlotsUsed(game,player)>states.partnerCapacity(game,player);}
    public void cleanup(long game,long player,Set<Long> before){var after=snapshot(game,player);for(long instance:before)if(!after.contains(instance))states.leftEquipment(game,player,instance);}
    public void reconcile(long game,long player,Set<Long> before,boolean passive){
        reconcile(game,player,before,passive,"MACHINE_PASSIVE_LOSS");
    }
    public void reconcile(long game,long player,Set<Long> before,boolean passive,String source){
        var after=snapshot(game,player);cleanup(game,player,before);
        if(passive){
            if(overloaded(game,player) && store.rows("SELECT id FROM game_pending_reward WHERE game_id=? AND player_id=? AND kind='FORCED_ORGANIZE' AND status='PENDING'",game,player).isEmpty())
                rewards.enqueue(game,player,"FORCED_ORGANIZE",source,n(store.clock(game,player),"personal_turn_no"),inventory.organizeTargets(game,player));
        } else if(!before.equals(after)) {
            var head=rewards.head(game);boolean forced=head!=null && "FORCED_ORGANIZE".equals(s(head,"kind")) && n(head,"player_id")==player;
            if(!forced)states.validateHoldings(game,player);
        }
    }
}
