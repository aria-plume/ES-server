package com.ariaplume.es.game.engine.resource;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.vo.DeckDrawResultVO;
import com.ariaplume.es.history.service.GameOperationEventScope;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.security.SecureRandom;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 四类实卡共用规则和事务，不合并实体表，不允许不支持的批次调用。
public final class EngineCardLifecycle {
    private final EngineStore store;private final EngineFacts facts;private final SecureRandom random=new SecureRandom();
    public EngineCardLifecycle(EngineStore store,EngineFacts facts){this.store=store;this.facts=facts;}
    public boolean enabled(long game){return EngineAdmission.deckLifecycle(store.state(game));}
    public void requireSchema(){
        try{
            for(var kind:DeckKind.values())store.rows("SELECT deck_position FROM "+kind.table+" WHERE 1=0");
            store.rows("SELECT player_quest_id,owner_player_id FROM game_quest_deck WHERE 1=0");
            store.rows("SELECT active_quest_id FROM player_quest WHERE 1=0");store.rows("SELECT active_partner_id FROM player_partner WHERE 1=0");
            store.rows("SELECT quest_card_id,player_quest_id FROM game_quest_discard WHERE 1=0");store.rows("SELECT draw_summary_json FROM game_pending_reward WHERE 1=0");
            store.jdbc().execute((org.springframework.jdbc.core.ConnectionCallback<Void>) connection->{
                var expected=new LinkedHashMap<String,List<String>>();for(var kind:DeckKind.values())expected.put(kind.table,List.of("game_id","deck_position"));expected.put("player_quest",List.of("game_id","player_id","active_quest_id"));expected.put("player_partner",List.of("game_id","player_id","active_partner_id"));expected.put("game_quest_discard",List.of());
                for(var table:expected.entrySet()){
                    var indexes=new HashMap<String,TreeMap<Short,String>>();try(var index=connection.getMetaData().getIndexInfo(connection.getCatalog(),null,table.getKey(),true,false)){while(index.next()){String column=index.getString("COLUMN_NAME");if(column!=null)indexes.computeIfAbsent(index.getString("INDEX_NAME"),ignored->new TreeMap<>()).put(index.getShort("ORDINAL_POSITION"),column.toLowerCase(Locale.ROOT));}}
                    var columns=indexes.values().stream().map(i->List.copyOf(i.values())).toList();
                    if(!table.getValue().isEmpty() && !columns.contains(table.getValue()))throw schema("缺少牌序或活跃实例唯一索引："+table.getKey());
                    if(table.getKey().equals("player_quest") && columns.contains(List.of("game_id","player_id","quest_id")) || table.getKey().equals("player_partner") && columns.contains(List.of("game_id","player_id","partner_id")) || table.getKey().equals("game_quest_discard") && columns.contains(List.of("game_id","quest_id")))throw schema("旧历史唯一约束尚未移除："+table.getKey());
                }return null;
            });
        }catch(org.springframework.jdbc.BadSqlGrammarException missing){throw new BusinessException(ErrorCode.GAME_ENGINE_SCHEMA_REQUIRED,"四类牌堆结构未就绪，请核对未执行的增量");}
    }
    private long context(long game){
        var scope=GameOperationEventScope.current();
        if(!TransactionSynchronizationManager.isActualTransactionActive() || scope==null || !scope.matches(game,scope.operationId()))throw new IllegalStateException("牌堆变更必须处于原对局事务和操作上下文内");
        store.one("SELECT id FROM game_session WHERE id=? FOR UPDATE",game);
        if(!enabled(game))throw new BusinessException(ErrorCode.GAME_ENGINE_INCOMPATIBLE);
        if(scope.actorUserId()!=null)return n(store.one("SELECT id FROM game_player WHERE game_id=? AND user_id=?",game,scope.actorUserId()),"id");
        return n(store.state(game),"current_player_id");
    }
    public void initialize(long game){
        long actor=context(game);
        for(var kind:DeckKind.values()){
            if(!store.rows("SELECT id FROM "+kind.table+" WHERE game_id=?",game).isEmpty())throw broken("禁止重建本局实卡");
            for(var c:store.configs(game,kind.resource,true)){
                int copies=kind==DeckKind.ITEM?Math.toIntExact(n(c,"deck_copy_count")):1;
                if(copies<1)throw broken("配置实卡数量无效："+kind);
                String initial=kind==DeckKind.QUEST && "TREASURE".equals(s(c,"quest_pool_type"))?"SPECIAL":(kind==DeckKind.PARTNER && "INVESTIGATION".equals(s(c,"source_deck")) || kind==DeckKind.ITEM && !"SHOP".equals(s(c,"deck_type")))?"SPECIAL_AVAILABLE":"DECK";
                for(int i=0;i<copies;i++)store.insert("INSERT INTO "+kind.table+"(game_id,"+kind.configColumn+","+kind.statusColumn+") VALUES(?,?,?)",game,n(c,"id"),initial);
            }
            shuffle(game,kind,actor,"INITIALIZE");
            audit(game,actor,kind,"DECK_INITIALIZED",null,"INITIALIZE",Map.of("cardCount",rows(game,kind,"DECK").size()));
        }
    }
    public List<Map<String,Object>> draw(long game,DeckKind kind,int count,long player,String source){
        return drawExcept(game,kind,count,player,source,Set.of());
    }
    // 暂不可兑现的宝藏留在原牌堆，不翻空壳、不改归属或牌序。
    public List<Map<String,Object>> drawExcept(long game,DeckKind kind,int count,long player,String source,Set<Long> excluded){
        context(game);if(count<0)throw new BusinessException(ErrorCode.PARAM_INVALID,"应抽数量不能为负");
        verifyConservation(game,kind);
        var result=new ArrayList<Map<String,Object>>();String batch=UUID.randomUUID().toString();
        while(result.size()<count){
            var deck=ordered(game,kind).stream().filter(card->!excluded.contains(n(card,"id"))).toList();
            if(deck.isEmpty()){
                var discard=rows(game,kind,"DISCARD");if(discard.isEmpty())break;
                for(var card:discard)move(game,kind,n(card,"id"),"DISCARD","DECK",clear(kind));
                shuffle(game,kind,player,"DISCARD_EXHAUSTION");deck=ordered(game,kind).stream().filter(card->!excluded.contains(n(card,"id"))).toList();
                if(deck.isEmpty())break;
            }
            for(var card:deck.subList(0,Math.min(count-result.size(),deck.size()))){
                store.admitted(game,kind.resource,n(card,kind.configColumn));long id=n(card,"id");
                move(game,kind,id,"DECK",kind.drawnStatus,Map.of("owner_player_id",player));
                audit(game,player,kind,"DECK_CARD_DRAWN",id,source,Map.of("drawBatchId",batch,"configurationId",n(card,kind.configColumn),"fromStatus","DECK","toStatus",kind.drawnStatus));result.add(card);
            }
        }
        String label=switch(kind){case QUEST->"任务";case ITEM->"道具";case PARTNER->"伙伴";case TREASURE->"宝藏";};
        var summary=new DeckDrawResultVO(batch,kind.name(),source,count,result.size(),result.size()<count,result.size()<count?"DECK_INSUFFICIENT":null,result.size()<count?label+"牌库不足，应抽"+count+"张，实际抽到"+result.size()+"张；原费用不退还，也不补发。":null);
        GameOperationEventScope.current().collectDeckDraw(player,summary);
        audit(game,player,kind,"DECK_DRAW_COMPLETED",null,source,Map.of("drawBatchId",batch,"requestedCount",count,"actualCount",result.size(),"shortage",result.size()<count));return result;
    }
    public long actor(long game){return context(game);}
    public void reservePartner(long game,long player,long card){
        context(game);store.one("SELECT id FROM game_partner_card WHERE game_id=? AND id=? AND card_status='DECK' AND owner_player_id IS NULL AND player_partner_id IS NULL",game,card);
        move(game,DeckKind.PARTNER,card,"DECK","RESERVED",Map.of("owner_player_id",player));
        shuffle(game,DeckKind.PARTNER,player,"TOKEN_RESERVE");
        audit(game,player,DeckKind.PARTNER,"DECK_CARD_RESERVED",card,"TOKEN",Map.of("fromStatus","DECK","toStatus","RESERVED"));
    }
    public void transition(long game,DeckKind kind,long card,String from,String to,Map<String,Object> bindings){context(game);move(game,kind,card,from,to,bindings);}
    private void move(long game,DeckKind kind,long card,String from,String to,Map<String,Object> bindings){
        var allowed=Set.of("owner_player_id","player_item_id","shop_shelf_id","discard_reason","player_partner_id","offer_id","offer_slot_no","player_quest_id");
        if(!allowed.containsAll(bindings.keySet()))throw new IllegalArgumentException("非法实卡归属字段");
        StringBuilder sql=new StringBuilder("UPDATE "+kind.table+" SET "+kind.statusColumn+"=?,deck_position=NULL");var args=new ArrayList<Object>();args.add(to);
        for(var e:bindings.entrySet()){sql.append(',').append(e.getKey()).append("=?");args.add(e.getValue());}
        sql.append(" WHERE game_id=? AND id=? AND ").append(kind.statusColumn).append("=?");args.add(game);args.add(card);args.add(from);store.changed(sql.toString(),args.toArray());
    }
    public void discard(long game,DeckKind kind,long card,String from,long player,String source,Map<String,Object> details){
        context(game);if(Set.of("DECK","DISCARD").contains(from))throw broken("不能重复弃置或直接弃置隐藏牌堆");
        // RESOLVED宝藏仍归玩家所有并计折合声望；本批没有该状态的弃置玩法。
        if(kind==DeckKind.TREASURE && from.equals("RESOLVED"))throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,"尚未核定已兑现宝藏的弃置行为");
        var before=store.one("SELECT * FROM "+kind.table+" WHERE game_id=? AND id=? AND "+kind.statusColumn+"=?",game,card,from);
        if(before.get("owner_player_id")!=null && n(before,"owner_player_id")!=player)throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED,"实卡不属于受影响玩家");
        if(kind==DeckKind.QUEST){
            var instance=before.get("player_quest_id");
            if("HELD".equals(from) && (!(details.get("playerQuestId") instanceof Number id) || !Objects.equals(id.longValue(),instance==null?null:n(before,"player_quest_id"))))throw broken("任务弃牌与实际实例不一致");
            store.insert("INSERT INTO game_quest_discard(game_id,quest_id,reason,quest_card_id,player_quest_id) VALUES(?,?,?,?,?)",game,n(before,"quest_id"),source,card,instance);
        }
        String to=special(game,kind,n(before,kind.configColumn))?(kind==DeckKind.QUEST?"RETIRED":"SPECIAL_DISCARD"):"DISCARD";
        var changes=clear(kind);if(kind==DeckKind.ITEM)changes.put("discard_reason",source);move(game,kind,card,from,to,changes);
        var meta=new LinkedHashMap<String,Object>(details);meta.put("configurationId",n(before,kind.configColumn));meta.put("fromStatus",from);meta.put("toStatus",to);meta.put("cardId",card);
        audit(game,player,kind,"DECK_CARD_DISCARDED",card,source,meta);
    }
    public void returnCandidates(long game,DeckKind kind,List<Long> cards,String from,long player,String source){
        returnCandidates(game,kind,cards,from,player,source,null);
    }
    public void returnCandidates(long game,DeckKind kind,List<Long> cards,String from,long player,String source,Long rewardId){
        context(game);if(cards.isEmpty())return;if(!from.equals(kind.drawnStatus) && !(kind==DeckKind.PARTNER && from.equals("OFFER")))throw broken("不是可归还的奖励候选状态");
        if(new HashSet<>(cards).size()!=cards.size())throw broken("归还候选包含重复实卡");
        for(var reward:store.rows("SELECT id,candidates_json FROM game_pending_reward WHERE game_id=? AND kind=? AND status='PENDING'",game,kind.name()))
            if(!Objects.equals(rewardId,n(reward,"id")) && objects(reward.get("candidates_json")).stream().anyMatch(c->cards.contains(n(c,"cardId"))))throw broken("归还实卡仍被其他待办占用");
        for(long card:cards){var owned=store.one("SELECT * FROM "+kind.table+" WHERE game_id=? AND id=? AND "+kind.statusColumn+"=?",game,card,from);if(n(owned,"owner_player_id")!=player)throw broken("候选归属不一致");String to=special(game,kind,n(owned,kind.configColumn))?(kind==DeckKind.QUEST?"SPECIAL":"SPECIAL_AVAILABLE"):"DECK";move(game,kind,card,from,to,clear(kind));audit(game,player,kind,"DECK_CARD_RETURNED",card,source,Map.of("configurationId",n(owned,kind.configColumn),"fromStatus",from,"toStatus",to));}
        shuffle(game,kind,player,"REWARD_RETURN");
    }
    private Map<String,Object> clear(DeckKind kind){var fields=new LinkedHashMap<String,Object>();fields.put("owner_player_id",null);switch(kind){case ITEM->{fields.put("player_item_id",null);fields.put("shop_shelf_id",null);fields.put("discard_reason",null);}case PARTNER->{fields.put("player_partner_id",null);fields.put("offer_id",null);fields.put("offer_slot_no",null);}case QUEST->fields.put("player_quest_id",null);default->{}}return fields;}
    private boolean special(long game,DeckKind kind,long id){var c=store.config(game,kind.resource,id);return kind==DeckKind.PARTNER && "INVESTIGATION".equals(s(c,"source_deck")) || kind==DeckKind.ITEM && !"SHOP".equals(s(c,"deck_type")) || kind==DeckKind.QUEST && "TREASURE".equals(s(c,"quest_pool_type"));}
    private List<Map<String,Object>> rows(long game,DeckKind kind,String status){return store.rows("SELECT * FROM "+kind.table+" WHERE game_id=? AND "+kind.statusColumn+"=? ORDER BY id",game,status);}
    private List<Map<String,Object>> ordered(long game,DeckKind kind){
        var cards=store.rows("SELECT * FROM "+kind.table+" WHERE game_id=? AND "+kind.statusColumn+"='DECK' ORDER BY deck_position,id",game);var positions=new HashSet<Long>();
        for(var card:cards){if(!(card.get("deck_position") instanceof Number p) || p.longValue()<0 || !positions.add(p.longValue()))throw broken("隐藏牌序缺失或重复："+kind);for(String key:clear(kind).keySet())if(!key.equals("discard_reason") && card.get(key)!=null)throw broken("隐藏牌堆混入已归属实卡："+kind);}
        return cards;
    }
    private void shuffle(long game,DeckKind kind,long player,String reason){
        verifyConservation(game,kind);
        var cards=new ArrayList<>(rows(game,kind,"DECK"));Collections.shuffle(cards,random);
        store.jdbc().update("UPDATE "+kind.table+" SET deck_position=NULL WHERE game_id=? AND "+kind.statusColumn+"='DECK'",game);
        for(int i=0;i<cards.size();i++)store.changed("UPDATE "+kind.table+" SET deck_position=? WHERE game_id=? AND id=? AND "+kind.statusColumn+"='DECK'",i,game,n(cards.get(i),"id"));
        // 不把隐藏排列写进可展示的事件或响应；牌序只存在权威实卡表。
        audit(game,player,kind,"DECK_SHUFFLED",null,reason,Map.of("cardCount",cards.size()));
    }
    private void audit(long game,long player,DeckKind kind,String type,Long card,String source,Map<String,Object> details){var data=new LinkedHashMap<String,Object>(details);data.put("deckType",kind.name());data.put("source",source);facts.event(game,player,type,"DECK",card,kind.name()+"_CARD",card,"SUCCESS","DECK_LIFECYCLE",null,data);}
    private BusinessException broken(String reason){return new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"牌堆状态损坏："+reason);}
    private BusinessException schema(String reason){return new BusinessException(ErrorCode.GAME_ENGINE_SCHEMA_REQUIRED,reason);}
    private void verifyConservation(long game,DeckKind kind){
        var expected=new TreeMap<Long,Long>();for(var config:store.configs(game,kind.resource,true))expected.put(n(config,"id"),kind==DeckKind.ITEM?n(config,"deck_copy_count"):1L);
        var actual=new TreeMap<Long,Long>();for(var row:store.rows("SELECT "+kind.configColumn+" AS config_id,COUNT(*) AS copies FROM "+kind.table+" WHERE game_id=? GROUP BY "+kind.configColumn,game))actual.put(n(row,"config_id"),n(row,"copies"));
        if(!expected.equals(actual))throw broken("实卡数量与本局副本不一致："+kind);
    }
}
