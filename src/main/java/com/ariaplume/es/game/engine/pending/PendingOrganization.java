package com.ariaplume.es.game.engine.pending;

import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.action.EngineItemActions;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.publicoperation.GamePublicOperations;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 通用强制整理不再属于某个角色；角色只负责在自己的阶段申请待办。
@Service
public class PendingOrganization {
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.action.PartnerRosterService roster;
    private final EngineInventory inventory;
    private final EngineItemState items;
    private final PendingQueue queue;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineItemActions actions;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineFacts facts;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private GamePublicOperations publicOperations;
    public PendingOrganization(EngineInventory inventory,EngineItemState items,PendingQueue queue){this.inventory=inventory;this.items=items;this.queue=queue;}
    public void resolve(long game,long player,Map<String,Object> card){
        String type=Objects.toString(card.get("targetType"),"ITEM");
        if("PARTNER".equals(type)){if(inventory.organizeTargets(game,player).stream().noneMatch(c->n(c,"playerPartnerId")==n(card,"playerPartnerId")))throw new BusinessException(ErrorCode.GAME_REWARD_TARGET_INVALID);roster.forceDismiss(game,player,n(card,"playerPartnerId"));}
        else {if(inventory.organizeTargets(game,player).stream().noneMatch(c->n(c,"playerItemId")==n(card,"playerItemId") && Objects.toString(c.get("actionType"),"DISCARD_ITEM").equals(Objects.toString(card.get("actionType"),"DISCARD_ITEM"))))throw new BusinessException(ErrorCode.GAME_REWARD_TARGET_INVALID);actions.item(game,player,Objects.toString(card.get("actionType"),"DISCARD_ITEM"),Map.of("playerItemId",n(card,"playerItemId")));}
        refresh(game);
    }
    public List<Map<String,Object>> targets(long game,long player){
        return inventory.organizeTargets(game,player);
    }
    public void refresh(long game){
        var head=queue.head(game);if(head==null || !"FORCED_ORGANIZE".equals(s(head,"kind")))return;
        long player=n(head,"player_id");
        if(inventory.itemCount(game,player)<=inventory.capacity(game,player) && items.partnerSlotsUsed(game,player)<=items.partnerCapacity(game,player)){
            PendingContext.finish(game,n(head,"id"),"CLAIMED",true,null);
            PendingContext.afterClose(()->{
                facts.event(game,player,"FORCED_ORGANIZATION_COMPLETED","REWARD",n(head,"id"),"PLAYER",player,"SUCCESS",null,null,Map.of("heldCount",inventory.itemCount(game,player),"loadCapacity",inventory.capacity(game,player)));
                if("BRIAN_END".equals(s(head,"source_type")))publicOperations.character(game,player,"END_ORGANIZE_COMPLETED",Map.of("rewardId",n(head,"id"),"heldCount",inventory.itemCount(game,player),"loadCapacity",inventory.capacity(game,player)));
            });
        }else PendingContext.refresh(game,n(head,"id"),targets(game,player),true,"LOAD_CAPACITY_EXCEEDED");
    }
}
