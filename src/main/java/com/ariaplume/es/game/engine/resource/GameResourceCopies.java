package com.ariaplume.es.game.engine.resource;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.EngineAdmission;
import com.ariaplume.es.game.engine.EngineStore;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class GameResourceCopies {
    private final EngineStore store;
    private final EngineAdmission admission;
    private final com.ariaplume.es.map.service.MapService maps;

    public GameResourceCopies(EngineStore store, EngineAdmission admission, com.ariaplume.es.map.service.MapService maps) {
        this.store = store; this.admission = admission; this.maps = maps;
    }

    public void requireObjectiveSchema() {
        store.jdbc().execute((org.springframework.jdbc.core.ConnectionCallback<Void>) connection->{
            var metadata=connection.getMetaData();boolean nullable=false;
            try(var columns=metadata.getColumns(connection.getCatalog(),null,"game_copy_quest_objective","source_id")){while(columns.next())nullable=columns.getInt("NULLABLE")==java.sql.DatabaseMetaData.columnNullable;}
            var indexes=new HashMap<String,TreeMap<Short,String>>();
            try(var rows=metadata.getIndexInfo(connection.getCatalog(),null,"game_copy_quest_objective",true,false)){while(rows.next()){String column=rows.getString("COLUMN_NAME");if(column!=null)indexes.computeIfAbsent(rows.getString("INDEX_NAME"),ignored->new TreeMap<>()).put(rows.getShort("ORDINAL_POSITION"),column.toLowerCase(Locale.ROOT));}}
            if(!nullable || indexes.values().stream().noneMatch(i->new ArrayList<>(i.values()).equals(List.of("game_id","logical_code"))))throw new BusinessException(ErrorCode.GAME_ENGINE_SCHEMA_REQUIRED,"多目标结构未就绪：source_id须可空且逻辑键须按局唯一");
            return null;
        });
    }

    // 只在开局事务的一致读快照中访问模板；运行查询永不调用本方法。
    public String copy(long gameId, long mapId) {
        return copy(gameId,mapId,EngineAdmission.BATCH);
    }
    public String copy(long gameId,long mapId,String batch) {
        EngineAdmission.manifest(batch);
        var rowsByKind = new EnumMap<ResourceKind,List<Map<String,Object>>>(ResourceKind.class);
        for (var kind : ResourceKind.values()) {
            String order = kind == ResourceKind.PARTNER_ATTRIBUTE ? "partner_id" : "id";
            var rows = store.rows("SELECT * FROM " + kind.template + ((kind == ResourceKind.CELL || kind == ResourceKind.EDGE)
                    ? " WHERE map_id=" + mapId : "") + " ORDER BY " + order);
            rowsByKind.put(kind, rows);
        }
        maps.buildMapResponse(mapId);
        validate(rowsByKind,batch);
        var parentCopies = new EnumMap<ResourceKind,Map<Long,Long>>(ResourceKind.class);
        var parentAdmitted = new EnumMap<ResourceKind,Map<Long,Boolean>>(ResourceKind.class);
        var digestInput = new ArrayList<Object>();
        digestInput.add(EngineAdmission.manifest(batch));
        digestInput.add(Map.of("mapId",mapId));
        for (var kind : ResourceKind.values()) {
            // 地图始终读取公共表；其余资源仍冻结为本局副本。
            if(kind==ResourceKind.CELL || kind==ResourceKind.EDGE)continue;
            var ids = new HashMap<Long,Long>(); var allowedIds = new HashMap<Long,Boolean>();
            for (var raw : rowsByKind.get(kind)) {
                var row = new LinkedHashMap<String,Object>();
                for(var entry:raw.entrySet()) {
                    var value=entry.getValue();row.put(entry.getKey(),value instanceof java.sql.Timestamp t?t.toLocalDateTime().toString():value);
                }
                if(kind==ResourceKind.ITEM && n(row,"id")==1017)row=new LinkedHashMap<>(EngineItemRules.freezePotion(row));
                if(kind==ResourceKind.PARTNER_SKILL && rowsByKind.get(ResourceKind.PARTNER).stream().anyMatch(p->n(p,"id")==n(raw,"partner_id") && "SWEETIE_BELLE".equals(s(p,"partner_code"))))row=new LinkedHashMap<>(EngineSweetieRules.freezeSkill(row));
                long logicalId = n(row, kind == ResourceKind.PARTNER_ATTRIBUTE ? "partner_id" : "id");
                Long parent = kind.parent == null ? null : parentCopies.get(kind.parent).get(n(row,kind.parentKey));
                if (kind.parent != null && parent == null) fail("子配置找不到本局父配置：" + kind + ":" + logicalId);
                boolean allowed = kind.parent == null ? admission.admitted(kind, row,batch)
                        : parentAdmitted.get(kind.parent).getOrDefault(n(row,kind.parentKey), false) && (row.get("enabled")==null || n(row,"enabled")==1);
                if(Boolean.FALSE.equals(row.get("runtime_enabled")))allowed=false;
                if(kind==ResourceKind.PARTNER_SKILL && "BOND".equals(s(row,"skill_type")) && rowsByKind.get(ResourceKind.PARTNER).stream()
                        .anyMatch(p->n(p,"id")==n(raw,"partner_id") && EnginePartnerPassives.EFFECTS.containsKey(s(p,"partner_code")))) {
                    row.put("runtime_enabled",false);allowed=false;
                }
                if(kind==ResourceKind.PARTNER_RECRUIT && "ITEM_SPEND".equals(s(row,"condition_type")) && n(row,"required_item_id")==1028) {
                    row.put("runtime_enabled",false);row.put("unavailable_reason","DEPENDENCY_NOT_ADMITTED");
                }
                if(allowed && kind==ResourceKind.PARTNER_RECRUIT && row.get("required_item_id")!=null && Set.of(1010L,1014L).contains(n(row,"required_item_id"))) {
                    row.put("runtime_enabled",false);row.put("unavailable_reason","DEPENDENCY_NOT_ADMITTED");
                }
                String code = code(kind,row);
                long copyId = store.insert("INSERT INTO " + kind.table
                                + "(game_id,source_id,logical_code,admitted,parent_copy_id,config_json) VALUES(?,?,?,?,?,?)",
                        gameId, logicalId, code, allowed ? 1 : 0, parent, json(row));
                ids.put(logicalId,copyId); allowedIds.put(logicalId,allowed);
                digestInput.add(List.of(kind.name(),logicalId,allowed,json(row)));
            }
            parentCopies.put(kind,ids); parentAdmitted.put(kind,allowedIds);
        }
        // 由核定结构化规则生成本版目标，不解析牌面文字；旧目标副本保留但不并行消费。
        for(var quest:rowsByKind.get(ResourceKind.QUEST)) if(admission.admitted(ResourceKind.QUEST,quest)) {
            long questId=n(quest,"id");
            if(EngineAttributeQuestRules.supports(quest)) {
                for(var objective:EngineAttributeQuestRules.definitions(quest)) {
                    store.insert("INSERT INTO game_copy_quest_objective(game_id,source_id,logical_code,admitted,parent_copy_id,config_json) VALUES(?,NULL,?,1,?,?)",gameId,s(objective,"objective_key"),parentCopies.get(ResourceKind.QUEST).get(questId),json(objective));
                    digestInput.add(objective);
                }
                continue;
            }
            var goal=new LinkedHashMap<String,Object>();
            goal.put("source","ENGINE_RULE");goal.put("objective_no",1);goal.put("quest_id",questId);
            goal.put("event_type",eventType(s(quest,"trigger_type")));goal.put("target_count",n(quest,"target_count"));
            goal.put("required_cell_tag",s(quest,"required_cell_tag"));goal.put("progress_mode",s(quest,"progress_mode"));
            goal.put("text",s(quest,"description"));goal.put("objective_key",s(quest,"quest_code")+":MAIN");
            goal.put("settlement_phase","IMMEDIATE");
            if("SHOP_SPEND_COINS".equals(s(quest,"trigger_type"))) {
                goal.put("object_type","RESOURCE");goal.put("resource","COINS");goal.put("source","SHOP_BUY");
                goal.put("required_result_type","SUCCESS");
                goal.put("action_type","SHOP_BUY_ITEM");goal.put("amount_sign","NEGATIVE");goal.put("unit","金币");
                goal.put("required_cell_tags",List.of("SHOP","CRYSTAL_MARKET"));
                goal.put("required_identity_fields",List.of("shelfSlotId","itemId","gameItemCardId"));
                goal.put("text","在水晶集市购买道具累计消费5金币");
            }
            if(EngineOrdinaryQuestRules.supports(quest))goal=new LinkedHashMap<>(EngineOrdinaryQuestRules.goal(quest));
            if(EngineStayQuestRules.supports(quest))goal=new LinkedHashMap<>(EngineStayQuestRules.goal(quest,EngineStayQuestRules.target(rowsByKind.get(ResourceKind.CELL))));
            store.insert("INSERT INTO game_copy_quest_objective(game_id,source_id,logical_code,admitted,parent_copy_id,config_json) VALUES(?,?,?,1,?,?)",
                    gameId,-questId,s(quest,"quest_code")+":MAIN",parentCopies.get(ResourceKind.QUEST).get(questId),json(goal));
            digestInput.add(goal);
        }
        for(String effect:new TreeSet<>(EngineAdmission.EFFECTS)) {
            String phase=effect.contains("START_DRAW")?"START":effect.contains("QUEST_COMPLETE")?"EVENT":effect.contains("BOND_")?"START":"MIDDLE";
            int priority=effect.contains("START_DRAW")?1000000:effect.contains("BOND_")?20:10;
            store.insert("INSERT INTO game_effect_definition(game_id,effect_code,phase,priority,trigger_json) VALUES(?,?,?,?,?)",
                    gameId,effect,phase,priority,json(Map.of("source",batch,"enabled",true)));
        }
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json(digestInput).getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }

    private void validateNewPartner(Map<ResourceKind,List<Map<String,Object>>> all,String code,long id) {
        var normal=all.get(ResourceKind.PARTNER_SKILL).stream().filter(r->n(r,"partner_id")==id && n(r,"enabled")==1 && !"BOND".equals(s(r,"skill_type"))).toList();
        if(normal.size()!=1 || !"NORMAL".equals(s(normal.get(0),"skill_type")) || !EnginePartnerPassives.EFFECTS.get(code).equals(s(normal.get(0),"effect_id"))
                || normal.get(0).get("effect_config")!=null)fail("伙伴被动配置不符合核定规则："+code);
        var rules=all.get(ResourceKind.PARTNER_RECRUIT).stream().filter(r->n(r,"partner_id")==id && n(r,"enabled")==1)
                .sorted(Comparator.comparingLong(r->n(r,"sort_order"))).toList();
        if(rules.size()!=2)fail("伙伴招募方式数量不符："+code);
        var prestige=rules.get(0);var alt=rules.get(1);
        int base=switch(code){case "LYRA"->2;case "CHEESE_SANDWICH"->3;default->4;};
        if(!"DEFAULT_PRESTIGE".equals(s(prestige,"condition_type")) || n(prestige,"cost_prestige")!=base
                || n(alt,"cost_prestige")!=0 || n(alt,"required_item_quantity")!=1
                || !switch(code){
                    case "LYRA"->"ITEM_OWNED".equals(s(alt,"condition_type")) && n(alt,"required_item_id")==1010 && n(alt,"consume_item")==0;
                    case "CHEESE_SANDWICH"->"ITEM_CATEGORY_SPEND".equals(s(alt,"condition_type")) && "杂物".equals(s(alt,"required_item_category")) && n(alt,"consume_item")==1;
                    default->"ITEM_SPEND".equals(s(alt,"condition_type")) && n(alt,"required_item_id")==1014 && n(alt,"consume_item")==1;
                })fail("伙伴招募方式不符合核定规则："+code);
        if(rules.stream().anyMatch(r->n(r,"cost_social")!=0 || n(r,"cost_coins")!=0 || r.get("attribute_type")!=null || r.get("history_event_type")!=null))
            fail("伙伴招募含未核定附加条件："+code);
    }
    private void validate(Map<ResourceKind,List<Map<String,Object>>> all,String batch) {
        for(String code:EngineAdmission.CHARACTERS)if(all.get(ResourceKind.CHARACTER).stream().noneMatch(r->code.equals(s(r,"code")) && admission.admitted(ResourceKind.CHARACTER,r)))fail("准入角色配置缺失或停用："+code);
        for(String code:EngineAdmission.partnersForBatch(batch))if(all.get(ResourceKind.PARTNER).stream().noneMatch(r->code.equals(s(r,"partner_code")) && admission.admitted(ResourceKind.PARTNER,r,batch)))fail("准入伙伴配置缺失或停用："+code);
        for(String code:EngineAdmission.QUESTS)if(all.get(ResourceKind.QUEST).stream().noneMatch(r->code.equals(s(r,"quest_code")) && admission.admitted(ResourceKind.QUEST,r)))fail("准入任务配置缺失或停用："+code);
        for(long id:EngineAdmission.ITEMS)if(all.get(ResourceKind.ITEM).stream().noneMatch(r->n(r,"id")==id && admission.admitted(ResourceKind.ITEM,r)))fail("准入道具配置缺失或停用："+id);
        var characters = all.get(ResourceKind.CHARACTER).stream().filter(row->admission.admitted(ResourceKind.CHARACTER,row)).toList();
        if (characters.size()<2) fail("至少需要两名核定初始角色");
        var cells = all.get(ResourceKind.CELL);
        if(cells.isEmpty() || cells.stream().noneMatch(c->tag(c,"START"))) fail("地图缺少START出生点");
        Set<Long> cellIds=new HashSet<>();cells.forEach(c->cellIds.add(n(c,"id")));
        for(var edge:all.get(ResourceKind.EDGE))
            if(!cellIds.contains(n(edge,"from_cell_id")) || !cellIds.contains(n(edge,"to_cell_id"))) fail("地图边跨图或端点缺失");
        for(var character:characters) admission.effect(s(character,"skill_effect_id"));
        for(var item:all.get(ResourceKind.ITEM)) if(admission.admitted(ResourceKind.ITEM,item)) {
            if(s(item,"special_effect_id")!=null && !s(item,"special_effect_id").isBlank()) admission.effect(s(item,"special_effect_id"));
            if(!Set.of("EQUIPMENT","CONSUMABLE").contains(s(item,"item_type"))) fail("未支持道具类型");
            if(n(item,"deck_copy_count")<1)fail("准入道具缺少实卡数量");
            if(n(item,"id")==1017)EngineItemRules.freezePotion(item);
            else if("CONSUMABLE".equals(s(item,"item_type")) && (!"TURN".equals(s(item,"attribute_duration_type")) || n(item,"attribute_duration_value")!=1))fail("首批消耗品持续语义未覆盖");
        }
        for(var partner:all.get(ResourceKind.PARTNER)) if(admission.admitted(ResourceKind.PARTNER,partner,batch)) {
            long id=n(partner,"id");
            if(all.get(ResourceKind.PARTNER_ATTRIBUTE).stream().noneMatch(a->n(a,"partner_id")==id)) fail("伙伴缺少完整六维："+id);
            String partnerCode=s(partner,"partner_code");
            if(EnginePartnerPassives.EFFECTS.containsKey(partnerCode)) {
                validateNewPartner(all,partnerCode,id);
                continue;
            }
            boolean sweetie="SWEETIE_BELLE".equals(s(partner,"partner_code"));
            for(var skill:all.get(ResourceKind.PARTNER_SKILL)) if(n(skill,"partner_id")==id && n(skill,"enabled")==1 && !(sweetie && Set.of(EngineSweetieRules.LEGACY,EngineSweetieRules.BOND).contains(s(skill,"effect_id")))) admission.effect(s(skill,"effect_id"));
            for(var skill:all.get(ResourceKind.PARTNER_SKILL))if(n(skill,"partner_id")==id && n(skill,"enabled")==1 && s(skill,"effect_config")!=null && !s(skill,"effect_config").isBlank())fail("准入伙伴存在未核定的技能参数，禁止忽略："+id);
            var actualSkills=all.get(ResourceKind.PARTNER_SKILL).stream().filter(r->n(r,"partner_id")==id && n(r,"enabled")==1).map(r->s(r,"effect_id")).collect(java.util.stream.Collectors.toSet());
            var expectedSkills=sweetie?Set.of(EngineSweetieRules.LEGACY,EngineSweetieRules.BOND):"BIG_MAC".equals(s(partner,"partner_code"))?Set.of("BIG_MAC_QUEST_COMPLETE_COINS_PLUS_2","APPLE_FAMILY_SWEET_APPLE_WORK_COINS_PLUS_1"):Set.of("PARTNER_NO_EFFECT","BOND_LUNA_CELESTIA_MATCH_HIGHEST_PRESTIGE");
            if(!actualSkills.equals(expectedSkills))fail("准入伙伴技能或羁绊不完整："+s(partner,"partner_code"));
            if(all.get(ResourceKind.PARTNER_RECRUIT).stream().noneMatch(a->n(a,"partner_id")==id && n(a,"enabled")==1)) fail("伙伴缺少招募条件："+id);
            for(var rule:all.get(ResourceKind.PARTNER_RECRUIT))if(n(rule,"partner_id")==id && n(rule,"enabled")==1) {
                if(sweetie && "ITEM_SPEND".equals(s(rule,"condition_type"))) {
                    if(n(rule,"required_item_id")!=1028 || n(rule,"required_item_quantity")!=1 || n(rule,"consume_item")!=1 || n(rule,"cost_social")!=0 || n(rule,"cost_coins")!=0 || n(rule,"cost_prestige")!=0)fail("甜贝儿蝴蝶结替代条件不符合核定配置");
                    if(all.get(ResourceKind.ITEM).stream().noneMatch(i->n(i,"id")==1028))fail("甜贝儿缺少关闭的蝴蝶结配置依赖");
                    continue;
                }
                if(!Set.of("DEFAULT_PRESTIGE","COINS_SPEND","LOWEST_EQUIV_PRESTIGE").contains(s(rule,"condition_type")))fail("招募条件未接入："+s(rule,"condition_type"));
                if(n(rule,"cost_social")!=0 || rule.get("required_item_id")!=null || rule.get("attribute_type")!=null || rule.get("history_event_type")!=null)fail("招募条件存在未迁移的关联依赖");
            }
            if(sweetie) {
                if(s(partner,"skill_one")==null || s(partner,"skill_one").isBlank() || s(partner,"bond_skill")==null || s(partner,"bond_skill").isBlank())fail("甜贝儿牌面技能或羁绊描述缺失");
                for(var skill:all.get(ResourceKind.PARTNER_SKILL))if(n(skill,"partner_id")==id && n(skill,"enabled")==1) {
                    String expected=EngineSweetieRules.LEGACY.equals(s(skill,"effect_id"))?"CHECK_REROLL_ON_FAIL":"BOND_ON_ACTIVE";
                    if(!expected.equals(s(skill,"trigger_timing")) || s(skill,"skill_text")==null || s(skill,"skill_text").isBlank())fail("甜贝儿来源技能文本或时机不完整");
                }
                var conditions=all.get(ResourceKind.PARTNER_RECRUIT).stream().filter(r->n(r,"partner_id")==id && n(r,"enabled")==1).toList();
                if(conditions.size()!=2 || conditions.stream().noneMatch(r->"DEFAULT_PRESTIGE".equals(s(r,"condition_type")) && n(r,"cost_prestige")==4 && n(r,"cost_coins")==0))fail("甜贝儿必须保留4声望及蝴蝶结两条招募条件");
                for(String dependency:List.of("APPLE_BLOOM","SCOOTALOO"))if(all.get(ResourceKind.PARTNER).stream().noneMatch(r->dependency.equals(s(r,"partner_code"))))fail("甜贝儿羁绊依赖缺失："+dependency);
                var a=all.get(ResourceKind.PARTNER_ATTRIBUTE).stream().filter(r->n(r,"partner_id")==id).findFirst().orElseThrow();
                if(!"3".equals(s(a,"attr_magic")) || !"5".equals(s(a,"attr_charm")) || !"4".equals(s(a,"attr_mind")) || !"-".equals(s(a,"attr_strength")) || !"-".equals(s(a,"attr_speed")) || !"-".equals(s(a,"attr_social")))fail("甜贝儿六维与核定牌面不一致");
            }
        }
        for(var quest:all.get(ResourceKind.QUEST)) if(admission.admitted(ResourceKind.QUEST,quest)) {
            if(EngineStayQuestRules.supports(quest)) {
                EngineStayQuestRules.verify(quest);EngineStayQuestRules.target(cells);
            }
            if(EngineAttributeQuestRules.supports(quest)) {
                EngineAttributeQuestRules.verify(quest);
                if(cells.stream().noneMatch(c->tag(c,"CANTERLOT_TRAIN_STATION")))fail("049缺少中心城火车站，泛STATION不满足条件");
            }
            if(EngineOrdinaryQuestRules.supports(quest)) {
                EngineOrdinaryQuestRules.verify(quest);
            }
            if(s(quest,"reward_special_effect_id")!=null || s(quest,"on_accept_special_effect_id")!=null) fail("首批任务含尚未迁移的附加效果："+s(quest,"quest_code"));
            if(!Set.of("WORK","SUBMIT_ITEM","RECRUIT_PARTNER","SOCIAL_CHECK","FULL_SOCIAL_CHECK","PAY_RESOURCE",
                    "ARRIVE_QUEST_POINT","ARRIVE_QUEST_POINT_WITH_PARTNER","SHOP_SPEND_COINS").contains(s(quest,"trigger_type")) && !(EngineStayQuestRules.supports(quest) && "STAY_END_TURN".equals(s(quest,"trigger_type")))) fail("任务触发类型未准入");
            if("OFFICIAL_QUEST_052".equals(s(quest,"quest_code"))) {
                if(!"SHOP_SPEND_COINS".equals(s(quest,"trigger_type")) || !"RESOURCE_AMOUNT_SUM".equals(s(quest,"progress_mode"))
                        || n(quest,"target_count")!=5 || !"CRYSTAL_MARKET".equals(s(quest,"required_cell_tag"))
                        || !"PUBLIC".equals(s(quest,"quest_pool_type")) || n(quest,"reward_prestige")!=3
                        || n(quest,"reward_coins")!=0 || n(quest,"reward_item_count")!=1)
                    fail("052核定规则不完整：须水晶集市购买累计5金币，奖励3声望及1道具");
                validateCrystalMarket(all,batch);
            } else if("SHOP_SPEND_COINS".equals(s(quest,"trigger_type")) || "RESOURCE_AMOUNT_SUM".equals(s(quest,"progress_mode")))fail("该累计消费任务尚未准入");
            String tag=s(quest,"required_cell_tag");
            if(tag!=null && cells.stream().noneMatch(c->tag(c,tag))) fail("任务地点标签在本局地图中不存在："+tag);
            if(n(quest,"required_cell_id")!=0) fail("首批任务不可绑死格子主键");
            if(n(quest,"required_max_turns_after_accept")>0) fail("首批正式任务不能隐含尚未核定的失败倒计时");
            for(String field:List.of("required_history_cell_tag","required_success_attributes","required_check_final_value","required_player_relation","target_count_discount_attribute_type"))if(quest.get(field)!=null && !(EngineAttributeQuestRules.supports(quest) && "required_success_attributes".equals(field)))fail("首批任务含未核定规则字段："+s(quest,"quest_code")+":"+field);
            for(String field:List.of("reward_coin_per_successful_check","reward_prestige_per_successful_check","reward_failure_coins","reward_failure_prestige","reward_failure_item_count","failure_skip_turns"))if(n(quest,field)!=0)fail("首批任务含未迁移的附加结算："+s(quest,"quest_code")+":"+field);
            if((n(quest,"reward_coin_per_margin")!=0 || n(quest,"reward_prestige_per_margin")!=0) && !Set.of("SOCIAL_CHECK","FULL_SOCIAL_CHECK").contains(s(quest,"trigger_type")))fail("边际奖励没有已迁移的判定来源");
            if(quest.get("required_item_id")!=null && !EngineAdmission.ITEMS.contains(n(quest,"required_item_id")))fail("任务所需道具未准入");
            if(quest.get("required_item_category")!=null && all.get(ResourceKind.ITEM).stream().noneMatch(i->admission.admitted(ResourceKind.ITEM,i) && Objects.equals(i.get("item_category"),quest.get("required_item_category"))))fail("任务所需类别没有准入道具");
        }
        // 完整复制未开放的条件伙伴配置，但不会准入其招募；羁绊条件和效果均未删减。
        if(all.get(ResourceKind.PARTNER).stream().noneMatch(p->"PRINCESS_CELESTIA".equals(s(p,"partner_code"))))
            fail("露娜羁绊缺少大公主配置依赖，不能静默裁剪");
        for(String tag:List.of("SHOP","PARTNER_SUMMON","STATION","WEATHER_FACTORY"))
            if(cells.stream().noneMatch(c->tag(c,tag))) fail("首批地图缺少必要地点："+tag);
        if(cells.stream().filter(c->tag(c,"WEATHER_FACTORY")).noneMatch(c->all.get(ResourceKind.WORK).stream().anyMatch(w->n(w,"cell_id")==n(c,"id") || tag(c,s(w,"required_cell_tag")))))fail("天气工厂没有可执行的打工规则，050无法闭环");
    }

    private void validateCrystalMarket(Map<ResourceKind,List<Map<String,Object>>> all,String batch) {
        var cells=all.get(ResourceKind.CELL);
        if(cells.stream().noneMatch(c->tag(c,"SHOP") && tag(c,"CRYSTAL_MARKET")))
            fail("052缺少同格SHOP、CRYSTAL_MARKET的水晶集市");
        long copies=all.get(ResourceKind.ITEM).stream().filter(i->admission.admitted(ResourceKind.ITEM,i)).mapToLong(i->n(i,"deck_copy_count")).sum();
        // 公共货架只占用一套实卡；实际少抽由牌堆结算，不能因入口数量而扩卡或拒绝正常不足。
        if(copies<1)fail("052缺少准入道具实卡配置");
    }

    private String code(ResourceKind kind,Map<String,Object> row) {
        for(String key:List.of("code","partner_code","quest_code","cell_code","card_code","boss_code","point_code"))
            if(row.get(key)!=null) return row.get(key).toString();
        return kind+":"+n(row,kind==ResourceKind.PARTNER_ATTRIBUTE?"partner_id":"id");
    }
    public static String eventType(String trigger) {
        return switch(trigger) {
            case "WORK" -> "WORK_RESOLVED";
            case "SUBMIT_ITEM" -> "QUEST_ITEM_SUBMITTED";
            case "RECRUIT_PARTNER" -> "PARTNER_RECRUITED";
            case "SOCIAL_CHECK","FULL_SOCIAL_CHECK" -> "CHECK_RESOLVED";
            case "PAY_RESOURCE" -> "QUEST_RESOURCE_PAID";
            case "SHOP_SPEND_COINS" -> "COINS_SPENT";
            case "ARRIVE_QUEST_POINT","ARRIVE_QUEST_POINT_WITH_PARTNER" -> "ARRIVE_CELL";
            case "STAY_END_TURN" -> "TURN_ENDED";
            default -> throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,"任务类型未映射："+trigger);
        };
    }
    private void fail(String message){throw new BusinessException(ErrorCode.GAME_RULE_DEPENDENCY_MISSING,message);}
}
