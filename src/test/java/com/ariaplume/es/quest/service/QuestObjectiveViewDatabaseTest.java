package com.ariaplume.es.quest.service;

import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.idempotency.impl.GameRequestIdempotencyServiceImpl;
import com.ariaplume.es.game.idempotency.mapper.GameRequestDedupMapper;
import com.ariaplume.es.history.entity.GameEventLog;
import com.ariaplume.es.history.service.GameHistoryService;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.quest.entity.PlayerQuest;
import com.ariaplume.es.quest.entity.QuestConfig;
import com.ariaplume.es.quest.event.QuestEventObjectiveMapper;
import com.ariaplume.es.quest.event.QuestGameEventDispatcherImpl;
import com.ariaplume.es.quest.mapper.*;
import com.ariaplume.es.quest.service.impl.PlayerQuestQueryServiceImpl;
import com.ariaplume.es.quest.service.impl.QuestTriggerServiceImpl;
import com.ariaplume.es.quest.vo.*;
import com.ariaplume.es.rule.attribute.TeamAttributeService;
import com.ariaplume.es.rule.check.vo.CheckRollResponse;
import com.ariaplume.es.rule.condition.ConditionCheckResult;
import com.ariaplume.es.rule.condition.ConditionChecker;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.transaction.SpringManagedTransactionFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Modifier;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 所有建表、奖励和去重验证只发生在随机命名的 H2 内存库。 */
class QuestObjectiveViewDatabaseTest {
    private JdbcTemplate jdbc;
    private SqlSessionTemplate sql;
    private QuestObjectiveViewService view;
    private PlayerQuestQueryServiceImpl query;
    private GamePlayerMapper players;
    private PlayerQuestMapper quests;
    private MapCellMapper cells;
    private ConditionChecker conditions;
    private TeamAttributeService attributes;
    private TransactionTemplate tx;

