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
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.skill.SkillDispatcher characters;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.resource.EngineItemState itemState;
    private final EngineStore store;private final EngineFacts facts;private final EngineChecks checks;private final EngineQuests quests;
    private final com.ariaplume.es.game.engine.check.EngineBusinessChecks businesses;
    private final com.ariaplume.es.game.engine.map.EngineMapRules maps;
    public EngineMovementActions(EngineStore store,EngineFacts facts,EngineChecks checks,EngineQuests quests,com.ariaplume.es.game.engine.check.EngineBusinessChecks businesses,com.ariaplume.es.game.engine.map.EngineMapRules maps){this.store=store;this.facts=facts;this.checks=checks;this.quests=quests;this.businesses=businesses;this.maps=maps;}
    public List<Map<String,Object>> edges(long gameId,long playerId,boolean railway) {
        return maps.edges(gameId,playerId,railway);
    }
    public MovementResultVO move(long gameId,long playerId,long target,boolean railway) {
        var p=store.player(gameId,playerId);long from=n(p,"current_cell_id");
        var fromCell=store.config(gameId,ResourceKind.CELL,from);var to=store.config(gameId,ResourceKind.CELL,target);
        if(n(p,"is_connected")==0)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"玩家当前离线");
        var edge=edges(gameId,playerId,railway).stream().filter(e->n(e,"from_cell_id")==target || n(e,"to_cell_id")==target).findFirst()
                .orElseThrow(()->new BusinessException(ErrorCode.EDGE_NOT_PASSABLE,"该方向没有符合原地图条件的可通行道路"));
        var quote=railway?maps.railwayFare(gameId,playerId):null;
        int fare=railway?quote.coins():0;
        facts.resource(gameId,playerId,"SPEED",-1,railway?"RAILWAY":"MOVE",Map.of("fromCellId",from,"targetCellId",target));
        if(railway){
            facts.resource(gameId,playerId,"COINS",-fare,"RAILWAY_FARE",Map.of("fromCellId",from,"targetCellId",target,"fareSource",quote.source()));
            if("CHARACTER_FREE_RAILWAY".equals(quote.source()))characters.railwayUsed(gameId,playerId,n(edge,"id"),fare);
        }
        facts.position(gameId,playerId,target,railway?"RAILWAY":"MOVE",Map.of("edgeId",n(edge,"id")));
        if(railway && "CHARACTER_FREE_RAILWAY".equals(quote.source()))publicOperations.character(gameId,playerId,"FREE_RAILWAY",Map.of("fromCellId",from,"targetCellId",target,"costSpeed",1,"costCoins",0,"remainingUses",Math.max(0,2-com.ariaplume.es.game.engine.skill.SkillUsageService.used(store,gameId,playerId)),"presentationOrder",List.of("SKILL","MOVEMENT","COST")));
        var result=new MovementResultVO(from,s(fromCell,"cell_code"),s(fromCell,"cell_name"),target,s(to,"cell_code"),s(to,"cell_name"),target,s(to,"cell_code"),s(to,"cell_name"),1,(int)n(store.player(gameId,playerId),"current_speed_points"));
        result.setSettlement(fare,(int)n(store.player(gameId,playerId),"coins"),"MOVED",null);if(railway)result.setRailwayFareSource(quote.source());return result;
    }
    public boolean requiresDirection(long game,long player){return maps.forest(game,player);}
    // 彩虹音爆在准备判定时已扣费，续接只处理实际落点和到达事实。
    public Map<String,Object> rainbowJump(long game,long player,long target,long partner,long check){
        long from=n(store.player(game,player),"current_cell_id");
        if(!maps.gapTargets(game,player).contains(target))
            return Map.of("moved",false,"fromCellId",from,"targetCellId",target,"reason","GAP_TARGET_UNAVAILABLE");
        var details=Map.<String,Object>of("playerPartnerId",partner,"checkId",check);
        boolean moved=facts.position(game,player,target,"RAINBOW_SONIC_RAINBOOM_GAP_JUMP",details);
        return Map.of("moved",moved,"fromCellId",from,"targetCellId",target,"costSpeed",3);
    }
    public MovementResultVO staffJump(long game,long player,long target){
        long turn=n(store.clock(game,player),"personal_turn_no");
        if(!itemState.staffReady(game,player) || !maps.staffTargets(game,player).contains(target))throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.ACTION_NOT_AVAILABLE,"本回合未选用仍装备的法杖，或目标不是合法跨缝对岸");
        var p=store.player(game,player);var from=store.config(game,ResourceKind.CELL,n(p,"current_cell_id"));var to=store.config(game,ResourceKind.CELL,target);
        facts.resource(game,player,"SPEED",-4,"STAFF_GAP_MOVE",Map.of("fromCellId",n(p,"current_cell_id"),"targetCellId",target));facts.position(game,player,target,"STAFF_GAP_MOVE",Map.of());
        var result=new MovementResultVO(n(from,"id"),s(from,"cell_code"),s(from,"cell_name"),target,s(to,"cell_code"),s(to,"cell_name"),target,s(to,"cell_code"),s(to,"cell_name"),4,(int)n(store.player(game,player),"current_speed_points"));result.setSettlement(0,(int)n(p,"coins"),"MOVED",null);return result;
    }
    public Map<String,Object> work(long gameId,long playerId) {
        var p=store.player(gameId,playerId);var cell=store.config(gameId,ResourceKind.CELL,n(p,"current_cell_id"));
        return store.configs(gameId,ResourceKind.WORK,true).stream().filter(w->n(w,"cell_id")==n(p,"current_cell_id") || tag(cell,s(w,"required_cell_tag")))
                .sorted(Comparator.comparingLong(w->n(w,"id"))).findFirst().orElseThrow(()->new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"当前位置不是打工点"));
    }

}
