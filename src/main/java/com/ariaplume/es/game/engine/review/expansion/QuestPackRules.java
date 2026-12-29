package com.ariaplume.es.game.engine.review.expansion;

import com.ariaplume.es.game.engine.*;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 未审核：只登记本次34张，不恢复031至036废弃反派任务，不改公共模板。
public final class QuestPackRules {
    private QuestPackRules(){}
    public static final String EVENT="QUEST_PACK_PROGRESS";
    public static final Set<String> CODES=codes();
    private static Set<String> codes(){var out=new TreeSet<String>();for(int id:new int[]{1,2,3,4,5,8,12,19,20,24,27,28,29,30,37,39,40,41,43,53,54,55,56,57,58,60,62,63,64,65,69,70,72,74})out.add("OFFICIAL_QUEST_"+String.format(Locale.ROOT,"%03d",id));return Collections.unmodifiableSet(out);}
    public static boolean supports(String code){return CODES.contains(code);}
    // 只修正正式地图的两张森林判定卡。旧局的目标校验仍读取原始文本。
    public static final String FOREST="无尽之森普通林地";
    public static boolean forestCheck(Map<String,Object> q){
        var code=s(q,"quest_code");
        return "EVERFREE".equals(s(q,"required_cell_tag")) && ("OFFICIAL_QUEST_012".equals(code)||"OFFICIAL_QUEST_043".equals(code));
    }
    public static Map<String,Object> presentation(Map<String,Object> raw){
        if(!forestCheck(raw))return raw;
        var shown=new LinkedHashMap<>(raw);
        var description=s(raw,"description");
        if(description!=null){
            description=description.replace("无尽之森任意格",FOREST+"（不含特殊地标）");
            if("OFFICIAL_QUEST_012".equals(s(raw,"quest_code")))description=description.replace("结果为6的力量判定","最终值恰好为6的力量判定");
            shown.put("description",description);
        }
        var location=s(raw,"location_text");
        if("森林".equals(location)||"无尽之森".equals(location))shown.put("location_text",FOREST);
        return shown;
    }
    public static boolean continuous(Map<String,Object> q){return "OFFICIAL_QUEST_074".equals(s(q,"quest_code"));}
    public static int target(Map<String,Object> q){return switch(s(q,"quest_code")){case "OFFICIAL_QUEST_003"->2;case "OFFICIAL_QUEST_005","OFFICIAL_QUEST_030"->12;case "OFFICIAL_QUEST_020"->18;case "OFFICIAL_QUEST_027","OFFICIAL_QUEST_040"->6;case "OFFICIAL_QUEST_065","OFFICIAL_QUEST_069"->3;case "OFFICIAL_QUEST_072"->4;default->1;};}
    public static Map<String,Object> freeze(Map<String,Object> raw){
        if(!supports(s(raw,"quest_code")))return raw;
        var q=new LinkedHashMap<>(raw);q.put("reviewStatus","UNREVIEWED_LOCAL");q.put("target_count",target(q));q.put("progress_mode","SUCCESS_COUNT");
        switch(s(q,"quest_code")){
            case "OFFICIAL_QUEST_001"->{q.put("trigger_type","SOCIAL_CHECK");q.put("check_attribute_types","STRENGTH");q.put("difficulty_level",7);q.put("required_social_cost",2);q.put("require_full_social",0);}
            case "OFFICIAL_QUEST_028","OFFICIAL_QUEST_029"->{q.put("trigger_type","RESOURCE_EXCHANGE");q.put("required_cell_tag","OFFICIAL_QUEST_028".equals(s(q,"quest_code"))?"LAS_PEGASUS":"HIGH_CLASS_PLACE");q.put("required_prestige_cost",0);q.put("required_coin_cost",0);if("OFFICIAL_QUEST_028".equals(s(q,"quest_code")))q.put("reward_coins",0);}
            case "OFFICIAL_QUEST_039"->{q.put("reward_coin_per_margin",0);q.put("reward_prestige_per_margin",0);}
            case "OFFICIAL_QUEST_040"->q.put("location_text","M6六处住所（含时装店）");
            case "OFFICIAL_QUEST_057"->q.put("location_text","骏鹰王国（I7）");
            case "OFFICIAL_QUEST_030"->q.put("required_max_turns_after_accept",0);
            case "OFFICIAL_QUEST_064"->q.put("reward_prestige",0);
        }
        return q;
    }
    public static Map<String,Object> goal(Map<String,Object> raw){
        var q=freeze(raw);var g=new LinkedHashMap<String,Object>();g.put("source","QUEST_PACK");g.put("reviewStatus","UNREVIEWED_LOCAL");g.put("objective_no",1);g.put("quest_id",n(q,"id"));g.put("objective_key",s(q,"quest_code")+":MAIN");g.put("event_type",continuous(q)?"QUEST_PACK_CONTINUOUS":EVENT);g.put("target_count",target(q));g.put("progress_mode","SUCCESS_COUNT");g.put("text",s(q,"description"));g.put("unit",switch(s(q,"quest_code")){case "OFFICIAL_QUEST_030"->"格";case "OFFICIAL_QUEST_005","OFFICIAL_QUEST_020"->"点";case "OFFICIAL_QUEST_040"->"处";default->continuous(q)?"持续":"次";});g.put("settlement_phase","MANUAL_SUBMIT");return g;
    }
    public static void validate(Map<String,Object> q){boolean treasure=Set.of("OFFICIAL_QUEST_069","OFFICIAL_QUEST_070","OFFICIAL_QUEST_072","OFFICIAL_QUEST_074").contains(s(q,"quest_code"));if(!supports(s(q,"quest_code")) || n(q,"enabled")!=1 || !(treasure?"TREASURE":"PUBLIC").equals(s(q,"quest_pool_type")))throw new IllegalArgumentException("未审核任务登记或来源损坏");}
}
