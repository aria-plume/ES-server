package com.ariaplume.es.game.engine.review;

import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.pending.PendingQueue;
import com.ariaplume.es.game.engine.action.PartnerRosterService;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 真实实卡的指定授予入口，不创建模板替身，不把获得冒充普通付费招募。
@Service
public class ReviewSupport {
    private final EngineStore store;private final EngineDecks decks;private final PendingQueue queue;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private PartnerRosterService roster;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineInventory inventory;
    @org.springframework.beans.factory.annotation.Autowired private EngineItemState items;
    public ReviewSupport(EngineStore store,EngineDecks decks,PendingQueue queue){this.store=store;this.decks=decks;this.queue=queue;}
    private void context(long game,long player){if(!org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive() || com.ariaplume.es.history.service.GameOperationEventScope.current()==null || !com.ariaplume.es.history.service.GameOperationEventScope.current().matches(game,com.ariaplume.es.history.service.GameOperationEventScope.current().operationId()))throw new IllegalStateException("待审授予须在原操作事务内");store.one("SELECT id FROM game_session WHERE id=? FOR UPDATE",game);store.player(game,player);}
    public void grantPartner(long game,long player,long partnerId,String source){context(game,player);store.admitted(game,ResourceKind.PARTNER,partnerId);var card=store.optional("SELECT * FROM game_partner_card WHERE game_id=? AND partner_id=? AND card_status IN('DECK','SPECIAL_AVAILABLE') AND owner_player_id IS NULL ORDER BY id LIMIT 1",game,partnerId);if(card==null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"指定伙伴实卡当前不可获得");partner(game,player,card,source);}
    public void randomPartner(long game,long player,String source){context(game,player);var drawn=decks.lifecycle().draw(game,DeckKind.PARTNER,1,player,source);if(!drawn.isEmpty()){var card=new LinkedHashMap<>(drawn.get(0));card.put("card_status","PENDING");partner(game,player,card,source);}}
    private void partner(long game,long player,Map<String,Object> card,String source){long id=n(card,"partner_id");decks.lifecycle().transition(game,DeckKind.PARTNER,n(card,"id"),s(card,"card_status"),"OFFER",Map.of("owner_player_id",player));var candidate=Map.<String,Object>of("cardId",n(card,"id"),"partnerId",id,"grantSource",source);if(items.rosterChangeReason(game,player,id,null,Set.of())==null && !roster.holdsPartner(game,player,id))roster.join(game,player,candidate,"REVIEW_PARTNER_GRANT");else queue.enqueue(game,player,"PARTNER","REVIEW_PARTNER_GRANT",n(card,"id"),List.of(candidate));}
    public void grantItem(long game,long player,long itemId,String source){context(game,player);store.admitted(game,ResourceKind.ITEM,itemId);var card=store.optional("SELECT * FROM game_item_card WHERE game_id=? AND item_id=? AND card_status IN('DECK','SPECIAL_AVAILABLE') AND owner_player_id IS NULL ORDER BY id LIMIT 1",game,itemId);if(card==null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"指定道具实卡当前不可获得");if(items.receiveReason(game,player,itemId)==null)inventory.acquireItem(game,player,n(card,"id"),itemId,s(card,"card_status"),source);else{decks.lifecycle().transition(game,DeckKind.ITEM,n(card,"id"),s(card,"card_status"),"PENDING",Map.of("owner_player_id",player));queue.enqueue(game,player,"ITEM",source,n(card,"id"),List.of(Map.of("cardId",n(card,"id"),"itemId",itemId)));}}
    public boolean itemAvailable(long game,long itemId){return !store.rows("SELECT id FROM game_item_card WHERE game_id=? AND item_id=? AND card_status IN('DECK','SPECIAL_AVAILABLE') AND owner_player_id IS NULL",game,itemId).isEmpty();}
    // 仅兑现无序已占用的同一张1036；满栏仍走原FIFO，不能改取另一张卡。
    public void claimHiddenHarmony(long game,long player,long card,long reservingPlayer){context(game,player);store.one("SELECT id FROM game_item_card WHERE game_id=? AND id=? AND item_id=1036 AND card_status='BOSS_HIDDEN' AND owner_player_id=?",game,card,reservingPlayer);if(items.receiveReason(game,player,1036)==null)inventory.acquireItem(game,player,card,1036,"BOSS_HIDDEN","DISCORD_HIDDEN_HARMONY");else{decks.lifecycle().transition(game,DeckKind.ITEM,card,"BOSS_HIDDEN","PENDING",Map.of("owner_player_id",player));queue.enqueue(game,player,"ITEM","DISCORD_HIDDEN_HARMONY",card,List.of(Map.of("cardId",card,"itemId",1036)));}}
}
