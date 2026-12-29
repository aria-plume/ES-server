package com.ariaplume.es.game.engine.map;

import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.game.engine.RuntimeRestrictions;
import com.ariaplume.es.game.engine.skill.SkillContext;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.ariaplume.es.game.engine.EngineStore.n;
import static com.ariaplume.es.game.engine.EngineStore.s;

// 薄适配：公共地图上的普通/铁路资格共用判断，保留既有动态封锁和距离服务。
@Service
public class EngineMapRules {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineRailwayRelief relief;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private RuntimeRestrictions restrictions;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.skill.SkillDispatcher skills;
    private final EngineStore store;
    private final com.ariaplume.es.map.service.MapDistanceService distances;
    private final com.ariaplume.es.game.mapper.GameSessionMapper sessions;
    private final com.ariaplume.es.game.mapper.GamePlayerMapper players;
    private final com.ariaplume.es.map.service.MapCellBlockService blocks;

    public EngineMapRules(EngineStore store,com.ariaplume.es.map.service.MapDistanceService distances,
            com.ariaplume.es.game.mapper.GameSessionMapper sessions,
            com.ariaplume.es.game.mapper.GamePlayerMapper players,
            com.ariaplume.es.map.service.MapCellBlockService blocks) {
        this.store = store;
        this.distances = distances;
        this.sessions=sessions;this.players=players;this.blocks=blocks;
    }

    public List<Map<String, Object>> edges(long game, long player, boolean railway) {
        long from = n(store.player(game, player), "current_cell_id");
        var cells = new HashMap<Long, Map<String, Object>>();
        for (var cell : store.configs(game, ResourceKind.CELL, true)) {
            cells.put(n(cell, "id"), cell);
        }
        var source = cells.get(from);
        if (source == null || (railway && !hasTag(source, "STATION"))) return List.of();
        var session=sessions.selectById(game);var owner=players.selectById(player);
        var result = new ArrayList<Map<String, Object>>();
        for (var edge : store.configs(game, ResourceKind.EDGE, true)) {
            long first = n(edge, "from_cell_id"), second = n(edge, "to_cell_id");
            if (first == second || (first != from && second != from)) continue;
            long target = first == from ? second : first;
            var destination = cells.get(target);
            if (destination == null || blocks.isCellBlockedForPlayer(session,owner,target) || restrictions.blocks(game,player,target)) continue;
            if(railway) {
                if (!"STATION_ROUTE".equals(s(edge,"edge_type")) || !hasTag(destination,"STATION"))continue;
            } else if(ordinaryReason(game,player,edge)!=null)continue;
            result.add(edge);
        }
        return result;
    }

    public int railwayCoinCost(long game, long player) {
        return railwayFare(game,player).coins();
    }
    public EngineRailwayRelief.Fare railwayFare(long game,long player){return relief.quote(game,player);}

    // cellCode字母前缀沿用公开地图地块身份；普通道路搜索不受剩余行动/社交影响。
    public List<Map<String,Object>> ordinaryRegion(long game,long player){
        var all=store.configs(game,ResourceKind.CELL,true);long from=n(store.player(game,player),"current_cell_id");
        var byId=new HashMap<Long,Map<String,Object>>();all.forEach(c->byId.put(n(c,"id"),c));
        var start=byId.get(from);String region=start==null?null:board(s(start,"cell_code"));
        if(region==null)return List.of();
        var session=sessions.selectById(game);var owner=players.selectById(player);
        var adjacency=new HashMap<Long,List<Long>>();
        for(var edge:store.configs(game,ResourceKind.EDGE,true)){
            if("GAP".equals(s(edge,"edge_type")) || "GAP_JUMP".equals(s(edge,"required_ability")) || ordinaryReason(game,player,edge)!=null)continue;
            long a=n(edge,"from_cell_id"),b=n(edge,"to_cell_id");
            if(!byId.containsKey(a) || !byId.containsKey(b) || !region.equals(board(s(byId.get(a),"cell_code"))) || !region.equals(board(s(byId.get(b),"cell_code"))))continue;
            adjacency.computeIfAbsent(a,k->new ArrayList<>()).add(b);adjacency.computeIfAbsent(b,k->new ArrayList<>()).add(a);
        }
        var seen=new java.util.LinkedHashSet<Long>();var queue=new java.util.ArrayDeque<Long>();seen.add(from);queue.add(from);
        while(!queue.isEmpty())for(long next:adjacency.getOrDefault(queue.remove(),List.of()))if(!seen.contains(next) && !blocks.isCellBlockedForPlayer(session,owner,next) && !restrictions.blocks(game,player,next)){seen.add(next);queue.add(next);}
        return seen.stream().map(byId::get).toList();
    }
    private static String board(String code){if(code==null || !code.matches("[A-Za-z]+[0-9]+"))return null;return code.replaceFirst("[0-9]+$","").toUpperCase(java.util.Locale.ROOT);}
    public List<Long> staffTargets(long game,long player){
        return gapTargets(game,player);
    }

