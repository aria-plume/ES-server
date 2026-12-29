package com.ariaplume.es.game.engine.resource;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

public final class EngineCloudTokenRules {
    private EngineCloudTokenRules() { }
    public static final Map<Long,String> EFFECTS=Map.of(1024L,"THUNDERCLOUD_PLACE_CHECK_DIFFICULTY_MARKER",1029L,"TOKEN_HOLD_REJECTED_PARTNER");
    public static void verify(Map<String,Object> c){
        long id=n(c,"id");
        if(!EFFECTS.containsKey(id) || !Objects.equals(EFFECTS.get(id),s(c,"special_effect_id")) || !"CONSUMABLE".equals(s(c,"item_type")) || !"SHOP".equals(s(c,"deck_type")))fail(id);
        for(var e:Map.of("buy_price",2,"sell_price",1,"deck_copy_count",2,"enabled",1,"purchasable",1).entrySet())if(!(c.get(e.getKey()) instanceof Number) || n(c,e.getKey())!=e.getValue())fail(id);
        for(String a:com.ariaplume.es.game.engine.attribute.AttributeCalculator.KEYS)if(!(c.get("attr_"+a+"_delta") instanceof Number) || n(c,"attr_"+a+"_delta")!=0)fail(id);
        for(String k:List.of("attribute_duration_type","attribute_duration_value","effect_type","effect_attribute","effect_value","effect_config"))if(c.get(k)!=null)fail(id);
    }
    public static Map<String,Object> freeze(Map<String,Object> source){
        verify(source);var c=new LinkedHashMap<>(source);c.put("source_description",source.get("description"));
        c.put("description",n(c,"id")==1024?"在本局任一合法格放置雷雨云，中心及普通道路一格内所有玩家的固定难度判定每片+2；范围内玩家最终确认有效骰面为1或6时解除覆盖他的全部云。":"主动消耗信物，从本局最近已结案的招募批次未选且仍在牌堆的伙伴中预留一张，作为自己下次招募的额外候选；选择30秒可放弃，均不退卡。");
        return c;
    }
    private static void fail(long id){throw new BusinessException(ErrorCode.GAME_RULE_DEPENDENCY_MISSING,id+"雷雨云/信物配置不符");}
}
