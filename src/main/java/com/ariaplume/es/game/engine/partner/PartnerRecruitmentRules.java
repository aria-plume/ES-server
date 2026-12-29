package com.ariaplume.es.game.engine.partner;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.action.PartnerRosterService;
import com.ariaplume.es.game.engine.skill.SkillResult;
import com.ariaplume.es.game.engine.review.boss.BossReviewService;
import com.ariaplume.es.game.engine.review.partnerquests.PartnerQuestReviewService;
import com.ariaplume.es.game.engine.pending.*;
import com.ariaplume.es.game.engine.pending.PendingPolicy.Block;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.partner.vo.PartnerRecruitPaymentVO;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.game.engine.pending.PendingParameters.*;
@Service
public class PartnerRecruitmentRules {
    @org.springframework.beans.factory.annotation.Autowired private EngineStore store;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineFacts facts;
    @org.springframework.beans.factory.annotation.Autowired private EngineDecks decks;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.skill.SkillDispatcher skills;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.skill.PartnerPresentations presentations;
    @org.springframework.beans.factory.annotation.Autowired private PartnerRosterService roster;
    @org.springframework.beans.factory.annotation.Autowired private PartnerTeam team;
    @org.springframework.beans.factory.annotation.Autowired private EngineItemState itemState;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.attribute.EngineAttributes attributes;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private PartnerQuestReviewService partnerQuests;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private BossReviewService boss;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private PendingQueue queue;
    private static final String MISC_PAYMENT="ITEM_CATEGORY_SPEND";
    private boolean methodAdmitted(long game,Map<String,Object> rule){
        String code=s(store.admitted(game,ResourceKind.PARTNER,n(rule,"partner_id")),"partner_code");
        return PartnerAdmissionRules.approvedMethod(code,rule);
    }
    public record RecruitQuote(int index,String method,PartnerRecruitPaymentVO.Cost cost,List<Map<String,Object>> items,Map<String,Object> rule,List<Map<String,Object>> adjustments){}
    private record Price(PartnerRecruitPaymentVO.Cost cost,List<Map<String,Object>> adjustments,SkillResult conversion){
        Price substitute(long points){
            if(conversion==null || points<1 || points>cost.prestige())
                throw new BusinessException(ErrorCode.PARAM_INVALID,"当前不能替代指定声望点数");
            long extra=Math.multiplyExact(points,n(conversion.values(),"coinsPerPrestige"));
            var changes=new ArrayList<>(adjustments);
            changes.add(Map.of("sourceType",conversion.sourceType(),"sourceId",conversion.sourceId(),"effectId",conversion.effectId(),
                    "before",cost.prestige(),"after",cost.prestige()-points,"amount",-points,"extraCoins",extra));
            return new Price(new PartnerRecruitPaymentVO.Cost(cost.prestige()-points,Math.addExact(cost.coins(),extra),
                    cost.social(),cost.itemQuantity()),List.copyOf(changes),null);
        }
    }
    public List<Map<String,Object>> recruitRules(long game,long partner,boolean admittedOnly) {
        return store.configs(game,ResourceKind.PARTNER_RECRUIT,admittedOnly).stream()
                .filter(r->n(r,"partner_id")==partner && (!admittedOnly || n(r,"enabled")==1))
                .sorted(Comparator.<Map<String,Object>>comparingLong(r->n(r,"sort_order")).thenComparingLong(r->n(r,"id"))).toList();
    }
    public PartnerRecruitPaymentVO.Cost cost(long game,long player,Map<String,Object> rule) {
        return price(game,player,rule).cost();
    }
    private Price price(long game,long player,Map<String,Object> rule){
        long prestige=n(rule,"cost_prestige");
        if(prestige<0 || n(rule,"cost_coins")<0 || n(rule,"cost_social")<0 || n(rule,"required_item_quantity")<0)throw new IllegalArgumentException("招募费用或数量规则损坏");
        String method=s(rule,"condition_type");if(Set.of("ITEM_OWNED","ITEM_SPEND","ITEM_CATEGORY_SPEND","NO_PARTNER_ITEM_SPEND").contains(method)){boolean consumes=!"ITEM_OWNED".equals(method);if(n(rule,"consume_item")!=(consumes?1:0) || n(rule,"required_item_quantity")<1 || ("ITEM_CATEGORY_SPEND".equals(method)?rule.get("required_item_category")==null:rule.get("required_item_id")==null))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"招募持有或支付方式与结构化物品规则不符");}
        var changes=new ArrayList<Map<String,Object>>();
        var groups=new HashSet<String>();
        SkillResult conversion=null;
        var context=com.ariaplume.es.game.engine.skill.SkillContext.of(game,player,com.ariaplume.es.game.engine.skill.SkillContext.Timing.RECRUIT_COST,
                Map.of("prestige",prestige,"partnerId",n(rule,"partner_id"),"conditionId",n(rule,"id")));
        for(var result:skills.dispatch(context)){
            String group=s(result.values(),"discountGroup");
            if(group!=null && !groups.add(group))continue;
            if(n(result.values(),"coinsPerPrestige")>0 && conversion==null)conversion=result;
            long before=prestige;
            prestige=Math.max(0,Math.addExact(prestige,n(result.values(),"prestige")));
            if(before!=prestige)changes.add(Map.of("sourceType",result.sourceType(),"sourceId",result.sourceId(),"effectId",result.effectId(),
                    "before",before,"after",prestige,"amount",prestige-before));
        }
        if(prestige>0){
            long before=prestige;
            prestige=partnerQuests.recruitPrestige(game,player,n(rule,"partner_id"),Math.toIntExact(prestige));
            if(prestige<0 || prestige>before)throw new IllegalStateException("任务招募减免越界");
            if(before!=prestige)changes.add(Map.of("sourceType","QUEST","effectId","QUEST_ALICORN_RECRUIT_PRESTIGE_COST_MINUS_3",
                    "before",before,"after",prestige,"amount",prestige-before));
        }
        return new Price(new PartnerRecruitPaymentVO.Cost(prestige,n(rule,"cost_coins"),n(rule,"cost_social"),
                n(rule,"consume_item")==1?n(rule,"required_item_quantity"):0),List.copyOf(changes),prestige>0?conversion:null);
    }
    public Block recruitRuleBlock(long game,long player,Map<String,Object> p,Map<String,Object> rule,PartnerRecruitPaymentVO.Cost cost) {
        String method=s(rule,"condition_type");
        if(n(rule,"enabled")!=1)return new Block("CONDITION_DISABLED","该招募方式已禁用",ErrorCode.GAME_RESOURCE_NOT_ADMITTED);
        if(Boolean.FALSE.equals(rule.get("runtime_enabled")))
            return new Block(Objects.toString(rule.get("unavailable_reason"),"CONDITION_DISABLED"),"该招募方式的依赖尚未开放",ErrorCode.GAME_RESOURCE_NOT_ADMITTED);
        if(!conditions.containsKey(method) || !methodAdmitted(game,rule))
            return new Block("METHOD_NOT_ADMITTED","该招募方式尚未开放",ErrorCode.GAME_RESOURCE_NOT_ADMITTED);
        var condition=conditions.get(method).apply(new RuleContext(game,player,rule));if(condition!=null)return condition;
        if(n(p,"prestige")<cost.prestige())return new Block("INSUFFICIENT_PRESTIGE","声望不足",ErrorCode.RESOURCE_NOT_ENOUGH);
        if(n(p,"coins")<cost.coins())return new Block("INSUFFICIENT_COINS","金币不足",ErrorCode.RESOURCE_NOT_ENOUGH);
        if(n(p,"current_social_points")<cost.social())return new Block("INSUFFICIENT_SOCIAL","社交点不足",ErrorCode.RESOURCE_NOT_ENOUGH);
        return null;
    }
    private record RuleContext(long game,long player,Map<String,Object> rule){}
    private final Map<String,java.util.function.Function<RuleContext,Block>> conditions=Map.ofEntries(
            Map.entry("DEFAULT_PRESTIGE",c->null),Map.entry("COINS_SPEND",c->null),Map.entry("LOWEST_EQUIV_PRESTIGE",this::lowest),
            Map.entry(MISC_PAYMENT,this::itemCondition),Map.entry("ITEM_OWNED",this::itemCondition),Map.entry("ITEM_SPEND",this::itemCondition),
            Map.entry("NO_PARTNER_ITEM_SPEND",c->team.current(c.game(),c.player()).partners()==0?itemCondition(c):conditionFailure("PARTNER_PRESENT","当前持有伙伴")),Map.entry("NO_PARTNER_PRESTIGE",c->team.current(c.game(),c.player()).partners()==0?null:conditionFailure("PARTNER_PRESENT","当前持有伙伴")),
            Map.entry("ATTRIBUTE_MIN",this::attributeCondition),Map.entry("HISTORY_EVENT",this::historyCondition),Map.entry("ARRIVED_CELL_CONTAINS",this::arrivalCondition),Map.entry("SOCIAL_CHECK",this::checkCondition));
    private Block conditionFailure(String code,String text){return new Block(code,text,ErrorCode.ACTION_NOT_AVAILABLE);}
    private Block lowest(RuleContext c){int own=roster.equivalentPrestige(c.game(),c.player());for(var other:store.rows("SELECT id FROM game_player WHERE game_id=?",c.game()))if(roster.equivalentPrestige(c.game(),n(other,"id"))<own)return conditionFailure("NOT_LOWEST_EQUIVALENT_PRESTIGE","折合声望不是最低");return null;}
    private Block itemCondition(RuleContext c){int amount=Math.toIntExact(n(c.rule(),"required_item_quantity"));if(amount<1 || c.rule().get("required_item_id")==null && c.rule().get("required_item_category")==null)throw new IllegalArgumentException("招募物品条件损坏");return recruitItems(c.game(),c.player(),c.rule(),n(c.rule(),"consume_item")==1?"HAND":null).size()>=amount?null:conditionFailure("NO_ELIGIBLE_ITEM","没有足够的合格道具；支付只接受手牌");}
    private Block attributeCondition(RuleContext c){String attribute=s(c.rule(),"attribute_type");if(attribute==null || c.rule().get("required_attribute_value")==null)throw new IllegalArgumentException("招募属性条件缺失");return attributes.resolveBestAttribute(c.game(),c.player(),null,attribute)>=n(c.rule(),"required_attribute_value")?null:conditionFailure("ATTRIBUTE_NOT_ENOUGH","有效属性不足");}
    private Block historyCondition(RuleContext c){String type=s(c.rule(),"history_event_type");if(type==null)throw new IllegalArgumentException("招募历史类型缺失");if("QUEST_CHECK_SUCCESS".equals(type)){for(var event:store.rows("SELECT metadata FROM game_event_log WHERE game_id=? AND player_id=? AND event_type='CHECK_RESOLVED' AND result_type='SUCCESS'",c.game(),c.player()))if("V2_QUEST".equals(s(object(event.get("metadata")),"source")))return null;return conditionFailure("HISTORY_REQUIRED","尚无任务最终成功判定");}return store.optional("SELECT id FROM game_event_log WHERE game_id=? AND player_id=? AND event_type=? AND result_type='SUCCESS' LIMIT 1",c.game(),c.player(),type)!=null?null:conditionFailure("HISTORY_REQUIRED","尚无所需真实历史");}
    private Block arrivalCondition(RuleContext c){String requiredTag=s(c.rule(),"target_cell_tag"),name=s(c.rule(),"target_cell_name_contains");if(requiredTag==null && (name==null || name.isBlank()))throw new IllegalArgumentException("招募到达条件缺少结构化地点");for(var event:store.rows("SELECT metadata FROM game_event_log WHERE game_id=? AND player_id=? AND event_type='ARRIVE_CELL' AND result_type='SUCCESS'",c.game(),c.player())){var data=object(event.get("metadata"));if(requiredTag!=null?tag(Map.of("interaction_tags",Objects.toString(data.get("cellTags"),"")),requiredTag):Objects.toString(data.get("cellName"),"").contains(name))return null;}return conditionFailure("ARRIVAL_REQUIRED","尚未实际到达指定地点");}
    private Block checkCondition(RuleContext c){if(c.rule().get("check_attribute_type")==null || c.rule().get("check_difficulty")==null)throw new IllegalArgumentException("额外招募判定规则缺失");return null;}
    public Block miscHandBlock(PartnerRecruitPaymentVO.Cost cost,int eligibleCount) {
        return eligibleCount<cost.itemQuantity()
                ?new Block("NO_ELIGIBLE_ITEM","没有足够的合格手牌",ErrorCode.RESOURCE_NOT_ENOUGH):null;
    }
    public List<Map<String,Object>> recruitOptions(long game,long player,Map<String,Object> head,Map<String,Object> candidate,boolean running,boolean pending) {
        long partner=n(candidate,"partnerId");boolean current=currentRecruitCard(game,head,candidate);
        var indexes=new HashMap<Long,Integer>();
        for(var rule:recruitRules(game,partner,true))indexes.put(n(rule,"id"),indexes.size()+1);
        var p=store.player(game,player);
        boolean owned=roster.holdsPartner(game,player,partner);
        var options=new ArrayList<Map<String,Object>>();
        for(var rule:recruitRules(game,partner,false)) {
            Integer index=indexes.get(n(rule,"id"));
            var pricing=price(game,player,rule);var cost=pricing.cost();
            String capacityReason=receivingReason(game,player,partner,rule);
            String method=s(rule,"condition_type");
            boolean misc=n(rule,"consume_item")==1;
            var hand=misc?eligibleItems(game,player,rule):List.<Map<String,Object>>of();
            Block requirement=recruitRuleBlock(game,player,p,rule,cost);
            var substitutions=new ArrayList<Map<String,Object>>();
            long requiredPoints=0;
            if(pricing.conversion()!=null){
                // 预览列出所有比例；缺省不自动扣金币，缺声望时显式标出需要选择的最低比例。
                for(long count=1;count<=cost.prestige();count++){
                    var alternate=pricing.substitute(count);
                    boolean affordable=n(p,"coins")>=alternate.cost().coins() && n(p,"prestige")>=alternate.cost().prestige();
                    substitutions.add(Map.of("prestigeToCoins",count,"cost",alternate.cost(),"affordable",affordable));
                    if(affordable && requirement!=null && "INSUFFICIENT_PRESTIGE".equals(requirement.code())){
                        requirement=recruitRuleBlock(game,player,p,rule,alternate.cost());
                        requiredPoints=count;
                    }
                }
            }
            if(requirement==null && index!=null)requirement=attemptBlock(game,player,head,candidate,index);
            if(requirement==null && misc)requirement=miscHandBlock(cost,hand.size());
            if(requirement==null && index==null)requirement=new Block("METHOD_NOT_ADMITTED","该招募方式尚未开放",ErrorCode.GAME_RESOURCE_NOT_ADMITTED);
            var option=new LinkedHashMap<>(rule);
            option.put("conditionIndex",index);
            option.put("method",method);
            option.put("conditionSatisfied",requirement==null);
            option.put("requiresOrganization",capacityReason!=null && requirement==null && !owned);
            option.put("capacitySatisfied",capacityReason==null);option.put("organizationReasonCode",capacityReason);
            Block block=requirement;
            if(!running)block=new Block("GAME_NOT_RUNNING","对局已结束",ErrorCode.ACTION_NOT_AVAILABLE);
            else if(pending)block=new Block("CHECK_ROLL_PENDING","先完成待掷骰判定",ErrorCode.CHECK_ROLL_PENDING);
            else if(!current)block=new Block("CANDIDATE_UNAVAILABLE","该候选实卡已不可招募",ErrorCode.ACTION_NOT_AVAILABLE);
            else if(block==null && owned)block=new Block("PARTNER_ALREADY_OWNED","已持有该伙伴",ErrorCode.ACTION_NOT_AVAILABLE);
            else if(block==null && capacityReason!=null)block=new Block("PARTNER_CAPACITY_EXCEEDED".equals(capacityReason)?"PARTNER_ROSTER_FULL":capacityReason,capacityText(capacityReason),ErrorCode.GAME_REWARD_CAPACITY);
            option.put("canExecute",block==null);
            option.put("unavailableReasonCode",block==null?null:block.code());
            option.put("unavailableReason",block==null?null:block.text());
            option.put("cost",cost);
            option.put("costAdjustments",pricing.adjustments());
            option.put("coinSubstitutions",substitutions);
            option.put("minimumPrestigeToCoins",requiredPoints);
            option.put("requiresCheck","SOCIAL_CHECK".equals(method));
            option.put("team",team.view(game,player));
            var display=new ArrayList<String>();
            if("DEFAULT_PRESTIGE".equals(method) || cost.prestige()>0)display.add(cost.prestige()+" 声望");
            if(cost.coins()>0)display.add(cost.coins()+" 金币");
            if(cost.social()>0)display.add(cost.social()+" 社交");
            if(n(rule,"required_item_quantity")>0){
                String name=rule.get("required_item_id")==null?Objects.toString(rule.get("required_item_category"),"指定道具"):
                        s(store.config(game,ResourceKind.ITEM,n(rule,"required_item_id")),"item_name");
                display.add((n(rule,"consume_item")==1?"消耗 ":"持有 ")+n(rule,"required_item_quantity")+" 件"+name);
            }
            if("LOWEST_EQUIV_PRESTIGE".equals(method))display.add("折合声望最低（允许并列）");
            if(method.startsWith("NO_PARTNER_"))display.add("没有伙伴");
            if("ATTRIBUTE_MIN".equals(method))display.add(s(rule,"attribute_type")+"至少"+n(rule,"required_attribute_value"));
            if("HISTORY_EVENT".equals(method))display.add("曾调查成功");
            if("ARRIVED_CELL_CONTAINS".equals(method))display.add("曾到达"+s(rule,"target_cell_tag"));
            if("SOCIAL_CHECK".equals(method))display.add(s(rule,"check_attribute_type")+"判定至少"+n(rule,"check_difficulty"));
            if(!substitutions.isEmpty())display.add("可自选每2金币替代1声望");
            option.put("displayText",String.join("，",display));
            var requirements=new LinkedHashMap<String,Object>();
            requirements.put("lowestEquivalentPrestige","LOWEST_EQUIV_PRESTIGE".equals(method));
            var item=new LinkedHashMap<String,Object>();
            item.put("itemId",rule.get("required_item_id"));item.put("itemCategory",rule.get("required_item_category"));
            item.put("quantity",n(rule,"required_item_quantity"));item.put("consumed",n(rule,"consume_item")==1);
            requirements.put("item",n(rule,"required_item_quantity")==0?null:item);
            option.put("requirements",requirements);
            option.put("eligibleItems",hand);
            option.put("ineligibleItems",misc?recruitItems(game,player,rule,"EQUIPPED").stream().map(ref->{
                var itemView=new LinkedHashMap<>(ref);
                itemView.put("unavailableReasonCode","ITEM_EQUIPPED");
                itemView.put("unavailableReason","请先按现有整理规则卸入手牌，再选择支付");
                return itemView;
            }).toList():List.of());
            options.add(option);
        }
        return options;
    }
    public String receivingReason(long game,long player,long partner,Map<String,Object> rule){
        int count=Math.toIntExact(n(rule,"consume_item")==1?n(rule,"required_item_quantity"):0);if(count<0)throw new IllegalArgumentException("支付数量不可为负");var items=count==0?List.<Map<String,Object>>of():eligibleItems(game,player,rule);
        if(count>items.size())return null;
        var reasons=new HashSet<String>();if(paymentFits(game,player,partner,items,count,0,new HashSet<>(),reasons))return null;return reasons.size()==1?reasons.iterator().next():"ROSTER_CHANGE_CAPACITY";
    }
    private boolean paymentFits(long game,long player,long partner,List<Map<String,Object>> items,int count,int offset,Set<Long> paid,Set<String> reasons){if(count==0){String reason=itemState.rosterChangeReason(game,player,partner,null,paid);if(reason!=null)reasons.add(reason);return reason==null;}for(int i=offset;i<=items.size()-count;i++){long id=n(items.get(i),"playerItemId");paid.add(id);if(paymentFits(game,player,partner,items,count-1,i+1,paid,reasons))return true;paid.remove(id);}return false;}
    public static String capacityText(String code){return switch(code){case "PARTNER_CAPACITY_EXCEEDED"->"条件已满足，伙伴栏不足，请先合法遣散整理";case "LOAD_CAPACITY_EXCEEDED"->"入队后负重不足，请先整理背包；不是伙伴满栏";default->"入队后伙伴栏或负重不足，请先合法整理";};}
    public String candidateCapacityReason(long game,long player,long partner){for(var rule:recruitRules(game,partner,true))if(!Boolean.FALSE.equals(rule.get("runtime_enabled")) && methodAdmitted(game,rule) && receivingReason(game,player,partner,rule)==null)return null;return "伙伴栏或负重不足，请先合法整理";}
    public Block attemptBlock(long game,long player,Map<String,Object> head,Map<String,Object> card,int index){
        var row=store.optional("SELECT payload_json FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code='PARTNER_RECRUIT_CHECK' AND source_key=?",game,player,PartnerRecruitment.key(head,card,index));if(row==null)return null;var proof=object(row.get("payload_json"));String state=s(proof,"state");if("PASSED".equals(state))return null;return conditionFailure("RECRUIT_METHOD_ALREADY_ATTEMPTED","该候选的本方式已发动，失败或取消后不能重试");
    }
    public List<Map<String,Object>> eligibleItems(long game,long player,Map<String,Object> rule) {
        return recruitItems(game,player,rule,"HAND");
    }
    private List<Map<String,Object>> recruitItems(long game,long player,Map<String,Object> rule,String location) {
        var items=new ArrayList<Map<String,Object>>();
        // 两张表分别校验同一状态，避免依赖旧表的字符排序规则相同。
        for(var row:store.rows("""
                SELECT p.id,p.item_id,p.item_card_id,p.location FROM player_item p
                JOIN game_item_card c ON c.id=p.item_card_id AND c.game_id=p.game_id AND c.player_item_id=p.id
                    AND c.owner_player_id=p.player_id AND c.item_id=p.item_id
                WHERE p.game_id=? AND p.player_id=? AND p.location IN('HAND','EQUIPPED') AND c.card_status=p.location ORDER BY p.id
                """,game,player)) {
            if(location!=null && !location.equals(s(row,"location")))continue;
            var config=store.admitted(game,ResourceKind.ITEM,n(row,"item_id"));
            if(rule.get("required_item_id")!=null && n(rule,"required_item_id")!=n(row,"item_id"))continue;
            if(rule.get("required_item_category")!=null && !Objects.equals(s(rule,"required_item_category"),itemState.category(game,player,row)))continue;
            items.add(Map.of("playerItemId",n(row,"id"),"itemId",n(row,"item_id"),"itemName",s(config,"item_name"),
                    "location",s(row,"location"),"gameItemCardId",n(row,"item_card_id")));
        }
        return items;
    }
    public RecruitQuote recruitQuote(long gameId,long playerId,long partnerId,Map<String,Object> payload) {
        var rule=ruleForPayload(gameId,partnerId,payload);
        var options=recruitRules(gameId,partnerId,true);
        Object selection=payload.get("conditionIndex");
        if(selection!=null && !(selection instanceof Integer || selection instanceof Long))throw new BusinessException(ErrorCode.PARAM_INVALID,"招募条件编号必须是整数");
        long index=selection==null?1:((Number)selection).longValue();
        if(index<1 || index>options.size())throw new BusinessException(ErrorCode.PARAM_INVALID,"招募条件编号无效");
        var pricing=price(gameId,playerId,rule);
        if(payload.containsKey("prestigeToCoins"))pricing=pricing.substitute(positive(payload,"prestigeToCoins"));
        var cost=pricing.cost();String method=s(rule,"condition_type");
        Block block=recruitRuleBlock(gameId,playerId,store.player(gameId,playerId),rule,cost);
        if(block!=null)throw block.exception();
        var selected=new ArrayList<Map<String,Object>>();
        if(n(rule,"consume_item")==1){
            var hand=eligibleItems(gameId,playerId,rule);
            var ids=selectedIds(payload);
            if(ids.size()!=n(rule,"required_item_quantity"))throw new BusinessException(ErrorCode.PARAM_INVALID,"支付实例数量必须准确，不得重复");
            for(long id:ids)selected.add(hand.stream().filter(i->n(i,"playerItemId")==id).findFirst().orElseThrow(()->new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"选定道具已不在可提交的手牌中")));
            block=miscHandBlock(cost,hand.size());
            if(block!=null)throw block.exception();
        }else if(payload.containsKey("playerItemId") || payload.containsKey("playerItemIds"))throw new BusinessException(ErrorCode.PARAM_INVALID,"该方式不接受道具支付实例");
        return new RecruitQuote((int)index,method,cost,List.copyOf(selected),rule,pricing.adjustments());
    }
    public Map<String,Object> ruleForPayload(long game,long partner,Map<String,Object> payload){var options=recruitRules(game,partner,true);long index=payload.get("conditionIndex")==null?1:positive(payload,"conditionIndex");if(index>options.size())throw new BusinessException(ErrorCode.PARAM_INVALID,"招募条件编号无效");return options.get((int)index-1);}
    public Set<Long> selectedIds(Map<String,Object> payload){var ids=new LinkedHashSet<Long>();Object values=payload.get("playerItemIds");if(values!=null && payload.containsKey("playerItemId"))throw new BusinessException(ErrorCode.PARAM_INVALID,"支付实例只接受单件或多件格式之一");if(values!=null){if(!(values instanceof List<?> list))throw new BusinessException(ErrorCode.PARAM_INVALID);for(Object v:list){if(!(v instanceof Integer || v instanceof Long) || ((Number)v).longValue()<1 || !ids.add(((Number)v).longValue()))throw new BusinessException(ErrorCode.PARAM_INVALID,"支付实例不得重复且必须为正整数");}}else if(payload.containsKey("playerItemId"))ids.add(positive(payload,"playerItemId"));return ids;}
    public PartnerRecruitPaymentVO payRecruit(long gameId,long playerId,long partnerId,RecruitQuote quote) {
        var cost=quote.cost();
        Long paidItem=null;
        for(var selected:quote.items()){
            long item=n(selected,"playerItemId");
            store.changed("UPDATE player_item SET location='DISCARD' WHERE game_id=? AND player_id=? AND id=? AND location='HAND'",gameId,playerId,item);
            decks.lifecycle().discard(gameId,DeckKind.ITEM,n(selected,"gameItemCardId"),"HAND",playerId,"PARTNER_RECRUIT_PAYMENT",Map.of("playerItemId",item,"partnerId",partnerId));
            facts.event(gameId,playerId,"ITEM_DISCARDED","PLAYER_ITEM",item,"ITEM",n(selected,"itemId"),"SUCCESS","ITEM_LOCATION",null,
                    Map.of("source","PARTNER_RECRUIT_PAYMENT","gameItemCardId",n(selected,"gameItemCardId"),"fromLocation","HAND","toLocation","DISCARD","partnerId",partnerId));
            paidItem=item;
        }
        facts.resource(gameId,playerId,"PRESTIGE",-Math.toIntExact(cost.prestige()),"PARTNER_RECRUIT",Map.of("partnerId",partnerId));
        facts.resource(gameId,playerId,"COINS",-Math.toIntExact(cost.coins()),"PARTNER_RECRUIT",Map.of("partnerId",partnerId));
        facts.resource(gameId,playerId,"SOCIAL",-Math.toIntExact(cost.social()),"PARTNER_RECRUIT",Map.of("partnerId",partnerId));
        for(var adjustment:quote.adjustments())if("PARTNER".equals(s(adjustment,"sourceType")) && n(adjustment,"amount")<0){
            presentations.effect(gameId,playerId,n(adjustment,"sourceId"),s(adjustment,"effectId"),
                    Map.of("partnerId",partnerId,"conditionIndex",quote.index(),"prestigeSaved",-n(adjustment,"amount")));
        }
        return new PartnerRecruitPaymentVO(quote.index(),quote.method(),cost,quote.items().size()==1?paidItem:null,quote.items().stream().map(i->n(i,"playerItemId")).toList());
    }
    // 原招募队首先校验资格；普通方式拦截不扣款，额外判定只在权威成功后返还实际支付。
    public boolean intercept(long game,long player,Map<String,Object> card,Map<String,Object> payload,PartnerRecruitPaymentVO paid){
        long partner=n(card,"partnerId"),id=n(card,"cardId");
        long recipient=boss.recruitRecipient(game,player,partner);
        if(recipient==player)return false;
        var head=queue.head(game);
        if(head==null || n(head,"player_id")!=player || !"PARTNER_RECRUIT".equals(s(head,"source_type"))
                || !currentRecruitCard(game,head,card))throw new BusinessException(ErrorCode.GAME_REWARD_NOT_HEAD);
        store.player(game,recipient);
        boolean prestige=boss.infiltrationPrestige(game,player,partner);
        var details=Map.<String,Object>of("partnerId",partner,"gamePartnerCardId",id,"recipientPlayerId",recipient,
                "interceptionResult",prestige?"PRESTIGE":"PARTNER");
        if(paid==null){
            var quote=recruitQuote(game,player,partner,payload);
            if("SOCIAL_CHECK".equals(quote.method()))return false;
        }else{
            if(!"SOCIAL_CHECK".equals(paid.method()) || paid.cost().itemQuantity()!=0)throw new BusinessException(ErrorCode.PARAM_INVALID);
            facts.resource(game,player,"SOCIAL",Math.toIntExact(paid.cost().social()),"PARTNER_INTERCEPT_REFUND",details);
        }
        if(prestige){
            // 仅退本次选中的实卡，其余候选由原队首收尾。声望由反派模块消费密选时唯一发放。
            decks.lifecycle().returnCandidates(game,DeckKind.PARTNER,List.of(id),"OFFER",player,"INFILTRATION",n(head,"id"));
        }else{
            var binding=new LinkedHashMap<String,Object>();
            binding.put("owner_player_id",recipient);
            binding.put("offer_id",null);
            binding.put("offer_slot_no",null);
            decks.lifecycle().transition(game,DeckKind.PARTNER,id,"OFFER","OFFER",binding);
            var grant=Map.<String,Object>of("partnerId",partner,"cardId",id,"grantSource","INFILTRATION");
            queue.enqueue(game,recipient,"PARTNER","REVIEW_PARTNER_GRANT",id,List.of(grant));
        }
        boss.recruitmentIntercepted(game,player,partner);
        facts.event(game,player,"PARTNER_INTERCEPTED","GAME_PARTNER_CARD",id,"PARTNER",partner,"SUCCESS","CARD_STATUS",null,details);
        return true;
    }
    public boolean currentRecruitCard(long game,Map<String,Object> head,Map<String,Object> candidate){
        return store.optional("""
                SELECT c.id FROM game_partner_card c JOIN player_partner_offer o ON o.id=c.offer_id AND o.game_id=c.game_id
                WHERE c.game_id=? AND o.id=? AND o.player_id=? AND o.status='OPEN' AND c.id=?
                  AND c.partner_id=? AND c.card_status='OFFER' AND c.owner_player_id=o.player_id
                """,game,n(head,"source_id"),n(head,"player_id"),n(candidate,"cardId"),n(candidate,"partnerId"))!=null;
    }
}
