package com.ariaplume.es.game.engine.review.performance;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.action.EngineItemActions;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.review.ReviewModule;
import com.ariaplume.es.game.engine.review.boss.BossReviewService;
import com.ariaplume.es.game.engine.skill.SkillContext;
import com.ariaplume.es.game.engine.skill.SkillEligibility;
import com.ariaplume.es.game.engine.theft.EngineTheftEquipment;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.*;

import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.pending.PendingParameters.positive;

// 未审核：只有时装出售是独立行动；技能发动、判定、续接全部由原伙伴入口处理。
@Service
public class PerformanceReviewService implements ReviewModule {
    static final String COCO="COCO_NEXT_CHECK_CHARM_OR_MIND";
    static final List<String> CHOICES=List.of("CHARM","MIND");
    private final EngineStore store;
    private final EngineItemActions items;
    private final EngineAttributes attributes;
    private final SkillEligibility eligibility;
    private final BossReviewService boss;

    public PerformanceReviewService(EngineStore store,@Lazy EngineItemActions items,@Lazy EngineAttributes attributes,
                                    @Lazy SkillEligibility eligibility,@Lazy BossReviewService boss){
        this.store=store;
        this.items=items;
        this.attributes=attributes;
        this.eligibility=eligibility;
        this.boss=boss;
    }

    @Override public String key(){return "performance";}
    @Override public Set<String> actions(){return Set.of("SELL_FASHION");}

    @Override public String reason(long game,long player,String action){
        if(!"SELL_FASHION".equals(action))return "UNKNOWN_ACTION";
        if(items.fashionIds(game,player).isEmpty())return "FASHION_REQUIRED";
        var owner=store.player(game,player);
        if(!tag(store.config(game,ResourceKind.CELL,n(owner,"current_cell_id")),"SHOP"))return "SHOP_REQUIRED";
        if(n(owner,"current_social_points")<1)return "SOCIAL_NOT_ENOUGH";
        return boss.actionBlock(game,player,"SHOP_SELL_ITEM");
    }

    @Override public Map<String,Object> view(long game,long player){
        var out=new LinkedHashMap<String,Object>();
        out.put("reviewStatus","UNREVIEWED_LOCAL");
        out.put("fashionIds",items.fashionIds(game,player));
        out.put("saleChoices",Map.of("COINS",4,"PRESTIGE",2));
        out.put("saleSocialCost",1);
        var next=next(game,player);
        if(next!=null)out.put("nextCheck",object(next.get("payload_json")));
        return out;
    }

    @Override public Map<String,Object> execute(long game,long player,String action,Map<String,Object> payload){
        if(!"SELL_FASHION".equals(action) || !payload.keySet().equals(Set.of("fashionId","reward"))
                || !(payload.get("reward") instanceof String reward))
            throw new BusinessException(ErrorCode.PARAM_INVALID,"请选择一件时装和一种售价");
        var sale=items.sellFashion(game,player,positive(payload,"fashionId"),reward);
        return Map.of("sale",sale,"message","售出时装，获得"+n(sale,"amount")+("COINS".equals(reward)?"金币":"声望"));
    }

    private Map<String,Object> reservation(long game,long player){
        return store.optional("SELECT id,payload_json FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code=? AND status='ACTIVE'",
                game,player,COCO);
    }

    private boolean held(long game,long player,Map<String,Object> row){
        long source=n(object(row.get("payload_json")),"playerPartnerId");
        return store.optional("SELECT id FROM player_partner WHERE game_id=? AND player_id=? AND id=? AND status='ACTIVE'",game,player,source)!=null;
    }

    private Map<String,Object> next(long game,long player){
        var row=reservation(game,player);
        return row!=null && held(game,player,row)?row:null;
    }

    boolean reserved(long game,long player){return next(game,player)!=null;}

