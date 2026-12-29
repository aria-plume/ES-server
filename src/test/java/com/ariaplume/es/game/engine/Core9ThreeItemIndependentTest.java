package com.ariaplume.es.game.engine;

import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.action.EngineApplePie;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.history.service.GameOperationEventScope;
import org.junit.jupiter.api.Test;
import java.util.*;
import java.util.concurrent.atomic.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// 共享链路仍由并行开发占用时，先验证独立资格与范围计算；不冒充集成验收。
class Core9ThreeItemIndependentTest {
    final List<Map<String,Object>> physical=new ArrayList<>(),hand=new ArrayList<>(),partners=new ArrayList<>(),edges=new ArrayList<>(),opponents=new ArrayList<>();
    final Map<Long,Map<String,Object>> configurations=new HashMap<>();
    final List<Object[]> inserts=new ArrayList<>();
    final AtomicBoolean pendingSkip=new AtomicBoolean();
    final EngineFacts facts=mock(EngineFacts.class);
    final EngineStore store=mock(EngineStore.class,invocation->{
        String method=invocation.getMethod().getName();Object[] args=invocation.getArguments();
        if(method.equals("rows")) {
            String sql=(String)args[0];
            if(sql.contains("player_partner"))return partners;
            if(sql.contains("location='EQUIPPED'"))return physical;
            if(sql.contains("location='HAND'"))return hand;
            if(sql.contains("location IN('HAND','EQUIPPED')"))return List.of();
            if(sql.contains("FROM game_player"))return opponents;
            return List.of();
        }
        if(method.equals("config") || method.equals("admitted"))return configurations.get(((Number)args[2]).longValue());
        if(method.equals("configs"))return args[1]==ResourceKind.EDGE?edges:List.of(Map.of("id",1L),Map.of("id",2L),Map.of("id",3L),Map.of("id",4L),Map.of("id",5L),Map.of("id",6L));
        if(method.equals("player"))return Map.of("id",1L,"current_cell_id",1L,"current_speed_points",0);
        if(method.equals("clock"))return Map.of("personal_turn_no",7L);
        if(method.equals("optional"))return pendingSkip.get()?Map.of("id",90L,"payload_json",json(Map.of("itemId",1019,"pendingSkipTurns",1))):null;
        if(method.equals("insert")){inserts.add(args);if(((String)args[0]).contains("APPLE_PIE_SKIP_NEXT"))pendingSkip.set(true);return 90L;}
        if(method.equals("changed")){if(((String)args[0]).contains("status='CONSUMED'"))pendingSkip.set(false);return null;}
        return RETURNS_DEFAULTS.answer(invocation);
    });
    Map<String,Object> item(long id,long template,String location){configurations.put(template,Map.of("id",template,"item_type",template==1019?"CONSUMABLE":"EQUIPMENT"));return Map.of("id",id,"item_id",template,"location",location,"item_card_id",id+100);}
    EngineEquipmentEligibility eligibility(){return new EngineEquipmentEligibility(store);}
    EngineApplePie pie(){return new EngineApplePie(store,facts,mock(com.ariaplume.es.map.service.MapCellBlockService.class),mock(com.ariaplume.es.game.mapper.GameSessionMapper.class),mock(com.ariaplume.es.game.mapper.GamePlayerMapper.class));}
    void edge(long from,long to,String type,int passable,String ability){var edge=new LinkedHashMap<String,Object>();edge.put("from_cell_id",from);edge.put("to_cell_id",to);edge.put("edge_type",type);edge.put("passable",passable);edge.put("required_ability",ability);edges.add(edge);}
    @Test void handMachineCannotActivateAndConsumablesAreNeverEquipment(){hand.add(item(10,1006,"HAND"));hand.add(item(11,1025,"HAND"));hand.add(item(12,1019,"HAND"));assertTrue(eligibility().effective(1,1).isEmpty());physical.add(item(13,1006,"EQUIPPED"));assertEquals(List.of(11L,13L),eligibility().effective(1,1).stream().map(row->n(row,"id")).toList());assertEquals("HAND",s(hand.get(1),"location"));}
    @Test void twoPhysicalMachinesDoNotDuplicateTheSameHandInstance(){physical.add(item(10,1006,"EQUIPPED"));physical.add(item(11,1006,"EQUIPPED"));hand.add(item(12,1015,"HAND"));assertEquals(3,eligibility().effective(1,1).size());assertEquals(List.of(10L,11L),eligibility().presentation(1,1,hand.get(0)).get("machinePlayerItemIds"));assertEquals("MACHINE",eligibility().presentation(1,1,hand.get(0)).get("effectActivationSource"));}
    @Test void activeAndPendingActivePartnersBothDisableHandEffects(){physical.add(item(10,1006,"EQUIPPED"));hand.add(item(11,1025,"HAND"));for(String status:List.of("ACTIVE","PENDING_ACTIVE")){partners.clear();partners.add(Map.of("id",1L,"status",status));assertEquals(1,eligibility().effective(1,1).size());assertFalse((boolean)eligibility().presentation(1,1,hand.get(0)).get("effectActive"));}}
    @Test void rangeIncludesSameCellAndTwoOrdinaryStepsButNotGapRailOrClosedRoad(){edge(1,2,"NORMAL",1,null);edge(2,3,"EVERFREE",1,null);edge(1,4,"GAP",1,"GAP_JUMP");edge(1,5,"STATION_ROUTE",1,null);edge(1,6,"NORMAL",0,null);opponents.add(Map.of("id",2L,"current_cell_id",1L));opponents.add(Map.of("id",3L,"current_cell_id",3L));opponents.add(Map.of("id",4L,"current_cell_id",4L));assertEquals(Set.of(1L,2L,3L),pie().cells(1,1));assertEquals(2,pie().targets(1,1).size());}
    @Test void selfUseOnlyProducesThreeAttributeDeltasWithoutResourceRefresh(){try(var scope=GameOperationEventScope.open(1L,"self","USE_ITEM","PLAYER",1L)){pie().use(1,1,item(10,1019,"HAND"),Map.of("playerItemId",10L,"useMode","SELF"));}assertEquals(1,inserts.size());assertTrue(((String)inserts.get(0)[0]).contains("ITEM_ATTRIBUTE"));var data=object(inserts.get(0)[4]);assertEquals(2,n(data,"strength"));assertEquals(2,n(data,"speed"));assertEquals(2,n(data,"social"));assertFalse(data.containsKey("magic"));assertFalse(pendingSkip.get());verify(facts,never()).resource(anyLong(),anyLong(),anyString(),anyInt(),anyString(),anyMap());}
    @Test void repeatedThrowsKeepOnePendingSkipAndConsumeOnlyOnce(){opponents.add(Map.of("id",2L,"current_cell_id",1L));var pie=pie();try(var scope=GameOperationEventScope.open(1L,"throw","USE_ITEM","PLAYER",1L)){pie.use(1,1,item(10,1019,"HAND"),Map.of("playerItemId",10L,"useMode","THROW","targetPlayerId",2L));pie.use(1,1,item(11,1019,"HAND"),Map.of("playerItemId",11L,"useMode","THROW","targetPlayerId",2L));assertEquals(1,inserts.size());assertTrue(pie.consumeSkip(1,2));assertFalse(pie.consumeSkip(1,2));}assertFalse(((String)inserts.get(0)[0]).contains("ITEM_ATTRIBUTE"));}
    @Test void invalidModeAndOutOfRangeRejectBeforeEffects(){var owned=item(10,1019,"HAND");try(var scope=GameOperationEventScope.open(1L,"reject","USE_ITEM","PLAYER",1L)){assertThrows(BusinessException.class,()->pie().use(1,1,owned,Map.of("playerItemId",10L)));assertThrows(BusinessException.class,()->pie().use(1,1,owned,Map.of("playerItemId",10.5,"useMode","SELF")));assertThrows(BusinessException.class,()->pie().use(1,1,owned,Map.of("playerItemId",10L,"useMode","THROW","targetPlayerId",3L)));}assertTrue(inserts.isEmpty());}
    @Test void realTemplatePreflightInIsolatedH2() throws Exception {
        if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null)throw new IllegalStateException("本批仅使用专属H2，拒绝外部库");
        var jdbc=new org.springframework.jdbc.core.JdbcTemplate(EngineTestDatabase.create());
        var rows=jdbc.queryForList("SELECT * FROM item_config WHERE id IN(1006,1019,1022) ORDER BY id");assertEquals(3,rows.size());
        for(var row:rows)EngineThreeItemRules.verify(row);
        var path=java.nio.file.Path.of("D:/ES/target/core9-items-three-20261211/template-preflight.json");
        java.nio.file.Files.writeString(path,json(Map.of("databaseKind","ISOLATED_H2","rows",rows)),java.nio.charset.StandardCharsets.UTF_8);
    }
}
