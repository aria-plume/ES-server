package com.ariaplume.es.game.engine.partner;

import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.review.team.TeamBorrowing;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class PartnerIdentity {
    private final EngineStore store;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy
    private com.ariaplume.es.game.engine.review.boss.BossReviewService bosses;
    @org.springframework.beans.factory.annotation.Autowired(required=false) private List<PartnerExtensions> extensions=List.of();
    public PartnerIdentity(EngineStore store){this.store=store;}
    public record Identity(boolean partner,int slots,boolean attributes,boolean skills,boolean bonds,Set<String> families){}
    public List<Map<String,Object>> held(long game,long player){return store.rows("SELECT * FROM player_partner WHERE game_id=? AND player_id=? AND status IN('ACTIVE','PENDING_ACTIVE') ORDER BY id",game,player);}
    private Map<String,Object> rules(long game,Map<String,Object> owned){
        return checkedRules(store.admitted(game,ResourceKind.PARTNER,n(owned,"partner_id")));
    }
    private Map<String,Object> checkedRules(Map<String,Object> config){
        var definition=PartnerAdmissionRules.DEFINITIONS.get(s(config,"partner_code"));if(definition==null)throw new IllegalArgumentException("伙伴结构身份未登记");
        var rules=config.get("runtimeIdentity")==null?definition.identity():object(config.get("runtimeIdentity"));
        if(!rules.equals(definition.identity()) && extensions.stream().noneMatch(e->e.identityCodes().contains(s(config,"partner_code"))))throw new IllegalArgumentException("伙伴身份配置未登记准入");
        if(!Set.of("countsAsPartner","slots","attributes","skills","bonds","families","capacityBonus","overrides").containsAll(rules.keySet()))throw new IllegalArgumentException("伙伴身份配置含未知字段");return rules;
    }
    public Identity identity(long game,Map<String,Object> owned,List<Map<String,Object>> roster){
        return identity(game,owned,roster,Set.of());
    }
    public Identity identity(long game,Map<String,Object> owned,List<Map<String,Object>> roster,Set<Long> excludedSources){
        return identity(owned,roster,excludedSources,rulesForRoster(game,roster));
    }
    public boolean instanceDisabled(long game,long player,long instance){return bosses.partnerInstanceDisabled(game,player,instance);}
    public boolean disabled(long game,long player){return bosses.partnerDisabled(game,player);}
    public static boolean borrowableRule(Map<String,Object> rule){return TeamBorrowing.allowed(rule,true);}
    // 仅供技能分发使用，不并入 held、属性、装备、遣散、羁绊或实卡操作。
    public List<Map<String,Object>> borrowed(long game,long player,Set<Long> excluded){
        var ids=new LinkedHashSet<>(bosses.borrowedPartnerIds(game,player));
        if(ids.isEmpty())return List.of();
        var state=store.state(game);
        if(n(state,"current_player_id")!=player || !"MIDDLE".equals(s(state,"phase")))return List.of();
        var result=new ArrayList<Map<String,Object>>();
        for(long id:ids){
            if(excluded.contains(id))continue;
            var row=store.optional("SELECT p.* FROM player_partner p JOIN game_partner_card c ON c.game_id=p.game_id "
                    +"AND c.player_partner_id=p.id AND c.owner_player_id=p.player_id AND c.partner_id=p.partner_id "
                    +"AND c.id=p.partner_card_id AND c.card_status='PLAYER' WHERE p.game_id=? AND p.id=? AND p.status='ACTIVE'",game,id);
            if(row==null || n(row,"player_id")==player || !bosses.partnerInstanceDisabled(game,n(row,"player_id"),n(row,"id")))continue;
            var definition=store.admitted(game,ResourceKind.PARTNER,n(row,"partner_id"));
            if(!"NORMAL".equals(s(definition,"partner_type")) || Boolean.FALSE.equals(checkedRules(definition).get("skills")))continue;
            row.put("_borrowedFor",player);
            result.add(row);
        }
        return List.copyOf(result);
    }
    public Map<Long,Map<String,Object>> rulesForRoster(long game,List<Map<String,Object>> roster){
        var rules=rulesForRoster(roster,store.configs(game,ResourceKind.PARTNER,true));
        if(!roster.isEmpty() && n(roster.get(0),"player_id")>0 && disabled(game,n(roster.get(0),"player_id"))){
            for(var entry:rules.entrySet()){if(roster.stream().filter(p->n(p,"partner_id")==entry.getKey()).noneMatch(p->bosses.partnerInstanceDisabled(game,n(p,"player_id"),n(p,"id"))))continue;var rule=entry.getValue();
                rule.put("attributes",false);rule.put("skills",false);rule.put("bonds",false);
                rule.remove("overrides");
            }
        }
        return rules;
    }
    public Map<Long,Map<String,Object>> rulesForRoster(List<Map<String,Object>> roster,List<Map<String,Object>> definitions){
        var result=new HashMap<Long,Map<String,Object>>();
        for(var config:definitions)if(roster.stream().anyMatch(p->n(p,"partner_id")==n(config,"id"))){
            var rule=new LinkedHashMap<>(checkedRules(config));
            rule.put("_code",s(config,"partner_code"));
            rule.put("_villain","VILLAIN".equals(s(config,"partner_type")));
            result.put(n(config,"id"),rule);
        }
        return result;
    }
    private boolean activeSource(Map<String,Object> source,Set<Long> excluded,Map<Long,Map<String,Object>> rules,String code){
        var rule=rules.get(n(source,"partner_id"));
        return "ACTIVE".equals(s(source,"status")) && !excluded.contains(n(source,"id"))
                && code.equals(s(rule,"_code")) && !Boolean.FALSE.equals(rule.get("skills"));
    }
    public Identity identity(Map<String,Object> owned,List<Map<String,Object>> roster,Set<Long> excludedSources,Map<Long,Map<String,Object>> rules){
        var r=new LinkedHashMap<>(Objects.requireNonNull(rules.get(n(owned,"partner_id")),"伙伴身份副本缺失"));
        var overlay=new LinkedHashMap<String,Object>();
        for(var source:roster)if("ACTIVE".equals(s(source,"status")) && !excludedSources.contains(n(source,"id")))for(var raw:list(rules.get(n(source,"partner_id")).get("overrides"))){
            var override=object(raw);if(!(override.get("partnerId") instanceof Number target) || target.longValue()<1 || !(override.get("identity") instanceof Map<?,?>))throw new IllegalArgumentException("身份覆盖缺少结构化目标");
            if(target.longValue()!=n(owned,"partner_id"))continue;
            var values=object(override.get("identity"));if(!Set.of("countsAsPartner","slots","attributes","skills","bonds","families").containsAll(values.keySet()))throw new IllegalArgumentException("伙伴身份覆盖规则损坏");
            for(var entry:values.entrySet()){if(overlay.containsKey(entry.getKey()) && !Objects.equals(overlay.get(entry.getKey()),entry.getValue()))throw new IllegalArgumentException("多个生效来源的身份覆盖冲突，不能按持有顺序决定");overlay.put(entry.getKey(),entry.getValue());}
        }
        r.putAll(overlay);
        for(String flag:List.of("countsAsPartner","attributes","skills","bonds"))if(r.containsKey(flag) && !(r.get(flag) instanceof Boolean))throw new IllegalArgumentException("伙伴身份布尔字段损坏");
        int slots=r.get("slots")==null?1:Math.toIntExact(n(r,"slots"));if(slots<0)throw new IllegalArgumentException("伙伴占栏不可为负");
        Set<String> families=new TreeSet<>();for(var value:list(r.get("families"))){if(!(value instanceof String))throw new IllegalArgumentException("家族标识必须为字符串");families.add(value.toString());}
        // 光环不移走实卡，不抹去技能、属性、组合，也不把家族成员伪造成婆婆本人。
        boolean partner=!Boolean.FALSE.equals(r.get("countsAsPartner"));
        if(!Boolean.TRUE.equals(r.get("_villain"))){
            if(roster.stream().anyMatch(p->activeSource(p,excludedSources,rules,"FLUTTERSHY")))partner=false;
            if(roster.stream().anyMatch(p->activeSource(p,excludedSources,rules,"GRANNY_SMITH")))families.add("APPLE_FAMILY");
            if("STARSWIRL".equals(s(r,"_code")) && roster.stream().anyMatch(p->activeSource(p,excludedSources,rules,"ROCKHOOF")))partner=false;
        }
        return new Identity(partner,slots,!Boolean.FALSE.equals(r.get("attributes")),!Boolean.FALSE.equals(r.get("skills")),!Boolean.FALSE.equals(r.get("bonds")),Set.copyOf(families));
    }
    public Identity identity(long game,Map<String,Object> owned){
        if(owned.containsKey("_borrowedFor")){
            boolean allowed=borrowed(game,n(owned,"_borrowedFor"),Set.of()).stream().anyMatch(row->n(row,"id")==n(owned,"id"));
            return new Identity(false,0,false,allowed,false,Set.of());
        }
        return identity(game,owned,held(game,n(owned,"player_id")));
    }
    public int partnerCount(long game,long player){return partnerCount(game,player,Set.of());}
    public int partnerCount(long game,long player,Set<Long> excludedSources){return solo(game,player,excludedSources).partners();}
    public record Solo(int partners,List<Long> doctors){}
    public Solo solo(long game,long player,Set<Long> excludedSources){
        var roster=held(game,player);
        if(roster.isEmpty())return new Solo(0,List.of());
        var rules=rulesForRoster(game,roster);
        int count=0;
        var doctors=new ArrayList<Long>();
        for(var p:roster){
            var identity=identity(p,roster,excludedSources,rules);
            if(identity.partner())count++;
            if(identity.skills() && activeSource(p,excludedSources,rules,"DOCTOR_HOOVES"))doctors.add(n(p,"id"));
        }
        return new Solo(count,List.copyOf(doctors));
    }
    public int capacity(long game,List<Map<String,Object>> roster){
        int total=3;
        if(roster.stream().noneMatch(p->"ACTIVE".equals(s(p,"status"))))return total;
        if(disabled(game,n(roster.get(0),"player_id")))return total;
        for(var p:roster)if("ACTIVE".equals(s(p,"status"))){
            int bonus=Math.toIntExact(n(rules(game,p),"capacityBonus"));
            if(bonus<0)throw new IllegalArgumentException("扩栏值不可为负");
            total=Math.addExact(total,bonus);
        }
        return total;
    }
    public Map<String,Object> incoming(long partner){return Map.of("partner_id",partner,"status","PENDING_ACTIVE","id",0L);}
    private List<?> list(Object value){if(value==null)return List.of();if(value instanceof List<?> rows)return rows;throw new IllegalArgumentException("伙伴身份列表损坏");}
}
