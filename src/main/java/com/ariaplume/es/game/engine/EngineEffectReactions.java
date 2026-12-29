package com.ariaplume.es.game.engine;

import com.ariaplume.es.game.engine.resource.EngineItemRules;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.history.entity.GameEventLog;
import com.ariaplume.es.history.service.GameOperationEventScope;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 同一操作的附加效果仍走原 FIFO；持久化执行键阻止资源事件递归重复触发。
@Service
public class EngineEffectReactions {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.pending.PendingEffects pendingEffects;

    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.reward.RewardSettlementService rewardSettlement;
    private final EngineStore store;
    public EngineEffectReactions(EngineStore store){this.store=store;}
    public void consume(GameEventLog event) {
        if(event.getPlayerId()==null)return;
        trophySale(event);
        gemSale(event);
        long game=event.getGameId(),player=event.getPlayerId(),turn=n(store.clock(game,player),"personal_turn_no");
        for(var effect:store.rows("SELECT * FROM game_runtime_effect WHERE game_id=? AND player_id=? AND phase='EVENT' AND status='ACTIVE' AND starts_personal_turn<=? AND (expires_personal_turn IS NULL OR expires_personal_turn>=?) ORDER BY priority,id",game,player,turn,turn)) {
            if(!"RUNNING".equals(s(store.one("SELECT status FROM game_session WHERE id=?",game),"status")))return;
            var payload=object(effect.get("payload_json"));if(!event.getEventType().equals(s(payload,"onEvent")))continue;
            String key="REACTION:"+n(effect,"id")+":"+GameOperationEventScope.current().operationId();
            if(store.jdbc().update("INSERT IGNORE INTO game_phase_execution(game_id,player_id,personal_turn_no,phase,effect_code,priority,status) VALUES(?,?,?,'EVENT',?,?,'PROCESSING')",game,player,turn,key,n(effect,"priority"))!=1)continue;
            pendingEffects.applyPayload(game,player,payload,s(effect,"source_code"),n(effect,"id"));
            store.changed("UPDATE game_phase_execution SET status='DONE',result_json=? WHERE game_id=? AND player_id=? AND personal_turn_no=? AND phase='EVENT' AND effect_code=? AND status='PROCESSING'",json(Map.of("eventId",event.getId())),game,player,turn,key);
        }
    }
    private void trophySale(GameEventLog event){
        if(!"ITEM_SOLD".equals(event.getEventType()) || !"SUCCESS".equals(event.getResultType())
            || !"SHOP_SELL_ITEM".equals(event.getActionType()) || !"ITEM".equals(event.getObjectType()) || !Objects.equals(event.getObjectId(),1023L))return;
        long game=event.getGameId(),player=event.getPlayerId();
        if(!"PLAYER_ITEM".equals(event.getTargetType()) || event.getTargetId()==null || event.getId()==null)throw brokenTrophy();
        long instance=event.getTargetId();String key=EngineItemRules.trophyKey(instance);
        // 记录绑定已出售的持有实例，不随重放发生的回合改变；同一实卡下次取得会有新实例。
        if(store.optional("SELECT id FROM game_phase_execution WHERE game_id=? AND player_id=? AND personal_turn_no=0 AND phase='EVENT' AND effect_code=? AND status='DONE'",game,player,key)!=null)return;
        var metadata=object(event.getMetadata());
        if(!(metadata.get("gameItemCardId") instanceof Number card) || !"HAND".equals(s(metadata,"fromLocation")) || !"DISCARD".equals(s(metadata,"toLocation")))throw brokenTrophy();
        if(store.optional("SELECT p.id FROM player_item p JOIN game_item_card c ON c.game_id=p.game_id AND c.id=p.item_card_id AND c.item_id=p.item_id WHERE p.id=? AND p.game_id=? AND p.player_id=? AND p.item_id=1023 AND p.item_card_id=? AND p.location='DISCARD' AND c.card_status='DISCARD' AND c.discard_reason='ITEM_SOLD'",instance,game,player,card.longValue())==null)throw brokenTrophy();
        if(!Objects.equals(event.getActorUserId(),n(store.player(game,player),"user_id")))throw brokenTrophy();
        var item=store.admitted(game,ResourceKind.ITEM,1023);
        EngineItemRules.verifyNew(item);
        int prestige=EngineItemRules.sale(item).prestige();
        if(store.jdbc().update("INSERT IGNORE INTO game_phase_execution(game_id,player_id,personal_turn_no,phase,effect_code,priority,status) VALUES(?,?,0,'EVENT',?,0,'PROCESSING')",game,player,key)!=1)throw brokenTrophy();
        var result=new LinkedHashMap<String,Object>();result.put("eventId",event.getId());result.put("sourceOperationId",event.getOperationId());result.put("playerItemId",instance);result.put("itemId",1023);result.put("gameItemCardId",card.longValue());
        var plan=rewardSettlement.prepare(game,player,"TROPHY_SALE_REWARD",Map.of("PRESTIGE",prestige),result);
        int granted=plan.adjusted().getOrDefault("PRESTIGE",0);
        result.put("prestigeGranted",granted);
        rewardSettlement.pay(game,player,"TROPHY_SALE_REWARD",plan,result);
        store.changed("UPDATE game_phase_execution SET status='DONE',result_json=? WHERE game_id=? AND player_id=? AND personal_turn_no=0 AND phase='EVENT' AND effect_code=? AND status='PROCESSING'",json(result),game,player,key);
        if(granted>0)GameOperationEventScope.current().collect(new com.ariaplume.es.quest.vo.QuestTriggerResult(null,null,List.of(),List.of("成功出售奖杯，额外获得"+granted+"声望。")));
    }
    private com.ariaplume.es.common.exception.BusinessException brokenTrophy(){return new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.GAME_SNAPSHOT_MISSING,"道具出售事件与真实持有实例或实卡不一致");}
    private void gemSale(GameEventLog event){
        if(!"ITEM_SOLD".equals(event.getEventType()) || !"SUCCESS".equals(event.getResultType()) || !"SHOP_SELL_ITEM".equals(event.getActionType()) || !"ITEM".equals(event.getObjectType()) || !Objects.equals(event.getObjectId(),1030L))return;
        long game=event.getGameId(),player=event.getPlayerId();String key="GEM_SOLD:"+event.getTargetId();
        if(store.optional("SELECT id FROM game_phase_execution WHERE game_id=? AND player_id=? AND personal_turn_no=0 AND phase='EVENT' AND effect_code=? AND status='DONE'",game,player,key)!=null)return;
        var data=object(event.getMetadata());
        if(event.getTargetId()==null || event.getId()==null || !"PLAYER_ITEM".equals(event.getTargetType()) || !Objects.equals(event.getActorUserId(),n(store.player(game,player),"user_id")) || !(data.get("gameItemCardId") instanceof Number card)
            || !"HAND".equals(s(data,"fromLocation")) || !"DISCARD".equals(s(data,"toLocation")) || store.optional("SELECT p.id FROM player_item p JOIN game_item_card c ON c.id=p.item_card_id AND c.game_id=p.game_id AND c.item_id=p.item_id WHERE p.game_id=? AND p.player_id=? AND p.id=? AND p.item_id=1030 AND p.location='DISCARD' AND c.id=? AND c.card_status='DISCARD' AND c.discard_reason='ITEM_SOLD'",game,player,event.getTargetId(),card.longValue())==null)throw brokenTrophy();
        var item=store.admitted(game,ResourceKind.ITEM,1030);
        EngineItemRules.verifyNext(item);
        store.insert("INSERT INTO game_phase_execution(game_id,player_id,personal_turn_no,phase,effect_code,priority,status) VALUES(?,?,0,'EVENT',?,0,'PROCESSING')",game,player,key);
        rewardSettlement.itemGrants(game,player,EngineItemRules.sale(item).pendingItemCount(),"GEM_SALE_REWARD",event.getTargetId());
        store.changed("UPDATE game_phase_execution SET status='DONE',result_json=? WHERE game_id=? AND player_id=? AND personal_turn_no=0 AND phase='EVENT' AND effect_code=?",json(Map.of("eventId",event.getId(),"sourceOperationId",event.getOperationId())),game,player,key);
    }
}
