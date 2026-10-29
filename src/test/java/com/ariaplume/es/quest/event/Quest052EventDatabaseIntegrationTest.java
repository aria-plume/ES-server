package com.ariaplume.es.quest.event;

import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.history.entity.GameEventLog;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class Quest052EventDatabaseIntegrationTest {

    private JdbcDataSource dataSource;
    private SqlSession sqlSession;
    private QuestEventObjectiveMapper objectiveMapper;
    private QuestTriggerService questTriggerService;
    private QuestGameEventDispatcherImpl dispatcher;

    @BeforeEach
    void setUp() throws Exception {
        dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:quest052;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE");
        createSchema();

        Configuration configuration = new Configuration(new Environment(
                "test", new JdbcTransactionFactory(), dataSource));
        configuration.setMapUnderscoreToCamelCase(true);
        String resource = "mapper/quest/QuestEventObjectiveMapper.xml";
        try (InputStream input = Thread.currentThread().getContextClassLoader().getResourceAsStream(resource)) {
            new XMLMapperBuilder(input, configuration, resource, configuration.getSqlFragments()).parse();
        }
        SqlSessionFactory factory = new SqlSessionFactoryBuilder().build(configuration);
        sqlSession = factory.openSession(true);
        objectiveMapper = sqlSession.getMapper(QuestEventObjectiveMapper.class);

        GamePlayer player = new GamePlayer();
        player.setId(2L);
        player.setGameId(1L);
        player.setCurrentCellId(9L);
        player.setCoins(10);
        player.setPrestige(0);
        player.setCurrentSocialPoints(3);
        GamePlayerMapper playerMapper = mock(GamePlayerMapper.class);
        when(playerMapper.selectById(2L)).thenReturn(player);
        MapCell cell = new MapCell();
        cell.setInteractionTags("SHOP,CRYSTAL_MARKET");
        MapCellMapper cellMapper = mock(MapCellMapper.class);
        when(cellMapper.selectById(9L)).thenReturn(cell);
        questTriggerService = mock(QuestTriggerService.class);
        when(questTriggerService.triggerQuest(any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new QuestTriggerResult(10, 0, Collections.emptyList(), Collections.emptyList()));
        dispatcher = new QuestGameEventDispatcherImpl(
                objectiveMapper, playerMapper, cellMapper, questTriggerService);
    }

    @AfterEach
    void tearDown() throws Exception {
        if (sqlSession != null) {
            sqlSession.close();
        }
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("DROP ALL OBJECTS");
        }
    }

    @Test
    void 正确配置累计消费二加三达到目标且重试不重复计数() throws Exception {
        insertQuest052Config(5);

        dispatcher.dispatch(spendEvent(101L, -2));
        dispatcher.dispatch(spendEvent(102L, -3));
        dispatcher.dispatch(spendEvent(102L, -3));

        assertEquals(5, queryInt("SELECT completed_count FROM player_quest_objective_progress"));
        assertEquals(5, queryInt("SELECT internal_count FROM player_quest_objective_progress"));
        assertEquals(2, queryInt("SELECT COUNT(*) FROM quest_event_consumption"));
        verify(questTriggerService, times(2))
                .triggerQuest(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void 错误目标量通过真实查询拒绝且不产生进度或消费记录() throws Exception {
        insertQuest052Config(4);

        assertThrows(BusinessException.class, () -> dispatcher.dispatch(spendEvent(101L, -2)));

        assertEquals(0, queryInt("SELECT COUNT(*) FROM player_quest_objective_progress"));
        assertEquals(0, queryInt("SELECT COUNT(*) FROM quest_event_consumption"));
        verify(questTriggerService, times(0))
                .triggerQuest(any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    private void createSchema() throws Exception {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("DROP ALL OBJECTS");
            statement.execute("CREATE TABLE quest_config (id BIGINT PRIMARY KEY, quest_code VARCHAR(64), trigger_type VARCHAR(64))");
            statement.execute("CREATE TABLE player_quest (id BIGINT PRIMARY KEY, game_id BIGINT, player_id BIGINT, quest_id BIGINT, status VARCHAR(32))");
            statement.execute("CREATE TABLE quest_event_objective_config (id BIGINT AUTO_INCREMENT PRIMARY KEY, quest_id BIGINT, objective_no INT, event_type VARCHAR(64), required_result_type VARCHAR(64), required_cell_tag VARCHAR(128), required_object_type VARCHAR(64), required_object_code VARCHAR(128), target_count INT, enabled TINYINT)");
            statement.execute("CREATE TABLE player_quest_objective_progress (id BIGINT AUTO_INCREMENT PRIMARY KEY, player_quest_id BIGINT, objective_id BIGINT, completed_count INT DEFAULT 0, internal_count INT DEFAULT 0, UNIQUE(player_quest_id, objective_id))");
            statement.execute("CREATE TABLE quest_event_consumption (id BIGINT AUTO_INCREMENT PRIMARY KEY, event_id BIGINT, player_quest_id BIGINT, objective_id BIGINT, UNIQUE(event_id, player_quest_id, objective_id))");
        }
    }

    private void insertQuest052Config(int targetCount) throws Exception {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO quest_config VALUES (52, 'OFFICIAL_QUEST_052', 'SHOP_SPEND_COINS')");
            statement.execute("INSERT INTO player_quest VALUES (20, 1, 2, 52, 'IN_PROGRESS')");
            statement.execute("INSERT INTO quest_event_objective_config "
                    + "(quest_id, objective_no, event_type, required_result_type, required_cell_tag, required_object_type, required_object_code, target_count, enabled) VALUES "
                    + "(52, 1, 'COINS_SPENT', 'SUCCESS', 'CRYSTAL_MARKET', 'SHOP_ITEM', NULL, " + targetCount + ", 1)");
        }
    }

    private GameEventLog spendEvent(Long eventId, int amount) {
        GameEventLog event = new GameEventLog();
        event.setId(eventId);
        event.setGameId(1L);
        event.setPlayerId(2L);
        event.setEventType("COINS_SPENT");
        event.setResultType("SUCCESS");
        event.setObjectType("SHOP_ITEM");
        event.setChangeAmount(amount);
        event.setStateVersion(7L);
        return event;
    }

    private int queryInt(String sql) throws Exception {
        try (Connection connection = dataSource.getConnection();
             Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            result.next();
            return result.getInt(1);
        }
    }
}
