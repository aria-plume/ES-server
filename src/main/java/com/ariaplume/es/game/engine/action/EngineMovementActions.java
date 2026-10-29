package com.ariaplume.es.game.engine.action;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.check.EngineChecks;
import com.ariaplume.es.game.engine.quest.EngineQuests;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.vo.*;
import com.ariaplume.es.work.vo.WorkResultVO;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EngineMovementActions {
    private final EngineStore store;private final EngineFacts facts;private final EngineChecks checks;private final EngineQuests quests;
    private final com.ariaplume.es.game.engine.check.EngineBusinessChecks businesses;
    public EngineMovementActions(EngineStore store,EngineFacts facts,EngineChecks checks,EngineQuests quests,com.ariaplume.es.game.engine.check.EngineBusinessChecks businesses){this.store=store;this.facts=facts;this.checks=checks;this.quests=quests;this.businesses=businesses;}
    public List<Map<String,Object>> edges(long gameId,long playerId,boolean railway) {
        long cell=n(store.player(gameId,playerId),"current_cell_id");
        return store.configs(gameId,ResourceKind.EDGE,true).stream().filter(e->(n(e,"from_cell_id")==cell || n(e,"to_cell_id")==cell)
                && (railway?"RAILWAY":"NORMAL").equals(s(e,"edge_type")) && n(e,"passable")==1).toList();
    }
    public MovementResultVO move(long gameId,long playerId,long target,boolean railway) {
        var p=store.player(gameId,playerId);long from=n(p,"current_cell_id");
        var fromCell=store.config(gameId,ResourceKind.CELL,from);var to=store.admitted(gameId,ResourceKind.CELL,target);
        var edge=edges(gameId,playerId,railway).stream().filter(e->n(e,"from_cell_id")==target || n(e,"to_cell_id")==target).findFirst()
                .orElseThrow(()->new BusinessException(ErrorCode.EDGE_NOT_PASSABLE,"该方向无本批开放的可通行道路"));
        if(edge.get("required_item_id")!=null && store.rows("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND item_id=? AND location IN('HAND','EQUIPPED')",gameId,playerId,n(edge,"required_item_id")).isEmpty())throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"缺少通行道具");
        if(railway && (!tag(fromCell,"STATION") || !tag(to,"STATION")))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"铁路两端必须是车站");
        facts.resource(gameId,playerId,"SPEED",-1,railway?"RAILWAY":"MOVE",Map.of("fromCellId",from,"targetCellId",target));
        if(railway)facts.resource(gameId,playerId,"COINS",-1,"RAILWAY_FARE",Map.of("fromCellId",from,"targetCellId",target));
        facts.position(gameId,playerId,target,railway?"RAILWAY":"MOVE",Map.of("edgeId",n(edge,"id")));
        return new MovementResultVO(from,s(fromCell,"cell_code"),s(fromCell,"cell_name"),target,s(to,"cell_code"),s(to,"cell_name"),target,s(to,"cell_code"),s(to,"cell_name"),1,(int)n(store.player(gameId,playerId),"current_speed_points"));
    }
    public Map<String,Object> work(long gameId,long playerId) {
        var p=store.player(gameId,playerId);var cell=store.config(gameId,ResourceKind.CELL,n(p,"current_cell_id"));
        return store.configs(gameId,ResourceKind.WORK,true).stream().filter(w->n(w,"cell_id")==n(p,"current_cell_id") || tag(cell,s(w,"required_cell_tag")))
                .sorted(Comparator.comparingLong(w->n(w,"id"))).findFirst().orElseThrow(()->new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"当前位置不是打工点"));
    }
    public WorkResultVO doWork(long gameId,long playerId,String attribute) {
        var rule=businesses.workRule(gameId,playerId,attribute);
        facts.resource(gameId,playerId,"SOCIAL",-(int)n(rule,"social_cost"),"WORK_COST",Map.of("workId",n(rule,"id")));
        var check=checks.automatic(gameId,playerId,attribute,(int)n(rule,"difficulty"),"WORK");
        return businesses.settleWork(gameId,playerId,rule,check,null);
    }
}
