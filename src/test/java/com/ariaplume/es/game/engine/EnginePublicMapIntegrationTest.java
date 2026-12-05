package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import javax.sql.DataSource;
import java.util.*;

import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 从既有公共正式地图建立真实新局；所有数据库操作只发生在显式隔离夹具中。
@SpringBootTest(properties={"es.engine.map-id=1","es.engine.batch=CORE_9_PUBLIC_SHOP","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class EnginePublicMapIntegrationTest {
    @TestConfiguration static class Database {
        @Bean @Primary DataSource formalMapDataSource()throws Exception{return EngineTestDatabase.create();}
    }
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineStore store;
    @Autowired EngineQueries queries;
    @Autowired com.ariaplume.es.game.engine.map.EngineMapRules maps;
    @Autowired com.ariaplume.es.game.movement.GameMovementService legacy;
    @Autowired com.ariaplume.es.game.mapper.GameSessionMapper sessions;
    @Autowired com.ariaplume.es.game.mapper.GamePlayerMapper players;
    @MockitoBean CurrentUserProvider users;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    @BeforeEach void setup(){beans.autowireBean(f);f.users=users;}

    @Test void createsFormalGameWithoutChangingAnyPublicConfiguration(){
        String before=templates();f.start();assertEquals(before,templates());
        assertEquals(1,n(store.one("SELECT map_config_id FROM game_session WHERE id=?",f.game),"map_config_id"));
        assertEquals(EngineAdmission.BATCH,s(store.state(f.game),"batch_id"));
        var cells=store.rows("SELECT * FROM map_cell WHERE map_id=1 ORDER BY id");
        var edges=store.rows("SELECT * FROM map_edge WHERE map_id=1 ORDER BY id");
        assertEquals(138,cells.size());assertEquals(385,edges.size());
        assertEquals(json(store.rows("SELECT id,map_id,cell_code,cell_name,q,r,interaction_tags FROM map_cell WHERE map_id=1 ORDER BY id")),json(store.configs(f.game,ResourceKind.CELL,false)));
        assertEquals(json(store.rows("SELECT id,map_id,from_cell_id,to_cell_id,edge_type,passable,required_ability,required_item_id FROM map_edge WHERE map_id=1 ORDER BY id")),json(store.configs(f.game,ResourceKind.EDGE,false)));
        assertTrue(store.rows("SELECT id FROM game_copy_cell WHERE game_id=?",f.game).isEmpty());
        assertTrue(store.rows("SELECT id FROM game_copy_edge WHERE game_id=?",f.game).isEmpty());
        assertFalse(store.rows("SELECT id FROM game_copy_item WHERE game_id=?",f.game).isEmpty());
        var response=queries.map(f.game);assertEquals("正式地图",response.getMapName());
        assertEquals(138,response.getCells().size());assertEquals(385,response.getEdges().size());
        assertEquals(13,response.getEdges().stream().filter(e->"STATION_ROUTE".equals(e.getEdgeType())).count());
        assertEquals(98,response.getEdges().stream().filter(e->"GAP".equals(e.getEdgeType())).count());
        assertTrue(response.getEdges().stream().filter(e->"GAP".equals(e.getEdgeType())).noneMatch(e->Boolean.TRUE.equals(e.getPassable())));
        assertFalse(response.getCells().stream().anyMatch(c->"B34".equals(c.getCellCode())));
        var qr=new HashSet<String>();for(var c:response.getCells()){assertNotNull(c.getQ());assertNotNull(c.getR());assertTrue(qr.add(c.getQ()+","+c.getR()));}
        assertCell(response,"A10",1,5);assertCell(response,"B24",-6,10);assertCell(response,"I1",-6,11);
        assertCell(response,"I4",-3,11);assertCell(response,"I5",-6,12);assertCell(response,"I7",-4,12);
    }
    @Test void existingGamesReadTheSamePublicMapAndDoNotUseCopies(){
        f.start();long other=f.initializer.expiredRoom(f.room());String before=json(queries.map(f.game));
        String name=s(store.one("SELECT cell_name FROM map_cell WHERE cell_code='A10' AND map_id=1"),"cell_name");
        try{store.jdbc().update("UPDATE map_cell SET cell_name='隔离模板变更' WHERE cell_code='A10' AND map_id=1");assertNotEquals(before,json(queries.map(f.game)));assertEquals(json(queries.map(f.game)),json(queries.map(other)));}
        finally{store.jdbc().update("UPDATE map_cell SET cell_name=? WHERE cell_code='A10' AND map_id=1",name);}
    }
    @Test void malformedCoordinatesReferencesAndDuplicateEdgesAreBusinessErrors(){
        var cells=store.rows("SELECT * FROM map_cell WHERE map_id=1 ORDER BY id");
        var edges=store.rows("SELECT * FROM map_edge WHERE map_id=1 ORDER BY id");
        var missing=copy(cells);missing.get(0).put("q",null);assertInvalid(missing,edges);
        var duplicate=copy(cells);duplicate.get(0).put("q",cells.get(1).get("q"));duplicate.get(0).put("r",cells.get(1).get("r"));assertInvalid(duplicate,edges);
        var dangling=copy(edges);dangling.get(0).put("to_cell_id",Long.MAX_VALUE);assertInvalid(cells,dangling);
        var self=copy(edges);self.get(0).put("to_cell_id",self.get(0).get("from_cell_id"));assertInvalid(cells,self);
        var repeated=copy(edges);repeated.get(0).put("from_cell_id",edges.get(1).get("from_cell_id"));repeated.get(0).put("to_cell_id",edges.get(1).get("to_cell_id"));assertInvalid(cells,repeated);
    }
    @Test void ordinaryRailwayIsRejectedAndDedicatedRailwayPaysBothDirections(){
        f.start();var e=edge("STATION_ROUTE",null);at(n(e,"from_cell_id"));long coins=coins(),speed=speed();
        String before=templates();long version=f.version(),arrivals=f.count("ARRIVE_CELL");
        assertThrows(BusinessException.class,()->f.act("MOVE_ONE_STEP",Map.of("targetCellId",n(e,"to_cell_id"))));assertEquals(coins,coins());assertEquals(speed,speed());
        var ordinary=f.act("USE_RAILWAY",Map.of("targetCellId",n(e,"to_cell_id")));assertEquals(coins-1,coins());assertEquals(speed-1,speed());
        assertEquals(version+1,ordinary.getNewStateVersion());assertEquals(arrivals+1,f.count("ARRIVE_CELL"));
        var rail=f.act("USE_RAILWAY",Map.of("targetCellId",n(e,"from_cell_id")));assertEquals(coins-2,coins());assertEquals(speed-2,speed());
        assertEquals(version+2,rail.getNewStateVersion());assertEquals(arrivals+2,f.count("ARRIVE_CELL"));f.cycle();assertEquals(before,templates());
    }
    @Test void dedicatedRailwayRetryReturnsOriginalResponseAndDoesNotChargeTwice(){
        f.start();var e=edge("STATION_ROUTE",null);at(n(e,"from_cell_id"));long coins=coins(),speed=speed();
        var request=f.request("USE_RAILWAY",Map.of("targetCellId",n(e,"to_cell_id")));
        var first=f.games.submitAction(f.game,request,"first");assertEquals(json(first),json(f.games.submitAction(f.game,request,"first")));
        assertEquals(coins-1,coins());assertEquals(speed-1,speed());
    }
    @Test void closedGapNeverBecomesOrdinaryMovement(){
        f.start();var e=edge("GAP",null);at(n(e,"from_cell_id"));long to=n(e,"to_cell_id"),speed=speed();
        assertFalse(movable(to));assertThrows(BusinessException.class,()->f.act("MOVE_ONE_STEP",Map.of("targetCellId",to)));assertEquals(speed,speed());
    }
    @Test void everfreeNoLongerRequiresImmunityAndEmptyRequirementStillWorks(){
        f.start();var required=edge("EVERFREE","EVERFREE");at(n(required,"from_cell_id"));long target=n(required,"to_cell_id");assertTrue(movable(target));
        // 未开放伙伴只用于隔离条件等价验证，不加入运行准入或玩家获取入口。
        long zecora=n(store.configs(f.game,ResourceKind.PARTNER,false).stream().filter(p->"ZECORA".equals(s(p,"partner_code"))).findFirst().orElseThrow(),"id");
        long partner=store.insert("INSERT INTO player_partner(game_id,player_id,partner_id,status) VALUES(?,?,?,'ACTIVE')",f.game,f.first,zecora);
        assertFalse(maps.edges(f.game,f.first,false).stream().noneMatch(e->n(e,"from_cell_id")==target || n(e,"to_cell_id")==target));
        store.jdbc().update("UPDATE player_partner SET status='DISMISSED' WHERE id=?",partner);assertTrue(movable(target));
        var open=edge("EVERFREE","");at(n(open,"from_cell_id"));assertTrue(movable(n(open,"to_cell_id")));
    }
    @Test void itemRequirementMatchesQueryAndExecutionAndDoesNotConsumeTheItem(){
        f.start();var e=edge("NORMAL",null);long target=n(e,"to_cell_id"),id=n(e,"id");at(n(e,"from_cell_id"));
        try{
            store.jdbc().update("UPDATE map_edge SET required_item_id=1003 WHERE id=?",id);assertFalse(movable(target));
            assertThrows(BusinessException.class,()->f.act("MOVE_ONE_STEP",Map.of("targetCellId",target)));
            long owned=f.give(1003,f.first);assertTrue(movable(target));f.act("MOVE_ONE_STEP",Map.of("targetCellId",target));
            assertEquals("HAND",s(store.one("SELECT location FROM player_item WHERE id=?",owned),"location"));
        }finally{store.jdbc().update("UPDATE map_edge SET required_item_id=? WHERE id=?",e.get("required_item_id"),id);}
    }
    @Test void activeStormBlocksOtherPlayersButNotItsSource(){
        f.start();var e=edge("NORMAL",null);long target=n(e,"to_cell_id");at(n(e,"from_cell_id"));
        long id=store.insert("INSERT INTO game_map_effect_state(game_id,map_id,source_player_id,target_cell_id,special_effect_id,status,start_round,start_turn_seq) VALUES(?,1,?,?,?,'ACTIVE',1,1)",f.game,f.second,target,com.ariaplume.es.boss.constant.SombraEffectIds.STORM_BLOCK_CELL);
        assertFalse(movable(target));assertThrows(BusinessException.class,()->f.act("MOVE_ONE_STEP",Map.of("targetCellId",target)));
        store.jdbc().update("UPDATE game_map_effect_state SET source_player_id=? WHERE id=?",f.first,id);assertTrue(movable(target));
    }
    @Test void distanceKeepsOldTopologyAndDoesNotApplyPlayerAbilityChecks(){
        f.start();var e=edge("EVERFREE","EVERFREE");at(n(e,"from_cell_id"));assertTrue(movable(n(e,"to_cell_id")));
        assertEquals(1,maps.shortestDistance(f.game,n(e,"from_cell_id"),n(e,"to_cell_id"),1));
        var rail=edge("STATION_ROUTE",null);assertEquals(1,maps.shortestDistance(f.game,n(rail,"from_cell_id"),n(rail,"to_cell_id"),1));
        assertEquals(0,maps.shortestDistance(f.game,n(rail,"from_cell_id"),n(rail,"from_cell_id"),0));
        assertEquals(-1,maps.shortestDistance(f.game,null,n(rail,"to_cell_id"),10));
    }
    @Test void allFormalPositionsMatchOldMovementOnTheSameMapAndState(){
        f.start();String before=templates();
        for(var cell:store.configs(f.game,ResourceKind.CELL,false)){
            at(n(cell,"id"));
            var expected=legacy.getMovableCells(sessions.selectById(f.game),players.selectById(f.first),e->com.ariaplume.es.rule.condition.MapEdgeConditions.check(e,()->true,item->false))
                    .stream().filter(c->!"STATION_ROUTE".equals(s(store.one("SELECT edge_type FROM map_edge WHERE map_id=1 AND ((from_cell_id=? AND to_cell_id=?) OR (from_cell_id=? AND to_cell_id=?))",n(cell,"id"),c.getCellId(),c.getCellId(),n(cell,"id")),"edge_type"))).map(c->c.getCellId()).sorted().toList();
            var actual=queries.movable(f.game,f.first).stream().map(c->c.getCellId()).sorted().toList();
            assertEquals(expected,actual,"同一正式地图位置："+s(cell,"cell_code"));
        }
        assertEquals(before,templates());
    }
    @Test void dynamicInvestigationStateRemainsPerGameWhileMapIsShared(){
        f.start();long other=f.initializer.expiredRoom(f.room());long cell=n(store.configs(f.game,ResourceKind.CELL,false).get(0),"id");
        store.changed("UPDATE game_cell_runtime SET investigation_available=0 WHERE game_id=? AND cell_id=?",f.game,cell);
        assertEquals(false,queries.cell(f.game,cell).getInvestigationAvailable());assertEquals(true,queries.cell(other,cell).getInvestigationAvailable());
        assertThrows(BusinessException.class,()->store.config(f.game,ResourceKind.CELL,90000101));
    }
    @Test void dedicatedRailwayKeepsOldExceptionsButOrdinaryMoveDoesNot(){
        f.start();var e=edge("STATION_ROUTE",null);long id=n(e,"id"),target=n(e,"to_cell_id");at(n(e,"from_cell_id"));
        try{
            store.jdbc().update("UPDATE map_edge SET passable=0,required_ability='EVERFREE',required_item_id=1003 WHERE id=?",id);
            assertFalse(movable(target));assertTrue(maps.edges(f.game,f.first,true).stream().anyMatch(c->n(c,"id")==id));
            f.act("USE_RAILWAY",Map.of("targetCellId",target));assertEquals(4,coins());
        }finally{store.jdbc().update("UPDATE map_edge SET passable=?,required_ability=?,required_item_id=? WHERE id=?",e.get("passable"),e.get("required_ability"),e.get("required_item_id"),id);}
    }
    @Test void failedArrivalEventRollsBackMoveVersionAndOriginalRequestThenRetries(){
        f.start();var e=edge("NORMAL",null);at(n(e,"from_cell_id"));var body=f.request("MOVE_ONE_STEP",Map.of("targetCellId",n(e,"to_cell_id")));
        String before=f.fingerprint(),constraint="fail_public_move_"+f.game;
        store.jdbc().execute("ALTER TABLE game_event_log ADD CONSTRAINT "+constraint+" CHECK(game_id<>"+f.game+" OR event_type<>'ARRIVE_CELL' OR action_type<>'MOVE_ONE_STEP')");
        try{assertThrows(RuntimeException.class,()->f.games.submitAction(f.game,body,"first"));}finally{store.jdbc().execute("ALTER TABLE game_event_log DROP CONSTRAINT "+constraint);}
        assertEquals(before,f.fingerprint());var first=f.games.submitAction(f.game,body,"first");assertEquals(json(first),json(f.games.submitAction(f.game,body,"first")));
    }
    @Test void simultaneousOriginalRequestMovesAndPublishesOnlyOnce()throws Exception{
        f.start();var e=edge("NORMAL",null);at(n(e,"from_cell_id"));var body=f.request("MOVE_ONE_STEP",Map.of("targetCellId",n(e,"to_cell_id")));
        long version=f.version(),arrivals=f.count("ARRIVE_CELL"),speed=speed();var pool=java.util.concurrent.Executors.newFixedThreadPool(2);
        try{var a=pool.submit(()->f.games.submitAction(f.game,body,"first"));var b=pool.submit(()->f.games.submitAction(f.game,body,"first"));assertEquals(json(a.get(30,java.util.concurrent.TimeUnit.SECONDS)),json(b.get(30,java.util.concurrent.TimeUnit.SECONDS)));}finally{pool.shutdownNow();}
        assertEquals(version+1,f.version());assertEquals(speed-1,speed());assertEquals(arrivals+1,f.count("ARRIVE_CELL"));
    }
    Map<String,Object> edge(String type,String ability){return store.configs(f.game,ResourceKind.EDGE,false).stream().filter(e->type.equals(s(e,"edge_type")) && (ability==null || ability.equals(Objects.toString(e.get("required_ability"),"")))).findFirst().orElseThrow();}
    void at(long cell){store.jdbc().update("UPDATE game_player SET current_cell_id=?,current_speed_points=20,coins=5 WHERE id=?",cell,f.first);}
    long coins(){return n(store.player(f.game,f.first),"coins");}
    long speed(){return n(store.player(f.game,f.first),"current_speed_points");}
    boolean movable(long id){return queries.movable(f.game,f.first).stream().anyMatch(c->c.getCellId()==id);}
    void assertInvalid(List<Map<String,Object>> cells,List<Map<String,Object>> edges){
        var cellMapper=org.mockito.Mockito.mock(com.ariaplume.es.map.mapper.MapCellMapper.class);
        var edgeMapper=org.mockito.Mockito.mock(com.ariaplume.es.map.mapper.MapEdgeMapper.class);
        var json=tools.jackson.databind.json.JsonMapper.builder().propertyNamingStrategy(tools.jackson.databind.PropertyNamingStrategies.SNAKE_CASE).disable(tools.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
        org.mockito.Mockito.when(cellMapper.selectByMapId(1L)).thenReturn(cells.stream().map(c->json.convertValue(c,com.ariaplume.es.map.entity.MapCell.class)).toList());
        org.mockito.Mockito.when(edgeMapper.selectByMapId(1L)).thenReturn(edges.stream().map(e->json.convertValue(e,com.ariaplume.es.map.entity.MapEdge.class)).toList());
        var service=new com.ariaplume.es.map.service.impl.MapServiceImpl(cellMapper,edgeMapper,null,null,null);
        assertEquals(ErrorCode.MAP_DATA_INVALID,assertThrows(BusinessException.class,()->service.buildMapResponse(1L)).getErrorCode());
    }
    List<Map<String,Object>> copy(List<Map<String,Object>> rows){return rows.stream().map(r->(Map<String,Object>)new LinkedHashMap<>(r)).toList();}
    void assertCell(com.ariaplume.es.map.vo.MapResponse r,String code,int q,int v){var c=r.getCells().stream().filter(x->code.equals(x.getCellCode())).findFirst().orElseThrow();assertEquals(q,c.getQ());assertEquals(v,c.getR());}
    String templates(){var all=new LinkedHashMap<String,Object>();for(var kind:ResourceKind.values())all.put(kind.name(),store.rows("SELECT * FROM "+kind.template+" ORDER BY "+(kind==ResourceKind.PARTNER_ATTRIBUTE?"partner_id":"id")));return json(all);}
}
