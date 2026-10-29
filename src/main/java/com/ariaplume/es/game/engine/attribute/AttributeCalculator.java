package com.ariaplume.es.game.engine.attribute;

import java.util.*;

// 纯计算：不访问数据库、不发奖、不消耗效果，也不刷新剩余行动资源。
public final class AttributeCalculator {
    public static final List<String> KEYS=List.of("strength","speed","social","charm","magic","mind");
    public record Result(Map<String,Integer> highest,int lowestMind) { }

    public Result calculate(Map<String,Object> character,List<Map<String,Object>> partners,
                            List<Map<String,Object>> equipment,List<Map<String,Object>> effects) {
        var values=new LinkedHashMap<String,Integer>();
        int lowest=value(character.get("attr_mind"));
        for(String key:KEYS) {
            int max=value(character.get("attr_"+key));
            for(var partner:partners) max=Math.max(max,value(partner.get("attr_"+key)));
            values.put(key,max);
        }
        for(var partner:partners) lowest=Math.min(lowest,value(partner.get("attr_mind")));
        for(var item:equipment) for(String key:KEYS) {
            int delta=value(item.get("attr_"+key+"_delta"));
            values.put(key,values.get(key)+delta);
            if(key.equals("mind")) lowest+=delta;
        }
        for(var effect:effects) for(String key:KEYS) {
            Object delta=effect.get(key);
            if(delta!=null) {
                values.put(key,values.get(key)+value(delta));
                if(key.equals("mind")) lowest+=value(delta);
            }
            Object set=effect.get("set_"+key);
            if(set!=null) {values.put(key,value(set));if(key.equals("mind")) lowest=value(set);}
        }
        return new Result(Collections.unmodifiableMap(values),lowest);
    }
    private int value(Object raw) {
        if(raw==null || "-".equals(raw)) return 0;
        if(raw instanceof Number n) return n.intValue();
        return Integer.parseInt(raw.toString());
    }
}