    @BeforeEach
    void setUp() throws Exception {
        JdbcDataSource ds = new JdbcDataSource();
        ds.setURL("jdbc:h2:mem:quest_view_" + UUID.randomUUID() + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        jdbc = new JdbcTemplate(ds);
        table("quest_config", QuestConfig.class);
        table("player_quest", PlayerQuest.class);
        table("game_player", GamePlayer.class);
        table("pending_game_check", com.ariaplume.es.rule.check.entity.PendingGameCheck.class);
        jdbc.execute("CREATE TABLE player_quest_check_progress(game_id BIGINT,player_quest_id BIGINT,attribute_type VARCHAR(100),success INT, UNIQUE(player_quest_id,attribute_type))");
        jdbc.execute("CREATE TABLE quest_event_objective_config(id BIGINT PRIMARY KEY,quest_id BIGINT,objective_no INT,event_type VARCHAR(64),required_result_type VARCHAR(32),required_cell_tag VARCHAR(64),required_object_type VARCHAR(32),required_object_code VARCHAR(64),target_count INT,enabled INT)");
        jdbc.execute("CREATE TABLE player_quest_objective_progress(id BIGINT AUTO_INCREMENT PRIMARY KEY,player_quest_id BIGINT,objective_id BIGINT,completed_count INT DEFAULT 0,internal_count INT DEFAULT 0,UNIQUE(player_quest_id,objective_id))");
        jdbc.execute("CREATE TABLE quest_event_consumption(id BIGINT AUTO_INCREMENT PRIMARY KEY,event_id BIGINT,player_quest_id BIGINT,objective_id BIGINT,UNIQUE(event_id,player_quest_id,objective_id))");
        jdbc.execute("CREATE TABLE game_quest_discard(game_id BIGINT,quest_id BIGINT,reason VARCHAR(32),UNIQUE(game_id,quest_id))");
        jdbc.execute("CREATE TABLE game_request_dedup(id BIGINT AUTO_INCREMENT PRIMARY KEY,game_id BIGINT,player_id BIGINT,request_id VARCHAR(64),request_kind VARCHAR(32),request_hash VARCHAR(64),status VARCHAR(32),response_json CLOB,created_at TIMESTAMP DEFAULT NOW(),completed_at TIMESTAMP,UNIQUE(game_id,player_id,request_id))");
        Configuration cfg = new Configuration(new Environment("isolated", new SpringManagedTransactionFactory(), ds));
        cfg.setMapUnderscoreToCamelCase(true);
        for (String resource : List.of("quest/QuestPresentationMapper", "quest/QuestConfigMapper", "quest/PlayerQuestMapper",
                "quest/PlayerQuestCheckProgressMapper", "quest/QuestEventObjectiveMapper", "game/GamePlayerMapper", "game/GameRequestDedupMapper")) {
            String path = "mapper/" + resource + ".xml";
            try (var stream = getClass().getClassLoader().getResourceAsStream(path)) {
                new XMLMapperBuilder(stream, cfg, path, cfg.getSqlFragments()).parse();
            }
        }
        sql = new SqlSessionTemplate(new SqlSessionFactoryBuilder().build(cfg));
        tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
        players = sql.getMapper(GamePlayerMapper.class);
        quests = sql.getMapper(PlayerQuestMapper.class);
        conditions = mock(ConditionChecker.class);
        when(conditions.checkQuest(any(), any(), any())).thenReturn(ConditionCheckResult.passed());
        cells = mock(MapCellMapper.class);
        MapCell cell = new MapCell();
        cell.setInteractionTags("STATION,WEATHER_FACTORY,CRYSTAL_MARKET");
        when(cells.selectById(9L)).thenReturn(cell);
        when(cells.selectById(10L)).thenReturn(new MapCell());
        attributes = mock(TeamAttributeService.class);
        var characters = mock(com.ariaplume.es.character.mapper.CharacterConfigMapper.class);
        var character = new com.ariaplume.es.character.entity.CharacterConfig(); character.setAttrSocial(3);
        when(characters.selectById(any())).thenReturn(character);
        view = new QuestObjectiveViewService(sql.getMapper(QuestPresentationMapper.class), sql.getMapper(QuestConfigMapper.class),
                players, cells, conditions, mock(GameHistoryService.class), attributes, characters);
        query = new PlayerQuestQueryServiceImpl(quests, view);
        jdbc.update("INSERT INTO game_player(id,game_id,user_id,current_cell_id,coins,prestige,current_social_points) VALUES(2,1,3,9,10,0,3)");
    }

    @ParameterizedTest
    @ValueSource(ints = {23, 50, 52})
    void 试点目标查询接取进度和完成后的快照一致(int number) {
        seed(number);
        var accepted = query.getAcceptedPlayerQuests(1L, 2L).getQuests().get(0);
        assertEquals("EVENT_1", accepted.getObjectives().get(0).objectiveKey());
        assertFalse(accepted.getObjectives().get(0).completed());
        assertTrue(accepted.getObjectives().get(0).text().contains(number == 23 ? "食品" : number == 50 ? "打工成功" : "累计消费5金币"));
        int count = number == 52 ? 5 : 1;
        jdbc.update("INSERT INTO player_quest_objective_progress(player_quest_id,objective_id,completed_count,internal_count) VALUES(100,200,?,?)", count, count);
        quests.updateProgressAndStatus(100L, count, "COMPLETED");
        QuestUpdateVO update = new QuestUpdateVO(100L, (long) number, "测试", count, count, "COMPLETED", 2, 1);
        query.populateQuestUpdates(1L, 2L, List.of(update));
        assertTrue(query.getAcceptedPlayerQuests(1L, 2L).getQuests().isEmpty());
        assertTrue(update.getObjectives().get(0).completed());
        assertEquals(update.getObjectives(), view.describe(1L, 2L, 100L).objectives());
        assertEquals(2, update.getRewardCoins());
    }

    @Test
    void 实际事件和旧奖励结算二加三后响应与数据库一致且重复事件不发奖() throws Exception {
        seed(52);
        QuestTriggerServiceImpl trigger = triggerService();
        QuestGameEventDispatcherImpl dispatcher = new QuestGameEventDispatcherImpl(
                sql.getMapper(QuestEventObjectiveMapper.class), players, cells, trigger);
        var first = tx.execute(status -> dispatcher.dispatch(spend(1L, 2)));
        query.populateQuestUpdates(1L, 2L, first.getQuestUpdates());
        assertEquals(2, first.getQuestUpdates().get(0).getProgress());
        assertFalse(first.getQuestUpdates().get(0).getObjectives().get(0).completed());
        var finalResult = tx.execute(status -> dispatcher.dispatch(spend(2L, 3)));
        query.populateQuestUpdates(1L, 2L, finalResult.getQuestUpdates());
        assertEquals("COMPLETED", finalResult.getQuestUpdates().get(0).getStatus());
        assertEquals(5, finalResult.getQuestUpdates().get(0).getObjectives().get(0).currentValue());
        assertEquals(1, players.selectById(2L).getPrestige());
        assertEquals(12, players.selectById(2L).getCoins());
        assertEquals("COMPLETED", jdbc.queryForObject("SELECT status FROM player_quest", String.class));
        tx.execute(status -> dispatcher.dispatch(spend(2L, 3)));
        assertEquals(1, players.selectById(2L).getPrestige());
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM quest_event_consumption", Integer.class));
    }

    @Test
    void 任务052累计二金币未完成五金币完成且离开不抹除目标() {
        seed(52);
        jdbc.update("INSERT INTO player_quest_objective_progress(player_quest_id,objective_id,completed_count,internal_count) VALUES(100,200,2,2)");
        var two = view.describe(1L, 2L, 100L);
        assertEquals(2, two.objectives().get(0).currentValue());
        assertFalse(two.objectives().get(0).completed());
        jdbc.update("UPDATE player_quest_objective_progress SET completed_count=5,internal_count=5");
        jdbc.update("UPDATE player_quest SET progress=5");
        players.updateCurrentCellAndSpeedPoints(2L, 10L, 2);
        var five = view.describe(1L, 2L, 100L);
        assertTrue(five.objectives().get(0).completed());
        assertFalse(five.conditions().get(0).satisfied());
        assertEquals(5, quests.selectAcceptedDetailsByGameAndPlayer(1L, 2L).get(0).getProgress());
    }

    @Test
    void 真实聚合SQL过滤失败且独立保留尝试属性() {
        seed(49);
        attempt("SPEED", true);
        attempt("MAGIC", false);
        var detail = quests.selectAcceptedDetailsByGameAndPlayer(1L, 2L).get(0);
        assertEquals("SPEED", detail.getCompletedSuccessAttributes());
        assertEquals("MAGIC,SPEED", detail.getAttemptedAttributes());
        assertEquals("SPEED", quests.selectInProgressDetailById(100L).getCompletedSuccessAttributes());
        assertEquals("SPEED", quests.selectDetailsByGameAndPlayer(1L, 2L).get(0).getCompletedSuccessAttributes());
        assertEquals("SPEED", quests.selectStealableInProgressQuest(1L, 2L, 49L).getCompletedSuccessAttributes());
        assertEquals("SPEED", quests.selectInProgressDetailByTriggerType(1L, 2L, "SOCIAL_CHECK", 49L).getCompletedSuccessAttributes());
        var goals = view.describe(1L, 2L, 100L).objectives();
        assertTrue(goals.get(0).completed());
        assertFalse(goals.get(1).completed());
        assertFalse(goals.get(2).completed());
        attempt("SPEED", true);
        assertEquals(3, view.describe(1L, 2L, 100L).objectives().size());
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM player_quest_check_progress", Integer.class));
    }

    @Test
    void 任务044六项尝试和三项成功分开展示失败终止不假勾选() {
        seed(44);
        attempt("STRENGTH", false);
        attempt("SPEED", true);
        var state = view.describe(1L, 2L, 100L);
        assertEquals(7, state.objectives().size());
        assertTrue(state.objectives().get(0).completed());
        assertEquals(false, state.objectives().get(0).successful());
        assertTrue(state.objectives().get(1).successful());
        assertEquals(1, state.objectives().get(6).currentValue());
        assertFalse(state.objectives().get(6).completed());
        for (String key : List.of("SOCIAL", "MAGIC", "CHARM", "MIND")) attempt(key, false);
        quests.updateProgressAndStatus(100L, 1, "TERMINATED");
        var finalState = query.getQuestUpdateSnapshot(1L, 2L, 100L);
        assertTrue(finalState.getObjectives().subList(0, 6).stream().allMatch(QuestObjectiveVO::completed));
        assertFalse(finalState.getObjectives().get(6).completed());
        assertEquals("TERMINATED", finalState.getStatus());
    }

    @Test
    void 骰点模式只证明尝试不伪造成功且目标键跨重连固定() {
        seed(11);
        attempt("STRENGTH", true);
        jdbc.update("UPDATE player_quest SET progress=6");
        var before = view.describe(1L, 2L, 100L);
        assertEquals("PARTIAL", before.objectivesStatus());
        assertTrue(before.objectives().get(0).completed());
        assertNull(before.objectives().get(0).successful());
        assertEquals(7, before.objectives().size());
        assertEquals(6, before.objectives().get(6).currentValue());
        assertEquals(before, view.describe(1L, 2L, 100L));
    }

    @Test
    void 地点属性组合键逐项读取记录而不是均分总进度() {
        seed(40);
        jdbc.update("UPDATE quest_config SET required_success_attributes='MIND@TWILIGHT_CASTLE,MIND@SWEET_APPLE_ACRES'");
        attempt("MIND@TWILIGHT_CASTLE", true);
        var state = view.describe(1L, 2L, 100L);
        assertTrue(state.objectives().get(0).completed());
        assertFalse(state.objectives().get(1).completed());
        assertEquals("SUCCESS_MIND@TWILIGHT_CASTLE", state.objectives().get(0).objectiveKey());
    }

    @Test
    void 查询重连无结算副作用且不解析描述() {
        seed(38);
        jdbc.update("UPDATE quest_config SET description='已经全部成功，给100金币',target_count=3");
        jdbc.update("UPDATE player_quest SET progress=1");
        for (int i = 0; i < 3; i++) {
            var state = query.getAcceptedPlayerQuests(1L, 2L).getQuests().get(0);
            assertEquals(1, state.getObjectives().get(0).currentValue());
            assertFalse(state.getObjectives().get(0).completed());
            assertFalse(state.getObjectives().get(0).text().contains("100"));
        }
        assertEquals(10, players.selectById(2L).getCoins());
        assertEquals(0, players.selectById(2L).getPrestige());
        assertEquals(1, jdbc.queryForObject("SELECT progress FROM player_quest", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM quest_event_consumption", Integer.class));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM game_quest_discard", Integer.class));
    }

    @Test
    void 目标配置缺失或错误明确报错不假装空列表() {
        seed(52);
        jdbc.update("UPDATE quest_event_objective_config SET target_count=1");
        assertEquals("QUEST_EVENT_CONFIG_MISSING", assertThrows(BusinessException.class,
                () -> view.describe(1L, 2L, 100L)).getErrorCode().name());
        jdbc.update("DELETE FROM quest_event_objective_config");
        assertThrows(BusinessException.class, () -> view.describe(1L, 2L, 100L));
        assertEquals(10, players.selectById(2L).getCoins());
    }

    @Test
    void 展示配置缺失时外层真实事务整体回滚而非提交半份行动() {
        seed(52);
        jdbc.update("UPDATE quest_event_objective_config SET target_count=1");
        assertThrows(BusinessException.class, () -> tx.executeWithoutResult(status -> {
            players.updateCoins(2L, 8);
            quests.updateProgressAndStatus(100L, 2, "IN_PROGRESS");
            query.populateQuestUpdates(1L, 2L, List.of(new QuestUpdateVO(100L, 52L, "测试", 2, 5, "IN_PROGRESS", 0, 0)));
        }));
        assertEquals(10, players.selectById(2L).getCoins());
        assertEquals(0, jdbc.queryForObject("SELECT progress FROM player_quest", Integer.class));
    }

    @Test
    void 事件表尚未迁移时返回明确业务错误() {
        seed(52);
        jdbc.execute("DROP TABLE player_quest_objective_progress");
        assertEquals("QUEST_EVENT_CONFIG_MISSING", assertThrows(BusinessException.class,
                () -> view.describe(1L, 2L, 100L)).getErrorCode().name());
    }

    @Test
    void 魔彩苹果失败尝试仍只勾尝试且继续判定不重复收满社交() throws Exception {
        seed(3);
        jdbc.update("UPDATE quest_config SET progress_mode='CHECK_ATTEMPT_COUNT',target_count=2,required_success_attributes='STRENGTH,SPEED'");
        attempt("STRENGTH", false);
        var detail = quests.selectInProgressDetailById(100L);
        assertNull(detail.getCompletedSuccessAttributes());
        assertEquals("STRENGTH", detail.getAttemptedAttributes());
        var state = view.describe(1L, 2L, 100L);
        assertTrue(state.objectives().get(0).completed());
        assertEquals(false, state.objectives().get(0).successful());
        assertFalse(state.objectives().get(1).completed());
        var ctor = com.ariaplume.es.quest.service.impl.QuestCheckActionServiceImpl.class.getConstructors()[0];
        Object service = ctor.newInstance(Arrays.stream(ctor.getParameterTypes()).map(org.mockito.Mockito::mock).toArray());
        var continuation = service.getClass().getDeclaredMethod("isContinuingAlreadyPaidFullSocialCheck", com.ariaplume.es.quest.entity.PlayerQuestDetail.class);
        continuation.setAccessible(true);
        assertEquals(true, continuation.invoke(service, detail));
    }

    @Test
    void 移动任务完成后属性变化不抹除有效八格目标() {
        seed(30);
        jdbc.update("UPDATE quest_config SET progress_mode='MOVE_STEP_COUNT',target_count=12,target_count_discount_attribute_type='MIND',target_count_discount_below_value=2,target_count_discount_value=4");
        quests.updateProgressAndStatus(100L, 8, "COMPLETED");
        when(attributes.resolveLowestMind(any(), any(), any())).thenReturn(3);
        var result = query.getQuestUpdateSnapshot(1L, 2L, 100L);
        assertTrue(result.getObjectives().get(0).completed());
        assertEquals(8, result.getObjectives().get(0).requiredValue());
    }

    @Test
    void 未知规则明确标为不支持而不是伪造完成() {
        seed(38);
        jdbc.update("UPDATE quest_config SET trigger_type='UNKNOWN'");
        var state = view.describe(1L, 2L, 100L);
        assertEquals("UNSUPPORTED", state.objectivesStatus());
        assertFalse(state.objectives().isEmpty());
        assertFalse(state.objectives().get(0).stateAvailable());
        assertFalse(state.objectiveNotes().isEmpty());
        assertThrows(BusinessException.class, () -> view.describe(1L, 99L, 100L));
    }

    @Test
    void 任务074展示不改保留和终止状态或奖励() {
        seed(74);
        assertEquals("READY", view.describe(1L, 2L, 100L).objectivesStatus());
        jdbc.update("UPDATE player_quest SET progress=1");
        assertEquals("PARTIAL", view.describe(1L, 2L, 100L).objectivesStatus());
        assertEquals("IN_PROGRESS", query.getQuestUpdateSnapshot(1L, 2L, 100L).getStatus());
        quests.updateProgressAndStatus(100L, 0, "TERMINATED");
        assertFalse(query.getQuestUpdateSnapshot(1L, 2L, 100L).getObjectives().get(0).completed());
        assertEquals(10, players.selectById(2L).getCoins());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ACTION", "CHECK_ROLL"})
    void 真实幂等记录重试原样恢复新增字段而非读取新状态(String kind) {
        seed(49);
        attempt("SPEED", true);
        QuestUpdateVO update = query.getQuestUpdateSnapshot(1L, 2L, 100L);
        var mapper = JsonMapper.builder().build();
        var dedup = new GameRequestIdempotencyServiceImpl(sql.getMapper(GameRequestDedupMapper.class), mapper);
        Object response;
        if (kind.equals("ACTION")) {
            // 测试通过实际 JSON 属性构建，与服务端 DTO 的存储方式相同。
            response = mapper.readValue("{\"questUpdates\":" + mapper.writeValueAsString(List.of(update)) + "}", GameActionResponse.class);
        } else {
            response = new CheckRollResponse(null, 6, 6, null, List.of(update), null, "判定成功", false);
        }
        tx.executeWithoutResult(status -> {
            var record = dedup.begin(1L, 2L, "retry-" + kind, kind, "original");
            dedup.complete(record, response);
        });
        var record = dedup.begin(1L, 2L, "retry-" + kind, kind, "original");
        attempt("SOCIAL", true);
        Object replay = kind.equals("ACTION") ? dedup.replay(record, GameActionResponse.class)
                : dedup.replay(record, CheckRollResponse.class);
        assertEquals(mapper.writeValueAsString(response), mapper.writeValueAsString(replay));
        assertTrue(record.getResponseJson().contains("SUCCESS_SPEED"));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM game_request_dedup", Integer.class));
    }

    @Test
    void 行动服务实际装配目标后保存响应并在重试时绕过展示查询() throws Exception {
        seed(49);
        var json = JsonMapper.builder().build();
        var ledger = new GameRequestIdempotencyServiceImpl(sql.getMapper(GameRequestDedupMapper.class), json);
        var querySpy = spy(query);
        var executed = new java.util.concurrent.atomic.AtomicInteger();
        var handler = new com.ariaplume.es.game.action.execution.GameActionHandler() {
            public Set<String> supportedActionTypes() { return Set.of("TEST_OBJECTIVES"); }
            public GameActionResponse execute(Long gameId, com.ariaplume.es.game.dto.GameActionRequest request, String header) {
                executed.incrementAndGet();
                attempt("SPEED", true);
                quests.updateProgressAndStatus(100L, 1, "IN_PROGRESS");
                return json.readValue("{\"questUpdates\":" + json.writeValueAsString(List.of(
                        new QuestUpdateVO(100L, 49L, "测试", 1, 3, "IN_PROGRESS", 0, 0))) + "}", GameActionResponse.class);
            }
        };
        var sessionMapper = mock(GameSessionMapper.class);
        var session = new GameSession(); session.setId(1L); session.setStatus("RUNNING"); session.setCurrentTurnUserId(4L);
        when(sessionMapper.selectByIdForUpdate(1L)).thenReturn(session);
        var auth = mock(com.ariaplume.es.auth.support.CurrentUserProvider.class);
        when(auth.getCurrentUserId(any())).thenReturn(3L);
        var registry = new com.ariaplume.es.game.action.execution.GameActionHandlerRegistry(List.of(handler));
        Map<Class<?>, Object> bindings = Map.of(GameSessionMapper.class, sessionMapper, GamePlayerMapper.class, players,
                com.ariaplume.es.auth.support.CurrentUserProvider.class, auth,
                com.ariaplume.es.game.action.execution.GameActionHandlerRegistry.class, registry,
                com.ariaplume.es.game.idempotency.GameRequestIdempotencyService.class, ledger,
                PlayerQuestQueryService.class, querySpy);
        var ctor = com.ariaplume.es.game.service.impl.GameServiceImpl.class.getConstructors()[0];
        var service = (com.ariaplume.es.game.service.impl.GameServiceImpl) ctor.newInstance(Arrays.stream(ctor.getParameterTypes())
                .map(type -> bindings.containsKey(type) ? bindings.get(type) : mock(type)).toArray());
        var request = new com.ariaplume.es.game.dto.GameActionRequest();
        request.setPlayerId(2L); request.setStateVersion(7L); request.setActionType("TEST_OBJECTIVES"); request.setRequestId("one-click");
        var first = tx.execute(status -> service.submitAction(1L, request, "Bearer test"));
        assertTrue(first.getQuestUpdates().get(0).getObjectives().get(0).completed());
        assertFalse(first.getQuestUpdates().get(0).getObjectives().get(1).completed());
        attempt("SOCIAL", true);
        var replay = tx.execute(status -> service.submitAction(1L, request, "Bearer test"));
        assertEquals(json.writeValueAsString(first), json.writeValueAsString(replay));
        assertEquals(1, executed.get());
        verify(querySpy, times(1)).populateQuestUpdates(any(), any(), any());
    }

    @Test
    void 任意判定监听器完成旁路任务仍返回最终目标且不重结算奖励() throws Exception {
        seed(5);
        jdbc.update("UPDATE quest_config SET trigger_type='ANY_CHECK',progress_mode='CHECK_DICE_SUM',target_count=12");
        quests.updateProgressAndStatus(100L, 6, "IN_PROGRESS");
        var before = query.captureQuestStates(1L, 2L);
        var listener = new com.ariaplume.es.quest.listener.QuestCheckCompletedListener(players, triggerService());
        var log = new com.ariaplume.es.game.vo.CheckLogVO(6, "SPEED", 2, 0, 8, 9, false);
        tx.executeWithoutResult(status -> listener.onGameCheckCompleted(
                new com.ariaplume.es.rule.check.event.GameCheckCompletedEvent(1L, 2L, 1L, "QUEST_SOCIAL", log)));
        List<QuestUpdateVO> updates = new ArrayList<>();
        query.appendChangedQuestSnapshots(1L, 2L, before, updates);
        assertEquals(1, updates.size());
        assertEquals("COMPLETED", updates.get(0).getStatus());
        assertTrue(updates.get(0).getObjectives().get(0).completed());
        assertTrue(updates.get(0).isStateSnapshot());
        assertTrue(query.getAcceptedPlayerQuests(1L, 2L).getQuests().isEmpty());
        assertEquals(12, players.selectById(2L).getCoins());
        assertEquals(1, players.selectById(2L).getPrestige());
        query.appendChangedQuestSnapshots(1L, 2L, before, updates);
        assertEquals(1, updates.size());
        assertEquals(1, players.selectById(2L).getPrestige());
    }

    private void table(String name, Class<?> type) {
        List<String> columns = new ArrayList<>();
        for (var field : type.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            String sqlType = field.getType() == Long.class ? "BIGINT" : field.getType() == Integer.class ? "INT"
                    : field.getType() == java.time.LocalDateTime.class ? "TIMESTAMP" : "VARCHAR(4000)";
            columns.add(field.getName().replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT)
                    + " " + sqlType + (field.getName().equals("id") ? " PRIMARY KEY" : ""));
        }
        jdbc.execute("CREATE TABLE " + name + "(" + String.join(",", columns) + ")");
    }

    private void seed(int number) {
        String code = String.format(Locale.ROOT, "OFFICIAL_QUEST_%03d", number);
        String mode = number == 52 ? "RESOURCE_AMOUNT_SUM" : number == 44 ? "CHECK_ATTEMPT_SUCCESS_THRESHOLD"
                : number == 11 ? "CHECK_DICE_SUM" : "SUCCESS_COUNT";
        String trigger = number == 52 ? "SHOP_SPEND_COINS" : number == 50 ? "WORK" : number == 23 ? "SUBMIT_ITEM"
                : number == 44 || number == 11 || number == 74 ? "FULL_SOCIAL_CHECK" : "SOCIAL_CHECK";
        String keys = number == 44 || number == 11 ? "STRENGTH,SPEED,SOCIAL,MAGIC,CHARM,MIND"
                : number == 49 ? "SPEED,SOCIAL,MAGIC" : null;
        int target = number == 52 ? 5 : number == 44 || number == 49 ? 3 : number == 11 ? 12 : 1;
        jdbc.update("INSERT INTO quest_config(id,quest_code,quest_name,enabled,trigger_type,progress_mode,target_count,required_success_attributes,reward_coins,reward_prestige,reward_item_count,quest_pool_type) VALUES(?,?,'测试任务',1,?,?,?,?,2,1,0,'PUBLIC')", number, code, trigger, mode, target, keys);
        jdbc.update("INSERT INTO player_quest(id,game_id,player_id,quest_id,progress,status) VALUES(100,1,2,?,0,'IN_PROGRESS')", number);
        if (number == 23 || number == 50 || number == 52) {
            String event = number == 50 ? "WORK_RESOLVED" : number == 23 ? "QUEST_ITEM_SUBMITTED" : "COINS_SPENT";
            String tag = number == 50 ? "WEATHER_FACTORY" : number == 23 ? "STATION" : "CRYSTAL_MARKET";
            jdbc.update("UPDATE quest_config SET required_cell_tag=?", tag);
            jdbc.update("INSERT INTO quest_event_objective_config VALUES(200,?,1,?,'SUCCESS',?,?,?, ?,1)", number, event, tag,
                    number == 50 ? null : number == 23 ? "ITEM_CATEGORY" : "SHOP_ITEM", number == 23 ? "FOOD" : null, target);
        }
    }

    private void attempt(String key, boolean success) {
        sql.getMapper(PlayerQuestCheckProgressMapper.class).insertIgnore(1L, 100L, key, success ? 1 : 0);
    }

    private GameEventLog spend(Long eventId, int amount) {
        GameEventLog event = new GameEventLog();
        event.setId(eventId); event.setGameId(1L); event.setPlayerId(2L);
        event.setEventType("COINS_SPENT"); event.setObjectType("SHOP_ITEM");
        event.setResultType("SUCCESS"); event.setChangeAmount(-amount); event.setStateVersion(1L);
        return event;
    }

    private QuestTriggerServiceImpl triggerService() throws Exception {
        GameSessionMapper sessions = mock(GameSessionMapper.class);
        GameSession session = new GameSession(); session.setId(1L);
        when(sessions.selectById(1L)).thenReturn(session);
        Map<Class<?>, Object> bindings = Map.of(QuestConfigMapper.class, sql.getMapper(QuestConfigMapper.class),
                PlayerQuestMapper.class, quests, PlayerQuestCheckProgressMapper.class, sql.getMapper(PlayerQuestCheckProgressMapper.class),
                GamePlayerMapper.class, players, GameSessionMapper.class, sessions, ConditionChecker.class, conditions, MapCellMapper.class, cells);
        var ctor = QuestTriggerServiceImpl.class.getConstructors()[0];
        return (QuestTriggerServiceImpl) ctor.newInstance(Arrays.stream(ctor.getParameterTypes())
                .map(type -> bindings.containsKey(type) ? bindings.get(type) : mock(type)).toArray());
    }
}
