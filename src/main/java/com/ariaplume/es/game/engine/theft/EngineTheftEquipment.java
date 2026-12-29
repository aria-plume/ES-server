package com.ariaplume.es.game.engine.theft;

import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 禁用范围只冻结在本次判定快照，不写真实装备、伙伴、容量或资源。
@Service
public class EngineTheftEquipment {
    private final EngineStore store;private final EngineItemState items;
    public EngineTheftEquipment(EngineStore store,EngineItemState items){this.store=store;this.items=items;}
    public int limit(long game,long actor){return items.equippedCount(game,actor,1002);}
    public List<Map<String,Object>> candidates(long game,long victim){
        var result=new ArrayList<Map<String,Object>>();
        for(var p:store.rows("SELECT * FROM player_partner WHERE game_id=? AND player_id=? AND status='ACTIVE' ORDER BY id",game,victim))result.add(Map.of("instanceType","PARTNER","instanceId",n(p,"id"),"playerPartnerId",n(p,"id"),"partnerId",n(p,"partner_id"),"gamePartnerCardId",n(p,"partner_card_id")));
        for(var i:items.equipped(game,victim))if(Boolean.TRUE.equals(items.equipmentPresentation(game,victim,i).get("effectActive")))result.add(Map.of("instanceType","ITEM","instanceId",n(i,"id"),"playerItemId",n(i,"id"),"itemId",n(i,"item_id"),"gameItemCardId",n(i,"item_card_id"),"location",s(i,"location")));
        return result;
    }
    public List<Map<String,Object>> freeze(long game,long actor,Long victim,Object selected){
        if(selected==null)return List.of();
        if(!(selected instanceof List<?> list))throw new BusinessException(ErrorCode.PARAM_INVALID,"disabledTargets须为实例选择数组");
        if(victim==null || list.size()>limit(game,actor))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"碎片仅可按生效数量禁用玩家目标的不同实例");
        var legal=candidates(game,victim);var result=new ArrayList<Map<String,Object>>();var used=new HashSet<String>();
        for(Object raw:list){
            if(!(raw instanceof Map<?,?>))throw new BusinessException(ErrorCode.PARAM_INVALID,"禁用目标须为实例对象");
            var choice=object(raw);
            if(!choice.keySet().equals(Set.of("instanceType","instanceId")) || !(choice.get("instanceId") instanceof Integer || choice.get("instanceId") instanceof Long) || n(choice,"instanceId")<=0)throw new BusinessException(ErrorCode.PARAM_INVALID);
            String key=s(choice,"instanceType")+":"+n(choice,"instanceId");
            if(!used.add(key))throw new BusinessException(ErrorCode.PARAM_INVALID,"不能重复禁用同一实例");
            result.add(legal.stream().filter(c->Objects.equals(c.get("instanceType"),choice.get("instanceType")) && n(c,"instanceId")==n(choice,"instanceId")).findFirst().orElseThrow(()->new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"禁用目标已失效；不会替选")));
        }
        return List.copyOf(result);
    }
    public static Set<Long> excluded(Map<String,Object> snapshot,String type){
        var result=new HashSet<Long>();Object raw=snapshot.get("disabledTargets");
        if(raw instanceof List<?> list)for(Object value:list){var selected=object(value);if(type.equals(s(selected,"instanceType")))result.add(n(selected,"instanceId"));}
        return Set.copyOf(result);
    }
}
