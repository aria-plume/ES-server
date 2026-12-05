package com.ariaplume.es.game.engine.check;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.quest.EngineQuests;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.reward.EngineRewards;
import com.ariaplume.es.game.vo.CheckLogVO;
import com.ariaplume.es.work.vo.WorkResultVO;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 非任务判定的权威业务结算；旧批次和主动投骰批次共享同一收入及抽牌规则。
@Service
public class EngineBusinessChecks {
    private final EngineStore store;private final EngineFacts facts;private final EngineQuests quests;
    private final EngineDecks decks;private final EngineRewards rewards;
    public EngineBusinessChecks(EngineStore store,EngineFacts facts,EngineQuests quests,EngineDecks decks,EngineRewards rewards){this.store=store;this.facts=facts;this.quests=quests;this.decks=decks;this.rewards=rewards;}
    public Map<String,Object> workRule(long game,long player,String attribute) {
        var p=store.player(game,player);var cell=store.config(game,ResourceKind.CELL,n(p,"current_cell_id"));
        var rule=store.configs(game,ResourceKind.WORK,true).stream().filter(w->n(w,"cell_id")==n(p,"current_cell_id") || tag(cell,s(w,"required_cell_tag")))
                .sorted(Comparator.comparingLong(w->n(w,"id"))).findFirst().orElseThrow(()->new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"当前位置不是打工点"));
        if(attribute==null || !com.ariaplume.es.game.engine.attribute.AttributeCalculator.KEYS.contains(attribute.toLowerCase(Locale.ROOT))
                || (!"ANY".equals(s(rule,"attribute_type")) && !Objects.equals(attribute,s(rule,"attribute_type"))))throw new BusinessException(ErrorCode.PARAM_INVALID,"该打工点的判定属性不匹配");
        return rule;
    }
    public WorkResultVO settleWork(long game,long player,Map<String,Object> rule,CheckLogVO check,Long pendingId) {
        int coins=check.getSuccess()?(int)n(rule,"reward_coins"):0;
        var cell=store.config(game,ResourceKind.CELL,n(store.player(game,player),"current_cell_id"));
        if(check.getSuccess() && tag(cell,"SWEET_APPLE_ACRES") && quests.hasActivePartner(game,player,"BIG_MAC"))
            for(var partner:store.rows("SELECT partner_id FROM player_partner WHERE game_id=? AND player_id=? AND status='ACTIVE'",game,player))
                if(Set.of("APPLEJACK","BIG_MAC","GRANNY_SMITH","APPLE_BLOOM").contains(s(store.admitted(game,ResourceKind.PARTNER,n(partner,"partner_id")),"partner_code")))coins++;
        var data=new LinkedHashMap<String,Object>();data.put("workId",n(rule,"id"));data.put("checkId",pendingId);data.put("attributeType",check.getAttributeType());data.put("finalValue",check.getFinalValue());data.put("rewardCoins",coins);
        facts.resource(game,player,"COINS",coins,"WORK_REWARD",data);
        facts.event(game,player,"WORK_RESOLVED","WORK",n(rule,"id"),"WORK",n(rule,"id"),check.getSuccess()?"SUCCESS":"FAILURE","WORK_RESULT",null,data);
        return new WorkResultVO((int)n(rule,"social_cost"),(int)n(store.player(game,player),"current_social_points"),coins,(int)n(store.player(game,player),"coins"),check,false);
    }
    public Long revealPartners(long game,long player,CheckLogVO check) {
        int value=check.getFinalValue(),count=value<=4?1:value<=6?2:value<=8?3:4;
        if(com.ariaplume.es.game.engine.resource.EnginePartnerPassives.active(store,game,player,"LYRA"))count++;
        var cards=decks.drawPartners(game,count);if(cards.isEmpty())return null;
        var session=store.one("SELECT * FROM game_session WHERE id=?",game);
        long offer=store.insert("INSERT INTO player_partner_offer(game_id,player_id,status,created_round,created_turn_seq) VALUES(?,?,'OPEN',?,?)",game,player,n(session,"current_round"),n(session,"current_turn_seq"));
        var choices=new ArrayList<Map<String,Object>>();
        for(int i=0;i<cards.size();i++) {
            var card=cards.get(i);long id=n(card,"id"),partner=n(card,"partner_id");store.admitted(game,ResourceKind.PARTNER,partner);
            if(decks.unified(game))decks.lifecycle().transition(game,com.ariaplume.es.game.engine.resource.DeckKind.PARTNER,id,"PENDING","OFFER",Map.of("offer_id",offer,"offer_slot_no",i+1,"owner_player_id",player));
            else store.changed("UPDATE game_partner_card SET card_status='OFFER',offer_id=?,offer_slot_no=? WHERE id=? AND game_id=? AND card_status='DECK'",offer,i+1,id,game);
            choices.add(Map.of("cardId",id,"partnerId",partner,"offerId",offer));
            facts.event(game,player,"PARTNER_OFFER_REVEALED","PARTNER_CARD",id,"PARTNER",partner,"SUCCESS","CARD_STATUS",null,Map.of("offerId",offer,"fromStatus","DECK","toStatus","OFFER"));
        }
        rewards.enqueue(game,player,"PARTNER","PARTNER_RECRUIT",offer,choices);return offer;
    }
}
