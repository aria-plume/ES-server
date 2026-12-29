package com.ariaplume.es.game.engine.action;

import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.check.EngineServerDice;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 范围和来源属于本局；读取只投影，只有最终确认才解除，不写公共地图。
@Service
public class EngineThunderclouds {
    private final EngineStore store;private final EngineFacts facts;private final com.ariaplume.es.game.engine.map.EngineMapRules maps;
    public EngineThunderclouds(EngineStore store,EngineFacts facts,com.ariaplume.es.game.engine.map.EngineMapRules maps){this.store=store;this.facts=facts;this.maps=maps;}
    public List<Long> targets(long game){return store.configs(game,ResourceKind.CELL,true).stream().map(c->n(c,"id")).toList();}
    public List<Long> area(long game,long player,long center){
        if(!targets(game).contains(center))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"雷雨云目标不是本局合法格");
        var result=new TreeSet<Long>();result.add(center);
        for(var e:store.configs(game,ResourceKind.EDGE,true)){
            if(!Set.of("NORMAL","EVERFREE").contains(s(e,"edge_type")) || "GAP_JUMP".equals(s(e,"required_ability")))continue;
            long a=n(e,"from_cell_id"),b=n(e,"to_cell_id"),next=a==center?b:b==center?a:-1;
            if(next>0 && next!=center && maps.destinationReason(game,player,center,next)==null)result.add(next);
        }return List.copyOf(result);
    }
    public void place(long game,long player,Map<String,Object> owned,Map<String,Object> payload){
        if(!payload.keySet().equals(Set.of("playerItemId","targetCellId")))throw new BusinessException(ErrorCode.PARAM_INVALID);
        long center=com.ariaplume.es.game.engine.pending.PendingParameters.positive(payload,"targetCellId");var cells=area(game,player,center);var session=store.one("SELECT * FROM game_session WHERE id=?",game);
        long id=store.insert("INSERT INTO game_map_effect_state(game_id,map_id,source_player_id,source_item_id,target_cell_id,special_effect_id,range_distance,difficulty_modifier,status,start_round,start_turn_seq) VALUES(?,?,?,?,?, ?,1,2,'ACTIVE',?,?)",game,n(session,"map_config_id"),player,1024,center,EngineCloudTokenRules.EFFECTS.get(1024L),n(session,"current_round"),n(session,"current_turn_seq"));
        var data=Map.<String,Object>of("mapEffectId",id,"playerItemId",n(owned,"id"),"gameItemCardId",n(owned,"item_card_id"),"cellIds",cells,"centerCellId",center,"difficultyModifier",2,"scope","ALL_PLAYERS");
        store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'THUNDERCLOUD',?,'STATE',0,?,?,'ACTIVE')",game,player,"THUNDERCLOUD:"+id,json(data),n(store.clock(game,player),"personal_turn_no"));
        facts.event(game,player,"THUNDERCLOUD_PLACED","MAP_EFFECT",id,"ITEM",1024L,"SUCCESS","MAP_MARKER",null,data);
    }
    public List<Map<String,Object>> markers(long game){
        var out=new ArrayList<Map<String,Object>>();
        for(var row:store.rows("SELECT * FROM game_map_effect_state WHERE game_id=? AND special_effect_id=? AND status='ACTIVE' ORDER BY id",game,EngineCloudTokenRules.EFFECTS.get(1024L))){
            var effect=store.optional("SELECT payload_json FROM game_runtime_effect WHERE game_id=? AND source_code='THUNDERCLOUD' AND source_key=? AND status='ACTIVE'",game,"THUNDERCLOUD:"+n(row,"id"));
            if(effect==null)throw new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"雷雨云范围快照缺失");
            var data=new LinkedHashMap<>(object(effect.get("payload_json")));data.put("sourcePlayerId",n(row,"source_player_id"));out.add(data);
        }return out;
    }
    public List<Long> covering(long game,long cell){return markers(game).stream().filter(m->m.get("cellIds") instanceof List<?> cells && cells.stream().anyMatch(c->c instanceof Number n && n.longValue()==cell)).map(m->n(m,"mapEffectId")).toList();}
    public int modifier(long game,long player,int base){return base>0?Math.multiplyExact(2,covering(game,n(store.player(game,player),"current_cell_id")).size()):0;}
    public Map<String,Object> view(long game){return Map.of("markers",markers(game),"players",store.rows("SELECT id,current_cell_id FROM game_player WHERE game_id=? ORDER BY id",game).stream().map(p->{var ids=covering(game,n(p,"current_cell_id"));return Map.of("playerId",n(p,"id"),"mapEffectIds",ids,"difficultyModifier",ids.size()*2);}).toList());}
    public void confirmed(PendingGameCheck check,int raw){
        int face=EngineServerDice.enabled(check)?(int)n(EngineServerDice.current(check),"effectiveDice"):check.getDiceOverride()==null?raw:check.getDiceOverride();
        if(face!=1 && face!=6)return;
        long game=check.getGameId();var ids=covering(game,check.getQuestPointCellId());
        for(long id:ids){
            store.changed("UPDATE game_map_effect_state SET status='REMOVED' WHERE game_id=? AND id=? AND status='ACTIVE'",game,id);
            store.changed("UPDATE game_runtime_effect SET status='REMOVED' WHERE game_id=? AND source_code='THUNDERCLOUD' AND source_key=? AND status='ACTIVE'",game,"THUNDERCLOUD:"+id);
            facts.event(game,check.getPlayerId(),"THUNDERCLOUD_REMOVED","MAP_EFFECT",id,"CHECK",check.getId(),"SUCCESS","MAP_MARKER",null,Map.of("checkId",check.getId(),"effectiveDiceFace",face,"checkCellId",check.getQuestPointCellId()));
        }
    }
}
