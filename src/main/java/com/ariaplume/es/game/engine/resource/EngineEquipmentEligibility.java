package com.ariaplume.es.game.engine.resource;

import com.ariaplume.es.game.engine.EngineStore;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 装备位置与效果资格分离。博士和机器共享一次手牌展开，不递归启动手中机器。
@Service
public class EngineEquipmentEligibility {
    private final EngineStore store;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.partner.PartnerIdentity identities;
    public EngineEquipmentEligibility(EngineStore store){this.store=store;}
    public List<Map<String,Object>> physical(long game,long player){return store.rows("SELECT * FROM player_item WHERE game_id=? AND player_id=? AND location='EQUIPPED' ORDER BY id",game,player);}
    public List<Long> machines(long game,long player){
        if(identities.partnerCount(game,player)>0)return List.of();
        return physical(game,player).stream().filter(item->n(item,"item_id")==1006).map(item->n(item,"id")).toList();
    }
    public List<Map<String,Object>> effective(long game,long player){
        return effective(game,player,Set.of());
    }
    // 判定内禁用只影响计算；伙伴仍真实持有，机器资格不以剔除伙伴冒充无伙伴。
    public List<Map<String,Object>> effective(long game,long player,Set<Long> excluded){
        return effective(game,player,excluded,Set.of());
    }
    public List<Map<String,Object>> effective(long game,long player,Set<Long> excluded,Set<Long> excludedPartners){
        var solo=identities.solo(game,player,excludedPartners);
        var held=store.rows("SELECT * FROM player_item WHERE game_id=? AND player_id=? AND location IN('HAND','EQUIPPED') ORDER BY id",game,player);
        return resolve(game,held,excluded,solo.partners()==0,!solo.doctors().isEmpty());
    }
    // 查询预验使用最终位置投影，和真实持有状态共用机器及实例去重规则。
    public List<Map<String,Object>> effective(long game,long player,List<Map<String,Object>> held,Set<Long> excluded){
        var solo=identities.solo(game,player,Set.of());
        return resolve(game,held,excluded,solo.partners()==0,!solo.doctors().isEmpty());
    }
    public List<Map<String,Object>> effective(long game,long player,List<Map<String,Object>> held,Set<Long> excluded,boolean noPartners){
        return effective(game,player,held,excluded,noPartners,Set.of());
    }
    public List<Map<String,Object>> effective(long game,long player,List<Map<String,Object>> held,Set<Long> excluded,boolean noPartners,Set<Long> removed){
        boolean doctor=noPartners && !identities.solo(game,player,removed).doctors().isEmpty();
        return resolve(game,held,excluded,noPartners,doctor);
    }
    private List<Map<String,Object>> resolve(long game,List<Map<String,Object>> held,Set<Long> excluded,boolean noPartners,boolean doctor){
        var result=new TreeMap<Long,Map<String,Object>>();held.stream().filter(item->"EQUIPPED".equals(s(item,"location")) && !excluded.contains(n(item,"id"))).forEach(item->result.put(n(item,"id"),item));
        boolean machine=result.values().stream().anyMatch(item->n(item,"item_id")==1006) && noPartners;
        if(machine || noPartners && doctor)for(var item:held) {
            if(!"HAND".equals(s(item,"location")))continue;
            if(excluded.contains(n(item,"id")))continue;
            if(n(item,"item_id")==1006)continue;
            var config=store.config(game,ResourceKind.ITEM,n(item,"item_id"));
            if("EQUIPMENT".equals(s(config,"item_type"))) {
                store.admitted(game,ResourceKind.ITEM,n(item,"item_id"));result.put(n(item,"id"),item);
            }
        }
        return List.copyOf(result.values());
    }
    public boolean active(long game,long player,long instance){return effective(game,player).stream().anyMatch(item->n(item,"id")==instance);}
    public Map<String,Object> presentation(long game,long player,Map<String,Object> item){
        boolean active=n(item,"item_id")==1006?machines(game,player).contains(n(item,"id")):active(game,player,n(item,"id"));
        boolean hand=active && "HAND".equals(s(item,"location"));
        var machines=hand?machines(game,player):List.<Long>of();
        var doctors=hand?identities.solo(game,player,Set.of()).doctors():List.<Long>of();
        String source=hand?(machines.isEmpty()?"DOCTOR":"MACHINE"):active?"EQUIPPED":"NONE";
        return Map.of("effectActive",active,"effectActivationSource",source,"machinePlayerItemIds",machines,"doctorPlayerPartnerIds",doctors);
    }
}
