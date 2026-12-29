package com.ariaplume.es.game.engine.action;

import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.pending.PendingQueue;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 逐实卡时机策略；只有信物使用回合外例外，不放宽装备/其他行动。
@Service
public class EngineItemUseEligibility {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.ReviewRuntime modules;
    private enum Timing { OWN_MIDDLE, GLOBAL_IDLE_MIDDLE }
    // 新卡只扩精确策略表；公共模板不能擅自给其他卡授予回合外权限。
    private static final Map<Long,Timing> TIMING=Map.of(1029L,Timing.GLOBAL_IDLE_MIDDLE);
    private Timing policy(long item){return TIMING.getOrDefault(item,Timing.OWN_MIDDLE);}
    private final EngineStore store;private final EnginePartnerToken token;private final EngineThunderclouds clouds;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private PendingQueue rewards;
    @org.springframework.beans.factory.annotation.Autowired private EnginePaperPen paper;
    @org.springframework.beans.factory.annotation.Autowired private EngineItemState itemState;
    public EngineItemUseEligibility(EngineStore store,EnginePartnerToken token,EngineThunderclouds clouds){this.store=store;this.token=token;this.clouds=clouds;}
    public Map<String,Object> owned(long game,long player,long id){
        return store.optional("SELECT i.* FROM player_item i JOIN game_item_card c ON c.id=i.item_card_id AND c.game_id=i.game_id AND c.item_id=i.item_id AND c.owner_player_id=i.player_id AND c.player_item_id=i.id AND c.card_status=i.location WHERE i.game_id=? AND i.player_id=? AND i.id=? AND i.location IN('HAND','EQUIPPED')",game,player,id);
    }
    private String timing(long game,long player,boolean outOfTurn){
        var state=store.state(game);var p=store.player(game,player);
        if(!"RUNNING".equals(s(store.one("SELECT status FROM game_session WHERE id=?",game),"status")))return "GAME_FINISHED";
        if(s(state,"paused_reason")!=null)return "GAME_PAUSED";
        if(!"MIDDLE".equals(s(state,"phase")))return "MIDDLE_REQUIRED";
        if(n(p,"is_connected")!=1)return "PLAYER_OFFLINE";
        String block=modules.actionBlock(game,player,"USE_ITEM",state);if(block!=null)return block;
        if(modules.foreignCheck(game,player))return "COORDINATED_CHECK_PENDING";
        if(!outOfTurn && n(state,"current_player_id")!=player)return "NOT_YOUR_TURN";
        if(rewards.head(game)!=null)return "REWARD_PENDING";
        if(!store.rows(outOfTurn?"SELECT id FROM pending_game_check WHERE game_id=? AND status='WAITING_ROLL'":"SELECT id FROM pending_game_check WHERE game_id=? AND player_id="+player+" AND status='WAITING_ROLL'",game).isEmpty())return "CHECK_ROLL_PENDING";
        if(!store.rows("SELECT id FROM game_theft WHERE game_id=? AND status IN('CHECKING','SELECTING','REWARD_PENDING')",game).isEmpty())return "THEFT_PENDING";
        return null;
    }
    public String reason(long game,long player,Map<String,Object> owned){
        if(owned==null)return "ITEM_INSTANCE_NOT_AVAILABLE";
        Map<String,Object> config;try{config=store.admitted(game,ResourceKind.ITEM,n(owned,"item_id"));}catch(BusinessException e){return "ITEM_NOT_ADMITTED";}
        if(!"HAND".equals(s(owned,"location")))return "HAND_REQUIRED";
        if("EQUIPMENT".equals(s(config,"item_type")))return "USE_EQUIPMENT_ACTION";
        long id=n(config,"id");if(id==1035)return "USE_SOUND_SYSTEM_REQUIRED";if(id==1036)return "BOSS_USE_HARMONY_REQUIRED";if(id==1039)return "SELL_RELIC_REQUIRED";if(!EngineItemRules.usable(config))return id==1021?"THEFT_PENALTY_ONLY":"SELL_TRIGGER_ONLY";
        String reason=timing(game,player,policy(id)==Timing.GLOBAL_IDLE_MIDDLE);if(reason!=null)return reason;
        if(id==1029 && token.candidates(game).isEmpty())return "TOKEN_NO_ELIGIBLE_PARTNER";
        if(id==1022 && paper.targets(game,player).stream().noneMatch(t->Boolean.TRUE.equals(t.get("canExecute"))))return "NO_LEGAL_TARGET";
        return null;
    }
    public Map<String,Object> view(long game,long player,Map<String,Object> item){
        var real=owned(game,player,n(item,"id"));String code=reason(game,player,real);var out=new LinkedHashMap<String,Object>();
        String playCode=playReason(game,player,real);
        out.put("playerItemId",n(item,"id"));out.put("itemId",n(item,"item_id"));out.put("canUse",code==null);out.put("unavailableReasonCode",code);out.put("unavailableReason",code==null?null:"当前不可使用："+code);out.put("allowedOutOfTurn",policy(n(item,"item_id"))==Timing.GLOBAL_IDLE_MIDDLE);
        out.put("canPlay",playCode==null);out.put("playUnavailableReasonCode",playCode);
        out.put("timingPolicy",policy(n(item,"item_id")).name());
        out.put("targetCells",code==null && n(item,"item_id")==1024?clouds.targets(game):List.of());
        out.put("tokenCandidates",code==null && n(item,"item_id")==1029?token.candidates(game):List.of());return out;
    }
    private String playReason(long game,long player,Map<String,Object> item){
        if(item==null)return "ITEM_INSTANCE_NOT_AVAILABLE";
        var c=store.admitted(game,ResourceKind.ITEM,n(item,"item_id"));
        if(!"EQUIPMENT".equals(s(c,"item_type")))return reason(game,player,item);
        String code=timing(game,player,false);if(code!=null)return code;
        if(!"HAND".equals(s(item,"location")))return "HAND_REQUIRED";
        boolean full=store.rows("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND location='EQUIPPED'",game,player).size()>=2;
        if(full && !store.rows("SELECT id FROM game_phase_execution WHERE game_id=? AND player_id=? AND personal_turn_no=? AND effect_code='UNEQUIP_MANUAL'",game,player,n(store.clock(game,player),"personal_turn_no")).isEmpty())return "UNEQUIP_LIMIT_USED";
        return itemState.equipAvailability(game,player,n(item,"id"));
    }

