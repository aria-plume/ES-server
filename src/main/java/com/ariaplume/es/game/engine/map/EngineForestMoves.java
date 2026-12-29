package com.ariaplume.es.game.engine.map;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.EngineFacts;
import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.vo.MovementResultVO;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import org.springframework.stereotype.Service;

import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static com.ariaplume.es.history.constant.GameEventTypes.*;

// 只负责方向快照与实际落点；费用、待骰和重投仍由现有原子行动链管理。
@Service
public class EngineForestMoves {
    private final EngineStore store;
    private final EngineMapRules maps;
    private final EngineFacts facts;
    public EngineForestMoves(EngineStore store,EngineMapRules maps,EngineFacts facts){this.store=store;this.maps=maps;this.facts=facts;}

    public Map<String,Object> preparation(long game,long player,long target){
        var p=store.player(game,player);long from=n(p,"current_cell_id");
        if(!maps.forest(game,player))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"出发格不是森林");
        if(n(p,"is_connected")==0)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"玩家当前离线");
        if(maps.edges(game,player,false).stream().noneMatch(e->n(e,"from_cell_id")==target || n(e,"to_cell_id")==target))throw new BusinessException(ErrorCode.EDGE_NOT_PASSABLE,"所选目标不是合法普通移动邻格");
        var source=store.config(game,ResourceKind.CELL,from);var requested=store.config(game,ResourceKind.CELL,target);
        for(var c:List.of(source,requested))if(!(c.get("q") instanceof Number) || !(c.get("r") instanceof Number))throw new BusinessException(ErrorCode.MAP_DATA_INVALID,"森林移动缺少QR坐标");
        var data=new LinkedHashMap<String,Object>();data.put("fromCellId",from);data.put("requestedTargetCellId",target);
        data.put("fromQ",n(source,"q"));data.put("fromR",n(source,"r"));data.put("targetQ",n(requested,"q"));data.put("targetR",n(requested,"r"));
        data.put("directionIndex",HexDirections.direction((int)(n(requested,"q")-n(source,"q")),(int)(n(requested,"r")-n(source,"r"))));
        data.put("costSpeed",1);data.put("costCoins",0);return data;
    }

    public boolean validSnapshot(PendingGameCheck c,Map<String,Object> data){
        for(String key:List.of("fromCellId","requestedTargetCellId","fromQ","fromR","targetQ","targetR","directionIndex","costSpeed","costCoins"))if(!(data.get(key) instanceof Number))return false;
        long direction=n(data,"directionIndex");if(direction<0 || direction>5 || n(data,"costSpeed")!=1 || n(data,"costCoins")!=0 || n(data,"fromCellId")==n(data,"requestedTargetCellId"))return false;
        if(!Objects.equals(c.getQuestPointCellId(),n(data,"fromCellId")) || !Objects.equals(c.getBusinessSourceId(),n(data,"fromCellId")))return false;
        try{return HexDirections.direction((int)(n(data,"targetQ")-n(data,"fromQ")),(int)(n(data,"targetR")-n(data,"fromR")))==direction;}
        catch(BusinessException invalid){return false;}
    }

    public boolean contextValid(PendingGameCheck c){
        var d=object(c.getPreparationJson());
        var cells=store.configs(c.getGameId(),ResourceKind.CELL,true);
        var from=cells.stream().filter(x->n(x,"id")==n(d,"fromCellId")).findFirst().orElse(null);
        var target=cells.stream().filter(x->n(x,"id")==n(d,"requestedTargetCellId")).findFirst().orElse(null);
        return from!=null && target!=null && tag(from,"MAZE") && n(from,"q")==n(d,"fromQ") && n(from,"r")==n(d,"fromR") && n(target,"q")==n(d,"targetQ") && n(target,"r")==n(d,"targetR");
    }

    public MovementResultVO finish(PendingGameCheck c,int effectiveDice,boolean fallback){
        long game=c.getGameId(),player=c.getPlayerId();var d=object(c.getPreparationJson());long from=n(d,"fromCellId"),requested=n(d,"requestedTargetCellId");
        int[] offset=HexDirections.offset((int)n(d,"directionIndex"),effectiveDice);
        var actual=store.configs(game,ResourceKind.CELL,true).stream().filter(x->n(x,"q")==n(d,"fromQ")+offset[0] && n(x,"r")==n(d,"fromR")+offset[1]).findFirst().orElse(null);
        String reason=actual==null?"NO_CELL":maps.forestDestinationReason(game,player,from,n(actual,"id"));
        long destination=reason==null?n(actual,"id"):from;
        var audit=new LinkedHashMap<String,Object>();audit.put("checkId",c.getId());audit.put("submittedDice",c.getSubmittedDice());audit.put("effectiveDice",effectiveDice);
        audit.put("authorizationRound",c.getAuthorizationRound());audit.put("fallbackUsed",fallback);audit.put("preparation",d);
        audit.put("actualTargetCellId",destination);audit.put("stayReason",reason);
        facts.event(game,player,FOREST_DIRECTION_ROLLED,"PENDING_CHECK",c.getId(),"MOVEMENT",c.getId(),"ROLLED","DICE",effectiveDice,audit);
        if(destination!=from)facts.position(game,player,destination,"FOREST_MOVE",audit);
        facts.event(game,player,FOREST_MOVE_RESOLVED,"PENDING_CHECK",c.getId(),"MOVEMENT",c.getId(),reason==null?"MOVED":"STAYED",null,null,audit);
        var source=store.config(game,ResourceKind.CELL,from);var asked=store.config(game,ResourceKind.CELL,requested);var end=store.config(game,ResourceKind.CELL,destination);var p=store.player(game,player);
        var result=new MovementResultVO(from,s(source,"cell_code"),s(source,"cell_name"),requested,s(asked,"cell_code"),s(asked,"cell_name"),destination,s(end,"cell_code"),s(end,"cell_name"),1,(int)n(p,"current_speed_points"));
        result.setSettlement(0,(int)n(p,"coins"),reason==null?"MOVED":"STAYED",reason);return result;
    }
}
