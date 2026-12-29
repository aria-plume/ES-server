package com.ariaplume.es.game.engine.action;

import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.pending.PendingQueue;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 信物是独占选择，不是招募响应窗；只以已结案批次和真实归还事实定位候选。
@Service
public class EnginePartnerToken {
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.publicoperation.PublicOperationProjector projector;
    public static final String KIND="TOKEN_CHOICE";
    private final EngineStore store;private final EngineDecks decks;private final EngineFacts facts;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private PendingQueue rewards;
    public EnginePartnerToken(EngineStore store,EngineDecks decks,EngineFacts facts){this.store=store;this.decks=decks;this.facts=facts;}
    public List<Map<String,Object>> candidates(long game){
        var latest=store.optional("SELECT * FROM game_pending_reward WHERE game_id=? AND kind='PARTNER' AND source_type='PARTNER_RECRUIT' AND status IN('CLAIMED','ABANDONED') ORDER BY queue_seq DESC,id DESC LIMIT 1",game);
        if(latest==null)return List.of();
        var batch=store.optional("SELECT r.*,e.id AS terminal_event_id,e.operation_id AS terminal_operation,e.object_id AS chosen_card,e.event_type AS terminal_type FROM game_pending_reward r JOIN game_event_log e ON e.game_id=r.game_id AND e.target_id=r.id AND e.target_type='REWARD' AND e.object_type='PARTNER' WHERE r.game_id=? AND r.id=? AND e.event_type IN('REWARD_CLAIMED','REWARD_ABANDONED') ORDER BY e.id DESC LIMIT 1",game,n(latest,"id"));
        if(batch==null)throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"最近已结案招募缺少真实领取/放弃事实；不回找更早批次");
        var offer=store.optional("SELECT * FROM player_partner_offer WHERE game_id=? AND id=? AND player_id=? AND status IN('RESOLVED','RETURNED')",game,n(batch,"source_id"),n(batch,"player_id"));
        if(offer==null)throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"最近招募批次缺少已结案候选身份");
        var returned=new HashSet<Long>();
        for(var e:store.rows("SELECT object_id,metadata FROM game_event_log WHERE game_id=? AND player_id=? AND operation_id=? AND event_type='DECK_CARD_RETURNED' AND object_type='PARTNER_CARD'",game,n(batch,"player_id"),s(batch,"terminal_operation")))if("PARTNER_RECRUIT".equals(s(object(e.get("metadata")),"source")))returned.add(n(e,"object_id"));
        var revealed=new HashSet<Long>();
        for(var e:store.rows("SELECT target_id AS card_id,metadata FROM game_event_log WHERE game_id=? AND event_type='PARTNER_OFFER_REVEALED' AND target_type='PARTNER_CARD' AND id<?",game,n(batch,"terminal_event_id")))if(n(object(e.get("metadata")),"offerId")==n(offer,"id"))revealed.add(n(e,"card_id"));
        var result=new ArrayList<Map<String,Object>>();
        for(var c:objects(batch.get("candidates_json"))){
            long card=n(c,"cardId");
            if(n(c,"offerId")!=n(offer,"id") || !revealed.contains(card))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"招募候选缺少实际展示事实");
            if("REWARD_CLAIMED".equals(s(batch,"terminal_type")) && card==n(batch,"chosen_card"))continue;
            if(!returned.contains(card))continue;
            var real=store.optional("SELECT id FROM game_partner_card WHERE game_id=? AND id=? AND partner_id=? AND card_status='DECK' AND owner_player_id IS NULL AND player_partner_id IS NULL AND offer_id IS NULL AND deck_position IS NOT NULL",game,card,n(c,"partnerId"));
            if(real!=null)result.add(Map.of("cardId",card,"gamePartnerCardId",card,"partnerId",n(c,"partnerId"),"sourceRewardId",n(batch,"id"),"offerId",n(offer,"id"),"face",projector.face(game,ResourceKind.PARTNER,n(c,"partnerId"))));
        }return result;
    }
    public void start(long game,long player,Map<String,Object> owned,Map<String,Object> payload){
        if(!payload.keySet().equals(Set.of("playerItemId")))throw new BusinessException(ErrorCode.PARAM_INVALID,"信物发动只提交本人手牌实例");
        var available=candidates(game);if(available.isEmpty())throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"TOKEN_NO_ELIGIBLE_PARTNER");
        String deadline=LocalDateTime.now().plusSeconds(30).toString();
        var choices=available.stream().map(c->{var copy=new LinkedHashMap<>(c);copy.put("expiresAt",deadline);return (Map<String,Object>)copy;}).toList();
        long reward=rewards.enqueue(game,player,KIND,KIND,n(owned,"id"),choices);
        facts.event(game,player,"TOKEN_ACTIVATED","PLAYER_ITEM",n(owned,"id"),"REWARD",reward,"SUCCESS",null,null,Map.of("sourceRewardId",n(available.get(0),"sourceRewardId"),"expiresAt",deadline,"candidateCount",choices.size()));
    }
    public String reason(long game,Map<String,Object> c){
        if(!LocalDateTime.parse(s(c,"expiresAt")).isAfter(LocalDateTime.now()))return "TOKEN_DEADLINE_EXPIRED";
        return candidates(game).stream().anyMatch(now->n(now,"cardId")==n(c,"cardId") && n(now,"sourceRewardId")==n(c,"sourceRewardId"))?null:"TOKEN_CANDIDATE_EXPIRED";
    }
    public boolean due(Map<String,Object> head){return head!=null && KIND.equals(s(head,"kind")) && !LocalDateTime.parse(s(objects(head.get("candidates_json")).get(0),"expiresAt")).isAfter(LocalDateTime.now());}
    public void resolve(long game,long player,Map<String,Object> head,Map<String,Object> card,boolean abandon){
        if(!KIND.equals(s(head,"kind")) || n(head,"player_id")!=player)throw new BusinessException(ErrorCode.GAME_REWARD_NOT_HEAD);
        boolean expired=due(head);boolean reserve=!abandon && !expired;
        if(reserve){
            String reason=reason(game,card);if(reason!=null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,reason);
            long real=n(card,"cardId");decks.lifecycle().reservePartner(game,player,real);
            var data=new LinkedHashMap<>(card);data.remove("expiresAt");data.put("playerItemId",n(head,"source_id"));data.put("choiceRewardId",n(head,"id"));
            store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'TOKEN_RESERVATION',?,'STATE',0,?,?,'ACTIVE')",game,player,"TOKEN_RESERVATION:"+n(head,"id"),json(data),n(store.clock(game,player),"personal_turn_no"));
            facts.event(game,player,"TOKEN_PARTNER_RESERVED","REWARD",n(head,"id"),"PARTNER_CARD",real,"SUCCESS",null,null,data);
        }else facts.event(game,player,"TOKEN_CHOICE_ABANDONED","REWARD",n(head,"id"),"PLAYER_ITEM",n(head,"source_id"),expired?"TIMEOUT":"ABANDONED",null,null,Map.of("cardRefunded",false,"endTurn",false));
        com.ariaplume.es.game.engine.pending.PendingContext.finish(game,n(head,"id"),reserve?"CLAIMED":"ABANDONED",false,null);
        com.ariaplume.es.history.service.GameOperationEventScope.current().recordPlayerMessage(reserve?"已预留一位伙伴，将在你下次正常招募时追加为候选，尚未入队；信物不退还。":expired?"信物选择已超时，已自动放弃；信物不退还，继续原玩家回合。":"已主动放弃信物选择；信物不退还，继续原玩家回合。");
    }
    public List<Map<String,Object>> reservations(long game,long player){
        return store.rows("SELECT * FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code='TOKEN_RESERVATION' AND status='ACTIVE' ORDER BY id",game,player);
    }
    public List<Map<String,Object>> take(long game,long player){
        var cards=new ArrayList<Map<String,Object>>();
        for(var row:reservations(game,player)){
            var data=object(row.get("payload_json"));var real=store.one("SELECT * FROM game_partner_card WHERE game_id=? AND id=? AND partner_id=? AND owner_player_id=? AND card_status='RESERVED'",game,n(data,"cardId"),n(data,"partnerId"),player);
            decks.lifecycle().transition(game,DeckKind.PARTNER,n(real,"id"),"RESERVED","PENDING",Map.of("owner_player_id",player));
            store.changed("UPDATE game_runtime_effect SET status='CONSUMED' WHERE game_id=? AND id=? AND status='ACTIVE'",game,n(row,"id"));
            var card=new LinkedHashMap<>(real);card.put("tokenReservationId",n(row,"id"));cards.add(card);
            facts.event(game,player,"TOKEN_RESERVATION_ADDED","EFFECT",n(row,"id"),"PARTNER_CARD",n(real,"id"),"SUCCESS",null,null,Map.of("playerItemId",n(data,"playerItemId")));
        }return cards;
    }
    public Map<String,Object> view(long game,long player){return Map.of("eligibleCandidates",candidates(game),"reservedPartners",reservations(game,player).stream().map(r->{var out=new LinkedHashMap<>(object(r.get("payload_json")));out.put("reservationId",n(r,"id"));return out;}).toList());}
}
