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
        var data=new LinkedHashMap<>(object(c.getPreparationJson()));data.put("diceProtocol",PROTOCOL);
        data.put("serverDice",Map.of("phase","WAITING_DRAW","rolls",List.of()));save(c,data);draw(c,false);
    }
    public boolean draw(PendingGameCheck c,boolean advanceVersion){
        if(!enabled(c))throw new BusinessException(ErrorCode.CHECK_PROTOCOL_MISMATCH,"该判定使用客户端投骰旧协议");
        if(damage(c)!=null)throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT,"服务端出点记录损坏");
        if(!"WAITING_DRAW".equals(s(state(c),"phase")))return false;
        if(advanceVersion){long old=c.getStateVersion();store.changed("UPDATE game_session SET state_version=state_version+1 WHERE id=? AND state_version=?",c.getGameId(),old);c.setStateVersion(old+1);}
        int raw=random.nextInt(6)+1;Integer fixed=c.getDiceOverride();Object effectId=null;
        // 后发动的红方效果属于下一次真实投掷，不回写此前已出的点或普通属性快照。
        var effect=store.optional("SELECT id FROM game_runtime_effect WHERE game_id=? AND player_id=? AND source_code='HONG_FANG_NEXT_CHECK' AND status='ACTIVE' ORDER BY id LIMIT 1",c.getGameId(),c.getPlayerId());
        if(effect!=null){effectId=n(effect,"id");store.changed("UPDATE game_runtime_effect SET status='CONSUMED' WHERE id=? AND status='ACTIVE'",effectId);fixed=6;}
        var point=new LinkedHashMap<String,Object>();point.put("authorizationRound",c.getAuthorizationRound());point.put("rawDice",raw);point.put("effectiveDice",fixed==null?raw:fixed);
        point.put("fixedEffectSource",fixed==null?null:effect==null?"PREPARED_OVERRIDE":"HONG_FANG_NEXT_CHECK");point.put("fixedEffectId",effectId);
        point.put("generatedAt",LocalDateTime.now().toString());point.put("origin",com.ariaplume.es.history.service.GameOperationEventScope.current().origin());
        var data=new LinkedHashMap<>(object(c.getPreparationJson()));var d=new LinkedHashMap<>(state(c));
        var rolls=new ArrayList<Object>((List<?>)d.get("rolls"));rolls.add(point);d.put("rolls",rolls);d.put("current",point);d.put("phase","ROLLED");data.put("serverDice",d);save(c,data);
        facts.event(c.getGameId(),c.getPlayerId(),"CHECK_DICE_GENERATED","PENDING_CHECK",c.getId(),"CHECK",c.getId(),"ROLLED","DICE",(int)n(point,"effectiveDice"),point);return true;
    }
    public void invalidate(PendingGameCheck c){
        if(!enabled(c))return;
        var data=new LinkedHashMap<>(object(c.getPreparationJson()));var d=new LinkedHashMap<>(state(c));d.remove("current");d.put("phase","WAITING_DRAW");data.put("serverDice",d);save(c,data);
    }
    public void completed(PendingGameCheck c){
        if(!enabled(c))return;
        var data=new LinkedHashMap<>(object(c.getPreparationJson()));var d=new LinkedHashMap<>(state(c));d.put("phase","COMPLETED");data.put("serverDice",d);save(c,data);
    }
    public int fallback(PendingGameCheck c){if(enabled(c)){draw(c,false);return (int)n(current(c),"rawDice");}return random.nextInt(6)+1;}
    public static int effective(PendingGameCheck c,int raw){return enabled(c)?(int)n(current(c),"effectiveDice"):c.getDiceOverride()==null?raw:c.getDiceOverride();}
    private void save(PendingGameCheck c,Map<String,Object> data){
        String encoded=json(data);store.changed("UPDATE pending_game_check SET preparation_json=?,state_version=?,updated_at=NOW() WHERE id=? AND game_id=? AND status='WAITING_ROLL'",encoded,c.getStateVersion(),c.getId(),c.getGameId());c.setPreparationJson(encoded);
    }
}
