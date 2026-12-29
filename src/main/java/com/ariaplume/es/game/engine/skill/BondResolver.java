package com.ariaplume.es.game.engine.skill;
import java.util.*;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.partner.PartnerSnapshot;
import org.springframework.stereotype.Service;
import static com.ariaplume.es.game.engine.EngineStore.*;
// 准入仍来自正式副本；组合和已使用状态按本次有效来源重新计算。
@Service
public class BondResolver {
    private final EngineStore store;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.partner.PartnerIdentity identities;
    public BondResolver(EngineStore store){this.store=store;}
    public boolean hasBond(long game,long player,String sourceCode,String targetCode,Set<Long> excluded){
        return PartnerSnapshot.load(store,identities,game,player,excluded).paired(sourceCode,targetCode);
    }
    public boolean hasBond(long game,long player,String sourceCode,String targetCode){
        return hasBond(game,player,sourceCode,targetCode,Set.of());
    }
    public boolean matches(SkillContext c,Map<String,Object> condition){
        return matches(c,condition,Map.of());
    }
    private boolean matches(SkillContext c,Map<String,Object> condition,Map<String,Object> skill){
        if(!Set.of("allOf","anyOf","minCount","mode","onceKey","scope").containsAll(condition.keySet()))throw new IllegalArgumentException("羁绊条件含未支持字段");
        var all=codes(condition.get("allOf"));var any=codes(condition.get("anyOf"));
        if(all.isEmpty() && any.isEmpty())throw new IllegalArgumentException("羁绊缺少明确组合");
        if(condition.containsKey("minCount") && (!(condition.get("minCount") instanceof Number) || n(condition,"minCount")<1))throw new IllegalArgumentException("羁绊组合数量损坏");
        if(condition.containsKey("scope") && !Set.of("TEAM","INSTANCE").contains(s(condition,"scope")))throw new IllegalArgumentException("羁绊去重范围不支持");
        var required=new HashSet<>(all);required.addAll(any);
        var tokens=memberTokens(c,skill,required);
        if(n(condition,"minCount")>tokens.size())return false;
        var requirements=new ArrayList<Set<String>>();for(String code:all)requirements.add(Set.of(code));for(int i=0;i<(any.isEmpty()?0:Math.max(1,n(condition,"minCount")));i++)requirements.add(any);
        return distinctMatch(tokens,requirements,0,new HashSet<>());
    }
    // 同一实卡的原名、家族和替身身份只形成一行，组合仍须匹配不同实例。
    private List<Set<String>> memberTokens(SkillContext c,Map<String,Object> skill,Set<String> required){
        var snapshot=c.data().get("_partnerSnapshot") instanceof PartnerSnapshot p?p:PartnerSnapshot.load(store,identities,c.game(),c.player(),c.excludedPartners());
        var tokens=new ArrayList<Set<String>>();
        var effect=s(skill,"effect_id");
        var source=snapshot.members().stream().filter(m->n(m.owned(),"partner_id")==n(skill,"partner_id")).map(PartnerSnapshot.Member::code).findFirst().orElse(null);
        for(var member:snapshot.members())if(member.identity().bonds()){
            var names=new HashSet<>(member.identity().families());
            names.add(member.code());
            if("APPLE_FAMILY_SWEET_APPLE_WORK_COINS_PLUS_1".equals(effect) && names.contains("APPLE_FAMILY"))names.addAll(required);
            for(var code:required)if(snapshot.substitutes(member,source,effect,code))names.add(code);
            tokens.add(names);
        }
        return tokens;
    }
    public int matchingMembers(SkillContext c,Map<String,Object> skill){
        var required=targets(skill);
        if(required.isEmpty())throw new IllegalArgumentException("羁绊计数缺少冻结组合");
        return (int)memberTokens(c,skill,required).stream().filter(names->names.stream().anyMatch(required::contains)).count();
    }
    public Set<String> targets(Map<String,Object> skill){
        var condition=rules(skill);
        var required=new TreeSet<>(codes(condition.get("anyOf")));
        required.addAll(codes(condition.get("allOf")));
        return required;
    }
    public static boolean distinctMatch(List<Set<String>> members,List<Set<String>> requirements,int index,Set<Integer> used){if(index==requirements.size())return true;for(int i=0;i<members.size();i++)if(!used.contains(i) && members.get(i).stream().anyMatch(requirements.get(index)::contains)){used.add(i);if(distinctMatch(members,requirements,index+1,used))return true;used.remove(i);}return false;}
    private Set<String> codes(Object value){if(value==null)return Set.of();if(!(value instanceof Collection<?> list) || list.stream().anyMatch(v->!(v instanceof String)))throw new IllegalArgumentException("羁绊组合配置损坏");return new TreeSet<>(list.stream().map(Object::toString).toList());}
    private static Map<String,Object> rules(Map<String,Object> skill){var parent=object(skill.get("rules"));var bond=parent==null?null:object(parent.get("bond"));return bond==null?Map.of():bond;}
    public boolean eligible(SkillContext c,Map<String,Object> skill){
        if(Boolean.FALSE.equals(skill.get("runtime_enabled")) || Boolean.FALSE.equals(skill.get("admitted")))return false;
        if(!"BOND".equals(s(skill,"skill_type")))return true;
        var condition=rules(skill);
        if(condition.isEmpty())throw new IllegalArgumentException("已准入羁绊缺少组合规则");String key=usageKey(skill);
        if(key!=null && c.timing()!=SkillContext.Timing.BOND_START)return false;
        return matches(c,condition,skill) && (key==null || !SkillUsageService.triggered(store,c.game(),c.player(),key));
    }
    public static String usageKey(Map<String,Object> skill){var bond=rules(skill);String mode=s(bond,"mode");if(mode==null || "CONTINUOUS".equals(mode))return null;if(!"ONCE".equals(mode))throw new IllegalArgumentException("羁绊生命周期模式不支持");String group=s(bond,"onceKey");if(group!=null && group.isBlank())throw new IllegalArgumentException("羁绊效果组为空");return "BOND:"+(group==null?s(skill,"effect_id"):group);}
    public String effectKey(Map<String,Object> skill,long instance){String once=usageKey(skill);return once==null?s(skill,"effect_id"):once;}
}