    // 法杖与彩虹音爆共用对岸判定，费用和发动条件各自处理。
    public List<Long> gapTargets(long game,long player){
        long from=n(store.player(game,player),"current_cell_id");var result=new ArrayList<Long>();
        for(var edge:store.configs(game,ResourceKind.EDGE,true)){
            if(!"GAP".equals(s(edge,"edge_type")) && !"GAP_JUMP".equals(s(edge,"required_ability")))continue;
            long a=n(edge,"from_cell_id"),b=n(edge,"to_cell_id"),target=a==from?b:b==from?a:-1;
            if(target>0 && target!=from && !result.contains(target)
                    && !blocks.isCellBlockedForPlayer(sessions.selectById(game),players.selectById(player),target)
                    && !restrictions.blocks(game,player,target))result.add(target);
        }return result;
    }

    public boolean forest(long game,long player) {
        if(!hasTag(store.config(game,ResourceKind.CELL,n(store.player(game,player),"current_cell_id")),"MAZE"))return false;
        return skills.sum(SkillContext.of(game,player,SkillContext.Timing.ACTION_ELIGIBILITY,
                Map.of("action","MOVE_ONE_STEP")),"ignoreForest")==0;
    }

    private String ordinaryReason(long game,long player,Map<String,Object> edge) {
        if("STATION_ROUTE".equals(s(edge,"edge_type")))return "RAILWAY_ONLY";
        if(n(edge,"passable")!=1)return "ROAD_CLOSED";
        if(edge.get("required_item_id")!=null && store.rows("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND item_id=? AND location IN ('HAND','EQUIPPED')",game,player,n(edge,"required_item_id")).isEmpty())return "REQUIRED_ITEM_MISSING";
        // 只撤销旧 EVERFREE 免疫门槛；其他能力继续保持旧条件入口的语义。
        return null;
    }

    // 方向骰按真实落点复核；不要把反派封锁扩大为雷云等非移动范围限制。
    public String forestDestinationReason(long game,long player,long from,long target) {
        String reason=destinationReason(game,player,from,target);
        return reason==null && restrictions.blocks(game,player,target)?"CELL_BLOCKED":reason;
    }

    public String destinationReason(long game,long player,long from,long target) {
        var cell=store.configs(game,ResourceKind.CELL,true).stream().filter(c->n(c,"id")==target).findFirst().orElse(null);
        if(cell==null)return "NO_CELL";
        var edges=store.configs(game,ResourceKind.EDGE,true).stream().filter(e->n(e,"from_cell_id")==from && n(e,"to_cell_id")==target || n(e,"to_cell_id")==from && n(e,"from_cell_id")==target).toList();
        if(edges.isEmpty())return "NO_ROAD";
        String reason=ordinaryReason(game,player,edges.get(0));
        if(reason!=null)return reason;
        return blocks.isCellBlockedForPlayer(sessions.selectById(game),players.selectById(player),target)?"CELL_BLOCKED":null;
    }

    // 这里只返回移动资源和目标方面的原因，不代替回合、阶段、队首及待判定检查。
    public String movementReason(long game, long player, boolean railway) {
        String passive=skills.actionReason(game,player,railway?"USE_RAILWAY":"MOVE_ONE_STEP",Map.of());if(passive!=null)return passive;
        var owner = store.player(game, player);
        if(n(owner,"is_connected")==0)return "玩家当前离线";
        if (n(owner, "current_speed_points") < 1) return "剩余速度不足";
        if (edges(game, player, railway).isEmpty()) {
            return railway ? "当前位置没有合法铁路目标" : "当前位置没有合法移动目标";
        }
        if (railway && n(owner, "coins") < railwayCoinCost(game, player)) return "铁路所需金币不足";
        return null;
    }

    public int shortestDistance(long game, Long from, Long to, int max) {
        // 公共地图恢复后直接复用旧距离算法，不另造按玩家能力计算的距离规则。
        long mapId=n(store.one("SELECT map_config_id FROM game_session WHERE id=?",game),"map_config_id");
        return distances.shortestDistance(mapId,from,to,max);
    }

    private boolean hasTag(Map<String, Object> cell, String expected) {
        for (String tag : Objects.toString(cell.get("interaction_tags"), "").split(",")) {
            if (expected.equalsIgnoreCase(tag.trim())) return true;
        }
        return false;
    }
}
