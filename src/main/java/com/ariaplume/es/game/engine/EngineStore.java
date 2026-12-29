package com.ariaplume.es.game.engine;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.sql.Statement;
import java.util.*;

@Repository
public class EngineStore {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private final JdbcTemplate jdbc;
    private final com.ariaplume.es.map.mapper.MapCellMapper cells;
    private final com.ariaplume.es.map.mapper.MapEdgeMapper edges;

    public EngineStore(JdbcTemplate jdbc,com.ariaplume.es.map.mapper.MapCellMapper cells,com.ariaplume.es.map.mapper.MapEdgeMapper edges) {
        this.jdbc = jdbc;this.cells=cells;this.edges=edges;
    }
    public JdbcTemplate jdbc() { return jdbc; }
    public List<Map<String,Object>> rows(String sql, Object... args) { return jdbc.queryForList(sql, args); }
    public Map<String,Object> one(String sql, Object... args) {
        var rows = rows(sql, args);
        if (rows.size() != 1) throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING, "期望唯一记录：" + rows.size());
        return rows.get(0);
    }
    public Map<String,Object> optional(String sql, Object... args) {
        var rows = rows(sql, args);
        if (rows.size() > 1) throw new IllegalStateException("对局记录不唯一");
        return rows.isEmpty() ? null : rows.get(0);
    }
    public void changed(String sql, Object... args) {
        if (jdbc.update(sql, args) != 1) throw new IllegalStateException("对局状态条件写入失败");
    }
    public long insert(String sql, Object... args) {
        var key = new GeneratedKeyHolder();
        if (jdbc.update(connection -> {
            var statement = connection.prepareStatement(sql, new String[]{"id"});
            for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
            return statement;
        }, key) != 1 || key.getKey() == null) throw new IllegalStateException("对局实例插入失败或没有主键");
        return key.getKey().longValue();
    }
    public Map<String,Object> state(long gameId) {
        try {
            var state = optional("SELECT * FROM game_engine_state WHERE game_id=?", gameId);
            if (state == null || !EngineAdmission.ENGINE.equals(state.get("engine_version")))
                throw new BusinessException(ErrorCode.GAME_ENGINE_INCOMPATIBLE);
            if(!EngineAdmission.SUPPORTED_BATCHES.contains(s(state,"batch_id")))throw new BusinessException(ErrorCode.GAME_ENGINE_INCOMPATIBLE,"当前程序仅支持正式CORE_9运行批次");
            if (n(state, "init_complete") != 1) throw new BusinessException(ErrorCode.GAME_PHASE_BLOCKED, "对局尚未初始化完成");
            if(state.get("admission_json")==null)throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"对局缺少准入快照");
            var admission=object(state.get("admission_json"));
            if(!Objects.equals(admission.get("engineVersion"),state.get("engine_version")) || !Objects.equals(admission.get("batchId"),state.get("batch_id")))throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"对局准入批次不一致");
            return state;
        } catch (BadSqlGrammarException e) {
            throw new BusinessException(ErrorCode.GAME_ENGINE_SCHEMA_REQUIRED);
        }
    }
    public boolean isNew(long gameId) {
        return !rows("SELECT game_id FROM game_engine_state WHERE game_id=? AND engine_version=?", gameId, EngineAdmission.ENGINE).isEmpty();
    }
    public Map<String,Object> config(long gameId, ResourceKind kind, long logicalId) {
        if(publicMap(gameId,kind)){
            var row=configs(gameId,kind,false).stream().filter(c->n(c,"id")==logicalId).findFirst().orElse(null);
            if(row==null)throw new BusinessException(ErrorCode.PARAM_INVALID,"格子或道路不属于本局地图");
            return row;
        }
        var row = optional("SELECT config_json FROM " + kind.table + " WHERE game_id=? AND source_id=?", gameId, logicalId);
        if (row == null) throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING, kind + ":" + logicalId);
        return object(row.get("config_json"));
    }
    public Map<String,Object> admitted(long gameId, ResourceKind kind, long logicalId) {
        if(publicMap(gameId,kind))return config(gameId,kind,logicalId);
        var row = optional("SELECT admitted FROM " + kind.table + " WHERE game_id=? AND source_id=?", gameId, logicalId);
        if (row == null) throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING, kind + ":" + logicalId);
        if (n(row, "admitted") != 1) throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED, kind + ":" + logicalId);
        var config=config(gameId, kind, logicalId);
        if(kind==ResourceKind.ITEM) {
            var state=one("SELECT batch_id,admission_json FROM game_engine_state WHERE game_id=?",gameId);
            var manifest=object(state.get("admission_json"));
            if(!(manifest.get("items") instanceof Collection<?> items) || items.stream().noneMatch(v->v instanceof Number id && id.longValue()==logicalId)
                    || !EngineAdmission.itemsForBatch(s(state,"batch_id")).contains(logicalId))
                throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,"本局未开放道具："+logicalId);
        }
        if(kind==ResourceKind.PARTNER) {
            var state=state(gameId);var manifest=object(state.get("admission_json"));
            if(!(manifest.get("partners") instanceof Collection<?> partners) || !partners.contains(s(config,"partner_code"))
                    || !EngineAdmission.partnersForBatch(s(state,"batch_id")).contains(s(config,"partner_code")))
                throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,"本局未开放伙伴："+logicalId);
        }
        if(kind==ResourceKind.QUEST) {
            var state=one("SELECT batch_id,admission_json FROM game_engine_state WHERE game_id=?",gameId);
            var manifest=object(state.get("admission_json"));
            if(!(manifest.get("quests") instanceof Collection<?> quests) || !quests.contains(s(config,"quest_code")))
                throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,"本局准入快照不包含任务："+s(config,"quest_code"));
            if(!EngineAdmission.questsForBatch(s(state,"batch_id")).contains(s(config,"quest_code")))
                throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,"本局未开放该任务");
        }
        return config;
    }
    public List<Map<String,Object>> configs(long gameId, ResourceKind kind, boolean onlyAdmitted) {
        if(kind==ResourceKind.CELL)return cells.selectByMapId(mapId(gameId)).stream().map(EngineStore::mapCell).toList();
        if(kind==ResourceKind.EDGE)return edges.selectByMapId(mapId(gameId)).stream().map(EngineStore::mapEdge).toList();
        return rows("SELECT config_json FROM " + kind.table + " WHERE game_id=?" + (onlyAdmitted ? " AND admitted=1" : "")
                + " ORDER BY source_id", gameId).stream().map(row -> object(row.get("config_json"))).toList();
    }
    private boolean publicMap(long gameId,ResourceKind kind){
        return kind==ResourceKind.CELL || kind==ResourceKind.EDGE;
    }
    private long mapId(long gameId){
        var session=optional("SELECT map_config_id FROM game_session WHERE id=?",gameId);
        if(session==null)throw new BusinessException(ErrorCode.GAME_NOT_FOUND);
        if(session.get("map_config_id")==null)throw new BusinessException(ErrorCode.MAP_CONFIG_MISSING);
        return n(session,"map_config_id");
    }
    public static Map<String,Object> mapCell(com.ariaplume.es.map.entity.MapCell cell){
        var row=new LinkedHashMap<String,Object>();row.put("id",cell.getId());row.put("map_id",cell.getMapId());
        row.put("cell_code",cell.getCellCode());row.put("cell_name",cell.getCellName());row.put("q",cell.getQ());row.put("r",cell.getR());
        row.put("interaction_tags",cell.getInteractionTags());return row;
    }
    public static Map<String,Object> mapEdge(com.ariaplume.es.map.entity.MapEdge edge){
        var row=new LinkedHashMap<String,Object>();row.put("id",edge.getId());row.put("map_id",edge.getMapId());
        row.put("from_cell_id",edge.getFromCellId());row.put("to_cell_id",edge.getToCellId());row.put("edge_type",edge.getEdgeType());
        row.put("passable",edge.getPassable());row.put("required_ability",edge.getRequiredAbility());row.put("required_item_id",edge.getRequiredItemId());return row;
    }
    public Map<String,Object> player(long gameId, long playerId) {
        var p = optional("SELECT * FROM game_player WHERE game_id=? AND id=?", gameId, playerId);
        if (p == null) throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED);
        return p;
    }
    public Map<String,Object> clock(long gameId, long playerId) {
        return one("SELECT * FROM game_player_runtime WHERE game_id=? AND player_id=?", gameId, playerId);
    }
    public static String json(Object value) { return JSON.writeValueAsString(value); }
    public static Map<String,Object> object(Object value) {
        if (value instanceof Map<?,?> map) return (Map<String,Object>)map;
        String raw = text(value);
        return JSON.readValue(raw, new TypeReference<LinkedHashMap<String,Object>>() { });
    }
    public static List<Map<String,Object>> objects(Object value) {
        String raw = text(value);
        return JSON.readValue(raw, new TypeReference<List<Map<String,Object>>>() { });
    }
    public static long n(Map<String,?> row, String key) {
        Object value = row.get(key);
        return value == null ? 0 : value instanceof Boolean b ? b ? 1 : 0 : ((Number)value).longValue();
    }
    public static String text(Object value) {
        if(value instanceof java.sql.Clob clob)try{return clob.getSubString(1,Math.toIntExact(clob.length()));}catch(java.sql.SQLException e){throw new IllegalStateException("读取配置快照失败",e);}
        return value instanceof byte[] b?new String(b,java.nio.charset.StandardCharsets.UTF_8):String.valueOf(value);
    }
    public static java.time.LocalDateTime time(Object value) {
        if(value==null)return null;
        if(value instanceof java.time.LocalDateTime time)return time;
        if(value instanceof java.sql.Timestamp timestamp)return timestamp.toLocalDateTime();
        throw new IllegalStateException("数据库时间类型不受支持："+value.getClass().getName());
    }
    public static String s(Map<String,?> row, String key) {
        return row.get(key) == null ? null : row.get(key).toString();
    }
    public static boolean tag(Map<String,?> cell, String tag) {
        return tag != null && Arrays.stream(Objects.toString(cell.get("interaction_tags"), "").split(","))
                .anyMatch(value -> value.trim().equals(tag));
    }
}
