package com.ariaplume.es.game.engine.resource;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 仅逐项核定本批三张，不依据enabled批量开放其他模板。
public final class EngineThreeItemRules {
    private EngineThreeItemRules(){ }
    public static final Map<Long,String> EFFECTS=Map.of(1006L,"MACHINE_NO_PARTNER_HAND_EQUIPMENT_ACTIVE",1019L,"APPLE_PIE_RANGE_SKIP_NEXT_TURN",1022L,"PAPER_PEN_SAME_CELL_STEAL_NORMAL_QUEST");
    public static void verify(Map<String,Object> item){
        long id=n(item,"id");
        if(!EFFECTS.containsKey(id))throw new IllegalArgumentException("不是本批道具");
        boolean pie=id==1019;
        if(!Objects.equals(EFFECTS.get(id),s(item,"special_effect_id")) || !Objects.equals(id==1006?"EQUIPMENT":"CONSUMABLE",s(item,"item_type")) || !"SHOP".equals(s(item,"deck_type")))fail(id,"类型或效果身份不符");
        for(var value:Map.of("buy_price",id==1006?3:2,"sell_price",id==1006?2:pie?0:1,"deck_copy_count",2,"enabled",1,"purchasable",1).entrySet())if(n(item,value.getKey())!=value.getValue())fail(id,value.getKey());
        for(String attribute:com.ariaplume.es.game.engine.attribute.AttributeCalculator.KEYS)if(n(item,"attr_"+attribute+"_delta")!=(pie && Set.of("strength","speed","social").contains(attribute)?2:0))fail(id,"六维："+attribute);
        if(pie){if(!"TURN".equals(s(item,"attribute_duration_type")) || n(item,"attribute_duration_value")!=1)fail(id,"苹果派仅使用当个人回合");}
        else if(item.get("attribute_duration_type")!=null || item.get("attribute_duration_value")!=null)fail(id,"存在额外持续时间");
    }
    private static void fail(long id,String reason){throw new BusinessException(ErrorCode.GAME_RULE_DEPENDENCY_MISSING,id+"本批道具配置不符："+reason);}
}
