package com.ariaplume.es.game.engine;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.resource.EngineItemState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.AutowireCapableBeanFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import static com.ariaplume.es.game.engine.EngineStore.*;
import static org.junit.jupiter.api.Assertions.*;

// 只验机器手牌眼镜的查询/创建交叉，不把内部集成回执冒充HTTP。
@SpringBootTest(properties={"es.engine.map-id=1","spring.sql.init.mode=never","es.engine.initial-delay-ms=3600000","es.game.pending-check.initial-delay-ms=3600000","es.room.character-selection.initial-delay-ms=3600000"})
class Core9TheftMachinePreviewTest {
    @TestConfiguration static class Database {
        @Bean @Primary DataSource focusedData()throws Exception {
            if(System.getenv("ES_ENGINE_V2_MYSQL_URL")!=null)throw new IllegalStateException("交叉业务只验隔离H2，MySQL另验原生DDL");
            return EngineTestDatabase.create();
        }
    }
    @Autowired AutowireCapableBeanFactory beans;
    @Autowired EngineStore store;
    @Autowired EngineItemState states;
    @Autowired EngineAttributes attributes;
    @MockitoBean CurrentUserProvider users;
    final EngineQuests038042IntegrationTest f=new EngineQuests038042IntegrationTest();
    @BeforeEach void start(){beans.autowireBean(f);f.users=users;f.start();}

    @ParameterizedTest @ValueSource(strings={"WORK","SHOP"})
    void machineHandGlassesPreviewMatchesCreatedCheck(String type)throws Exception {
        // 角色、面板和位置是隔离前置；装备、查询和真正待判定创建走正式业务。
        store.changed("UPDATE game_player SET initial_character_id=105 WHERE id=?",f.first);
        store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'ISOLATED_PANEL','THEFT_MACHINE_PREVIEW','PASSIVE',0,?,?,'ACTIVE')",f.game,f.first,json(Map.of("charm",3,"mind",-3)),n(store.clock(f.game,f.first),"personal_turn_no"));
        long machine=f.give(1006,f.first),glasses=f.give(1025,f.first);
        f.act("EQUIP_ITEM",Map.of("playerItemId",machine));
        f.at(type.equals("WORK")?"WEATHER_FACTORY":"SHOP");
        assertEquals(0,states.realPartners(f.game,f.first));
        assertEquals("EQUIPPED",s(store.one("SELECT location FROM player_item WHERE id=?",machine),"location"));
        assertEquals("HAND",s(store.one("SELECT location FROM player_item WHERE id=?",glasses),"location"));
        assertTrue(attributes.calculate(f.game,f.first).highest().get("charm")>=5);
        assertEquals(1,states.glassesReduction(f.game,f.first,attributes.calculate(f.game,f.first).highest().get("charm")));
        var theft=object(f.games.getPlayerView(f.game,"first").getEngineState().get("theft"));
        var preview=((List<?>)theft.get("targets")).stream().map(EngineStore::object).filter(value->type.equals(s(value,"targetType"))).findFirst().orElseThrow();
        int base=type.equals("WORK")?7:8,expected=base-1;
        assertEquals(true,preview.get("canExecute"));assertEquals(base,n(preview,"baseDifficulty"));assertEquals(1,n(preview,"difficultyReduction"));assertEquals(expected,n(preview,"difficulty"));
        var response=f.act("STEAL",Map.of("targetType",type,"attributeType","SPEED"));
        var created=store.one("SELECT * FROM pending_game_check WHERE game_id=? AND id=?",f.game,response.getPendingCheck().getCheckId());
        var preparation=object(created.get("preparation_json"));
        assertEquals(expected,n(created,"difficulty"));assertEquals(expected,response.getPendingCheck().getDifficulty());
        assertEquals(base,n(preparation,"baseDifficulty"));assertEquals(1,n(preparation,"difficultyReduction"));
        var directory=Path.of("D:/ES/target/core9-final-release-20261212/focused");Files.createDirectories(directory);
        Files.writeString(directory.resolve(type+".json"),json(Map.of("evidenceType","ISOLATED_H2_ENGINE_NOT_HTTP","targetType",type,"gameId",f.game,"playerId",f.first,"machinePlayerItemId",machine,"handGlassesPlayerItemId",glasses,"preview",preview,"createdPendingCheckId",response.getPendingCheck().getCheckId(),"actualDifficulty",n(created,"difficulty"),"preparation",preparation)),StandardCharsets.UTF_8);
    }
}
