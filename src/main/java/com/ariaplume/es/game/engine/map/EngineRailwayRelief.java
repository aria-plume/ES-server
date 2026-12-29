package com.ariaplume.es.game.engine.map;

import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.review.investigation.TreasureQuests;
import com.ariaplume.es.game.engine.skill.CharacterSkillHandler;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// UNREVIEWED_LOCAL：低保只免相邻站金币，所有行动/阶段资格仍由原入口检查。
@Service
public class EngineRailwayRelief {
    public record Fare(int coins,String source) {}
    private final EngineStore store;
    private final EngineMapRules maps;
    private final EngineItemState items;
    private final TreasureQuests treasure;
    public EngineRailwayRelief(EngineStore store,@Lazy EngineMapRules maps,@Lazy EngineItemState items,@Lazy TreasureQuests treasure){
        this.store=store;this.maps=maps;this.items=items;this.treasure=treasure;
    }
    public Fare quote(long game,long player){
        // 原角色优惠优先，不能把低保误作角色用量或提前耗尽角色机会。
        if(CharacterSkillHandler.railwayCost(store,game,player)==0)return new Fare(0,"CHARACTER_FREE_RAILWAY");
        var owner=store.player(game,player);
        if(n(owner,"coins")!=0)return new Fare(1,"STANDARD");
        var reachable=maps.ordinaryRegion(game,player);
        if(reachable.isEmpty() || hasIncome(game,player,owner,reachable))return new Fare(1,"STANDARD");
        return new Fare(0,"POVERTY_RELIEF");
    }
    private boolean hasIncome(long game,long player,Map<String,Object> owner,List<Map<String,Object>> reachable){
        // 忽略本回合临时耗尽的行动/社交，不猜未来随机牌或未来队伍。
        var work=store.configs(game,ResourceKind.WORK,true);
        if(reachable.stream().anyMatch(c->work.stream().anyMatch(w->n(w,"reward_coins")>0 &&
                (n(w,"cell_id")==n(c,"id") || tag(c,s(w,"required_cell_tag"))))))return true;
        if(n(owner,"prestige")>0 && reachable.stream().anyMatch(c->tag(c,"EXCHANGE")))return true;
        var held=store.rows("SELECT p.* FROM player_item p JOIN game_item_card c ON c.id=p.item_card_id AND c.game_id=p.game_id AND c.item_id=p.item_id AND c.owner_player_id=p.player_id AND c.player_item_id=p.id AND c.card_status=p.location WHERE p.game_id=? AND p.player_id=? AND p.location IN('HAND','EQUIPPED') ORDER BY p.id",game,player);
        if(reachable.stream().anyMatch(c->tag(c,"SHOP")))for(var item:held){
            var config=store.admitted(game,ResourceKind.ITEM,n(item,"item_id"));
            var remaining=held.stream().filter(i->n(i,"id")!=n(item,"id")).toList();
            boolean fits=remaining.size()<=items.projectedLoadCapacity(game,player,null,remaining);
            if(fits && (EngineItemRules.ordinarySale(n(config,"id")) && n(config,"sell_price")>0
                    || n(config,"id")==1039 && "HAND".equals(s(item,"location"))))return true;
        }
        for(var quest:store.rows("SELECT p.*,r.settlement_json FROM player_quest p JOIN game_quest_runtime r ON r.player_quest_id=p.id AND r.game_id=p.game_id WHERE p.game_id=? AND p.player_id=? AND p.status IN('IN_PROGRESS','READY_TO_SUBMIT','READY_TO_SETTLE')",game,player)){
            var config=store.admitted(game,ResourceKind.QUEST,n(quest,"quest_id"));
            if(treasure.suppress(game,player,n(quest,"quest_id")))continue;
            if(!"IN_PROGRESS".equals(s(quest,"status"))){
                var frozen=object(quest.get("settlement_json"));
                if(frozen!=null && !Boolean.TRUE.equals(frozen.get("rewardSuppressed")) && n(frozen,"coins")+n(frozen,"partnerCoins")>0)return true;
                continue;
            }
            if(n(config,"reward_coins")<=0 || n(config,"required_coin_cost")>0)continue;
            String required=s(config,"required_cell_tag");
            if(required!=null && reachable.stream().noneMatch(c->tag(c,required)))continue;
            if("PAY_RESOURCE".equals(s(config,"trigger_type")) && n(owner,"prestige")>=n(config,"required_prestige_cost"))return true;
            if("SUBMIT_ITEM".equals(s(config,"trigger_type")) && held.stream().anyMatch(i->"HAND".equals(s(i,"location")) &&
                    (config.get("required_item_id")==null || n(i,"item_id")==n(config,"required_item_id")) &&
                    (config.get("required_item_category")==null || Objects.equals(items.category(game,player,i),s(config,"required_item_category")))))return true;
        }
        return false;
    }
}
