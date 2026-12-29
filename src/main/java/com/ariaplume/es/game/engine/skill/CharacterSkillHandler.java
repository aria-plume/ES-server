package com.ariaplume.es.game.engine.skill;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.check.EngineChecks;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.pending.PendingQueue;
import com.ariaplume.es.game.engine.action.EngineItemActions;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class CharacterSkillHandler {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.check.CoordinatedChecks coordinated;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy com.ariaplume.es.game.engine.resource.EngineInventory inventory;


    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.reward.RewardSettlementService rewardSettlement;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.theft.EngineTheft theft;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper pending;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.check.EngineRerolls rerolls;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.check.EngineServerDice serverDice;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.quest.EngineQuests quests;
    @org.springframework.beans.factory.annotation.Autowired private EngineItemState itemState;
    private final EngineStore store;private final EngineFacts facts;private final EngineDecks decks;private final EngineChecks checks;private final PendingQueue rewards;
    private final com.ariaplume.es.game.engine.check.EngineBusinessChecks businesses;
    @FunctionalInterface private interface ActiveSkill {void apply(long game,long player,Map<String,Object> payload,Map<String,Object> details);}
    private final Map<String,ActiveSkill> activeSkills=Map.of("CHARACTER_YE_LING_EXTRA_TURN_PENDING",this::night,"CHARACTER_HONG_FANG_SET_DICE_6",this::hongFang,EngineCharacterRules.CHANCE,this::chance,EngineCharacterRules.ORANGE,this::orange,EngineCharacterRules.TURBID,this::turbid);
    private static final Map<String,Set<String>> TIMINGS=Map.of("CHARACTER_YE_LING_EXTRA_TURN_PENDING",Set.of("ACTIVE"),"CHARACTER_HONG_FANG_SET_DICE_6",Set.of("ACTIVE"),EngineCharacterRules.CHANCE,Set.of("ACTIVE"),EngineCharacterRules.ORANGE,Set.of("ACTIVE"),EngineCharacterRules.TURBID,Set.of("ACTIVE"),EngineCharacterRules.BRIAN,Set.of("START","END","OWN_ATTRIBUTES"),EngineCharacterRules.XUN,Set.of("ARRIVAL"),EngineCharacterRules.EGG,Set.of("RAILWAY"),"CHARACTER_EQUATIONS_START_DRAW_ITEM_3_CHOOSE_1",Set.of("OPENING"),"CHARACTER_DAN_QING_WIN_TARGET_22_PRESTIGE",Set.of("COMPARISON"));
    public boolean handles(long game,long player,String timing){return TIMINGS.getOrDefault(effect(store,game,player),Set.of()).contains(timing);}
    public boolean questLocationBypass(long game,long player){return EngineCharacterRules.ORANGE.equals(effect(store,game,player)) && SkillUsageService.used(store,game,player)==0;}
    public String startChoiceReason(long game,long player){return handles(game,player,"START")?null:"角色开始选择已失效";}
    public CharacterSkillHandler(EngineStore store,EngineFacts facts,EngineDecks decks,EngineChecks checks,PendingQueue rewards,com.ariaplume.es.game.engine.check.EngineBusinessChecks businesses){this.store=store;this.facts=facts;this.decks=decks;this.checks=checks;this.rewards=rewards;this.businesses=businesses;}

    public String skillReason(long gameId,long playerId){
        String code=skillReasonCode(gameId,playerId);return code==null?null:reasonText(code);
    }
    public String skillReasonCode(long gameId,long playerId){
        String effect=com.ariaplume.es.game.engine.skill.CharacterSkillHandler.effect(store,gameId,playerId);
        if(!Set.of("CHARACTER_HONG_FANG_SET_DICE_6","CHARACTER_YE_LING_EXTRA_TURN_PENDING",EngineCharacterRules.CHANCE,EngineCharacterRules.ORANGE,EngineCharacterRules.TURBID).contains(effect))return "PASSIVE_SKILL";
        int max=EngineCharacterRules.CHANCE.equals(effect)?2:1;if(com.ariaplume.es.game.engine.skill.SkillUsageService.used(store,gameId,playerId)>=max)return "SKILL_USES_EXHAUSTED";
        var state=store.state(gameId);var head=rewards.head(gameId);var active=pending.selectActiveByGameAndPlayer(gameId,playerId);
        if(com.ariaplume.es.game.engine.theft.EngineTheft.owns(active) && !Set.of("CHARACTER_HONG_FANG_SET_DICE_6",EngineCharacterRules.CHANCE).contains(effect))return "THEFT_CHECK_SKILL_ONLY";
        if(!"RUNNING".equals(s(store.one("SELECT status FROM game_session WHERE id=?",gameId),"status")))return "GAME_FINISHED";
        if(com.ariaplume.es.game.engine.theft.EngineTheft.owns(active) && Set.of("CHARACTER_HONG_FANG_SET_DICE_6",EngineCharacterRules.CHANCE).contains(effect)){
            String reason=theft.controlReason(active,false);if(reason!=null)return reason;
        }else if((coordinated.owns(active)) && Set.of("CHARACTER_HONG_FANG_SET_DICE_6",EngineCharacterRules.CHANCE).contains(effect)){if(!coordinated.valid(active))return "CHECK_CONTEXT_CHANGED";}
        else if(n(state,"current_player_id")!=playerId)return "NOT_YOUR_TURN";
        if(s(state,"paused_reason")!=null)return "GAME_PAUSED";
        if(!"MIDDLE".equals(s(state,"phase")) && !(coordinated.allowsPhase(active,"START") && "START".equals(s(state,"phase"))))return "MIDDLE_REQUIRED";
        if(head!=null && (n(head,"player_id")!=playerId || active==null))return "REWARD_PENDING";
        if("CHARACTER_YE_LING_EXTRA_TURN_PENDING".equals(effect))return active==null || com.ariaplume.es.game.engine.check.EngineServerDice.enabled(active)?null:"CHECK_PENDING";
        if(EngineCharacterRules.ORANGE.equals(effect)){
            if(active!=null)return "CHECK_PENDING";if(n(store.player(gameId,playerId),"current_social_points")<1)return "SOCIAL_NOT_ENOUGH";
            if(!quests.hasCapacity(gameId,playerId))return "QUEST_CAPACITY_FULL";
            return store.rows("SELECT id FROM player_quest_offer WHERE game_id=? AND player_id=0",gameId).isEmpty()?"NO_QUEST_OFFER":null;
        }
        if(EngineCharacterRules.TURBID.equals(effect)){if(active!=null)return "CHECK_PENDING";return categoryTargets(gameId,playerId).isEmpty()?"NO_LEGAL_ITEM":null;}
        var c=active;
        if(!com.ariaplume.es.game.engine.check.EngineServerDice.enabled(c))return "SERVER_ROLLED_CHECK_REQUIRED";
        if(!"ROLLED".equals(s(com.ariaplume.es.game.engine.check.EngineServerDice.state(c),"phase")) || !Boolean.TRUE.equals(rerolls.view(c).getCanConfirm()))return "ROLLED_CONFIRMABLE_REQUIRED";
        return null;
    }
    private String reasonText(String code){return switch(code){case "PASSIVE_SKILL"->"被动或强制阶段技能，无需主动发动";case "SKILL_USES_EXHAUSTED"->"本局技能次数已用完";case "SOCIAL_NOT_ENOUGH"->"需要1社交";case "QUEST_CAPACITY_FULL"->"任务栏已满（上限2张）";case "NO_QUEST_OFFER"->"没有可接取的公共任务";case "NO_LEGAL_ITEM"->"没有合法道具实例";case "SERVER_ROLLED_CHECK_REQUIRED","ROLLED_CONFIRMABLE_REQUIRED"->"需要本人有效的服务端已出点待确认投掷";default->"当前不可发动："+code;};}
    public void validateSkillRequest(long game,long player,Map<String,Object> payload){
        var p=store.player(game,player);String effect=s(store.admitted(game,ResourceKind.CHARACTER,n(p,"initial_character_id")),"skill_effect_id");
        var keys=new HashSet<>(Set.of("skillEffectId"));if(EngineCharacterRules.ORANGE.equals(effect))keys.add("questId");if(EngineCharacterRules.TURBID.equals(effect))keys.addAll(Set.of("playerItemId","targetCategory","originalCategory"));
        if(!keys.containsAll(payload.keySet()) || payload.containsKey("skillEffectId") && !effect.equals(payload.get("skillEffectId")))throw new BusinessException(ErrorCode.PARAM_INVALID,"技能只接收服务端列出的目标/选择，不接收骰点、费用或结果");
        String reason=skillReason(game,player);if(reason!=null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,reason);
    }
    public Map<String,Object> skill(long gameId,long playerId){return skill(gameId,playerId,Map.of());}
    public Map<String,Object> skill(long gameId,long playerId,Map<String,Object> payload) {
        var p=store.player(gameId,playerId);var character=store.admitted(gameId,ResourceKind.CHARACTER,n(p,"initial_character_id"));
        validateSkillRequest(gameId,playerId,payload);var clock=store.clock(gameId,playerId);
        String effect=s(character,"skill_effect_id");
        var details=new LinkedHashMap<String,Object>();details.put("effectCode",effect);
        var handler=activeSkills.get(effect);if(handler==null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"该角色没有可主动发动的本批技能");handler.apply(gameId,playerId,payload,details);
        int used=(int)n(clock,"skill_used");SkillUsageService.consume(store,gameId,playerId,used);
        facts.event(gameId,playerId,"CHARACTER_SKILL_USED","PLAYER",playerId,"CHARACTER",n(p,"initial_character_id"),"SUCCESS",null,null,details);
        details.put("skillEffectId",effect);details.put("skillName",s(character,"skill_name"));details.put("used",used+1);details.put("remainingUses",Math.max(0,(EngineCharacterRules.CHANCE.equals(effect)?2:1)-used-1));return details;
    }
    public List<String> categories(long game){return store.configs(game,ResourceKind.ITEM,false).stream().map(i->s(i,"item_category")).filter(c->c!=null && !c.isBlank()).distinct().sorted().toList();}
    private void night(long g,long p,Map<String,Object> body,Map<String,Object> out){out.put("extraTurnId",store.insert("INSERT INTO game_extra_turn_qualification(game_id,player_id,source_code,source_key,priority,status) VALUES(?,?,?,'YE_LING_ONCE',10,'QUEUED')",g,p,"CHARACTER_YE_LING_EXTRA_TURN_PENDING"));}
    private com.ariaplume.es.rule.check.entity.PendingGameCheck current(long g,long p){var check=pending.selectByIdForUpdate(pending.selectActiveByGameAndPlayer(g,p).getId());checks.validate(check);return check;}
    private void hongFang(long g,long p,Map<String,Object> body,Map<String,Object> out){out.putAll(serverDice.forceCurrentSix(current(g,p)));}
    private void chance(long g,long p,Map<String,Object> body,Map<String,Object> out){out.putAll(serverDice.addResultBonus(current(g,p),4,EngineCharacterRules.CHANCE));}
    private void orange(long g,long p,Map<String,Object> body,Map<String,Object> out){long quest=com.ariaplume.es.game.engine.pending.PendingParameters.positive(body,"questId");quests.accept(g,p,quest,true);out.put("questId",quest);}
    private void turbid(long g,long p,Map<String,Object> body,Map<String,Object> out){
        long id=com.ariaplume.es.game.engine.pending.PendingParameters.positive(body,"playerItemId");var owned=categoryTargets(g,p).stream().filter(i->n(i,"playerItemId")==id).findFirst().orElseThrow(()->new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED,"选定道具不属于本人或实卡状态不一致"));
        String category=body.get("targetCategory") instanceof String value?value:null;
        if(category==null || !categories(g).contains(category))throw new BusinessException(ErrorCode.PARAM_INVALID,"目标类别不属于本局合法类别");
        if(body.containsKey("originalCategory") && !Objects.equals(body.get("originalCategory"),owned.get("effectiveCategory")))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"道具当前类别已变化");
        long turn=n(store.clock(g,p),"personal_turn_no");itemState.save(g,p,"ITEM_CATEGORY_OVERRIDE","ITEM:"+id,Map.of("playerItemId",id,"category",category,"originalCategory",owned.get("effectiveCategory")),turn);
        out.put("playerItemId",id);out.put("originalCategory",owned.get("effectiveCategory"));out.put("effectiveCategory",category);out.put("expiresPersonalTurn",turn);
    }
    public void arrived(long game,long player,long from,long target){
        if(!EngineCharacterRules.XUN.equals(effect(store,game,player)) || !tag(store.config(game,ResourceKind.CELL,target),"WEATHER_FACTORY") || SkillUsageService.used(store,game,player)!=0)return;
        SkillUsageService.consume(store,game,player,0);
        int coins=rewardSettlement.grant(game,player,"COINS",4,"XUN_FIRST_WEATHER_FACTORY",Map.of("targetCellId",target)).adjusted().get("COINS");
        publicOperations.character(game,player,"FIRST_WEATHER_FACTORY",Map.of("fromCellId",from,"targetCellId",target,"coinsGranted",coins,"coinsAfter",n(store.player(game,player),"coins"),"presentationOrder",List.of("MOVEMENT","SKILL","GAIN")));
    }
    public void railwayUsed(long game,long player,long edge,int fare){
        if(fare!=0)return;int used=SkillUsageService.used(store,game,player);SkillUsageService.consume(store,game,player,used);
        facts.event(game,player,"CHARACTER_PASSIVE_USED","CHARACTER",n(store.player(game,player),"initial_character_id"),"RAILWAY",edge,"SUCCESS","FREE_RAILWAY_USES",1,Map.of("remainingUses",1-used,"coinCost",0,"speedCost",1));
    }
    public long comparisonScore(long game,long player,long raw){return raw-("CHARACTER_DAN_QING_WIN_TARGET_22_PRESTIGE".equals(effect(store,game,player))?2:0);}
    public void opening(long game,long player){
        var clock=store.clock(game,player);if(n(clock,"opening_processed")==1)return;
        if(n(clock,"personal_turn_no")!=1)throw new IllegalStateException("首回合开局技能记录缺失，禁止在额外回合补发");
        var p=store.player(game,player);if("CHARACTER_EQUATIONS_START_DRAW_ITEM_3_CHOOSE_1".equals(effect(store,game,player)))rewardSettlement.itemChoice(game,player,3,"OPENING_SKILL",n(p,"initial_character_id"));
        store.changed("UPDATE game_player_runtime SET opening_processed=1 WHERE player_id=? AND opening_processed=0",player);
    }
    public List<Map<String,Object>> categoryTargets(long game,long player){var out=new ArrayList<Map<String,Object>>();for(var owned:store.rows("SELECT i.* FROM player_item i JOIN game_item_card c ON c.id=i.item_card_id AND c.game_id=i.game_id AND c.item_id=i.item_id AND c.player_item_id=i.id AND c.owner_player_id=i.player_id AND c.card_status=i.location WHERE i.game_id=? AND i.player_id=? AND i.location IN('HAND','EQUIPPED') ORDER BY i.id",game,player))out.add(Map.of("playerItemId",n(owned,"id"),"itemId",n(owned,"item_id"),"gameItemCardId",n(owned,"item_card_id"),"location",s(owned,"location"),"effectiveCategory",itemState.category(game,player,owned)));return out;}
    public List<Map<String,Object>> capabilities(long game,long player){
        var p=store.player(game,player);var c=store.admitted(game,ResourceKind.CHARACTER,n(p,"initial_character_id"));String effect=s(c,"skill_effect_id"),reason=skillReasonCode(game,player);boolean active=Set.of("CHARACTER_HONG_FANG_SET_DICE_6","CHARACTER_YE_LING_EXTRA_TURN_PENDING",EngineCharacterRules.CHANCE,EngineCharacterRules.ORANGE,EngineCharacterRules.TURBID).contains(effect);
        Integer maximum=null;if(EngineCharacterRules.CHANCE.equals(effect)||EngineCharacterRules.EGG.equals(effect))maximum=2;else if(active||EngineCharacterRules.XUN.equals(effect))maximum=1;
        var view=new LinkedHashMap<String,Object>();view.put("skillEffectId",effect);view.put("skillName",s(c,"skill_name"));view.put("sourceType","CHARACTER");view.put("sourceId",n(c,"id"));view.put("activationType",active?"ACTIVE":EngineCharacterRules.BRIAN.equals(effect)?"FORCED_START":"PASSIVE");view.put("actionType",active?"USE_CHARACTER_SKILL":null);view.put("canExecute",reason==null);view.put("unavailableReasonCode",reason);view.put("unavailableReason",reason==null?null:reasonText(reason));view.put("maxUses",maximum);view.put("used",com.ariaplume.es.game.engine.skill.SkillUsageService.used(store,game,player));view.put("remainingUses",maximum==null?null:Integer.valueOf(Math.max(0,maximum-com.ariaplume.es.game.engine.skill.SkillUsageService.used(store,game,player))));
        var check=pending.selectActiveByGameAndPlayer(game,player);if(check!=null)view.put("check",Map.of("checkId",check.getId(),"authorizationRound",check.getAuthorizationRound(),"stateVersion",check.getStateVersion()));
        var offers=new ArrayList<Map<String,Object>>();if(EngineCharacterRules.ORANGE.equals(effect))for(var offer:store.rows("SELECT id,quest_id FROM player_quest_offer WHERE game_id=? AND player_id=0 ORDER BY slot_no,id",game))offers.add(Map.of("offerId",n(offer,"id"),"questId",n(offer,"quest_id")));
        view.put("targets",EngineCharacterRules.ORANGE.equals(effect)?offers:EngineCharacterRules.TURBID.equals(effect)?categoryTargets(game,player):List.of());view.put("categories",EngineCharacterRules.TURBID.equals(effect)?categories(game):List.of());return List.of(view);
    }
    public void startChoice(long game,long player){if(!EngineCharacterRules.BRIAN.equals(com.ariaplume.es.game.engine.skill.CharacterSkillHandler.effect(store,game,player)))return;var c=store.admitted(game,ResourceKind.CHARACTER,n(store.player(game,player),"initial_character_id"));var options=new ArrayList<Map<String,Object>>();for(String attr:com.ariaplume.es.game.engine.attribute.AttributeCalculator.KEYS)options.add(Map.of("cardId",options.size()+1L,"attributeType",attr.toUpperCase(Locale.ROOT),"ownValueBefore",n(c,"attr_"+attr),"ownValueAfter",n(c,"attr_"+attr)+1,"amount",1));long reward=rewards.enqueue(game,player,"CHARACTER_START","BRIAN_START",n(c,"id"),options);publicOperations.character(game,player,"START_CHOICE_REQUIRED",Map.of("rewardId",reward));}
    public void resolveStart(long game,long player,Map<String,Object> card){String attribute=s(card,"attributeType");if(!EngineCharacterRules.BRIAN.equals(com.ariaplume.es.game.engine.skill.CharacterSkillHandler.effect(store,game,player)) || !com.ariaplume.es.game.engine.attribute.AttributeCalculator.KEYS.contains(attribute.toLowerCase(Locale.ROOT)))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE);long turn=n(store.clock(game,player),"personal_turn_no");itemState.save(game,player,"BRIAN_ATTRIBUTE","TURN:"+turn,Map.of("attributeType",attribute,"amount",1),turn);facts.event(game,player,"EFFECT_APPLIED","CHARACTER",102L,"CHARACTER",102L,"SUCCESS","CHARACTER_ATTRIBUTE",1,card);if(Set.of("SPEED","SOCIAL").contains(attribute))facts.resource(game,player,attribute,1,"BRIAN_START",Map.of("personalTurnNo",turn));publicOperations.character(game,player,"START_CHOICE_APPLIED",Map.of("attributeType",attribute,"amount",1,"speedGranted","SPEED".equals(attribute)?1:0,"socialGranted","SOCIAL".equals(attribute)?1:0,"loadBonus","STRENGTH".equals(attribute)?1:0));}
    public void ensureOrganization(long game,long player){if(!EngineCharacterRules.BRIAN.equals(com.ariaplume.es.game.engine.skill.CharacterSkillHandler.effect(store,game,player)) || inventory.itemCount(game,player)<=inventory.capacity(game,player))return;long reward=rewards.enqueue(game,player,"FORCED_ORGANIZE","BRIAN_END",n(store.clock(game,player),"personal_turn_no"),inventory.organizeTargets(game,player));publicOperations.character(game,player,"END_ORGANIZE_REQUIRED",Map.of("rewardId",reward,"heldCount",inventory.itemCount(game,player),"loadCapacity",inventory.capacity(game,player)));}
    public static String effect(EngineStore store,long game,long player){return s(store.admitted(game,ResourceKind.CHARACTER,n(store.player(game,player),"initial_character_id")),"skill_effect_id");}
    public static int ownBonus(EngineStore store,long game,long player,String attribute){
        long turn=n(store.clock(game,player),"personal_turn_no");int result=0;
        for(var row:store.rows("SELECT payload_json FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code='BRIAN_ATTRIBUTE' AND status='ACTIVE' AND starts_personal_turn=? AND expires_personal_turn=?",game,player,turn,turn)){var data=object(row.get("payload_json"));if(attribute.equalsIgnoreCase(s(data,"attributeType")))result+=(int)n(data,"amount");}return result;
    }
    public static String category(EngineStore store,long game,long player,Map<String,Object> owned){
        long turn=n(store.clock(game,player),"personal_turn_no");var override=store.optional("SELECT payload_json FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code='ITEM_CATEGORY_OVERRIDE' AND source_key=? AND status='ACTIVE' AND starts_personal_turn<=? AND expires_personal_turn>=?",game,player,"ITEM_CATEGORY_OVERRIDE:ITEM:"+n(owned,"id"),turn,turn);
        return override==null?s(store.admitted(game,ResourceKind.ITEM,n(owned,"item_id")),"item_category"):s(object(override.get("payload_json")),"category");
    }
    public static int railwayCost(EngineStore store,long game,long player){return EngineCharacterRules.EGG.equals(effect(store,game,player)) && SkillUsageService.used(store,game,player)<2?0:1;}
}
