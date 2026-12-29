package com.ariaplume.es.game.engine.check;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import org.springframework.stereotype.Service;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 业务快照保持不变；出点轮次和历史复用待判定的持久化 JSON，与原事务一起提交。
@Service
public class EngineServerDice {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EnginePendingVersions versions;
    public static final String PROTOCOL="SERVER_DICE_V1";
    private final EngineStore store;private final EngineFacts facts;
    private final SecureRandom random=new SecureRandom();
    public EngineServerDice(EngineStore store,EngineFacts facts){this.store=store;this.facts=facts;}
    public static boolean enabled(PendingGameCheck c){
        if(c==null || c.getPreparationJson()==null)return false;
        try{var data=object(c.getPreparationJson());return data!=null && PROTOCOL.equals(s(data,"diceProtocol"));}
        catch(RuntimeException malformed){return false;}
    }
    public static Map<String,Object> state(PendingGameCheck c){return enabled(c) && object(c.getPreparationJson()).get("serverDice") instanceof Map<?,?> d?object(d):Map.of();}
    public static Map<String,Object> current(PendingGameCheck c){return state(c).get("current") instanceof Map<?,?> d?object(d):Map.of();}
    public static String damage(PendingGameCheck c){
        if(!enabled(c))return null;
        var d=state(c);String phase=s(d,"phase");
        if(!Set.of("WAITING_DRAW","ROLLED","COMPLETED").contains(Objects.toString(phase,"")) || !(d.get("rolls") instanceof List<?>))return "SERVER_DICE_SNAPSHOT_INVALID";
        var rolls=(List<?>)d.get("rolls");int round=c.getAuthorizationRound()==null?-1:c.getAuthorizationRound();
        if(round<0 || rolls.size()!=("WAITING_DRAW".equals(phase)?round:round+1))return "SERVER_DICE_SNAPSHOT_INVALID";
        for(int i=0;i<rolls.size();i++){
            if(!(rolls.get(i) instanceof Map<?,?> row))return "SERVER_DICE_SNAPSHOT_INVALID";
            var history=object(row);
            if(history.containsKey("skillBonus") && (!(history.get("skillBonus") instanceof Number) || !Set.of(4L,8L).contains(n(history,"skillBonus")) || !com.ariaplume.es.game.engine.resource.EngineCharacterRules.CHANCE.equals(s(history,"skillEffectSource"))))return "SERVER_DICE_SNAPSHOT_INVALID";
            for(String key:List.of("rawDice","effectiveDice","authorizationRound"))if(!(history.get(key) instanceof Number))return "SERVER_DICE_SNAPSHOT_INVALID";
            if(n(history,"authorizationRound")!=i || n(history,"rawDice")<1 || n(history,"rawDice")>6 || n(history,"effectiveDice")<1 || n(history,"effectiveDice")>6 || !(history.get("generatedAt") instanceof String))return "SERVER_DICE_SNAPSHOT_INVALID";
        }
        var point=current(c);
        if("WAITING_DRAW".equals(phase))return point.isEmpty()?null:"SERVER_DICE_SNAPSHOT_INVALID";
        for(String key:List.of("rawDice","effectiveDice","authorizationRound"))if(!(point.get(key) instanceof Number))return "SERVER_DICE_SNAPSHOT_INVALID";
        if(n(point,"rawDice")<1 || n(point,"rawDice")>6 || n(point,"effectiveDice")<1 || n(point,"effectiveDice")>6 || !Objects.equals(c.getAuthorizationRound(),(int)n(point,"authorizationRound")))return "SERVER_DICE_SNAPSHOT_INVALID";
        if(!point.equals(rolls.get(rolls.size()-1)))return "SERVER_DICE_SNAPSHOT_INVALID";
        return null;
    }
    public void begin(PendingGameCheck c){
        initialize(c);draw(c,false);
    }
    public void initialize(PendingGameCheck c){
        var data=new LinkedHashMap<>(object(c.getPreparationJson()));data.put("diceProtocol",PROTOCOL);
        data.put("serverDice",Map.of("phase","WAITING_DRAW","rolls",List.of()));save(c,data);
    }
    public boolean draw(PendingGameCheck c,boolean advanceVersion){
        if(!enabled(c))throw new BusinessException(ErrorCode.CHECK_PROTOCOL_MISMATCH,"该判定使用客户端投骰旧协议");
        if(damage(c)!=null)throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT,"服务端出点记录损坏");
        if(!"WAITING_DRAW".equals(s(state(c),"phase")))return false;
        if(advanceVersion)c.setStateVersion(versions.increment(c.getGameId(),c.getId()));
        int raw=random.nextInt(6)+1;Integer fixed=c.getDiceOverride();
        var point=new LinkedHashMap<String,Object>();point.put("authorizationRound",c.getAuthorizationRound());point.put("rawDice",raw);point.put("effectiveDice",fixed==null?raw:fixed);
        point.put("fixedEffectSource",fixed==null?null:"PREPARED_OVERRIDE");point.put("fixedEffectId",null);
        point.put("generatedAt",LocalDateTime.now().toString());point.put("origin",com.ariaplume.es.history.service.GameOperationEventScope.current().origin());
        var data=new LinkedHashMap<>(object(c.getPreparationJson()));var d=new LinkedHashMap<>(state(c));
        var rolls=new ArrayList<Object>((List<?>)d.get("rolls"));rolls.add(point);d.put("rolls",rolls);d.put("current",point);d.put("phase","ROLLED");data.put("serverDice",d);save(c,data);
        facts.event(c.getGameId(),c.getPlayerId(),"CHECK_DICE_GENERATED","PENDING_CHECK",c.getId(),"CHECK",c.getId(),"ROLLED","DICE",(int)n(point,"effectiveDice"),point);return true;
    }
    public void invalidate(PendingGameCheck c){
        if(!enabled(c))return;
        var data=new LinkedHashMap<>(object(c.getPreparationJson()));var d=new LinkedHashMap<>(state(c));d.remove("current");d.put("phase","WAITING_DRAW");data.put("serverDice",d);save(c,data);
    }
    // 仅修改当前轮有效点；原始骰点、生成身份、期限和业务快照不变，历史出点事件不重写。
    public Map<String,Object> forceCurrentSix(PendingGameCheck c){
        if(!enabled(c) || damage(c)!=null || !"WAITING_ROLL".equals(c.getStatus()) || !"ROLLED".equals(s(state(c),"phase")))throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT,"当前不是有效的已出点待确认状态");
        var point=new LinkedHashMap<>(current(c));var details=new LinkedHashMap<String,Object>();details.put("checkId",c.getId());details.put("authorizationRound",c.getAuthorizationRound());details.put("rawDice",point.get("rawDice"));details.put("beforeEffectiveDice",point.get("effectiveDice"));details.put("previousFixedEffectSource",point.get("fixedEffectSource"));details.put("previousFixedEffectId",point.get("fixedEffectId"));details.put("effectiveDice",6);
        point.put("effectiveDice",6);point.put("fixedEffectSource","CHARACTER_HONG_FANG_SET_DICE_6");point.put("fixedEffectId",null);
        var data=new LinkedHashMap<>(object(c.getPreparationJson()));var dice=new LinkedHashMap<>(state(c));var rolls=new ArrayList<Object>((List<?>)dice.get("rolls"));rolls.set(rolls.size()-1,point);dice.put("rolls",rolls);dice.put("current",point);data.put("serverDice",dice);save(c,data);return details;
    }
    // 加在本轮最终数值，不伪造1～6原骰；仅森林将方向采用值封顶6。
    public Map<String,Object> addResultBonus(PendingGameCheck c,int amount,String source){
        if(!enabled(c) || damage(c)!=null || !"WAITING_ROLL".equals(c.getStatus()) || !"ROLLED".equals(s(state(c),"phase")))throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
        var point=new LinkedHashMap<>(current(c));int bonus=Math.addExact((int)n(point,"skillBonus"),amount);if(amount!=4 || bonus>8)throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
        point.put("skillBonus",bonus);point.put("skillEffectSource",source);
        if(Set.of("FOREST_MOVE","TRIAL_ATTRIBUTE").contains(c.getBusinessType()))point.put("directionDice",Math.min(6,(int)n(point,"effectiveDice")+bonus));
        else point.put("finalValuePreview",Math.addExact(c.getAttributeValue()+c.getModifier()+(int)n(point,"effectiveDice"),bonus));
        var data=new LinkedHashMap<>(object(c.getPreparationJson()));var d=new LinkedHashMap<>(state(c));var rolls=new ArrayList<Object>((List<?>)d.get("rolls"));rolls.set(rolls.size()-1,point);d.put("rolls",rolls);d.put("current",point);data.put("serverDice",d);save(c,data);
        var result=new LinkedHashMap<String,Object>();result.put("checkId",c.getId());result.put("authorizationRound",c.getAuthorizationRound());result.put("amount",amount);result.put("skillBonus",bonus);result.put("rawDice",point.get("rawDice"));result.put("effectiveDice",point.get("effectiveDice"));if(point.containsKey("directionDice"))result.put("directionDice",point.get("directionDice"));if(point.containsKey("finalValuePreview"))result.put("finalValuePreview",point.get("finalValuePreview"));return result;
    }
    public void completed(PendingGameCheck c){
        if(!enabled(c))return;
        var data=new LinkedHashMap<>(object(c.getPreparationJson()));var d=new LinkedHashMap<>(state(c));d.put("phase","COMPLETED");data.put("serverDice",d);save(c,data);
    }
    public int fallback(PendingGameCheck c){if(enabled(c)){draw(c,false);return (int)n(current(c),"rawDice");}return random.nextInt(6)+1;}
    public static int skillBonus(PendingGameCheck c){return enabled(c)?(int)n(current(c),"skillBonus"):0;}
    public static int effective(PendingGameCheck c,int raw){int value=enabled(c)?(int)n(current(c),"effectiveDice"):c.getDiceOverride()==null?raw:c.getDiceOverride();return Set.of("FOREST_MOVE","TRIAL_ATTRIBUTE").contains(c.getBusinessType())?Math.min(6,value+skillBonus(c)):value;}
    private void save(PendingGameCheck c,Map<String,Object> data){
        String encoded=json(data);store.changed("UPDATE pending_game_check SET preparation_json=?,state_version=?,updated_at=NOW() WHERE id=? AND game_id=? AND status='WAITING_ROLL'",encoded,c.getStateVersion(),c.getId(),c.getGameId());c.setPreparationJson(encoded);
    }
}
