package com.ariaplume.es.game.engine.map;

import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.history.service.GameOperationEventScope;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static com.ariaplume.es.character.constant.CharacterSkillEffectIds.EGG_WHITE_FREE_RAILWAY_2;
import static com.ariaplume.es.game.engine.EngineStore.n;
import static com.ariaplume.es.game.engine.EngineStore.s;
import static com.ariaplume.es.partner.constant.PartnerSkillEffectIds.ZECORA_NOT_CONSIDERED_PARTNER_IGNORE_EVERFREE;

// 薄适配：公共地图上的普通/铁路资格共用判断，保留既有动态封锁和距离服务。
@Service
public class EngineMapRules {
    private static final Set<String> PARTNER_DISABLE_EFFECTS = Set.of(
            "STARLIGHT_PARTNERS_DISABLED_STATE", "ROPE_RANGE_DISABLE_PARTNER_1_ROUND");
    private static final String PARTNER_TARGET_DISABLED = "BLACK_STONE_STEAL_DISABLE_TARGET";
    private static final String BORROWED_PARTNER_SKILL = "STARLIGHT_BORROWED_PARTNER_SKILL_";

    private final EngineStore store;
    private final com.ariaplume.es.map.service.MapDistanceService distances;
    private final com.ariaplume.es.game.movement.GameMovementService movement;
    private final com.ariaplume.es.game.mapper.GameSessionMapper sessions;
    private final com.ariaplume.es.game.mapper.GamePlayerMapper players;
    private final com.ariaplume.es.map.mapper.MapEdgeMapper edgeMapper;
    private final com.ariaplume.es.boss.service.SombraService blocks;

    public EngineMapRules(EngineStore store,com.ariaplume.es.map.service.MapDistanceService distances,
            com.ariaplume.es.game.movement.GameMovementService movement,com.ariaplume.es.game.mapper.GameSessionMapper sessions,
            com.ariaplume.es.game.mapper.GamePlayerMapper players,com.ariaplume.es.map.mapper.MapEdgeMapper edgeMapper,
            com.ariaplume.es.boss.service.SombraService blocks) {
        this.store = store;
        this.distances = distances;
        this.movement=movement;this.sessions=sessions;this.players=players;this.edgeMapper=edgeMapper;this.blocks=blocks;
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
            if (destination == null || blocks.isCellBlockedForPlayer(session,owner,target)) continue;
            if(railway) {
                if (!"STATION_ROUTE".equals(s(edge,"edge_type")) || !hasTag(destination,"STATION"))continue;
            } else if(ordinaryReason(game,player,edge)!=null)continue;
            result.add(edge);
        }
        return result;
    }

    public int railwayCoinCost(long game, long player) {
        // 新请求统一逐站付费；不消费历史免票次数，也不改写历史回执。
        return 1;
    }

    public boolean forest(long game,long player) {
        return hasTag(store.config(game,ResourceKind.CELL,n(store.player(game,player),"current_cell_id")),"MAZE");
    }

    private String ordinaryReason(long game,long player,Map<String,Object> edge) {
        if("STATION_ROUTE".equals(s(edge,"edge_type")))return "RAILWAY_ONLY";
        if(n(edge,"passable")!=1)return "ROAD_CLOSED";
        if(edge.get("required_item_id")!=null && store.rows("SELECT id FROM player_item WHERE game_id=? AND player_id=? AND item_id=? AND location IN ('HAND','EQUIPPED')",game,player,n(edge,"required_item_id")).isEmpty())return "REQUIRED_ITEM_MISSING";
        // 只撤销旧 EVERFREE 免疫门槛；其他能力继续保持旧条件入口的语义。
        return null;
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

    // 保留旧内部入口供兼容审计；本批没有调用方，固定票价也使其不再写入免票记录。
    public void recordFreeRailway(long game, long player) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("铁路免票记录必须处于原对局事务内");
        }
        var scope = GameOperationEventScope.current();
        if (scope == null || !scope.matches(game, scope.operationId())) {
            throw new IllegalStateException("铁路免票记录缺少匹配本局的原操作上下文");
        }
        if (railwayCoinCost(game, player) != 0) return;
        var session = store.one("SELECT current_round,current_turn_seq FROM game_session WHERE id=?", game);
        store.insert("INSERT INTO player_effect_state(game_id,source_player_id,target_player_id,source_item_id,special_effect_id,status,start_round,start_turn_seq,expire_round,expire_turn_seq,remaining_trigger_count) VALUES(?,?,?,NULL,?,'CONSUMED',?,?,NULL,NULL,0)",
                game, player, player, EGG_WHITE_FREE_RAILWAY_2, session.get("current_round"), Math.max(1L, n(session, "current_turn_seq")));
    }

    // 这里只返回移动资源和目标方面的原因，不代替回合、阶段、队首及待判定检查。
    public String movementReason(long game, long player, boolean railway) {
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

    private boolean hasPartnerEffect(long game, long player, String effectId) {
        var effects = store.rows("SELECT special_effect_id,source_item_id FROM player_effect_state WHERE game_id=? AND target_player_id=? AND status='ACTIVE'",
                game, player);
        // 旧 SQL 在 UNION ALL 后独立查询借用效果，不受伙伴全局或单体停用条件限制。
        if (effects.stream().anyMatch(effect -> (BORROWED_PARTNER_SKILL + effectId).equals(s(effect, "special_effect_id")))) {
            return true;
        }
        if (effects.stream().anyMatch(effect -> PARTNER_DISABLE_EFFECTS.contains(Objects.toString(effect.get("special_effect_id"), "")))) {
            return false;
        }
        var disabledPartners = new HashSet<Long>();
        for (var effect : effects) {
            if (PARTNER_TARGET_DISABLED.equals(s(effect, "special_effect_id")) && effect.get("source_item_id") != null) {
                disabledPartners.add(n(effect, "source_item_id"));
            }
        }

        // 技能必须来自本局副本；与旧 SQL 一样按 enabled 判断，不另加资源准入过滤。
        var partnersWithEffect = new HashSet<Long>();
        for (var skill : store.configs(game, ResourceKind.PARTNER_SKILL, false)) {
            if (n(skill, "enabled") == 1 && effectId.equals(s(skill, "effect_id"))) {
                partnersWithEffect.add(n(skill, "partner_id"));
            }
        }
        for (var partner : store.rows("SELECT id,partner_id FROM player_partner WHERE game_id=? AND player_id=? AND status='ACTIVE'", game, player)) {
            if (partnersWithEffect.contains(n(partner, "partner_id")) && !disabledPartners.contains(n(partner, "id"))) {
                return true;
            }
        }
        return false;
    }

    private boolean hasTag(Map<String, Object> cell, String expected) {
        for (String tag : Objects.toString(cell.get("interaction_tags"), "").split(",")) {
            if (expected.equalsIgnoreCase(tag.trim())) return true;
        }
        return false;
    }
}