    Map<String,Object> reserve(long game,long player,long instance,String attribute){
        if(attribute==null || !CHOICES.contains(attribute))throw new BusinessException(ErrorCode.PARAM_INVALID,"必须选择魅力或心灵");
        expireLostSource(game,player);
        var data=Map.<String,Object>of("playerPartnerId",instance,"attributeType",attribute);
        long id=store.insert("""
                INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status)
                VALUES(?,?,?,?,'STATE',0,?,?,'ACTIVE')
                """,game,player,COCO,"COCO:"+UUID.randomUUID(),json(data),n(store.clock(game,player),"personal_turn_no"));
        return Map.of("nextCheck",data,"effectInstanceId",id);
    }

    // 转移事实有时记在新主人名下，查询即时检查原实例，下一次本人开始时清理。
    @Override public void fact(long game,long player,String event,Map<String,Object> metadata){
        if("PARTNER_DISMISSED".equals(event))expireLostSource(game,player);
    }

    @Override public void start(long game,long player){expireLostSource(game,player);}

    private void expireLostSource(long game,long player){
        var row=reservation(game,player);
        if(row!=null && !held(game,player,row))
            store.changed("UPDATE game_runtime_effect SET status='EXPIRED' WHERE game_id=? AND id=? AND status='ACTIVE'",game,n(row,"id"));
    }

    private record OverrideValue(long id,long instance,String attribute,int value){}

    private OverrideValue override(long game,long player,Map<String,Object> details){
        var row=next(game,player);
        if(row==null)return null;
        var data=object(row.get("payload_json"));
        long source=n(data,"playerPartnerId");
        String attribute=s(data,"attributeType");
        if(attribute==null || !CHOICES.contains(attribute))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"下次判定快照损坏");
        var partners=EngineTheftEquipment.excluded(details,"PARTNER");
        var snapshot=eligibility.snapshot(new SkillContext(game,player,SkillContext.Timing.ATTRIBUTES,Map.of(),partners));
        if(snapshot.members().stream().noneMatch(m->m.instance()==source && m.identity().skills()))return null;
        var panel=attributes.calculate(game,player,EngineTheftEquipment.excluded(details,"ITEM"),partners);
        return new OverrideValue(n(row,"id"),source,attribute,panel.highest().get(attribute.toLowerCase(Locale.ROOT)));
    }

    public void previewNextCheck(long game,long player,Map<String,Object> out){
        if("FOREST_MOVE".equals(out.get("businessType")))return;
        var value=override(game,player,Map.of());
        if(value==null)return;
        out.put("effectiveAttributeType",value.attribute());
        out.put("effectiveAttributeValue",value.value());
        out.put("cocoPlayerPartnerId",value.instance());
        if(out.get("attributeType")!=null)out.put("attributeValue",value.value());
        if(out.get("attributeOptions") instanceof List<?> options)for(var raw:options){
            var option=object(raw);
            option.put("effectiveAttributeType",value.attribute());
            option.put("attributeValue",value.value());
        }
    }

    // 仅在原 prepare 事务内调用。任务目标、打工资格等仍锁定原始类型，计算值取实际属性。
    public void applyNextCheck(PendingGameCheck check,Map<String,Object> snapshot){
        if("DIRECTION".equals(check.getAttributeType()) || "FOREST_MOVE".equals(check.getBusinessType()))return;
        var value=override(check.getGameId(),check.getPlayerId(),snapshot);
        if(value==null)return;
        snapshot.put("originalAttributeType",check.getAttributeType());
        snapshot.put("originalAttributeValue",check.getAttributeValue());
        snapshot.put("effectiveAttributeType",value.attribute());
        snapshot.put("effectiveAttributeValue",value.value());
        snapshot.put("cocoPlayerPartnerId",value.instance());
        snapshot.put("cocoEffectId",value.id());
        check.setAttributeValue(value.value());
        store.changed("UPDATE game_runtime_effect SET status='CONSUMED' WHERE game_id=? AND player_id=? AND id=? AND source_code=? AND status='ACTIVE'",
                check.getGameId(),check.getPlayerId(),value.id(),COCO);
    }

    public static String effectiveAttribute(PendingGameCheck check){
        if(check.getPreparationJson()==null)return check.getAttributeType();
        return Objects.requireNonNullElse(s(object(check.getPreparationJson()),"effectiveAttributeType"),check.getAttributeType());
    }
}