    public boolean tokenRequest(long game,long player,String action,Map<String,Object> payload){
        if(!Set.of("USE_ITEM","PLAY_ITEM").contains(action) || !(payload.get("playerItemId") instanceof Integer || payload.get("playerItemId") instanceof Long))return false;
        var item=owned(game,player,n(payload,"playerItemId"));return item!=null && policy(n(item,"item_id"))==Timing.GLOBAL_IDLE_MIDDLE && reason(game,player,item)==null;
    }
    public void require(long game,long player,String action,Map<String,Object> payload){
        long id=com.ariaplume.es.game.engine.pending.PendingParameters.positive(payload,"playerItemId");var item=owned(game,player,id);
        if(item!=null && "PLAY_ITEM".equals(action) && "EQUIPMENT".equals(s(store.admitted(game,ResourceKind.ITEM,n(item,"item_id")),"item_type"))){
            String code=playReason(game,player,item);if(code==null)return;throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,code);
        }
        String code=reason(game,player,item);if(code!=null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,code);
        if(Set.of(1003L,1004L,1005L,1012L,1016L,1017L,1031L).contains(n(item,"item_id")) && !payload.keySet().equals(Set.of("playerItemId")))throw new BusinessException(ErrorCode.PARAM_INVALID,"普通主动用卡只接收本人道具实例");
    }
}
