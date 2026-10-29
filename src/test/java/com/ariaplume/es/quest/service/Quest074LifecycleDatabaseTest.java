package com.ariaplume.es.quest.service;

import com.ariaplume.es.history.service.GameOperationEventScope;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.character.service.CharacterSkillService;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.effect.entity.PlayerEffectState;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.game.action.AvailableActionService;
import com.ariaplume.es.game.action.execution.*;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.*;
import com.ariaplume.es.game.idempotency.impl.GameRequestIdempotencyServiceImpl;
import com.ariaplume.es.game.idempotency.mapper.GameRequestDedupMapper;
import com.ariaplume.es.game.mapper.*;
import com.ariaplume.es.game.service.impl.GameServiceImpl;
import com.ariaplume.es.game.settlement.impl.GameSettlementServiceImpl;
import com.ariaplume.es.game.view.PlayerViewPlayerAssembler;
import com.ariaplume.es.game.vo.*;
import com.ariaplume.es.history.entity.GameEventLog;
import com.ariaplume.es.history.mapper.GameEventLogMapper;
import com.ariaplume.es.history.service.GameHistoryService;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.history.service.impl.StructuredGameEventServiceImpl;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.partner.service.PartnerItemEffectService;
import com.ariaplume.es.partner.service.PartnerSkillRuleService;
import com.ariaplume.es.quest.action.QuestGameActionHandler;
import com.ariaplume.es.quest.entity.*;
import com.ariaplume.es.quest.event.QuestGameEventDispatcher;
import com.ariaplume.es.quest.mapper.*;
import com.ariaplume.es.quest.service.impl.*;
import com.ariaplume.es.quest.vo.*;
import com.ariaplume.es.room.lifecycle.RoomGameLifecycleService;
import com.ariaplume.es.rule.attribute.TeamAttributeService;
import com.ariaplume.es.rule.check.*;
import com.ariaplume.es.rule.check.dto.SubmitCheckRollRequest;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import com.ariaplume.es.rule.check.impl.PendingCheckServiceImpl;
import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import com.ariaplume.es.rule.check.vo.*;
import com.ariaplume.es.rule.condition.*;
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
import org.springframework.transaction.TransactionDefinition;
import tools.jackson.databind.json.JsonMapper;

import java.lang.reflect.Modifier;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** 真实 Mapper、锁、事件、幂等及事务；所有写入仅在独立 H2 内存库中。 */
class Quest074LifecycleDatabaseTest {
    private JdbcTemplate jdbc;
    private SqlSessionTemplate sql;
    private TransactionTemplate tx;
    private TransactionTemplate maintenanceTx;
    private boolean mysql;
    private GamePlayerMapper players;
    private GameSessionMapper sessions;
    private PlayerQuestMapper quests;
    private PendingGameCheckMapper checks;
    private PendingCheckServiceImpl rolls;
    private GameServiceImpl actions;
    private QuestCheckActionServiceImpl questChecks;
    private QuestTriggerServiceImpl trigger;
    private PlayerQuestQueryServiceImpl query;
    private StructuredGameEventService events;
    private final JsonMapper json = JsonMapper.builder().build();
    private final AtomicBoolean reroll = new AtomicBoolean();
    private final AtomicBoolean failLateEvent = new AtomicBoolean();
    private final AtomicBoolean fixedDice = new AtomicBoolean();
    private PartnerSkillRuleService partnerRules;
    private PartnerItemEffectService partnerItems;
    private QuestLifecycleEffectService lifecycle;
    private PlayerEffectStateMapper effects;
    private RoomGameLifecycleService roomLifecycle;

    @BeforeEach
    void setUp() throws Exception {
        javax.sql.DataSource ds;
        String isolatedUrl = System.getenv("ES_PENDING_ISOLATED_MYSQL_URL");
        mysql = isolatedUrl != null && !isolatedUrl.isBlank();
        if (mysql) {
            // 只接受显式临时本机实例，不读取项目配置，也不能复用运行库或常用端口。
            if (!isolatedUrl.matches("jdbc:mysql://127\\.0\\.0\\.1:(?!3306/|33060/)\\d+/")) {
                throw new IllegalArgumentException("必须使用独立本机 MySQL 端口和无数据库名的根 URL");
            }
            String database = "es_pending_isolated_" + UUID.randomUUID().toString().replace("-", "");
            var admin = new org.springframework.jdbc.datasource.DriverManagerDataSource(isolatedUrl, "root", "");
            new JdbcTemplate(admin).execute("CREATE DATABASE " + database + " CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            ds = new org.springframework.jdbc.datasource.DriverManagerDataSource(isolatedUrl + database + "?useSSL=false&allowPublicKeyRetrieval=true&characterEncoding=UTF-8", "root", "");
        } else {
            JdbcDataSource h2 = new JdbcDataSource();
            h2.setURL("jdbc:h2:mem:quest074_" + UUID.randomUUID() + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000");
            ds = h2;
        }
        jdbc = new JdbcTemplate(ds);
        for (var entry : Map.of("quest_config", QuestConfig.class, "player_quest", PlayerQuest.class,
                "game_player", GamePlayer.class, "game_session", GameSession.class, "pending_game_check", PendingGameCheck.class,
                "game_event_log", GameEventLog.class, "game_action_log", GameActionLog.class, "game_check_log", GameCheckLog.class).entrySet()) {
            table(entry.getKey(), entry.getValue());
        }
        table("player_effect_state", PlayerEffectState.class);
        table("item_config", com.ariaplume.es.shop.entity.ItemConfig.class);
        table("player_item", com.ariaplume.es.shop.entity.PlayerItem.class);
        table("game_item_card", com.ariaplume.es.shop.entity.GameItemCard.class);
        jdbc.execute("ALTER TABLE pending_game_check ADD active_player_id BIGINT GENERATED ALWAYS AS (CASE WHEN status='WAITING_ROLL' THEN player_id ELSE NULL END)");
        jdbc.execute("CREATE UNIQUE INDEX active_check ON pending_game_check(game_id,active_player_id)");
        jdbc.execute("CREATE TABLE player_quest_check_progress(id BIGINT AUTO_INCREMENT PRIMARY KEY,game_id BIGINT,player_quest_id BIGINT,attribute_type VARCHAR(100),success INT,UNIQUE(player_quest_id,attribute_type))");
        jdbc.execute("CREATE TABLE game_quest_discard(game_id BIGINT,quest_id BIGINT,reason VARCHAR(32),UNIQUE(game_id,quest_id))");
        jdbc.execute("CREATE TABLE game_request_dedup(id BIGINT AUTO_INCREMENT PRIMARY KEY,game_id BIGINT,player_id BIGINT,request_id VARCHAR(64),request_kind VARCHAR(32),request_hash VARCHAR(64),status VARCHAR(32),response_json TEXT,created_at TIMESTAMP DEFAULT NOW(),completed_at TIMESTAMP,UNIQUE(game_id,player_id,request_id))");
        Configuration cfg = new Configuration(new Environment("isolated", new SpringManagedTransactionFactory(), ds));
        cfg.setMapUnderscoreToCamelCase(true);
        for (String resource : List.of("quest/QuestPresentationMapper", "quest/QuestConfigMapper", "quest/PlayerQuestMapper",
                "quest/PlayerQuestCheckProgressMapper", "game/GamePlayerMapper", "game/GameSessionMapper",
                "game/PendingGameCheckMapper", "game/GameRequestDedupMapper", "game/GameActionLogMapper", "history/GameEventLogMapper",
                "game/GameCheckLogMapper", "effect/PlayerEffectStateMapper", "shop/ItemConfigMapper", "shop/PlayerItemMapper", "shop/GameItemCardMapper")) {
            String path = "mapper/" + resource + ".xml";
            try (var stream = getClass().getClassLoader().getResourceAsStream(path)) {
                new XMLMapperBuilder(stream, cfg, path, cfg.getSqlFragments()).parse();
            }
        }
        sql = new SqlSessionTemplate(new SqlSessionFactoryBuilder().build(cfg));
        tx = new TransactionTemplate(new DataSourceTransactionManager(ds));
        maintenanceTx = new TransactionTemplate(new DataSourceTransactionManager(ds));
        maintenanceTx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        players = sql.getMapper(GamePlayerMapper.class);
        sessions = spy(sql.getMapper(GameSessionMapper.class));
        quests = sql.getMapper(PlayerQuestMapper.class);
        checks = spy(sql.getMapper(PendingGameCheckMapper.class));
        var configs = sql.getMapper(QuestConfigMapper.class);
        var auth = mock(CurrentUserProvider.class);
        when(auth.getCurrentUserId("Bearer test")).thenReturn(3L);
        var conditions = mock(ConditionChecker.class);
        when(conditions.checkQuest(any(), any(), any())).thenReturn(ConditionCheckResult.passed());
        var cells = mock(MapCellMapper.class);
        var cell = new MapCell(); cell.setId(9L); cell.setInteractionTags("CRYSTAL_CASTLE,QUEST_POINT");
        when(cells.selectById(9L)).thenReturn(cell);
        when(cells.selectById(10L)).thenReturn(new MapCell());
        var points = mock(QuestPointConfigMapper.class);
        var point = new QuestPointConfig(); point.setId(8L); point.setMapId(1L); point.setCellId(9L); point.setPointName("水晶城堡");
        when(points.selectEnabledByMapAndCell(1L, 9L)).thenReturn(point);
        when(points.selectById(8L)).thenReturn(point);
        var characters = mock(CharacterConfigMapper.class);
        var character = new CharacterConfig(); character.setAttrSocial(3);
        when(characters.selectById(7L)).thenReturn(character);
        var history = mock(GameHistoryService.class);
        var attributes = mock(TeamAttributeService.class);
        when(attributes.resolveBestAttribute(any(), any(), any(), any())).thenReturn(3);
        query = new PlayerQuestQueryServiceImpl(quests, new QuestObjectiveViewService(
                sql.getMapper(QuestPresentationMapper.class), configs, players, cells, conditions, history, attributes, characters));
        var dispatcher = mock(QuestGameEventDispatcher.class);
        var realEvents = new StructuredGameEventServiceImpl(sql.getMapper(GameEventLogMapper.class), dispatcher);
        events = (session, player, draft) -> {
            var result = realEvents.publish(session, player, draft);
            // 在实际资源及事件写入之后注入失败，验证整个事务回滚。
            if (failLateEvent.get() && (draft.eventType().equals("QUEST_CONTINUOUS_REWARDED") || draft.eventType().equals("QUEST_RETAINED") || draft.eventType().equals("CHECK_CANCELLED") || draft.eventType().equals("ITEM_ACQUIRED") || draft.eventType().equals("QUEST_COMPLETED"))) {
                throw new IllegalStateException("测试：后续事件写入失败");
            }
            return result;
        };
        var termination = new QuestTerminationServiceImpl(quests, configs, players, events, sessions);
        QuestRewardServiceImpl rewards = construct(QuestRewardServiceImpl.class, Map.of(
                com.ariaplume.es.shop.service.ItemDeckService.class, new com.ariaplume.es.shop.service.impl.ItemDeckServiceImpl(sql.getMapper(com.ariaplume.es.shop.mapper.GameItemCardMapper.class)),
                com.ariaplume.es.shop.mapper.GameItemCardMapper.class, sql.getMapper(com.ariaplume.es.shop.mapper.GameItemCardMapper.class),
                com.ariaplume.es.shop.mapper.PlayerItemMapper.class, sql.getMapper(com.ariaplume.es.shop.mapper.PlayerItemMapper.class),
                com.ariaplume.es.shop.mapper.ItemConfigMapper.class, sql.getMapper(com.ariaplume.es.shop.mapper.ItemConfigMapper.class)));
        effects = spy(sql.getMapper(PlayerEffectStateMapper.class));
        var skills = mock(CharacterSkillService.class);
        when(skills.resolveAndConsumeCheckModifier(any())).thenAnswer(inv ->
                new com.ariaplume.es.character.service.result.CharacterCheckModifierResult(0, fixedDice.get() ? 6 : null));
        when(skills.resolveWinTargetPrestige(any(), anyInt())).thenReturn(20);
        var itemModifiers = mock(com.ariaplume.es.item.effect.check.ItemCheckModifierService.class);
        when(itemModifiers.resolveModifiers(any(), any())).thenReturn(new com.ariaplume.es.item.effect.check.ItemCheckModifierResult(0, 0));
        var partnerSkills = mock(com.ariaplume.es.partner.mapper.PartnerSkillMapper.class);
        when(partnerSkills.countActivePlayerEffect(any(), any(), any())).thenAnswer(inv -> reroll.get() ? 1 : 0);
        org.springframework.context.ApplicationEventPublisher publisher = event -> {
            if (event instanceof com.ariaplume.es.rule.check.event.GameCheckCompletedEvent completed) {
                new com.ariaplume.es.quest.listener.QuestCheckCompletedListener(players, trigger).onGameCheckCompleted(completed);
            }
        };
        var engine = construct(com.ariaplume.es.rule.check.impl.GameCheckServiceImpl.class, Map.of(
                CharacterConfigMapper.class, characters, GameCheckLogMapper.class, sql.getMapper(GameCheckLogMapper.class),
                GameSessionMapper.class, sessions, GamePlayerMapper.class, players, CharacterSkillService.class, skills,
                TeamAttributeService.class, attributes, PlayerEffectStateMapper.class, effects,
                com.ariaplume.es.item.effect.check.ItemCheckModifierService.class, itemModifiers,
                com.ariaplume.es.partner.mapper.PartnerSkillMapper.class, partnerSkills,
                org.springframework.context.ApplicationEventPublisher.class, publisher));
        questChecks = new QuestCheckActionServiceImpl(points, quests, sql.getMapper(PlayerQuestCheckProgressMapper.class), configs,
                characters, engine, players, sessions, history, cells, conditions, effects, checks, termination);
        var assembler = mock(PlayerViewPlayerAssembler.class);
        when(assembler.assemble(any())).thenAnswer(inv -> {
            GamePlayer p = inv.getArgument(0);
            return new PlayerViewPlayerVO(p.getId(), p.getUserId(), p.getInitialCharacterId(), 1, p.getCurrentCellId(),
                    p.getCoins(), p.getPrestige(), p.getPrestige(), p.getCurrentSpeedPoints(), p.getCurrentSocialPoints(), 1);
        });
        var available = mock(AvailableActionService.class);
        var support = new GameActionSupport(auth, sessions, players, cells, sql.getMapper(GameActionLogMapper.class), available, assembler, checks);
        roomLifecycle = mock(RoomGameLifecycleService.class);
        var settlement = new GameSettlementServiceImpl(sessions, roomLifecycle, sql.getMapper(GameActionLogMapper.class), skills);
        var ledger = new GameRequestIdempotencyServiceImpl(sql.getMapper(GameRequestDedupMapper.class), json);
        partnerRules = mock(PartnerSkillRuleService.class);
        partnerItems = mock(PartnerItemEffectService.class);
        lifecycle = mock(QuestLifecycleEffectService.class);
        Map<Class<?>, Object> bindings = new HashMap<>();
        bindings.put(QuestConfigMapper.class, configs); bindings.put(PlayerQuestMapper.class, quests);
        bindings.put(PlayerQuestCheckProgressMapper.class, sql.getMapper(PlayerQuestCheckProgressMapper.class));
        bindings.put(GamePlayerMapper.class, players); bindings.put(GameSessionMapper.class, sessions);
        bindings.put(GameActionLogMapper.class, sql.getMapper(GameActionLogMapper.class));
        bindings.put(ConditionChecker.class, conditions); bindings.put(QuestRewardService.class, rewards);
        bindings.put(PartnerSkillRuleService.class, partnerRules); bindings.put(PartnerItemEffectService.class, partnerItems);
        bindings.put(QuestLifecycleEffectService.class, lifecycle); bindings.put(MapCellMapper.class, cells);
        trigger = construct(QuestTriggerServiceImpl.class, bindings);
        var continuous = new ContinuousQuestSettlementService(quests, configs, players, rewards, termination, events);
        rolls = new PendingCheckServiceImpl(auth, checks, sessions, players, engine, questChecks, trigger, settlement, support, ledger, events, query, continuous,
                new com.ariaplume.es.quest.event.QuestRewardItemEventService(events, players, settlement));
        bindings.put(GameActionSupport.class, support); bindings.put(QuestCheckActionService.class, questChecks);
        bindings.put(QuestTriggerService.class, trigger); bindings.put(QuestTerminationService.class, termination);
        bindings.put(PlayerQuestQueryService.class, query); bindings.put(StructuredGameEventService.class, events);
        var handler = construct(QuestGameActionHandler.class, bindings);
        bindings.put(CurrentUserProvider.class, auth); bindings.put(PendingGameCheckMapper.class, checks);
        bindings.put(GameActionHandlerRegistry.class, new GameActionHandlerRegistry(List.of(handler)));
        bindings.put(com.ariaplume.es.game.idempotency.GameRequestIdempotencyService.class, ledger);
        actions = construct(GameServiceImpl.class, bindings);
        jdbc.update("INSERT INTO game_session(id,map_config_id,status,current_round,current_turn_user_id,current_turn_seq,state_version) VALUES(1,1,'RUNNING',1,3,1,1)");
        jdbc.update("INSERT INTO game_player(id,game_id,user_id,initial_character_id,current_cell_id,coins,prestige,current_social_points,current_speed_points) VALUES(2,1,3,7,9,10,1,3,3)");
        jdbc.update("INSERT INTO quest_config(id,quest_code,quest_name,enabled,trigger_type,progress_mode,target_count,required_cell_tag,check_attribute_types,difficulty_level,reward_special_effect_id,reward_coins,reward_prestige,reward_item_count,quest_pool_type) VALUES(74,'OFFICIAL_QUEST_074','照顾天角宝宝',1,'FULL_SOCIAL_CHECK','SUCCESS_COUNT',1,'CRYSTAL_CASTLE','CHARM,MIND',9,'CHOICE_PRESTIGE_2_OR_COINS_4',0,0,0,'TREASURE')");
        jdbc.update("INSERT INTO player_quest(id,game_id,player_id,quest_id,progress,status) VALUES(100,1,2,74,0,'IN_PROGRESS')");
    }

    @Test
    void 两次新判定分别领奖并持续保留且每次必须重新支付满社交() {
        var one = begin("PRESTIGE", false);
        assertEquals(0, players.selectById(2L).getCurrentSocialPoints());
        assertEquals(3, checks.selectById(one.getId()).getAttributeValue());
        assertEquals(9, checks.selectById(one.getId()).getDifficulty());
        var first = roll(one, 6, "reward-one");
        assertEquals(2, first.getQuestUpdates().get(0).getRewardPrestige());
        assertEquals(3, first.getPlayerViewState().getPlayers().get(0).getPrestige());
        assertActive(1);
        assertThrows(BusinessException.class, () -> begin("COINS", false));
        players.updateSocialPoints(2L, 3);
        var two = begin("COINS", false);
        var second = roll(two, 6, "reward-two");
        assertEquals(4, second.getQuestUpdates().get(0).getRewardCoins());
        assertEquals(14, second.getPlayerViewState().getPlayers().get(0).getCoins());
        assertActive(2);
        assertEquals(2, query.getAcceptedPlayerQuests(1L, 2L).getQuests().get(0).getContinuousTask().recordedSuccessCount());
        assertEquals(List.of("CHECK_ROLLED", "CHECK_RESOLVED", "PRESTIGE_GAINED", "QUEST_CONTINUOUS_REWARDED"), eventTypes("reward-one"));
        assertFalse(eventTypes("reward-two").contains("QUEST_COMPLETED"));
        verifyNoInteractions(partnerRules, partnerItems, lifecycle);
    }

    @Test
    void 最终失败付费保留不清除既有成功目标并可重连恢复() throws Exception {
        roll(begin("PRESTIGE", true), 6, "success");
        players.updateSocialPoints(2L, 3);
        var pending = begin("COINS", true);
        assertEquals(pending.getId(), rolls.getPendingCheck(1L, "Bearer test").getCheckId());
        var response = roll(pending, 1, "retain");
        assertEquals("FAILURE_RETAINED", response.getPendingCheck().getQuestResolution());
        assertEquals(8, players.selectById(2L).getCoins());
        assertActive(1);
        assertTrue(response.getQuestUpdates().get(0).getObjectives().get(0).completed());
        var reconnected = query.getAcceptedPlayerQuests(1L, 2L).getQuests().get(0);
        assertEquals(response.getQuestUpdates().get(0).getContinuousTask(), reconnected.getContinuousTask());
        assertEquals(1, reconnected.getContinuousTask().recordedRetentionCount());
        assertEquals(json.writeValueAsString(response), json.writeValueAsString(roll(pending, 1, "retain")));
        assertEquals(List.of("CHECK_ROLLED", "CHECK_RESOLVED", "COINS_SPENT", "QUEST_RETAINED"), eventTypes("retain"));
        assertEquals("FAILURE", jdbc.queryForObject("SELECT result_type FROM game_event_log WHERE operation_id='retain' AND event_type='CHECK_RESOLVED'", String.class));
        assertEquals("SUCCESS", jdbc.queryForObject("SELECT result_type FROM game_event_log WHERE operation_id='retain' AND event_type='COINS_SPENT'", String.class));
        assertNull(rolls.getPendingCheck(1L, "Bearer test"));
        roll(pending, 1, "retain-new-id");
        assertEquals(8, players.selectById(2L).getCoins());
        assertEquals(4, eventTypes("retain").size());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void 未选择保留或金币不足时终止弃牌且不扣声望(boolean insufficient) {
        if (insufficient) players.updateCoins(2L, 1);
        var response = roll(begin("PRESTIGE", insufficient), 1, "terminate");
        assertEquals("TERMINATED", response.getQuestUpdates().get(0).getStatus());
        assertEquals("FAILURE_TERMINATED", response.getPendingCheck().getQuestResolution());
        assertEquals(1, players.selectById(2L).getPrestige());
        assertEquals(insufficient ? 1 : 10, players.selectById(2L).getCoins());
        assertEquals(1, count("game_quest_discard"));
        assertTrue(eventTypes("terminate").contains("QUEST_TERMINATED"));
        assertFalse(eventTypes("terminate").contains("PRESTIGE_SPENT"));
        players.updateSocialPoints(2L, 3);
        assertThrows(BusinessException.class, () -> begin("PRESTIGE", false));
    }

    @Test
    void 主动放弃走原行动扣一声望并阻止再次判定() {
        var request = action("ABANDON_QUEST", "abandon", Map.of("playerQuestId", 100));
        var result = tx.execute(status -> actions.submitAction(1L, request, "Bearer test"));
        assertEquals("TERMINATED", result.getQuestUpdates().get(0).getStatus());
        assertEquals(0, players.selectById(2L).getPrestige());
        assertEquals(1, count("game_quest_discard"));
        assertEquals(List.of("PRESTIGE_SPENT", "QUEST_ABANDONED"), eventTypes("abandon"));
        tx.execute(status -> actions.submitAction(1L, request, "Bearer test"));
        assertEquals(0, players.selectById(2L).getPrestige());
        assertThrows(BusinessException.class, () -> begin("COINS", false));
    }

    @Test
    void 重掷中失败不扣保留费不终止最后失败才支付一次() {
        reroll.set(true);
        var check = begin("COINS", true);
        var waiting = roll(check, 1, "roll-first");
        assertEquals("WAITING_ROLL", waiting.getPendingCheck().getStatus());
        assertEquals("FREE_REROLL", waiting.getPendingCheck().getRollType());
        assertEquals(10, players.selectById(2L).getCoins());
        assertEquals(List.of("CHECK_ROLLED"), eventTypes("roll-first"));
        assertEquals(0, waiting.getQuestUpdates().get(0).getContinuousTask().recordedFinalCheckCount());
        var finalCheck = checks.selectById(check.getId());
        var resolved = roll(finalCheck, 1, "roll-second");
        assertEquals("FAILURE_RETAINED", resolved.getPendingCheck().getQuestResolution());
        assertEquals(8, players.selectById(2L).getCoins());
        assertEquals(1, resolved.getQuestUpdates().get(0).getContinuousTask().recordedRetentionCount());
    }

    @Test
    void 暂时失败后重掷成功只发最终奖励且不支付保留费() {
        reroll.set(true);
        var check = begin("COINS", true);
        roll(check, 1, "temporary-failure");
        assertEquals(1, count("player_effect_state"));
        assertEquals(0, count("game_check_log"));
        var result = roll(checks.selectById(check.getId()), 6, "reroll-success");
        assertEquals("SUCCESS_REWARDED", result.getPendingCheck().getQuestResolution());
        assertEquals(14, players.selectById(2L).getCoins());
        assertEquals(0, result.getQuestUpdates().get(0).getContinuousTask().recordedRetentionCount());
        assertEquals(1, count("game_check_log"));
    }

    @Test
    void 固定六点效果仍按快照应用客户端提交点数不能覆盖() {
        fixedDice.set(true);
        var check = begin("PRESTIGE", false);
        assertEquals(6, checks.selectById(check.getId()).getDiceOverride());
        var result = roll(check, 1, "fixed-dice");
        assertEquals(1, result.getSubmittedDice());
        assertEquals(6, result.getEffectiveDice());
        assertEquals(2, result.getQuestUpdates().get(0).getRewardPrestige());
        assertActive(1);
    }

    @Test
    void 当前地点和社交条件失效不撤销已成功目标() {
        var result = roll(begin("PRESTIGE", false), 6, "condition-success");
        assertFalse(result.getQuestUpdates().get(0).getConditions().stream()
                .filter(c -> c.conditionKey().equals("FULL_SOCIAL")).findFirst().orElseThrow().satisfied());
        players.updateCurrentCellAndSpeedPoints(2L, 10L, 3);
        var state = query.getAcceptedPlayerQuests(1L, 2L).getQuests().get(0);
        assertFalse(state.getConditions().get(0).satisfied());
        assertTrue(state.getObjectives().get(0).completed());
        assertEquals(1, state.getContinuousTask().recordedSuccessCount());
    }

    @Test
    void 魅力判定也是合法属性且成功事件关联本次判定与操作() {
        var req = action("QUEST_FULL_SOCIAL_CHECK", "charm-begin",
                Map.of("questId", 74, "attributeType", "CHARM", "rewardChoice", "COINS", "continueOnFailure", false));
        tx.execute(status -> actions.submitAction(1L, req, "Bearer test"));
        var check = checks.selectActiveByGameAndPlayer(1L, 2L);
        assertEquals("CHARM", check.getAttributeType());
        roll(check, 6, "charm-roll");
        assertEquals(check.getId(), jdbc.queryForObject("SELECT object_id FROM game_event_log WHERE operation_id='charm-roll' AND event_type='COINS_GAINED'", Long.class));
        assertEquals(List.of(1, 2, 3, 4), jdbc.queryForList("SELECT event_sequence FROM game_event_log WHERE operation_id='charm-roll' ORDER BY event_sequence", Integer.class));
        assertEquals("charm-roll", checks.selectById(check.getId()).getSettlementOperationId());
    }

    @Test
    void 持续成功不推进仅监听整张完成的任务() {
        jdbc.update("INSERT INTO quest_config(id,quest_code,quest_name,enabled,trigger_type,progress_mode,target_count,reward_coins,reward_prestige,reward_item_count,quest_pool_type) VALUES(71,'OFFICIAL_QUEST_071','欲擒故纵',1,'QUEST_COMPLETED','SUCCESS_COUNT',2,0,0,0,'TREASURE')");
        jdbc.update("INSERT INTO player_quest(id,game_id,player_id,quest_id,progress,status) VALUES(171,1,2,71,0,'IN_PROGRESS')");
        roll(begin("PRESTIGE", false), 6, "not-completed");
        assertEquals(0, quests.selectByGamePlayerAndQuest(1L, 2L, 71L).getProgress());
        verifyNoInteractions(partnerRules, partnerItems, lifecycle);
    }

    @Test
    void 断线超时兜底明确标记系统且重复扫描不再领奖() {
        fixedDice.set(true);
        var check = begin("COINS", true);
        jdbc.update("UPDATE pending_game_check SET expires_at=? WHERE id=?", java.time.LocalDateTime.now().minusSeconds(10), check.getId());
        maintenanceTx.executeWithoutResult(status -> rolls.processExpiredCheck(check.getId()));
        maintenanceTx.executeWithoutResult(status -> rolls.processExpiredCheck(check.getId()));
        assertEquals(14, players.selectById(2L).getCoins());
        assertActive(1);
        var completed = checks.selectById(check.getId());
        assertTrue(completed.getFallbackUsed());
        assertEquals("SUCCESS_REWARDED", completed.getQuestResolution());
        assertEquals(4, jdbc.queryForObject("SELECT COUNT(*) FROM game_event_log WHERE origin='SYSTEM'", Integer.class));
        assertEquals(1, count("game_check_log"));
    }

    @Test
    void 旧版本已完成任务不会自动恢复或补发奖励() {
        quests.updateProgressAndStatus(100L, 1, "COMPLETED");
        assertTrue(query.getAcceptedPlayerQuests(1L, 2L).getQuests().isEmpty());
        assertThrows(BusinessException.class, () -> begin("COINS", false));
        assertEquals(10, players.selectById(2L).getCoins());
        assertEquals(0, count("pending_game_check"));
    }

    @Test
    void 旧待判定缺准备快照时明确拒绝恢复不重算效果或领奖() {
        var check = begin("COINS", true);
        jdbc.update("UPDATE pending_game_check SET attribute_value=NULL WHERE id=?", check.getId());
        int dedupCount = count("game_request_dedup");
        assertThrows(BusinessException.class, () -> rolls.getPendingCheck(1L, "Bearer test"));
        assertThrows(BusinessException.class, () -> roll(check, 6, "broken-old"));
        assertEquals(dedupCount, count("game_request_dedup"));
        assertEquals(10, players.selectById(2L).getCoins());
        assertActive(0);
        assertEquals(0, count("game_check_log"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"attribute_value", "modifier", "difficulty", "expires_at"})
    void 后台安全取消明确损坏判定不改资源任务弃牌并恢复行动(String missingColumn) {
        var check = begin("COINS", true);
        jdbc.update("UPDATE pending_game_check SET " + missingColumn + "=NULL WHERE id=?", check.getId());
        long version = sessions.selectById(1L).getStateVersion();
        int oldEvents = count("game_event_log");
        assertThrows(BusinessException.class, () -> rolls.getPendingCheck(1L, "Bearer test"));
        assertThrows(BusinessException.class, () -> begin("COINS", true));
        maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(check.getId()));
        var cancelled = checks.selectById(check.getId());
        assertEquals("CANCELLED", cancelled.getStatus());
        assertEquals(missingColumn.equals("expires_at") ? "MISSING_EXPIRY" : "MISSING_PREPARATION_SNAPSHOT", cancelled.getCancellationReason());
        assertNull(cancelled.getSuccess());
        assertNull(cancelled.getEffectiveDice());
        assertNull(cancelled.getQuestResolution());
        assertEquals(version + 1, sessions.selectById(1L).getStateVersion());
        assertEquals(oldEvents + 1, count("game_event_log"));
        assertEquals(0, checks.countActiveByGameAndPlayer(1L, 2L));
        assertNull(rolls.getPendingCheck(1L, "Bearer test"));
        assertActive(0);
        assertEquals(10, players.selectById(2L).getCoins());
        assertEquals(1, players.selectById(2L).getPrestige());
        assertEquals(0, players.selectById(2L).getCurrentSocialPoints());
        assertEquals(0, count("game_check_log"));
        var error = assertThrows(BusinessException.class, () -> roll(check, 6, "cancelled-roll"));
        assertEquals(com.ariaplume.es.common.enums.ErrorCode.CHECK_CANCELLED, error.getErrorCode());
        maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(check.getId()));
        maintenanceTx.executeWithoutResult(status -> rolls.processExpiredCheck(check.getId()));
        assertEquals(version + 1, sessions.selectById(1L).getStateVersion());
        assertEquals(oldEvents + 1, count("game_event_log"));
        var event = jdbc.queryForMap("SELECT * FROM game_event_log WHERE event_type='CHECK_CANCELLED'");
        assertEquals("SYSTEM", event.get("origin"));
        assertEquals(check.getId(), ((Number) event.get("target_id")).longValue());
        assertEquals("system-cancel-check-" + check.getId(), event.get("operation_id"));
        // 后续社交恢复属于原回合规则；测试夹具补满后验证可以重新正常发起，不是取消自动退款。
        players.updateSocialPoints(2L, 3);
        assertNotEquals(check.getId(), begin("COINS", false).getId());
    }

    @Test
    void 取消写事件失败状态版本及事件整体回滚后可重试() {
        var check = begin("COINS", true);
        jdbc.update("UPDATE pending_game_check SET modifier=NULL WHERE id=?", check.getId());
        long version = sessions.selectById(1L).getStateVersion();
        int eventCount = count("game_event_log");
        int requestCount = count("game_request_dedup");
        failLateEvent.set(true);
        assertThrows(IllegalStateException.class, () -> maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(check.getId())));
        assertEquals("WAITING_ROLL", checks.selectById(check.getId()).getStatus());
        assertEquals(version, sessions.selectById(1L).getStateVersion());
        assertEquals(eventCount, count("game_event_log"));
        assertEquals(requestCount, count("game_request_dedup"));
        assertEquals(10, players.selectById(2L).getCoins());
        assertActive(0);
        failLateEvent.set(false);
        maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(check.getId()));
        assertEquals("CANCELLED", checks.selectById(check.getId()).getStatus());
    }

    @Test
    void 技术异常保留判定不误取消且下一次维护可重试() {
        var check = begin("COINS", false);
        jdbc.update("UPDATE pending_game_check SET expires_at=? WHERE id=?", java.time.LocalDateTime.now().minusMinutes(1), check.getId());
        int eventsBefore = count("game_event_log");
        doThrow(new org.springframework.dao.CannotAcquireLockException("测试锁等待失败"))
                .when(sessions).selectByIdForUpdate(1L);
        assertThrows(org.springframework.dao.CannotAcquireLockException.class, () -> maintenanceTx.executeWithoutResult(status -> rolls.processExpiredCheck(check.getId())));
        assertEquals("WAITING_ROLL", checks.selectById(check.getId()).getStatus());
        assertEquals(eventsBefore, count("game_event_log"));
        assertEquals(10, players.selectById(2L).getCoins());
        doAnswer(inv -> sql.getMapper(GameSessionMapper.class).selectByIdForUpdate(1L)).when(sessions).selectByIdForUpdate(1L);
        maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(check.getId()));
        assertEquals("WAITING_ROLL", checks.selectById(check.getId()).getStatus());
    }

    @Test
    void 三个入口均先锁游戏再锁判定() {
        var check = begin("COINS", false);
        clearInvocations(sessions, checks);
        roll(check, 6, "ordered");
        var order = inOrder(sessions, checks);
        order.verify(sessions).selectByIdForUpdate(1L);
        order.verify(checks).selectByIdForUpdate(check.getId());
        clearInvocations(sessions, checks);
        maintenanceTx.executeWithoutResult(status -> rolls.processExpiredCheck(check.getId()));
        order = inOrder(sessions, checks);
        order.verify(checks).selectById(check.getId());
        order.verify(sessions).selectByIdForUpdate(1L);
        order.verify(checks).selectByIdForUpdate(check.getId());
        clearInvocations(sessions, checks);
        maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(check.getId()));
        order = inOrder(sessions, checks);
        order.verify(checks).selectById(check.getId());
        order.verify(sessions).selectByIdForUpdate(1L);
        order.verify(checks).selectByIdForUpdate(check.getId());
    }

    @Test
    void 玩家提交与过期兜底并发只结算一次且原请求重放正常() throws Exception {
        fixedDice.set(true);
        var check = begin("COINS", false);
        jdbc.update("UPDATE pending_game_check SET expires_at=? WHERE id=?", java.time.LocalDateTime.now().minusMinutes(1), check.getId());
        var gate = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var player = pool.submit(() -> { gate.await(); return roll(check, 1, "versus-fallback"); });
            var fallback = pool.submit(() -> { gate.await(); maintenanceTx.executeWithoutResult(status -> rolls.processExpiredCheck(check.getId())); return true; });
            gate.countDown();
            var response = player.get(15, TimeUnit.SECONDS);
            assertTrue(fallback.get(15, TimeUnit.SECONDS));
            assertEquals(14, players.selectById(2L).getCoins());
            assertActive(1);
            assertEquals(1, count("game_check_log"));
            assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM game_event_log WHERE event_type='CHECK_RESOLVED'", Integer.class));
            assertEquals(json.writeValueAsString(response), json.writeValueAsString(roll(check, 1, "versus-fallback")));
        } finally { pool.shutdownNow(); assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS)); }
    }

    @Test
    void 兜底等待游戏锁时玩家重掷延长时间不会提前结算() throws Exception {
        reroll.set(true);
        var check = begin("COINS", true);
        jdbc.update("UPDATE pending_game_check SET expires_at=? WHERE id=?", java.time.LocalDateTime.now().minusMinutes(1), check.getId());
        var located = new CountDownLatch(1);
        doAnswer(inv -> {
            var snapshot = sql.getMapper(PendingGameCheckMapper.class).selectById(check.getId());
            located.countDown(); return snapshot;
        }).when(checks).selectById(check.getId());
        var pool = Executors.newSingleThreadExecutor();
        java.util.concurrent.atomic.AtomicReference<Future<?>> fallback = new java.util.concurrent.atomic.AtomicReference<>();
        try {
            tx.executeWithoutResult(status -> {
                sessions.selectByIdForUpdate(1L);
                fallback.set(pool.submit(() -> maintenanceTx.executeWithoutResult(inner -> rolls.processExpiredCheck(check.getId()))));
                try { assertTrue(located.await(5, TimeUnit.SECONDS)); }
                catch (InterruptedException interrupted) { throw new RuntimeException(interrupted); }
                assertEquals("WAITING_ROLL", roll(check, 1, "reroll-under-lock").getPendingCheck().getStatus());
            });
            fallback.get().get(15, TimeUnit.SECONDS);
            var current = checks.selectById(check.getId());
            assertEquals("WAITING_ROLL", current.getStatus());
            assertEquals(2, current.getAttemptNo());
            assertTrue(current.getExpiresAt().isAfter(java.time.LocalDateTime.now()));
            assertFalse(current.getFallbackUsed());
            assertEquals(10, players.selectById(2L).getCoins());
            assertActive(0);
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM game_event_log WHERE event_type='CHECK_RESOLVED'", Integer.class));
        } finally { pool.shutdownNow(); assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS)); }
    }

    @Test
    void 两个后台同时取消损坏判定仅生成一个事件和一次版本变化() throws Exception {
        var check = begin("COINS", true);
        jdbc.update("UPDATE pending_game_check SET difficulty=NULL WHERE id=?", check.getId());
        long version = sessions.selectById(1L).getStateVersion();
        var gate = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var one = pool.submit(() -> { gate.await(); maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(check.getId())); return true; });
            var two = pool.submit(() -> { gate.await(); maintenanceTx.executeWithoutResult(status -> rolls.processExpiredCheck(check.getId())); return true; });
            gate.countDown();
            assertTrue(one.get(15, TimeUnit.SECONDS)); assertTrue(two.get(15, TimeUnit.SECONDS));
            assertEquals(version + 1, sessions.selectById(1L).getStateVersion());
            assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM game_event_log WHERE event_type='CHECK_CANCELLED'", Integer.class));
            assertEquals(10, players.selectById(2L).getCoins());
            assertActive(0);
        } finally { pool.shutdownNow(); assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS)); }
    }

    @ParameterizedTest
    @ValueSource(ints = {55, 205})
    void 实际SQL游标越过持续失败前缀处理后续正常判定(int failureCount) {
        var expiry = java.time.LocalDateTime.now().minusMinutes(1).withNano(0);
        for (int i = 0; i < failureCount; i++) {
            // 隔离夹具：不存在的对局造成可定位技术/一致性失败，不能擅自取消这些记录。
            jdbc.update("INSERT INTO pending_game_check(game_id,player_id,user_id,status,attribute_value,modifier,difficulty,expires_at) VALUES(999,?,?,'WAITING_ROLL',3,0,9,?)",
                    i + 1000, i + 1000, expiry);
        }
        fixedDice.set(true);
        var check = begin("COINS", false);
        jdbc.update("UPDATE pending_game_check SET expires_at=? WHERE id=?", expiry, check.getId());
        var transactional = mock(PendingCheckService.class);
        doAnswer(inv -> { maintenanceTx.executeWithoutResult(status -> rolls.processExpiredCheck(inv.getArgument(0))); return null; })
                .when(transactional).processExpiredCheck(anyLong());
        doAnswer(inv -> { maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(inv.getArgument(0))); return null; })
                .when(transactional).cancelDamagedCheck(anyLong());
        var scheduler = new PendingCheckScheduler(checks, transactional);
        // 避免测试中大量预期异常淹没输出；生产限频日志由独立测试验证。
        var logger = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(PendingCheckScheduler.class);
        var level = logger.getLevel(); logger.setLevel(ch.qos.logback.classic.Level.OFF);
        try {
            scheduler.processExpiredChecks();
            if (failureCount > 200) {
                assertEquals("WAITING_ROLL", checks.selectById(check.getId()).getStatus());
                verify(transactional, times(200)).processExpiredCheck(anyLong());
                scheduler.processExpiredChecks();
            }
            assertEquals("COMPLETED", checks.selectById(check.getId()).getStatus());
            assertEquals(14, players.selectById(2L).getCoins());
            assertEquals(failureCount, jdbc.queryForObject("SELECT COUNT(*) FROM pending_game_check WHERE game_id=999 AND status='WAITING_ROLL'", Integer.class));
            scheduler.processExpiredChecks();
            verify(transactional, times(2)).processExpiredCheck(1L);
        } finally { logger.setLevel(level); }
    }

    @Test
    void 实际SQL损坏扫描包含空截止时间及未过期快照缺失但不包含已结束记录() {
        var check = begin("COINS", false);
        assertTrue(checks.selectDamagedPage(0, 50).isEmpty());
        jdbc.update("UPDATE pending_game_check SET expires_at=NULL WHERE id=?", check.getId());
        assertTrue(checks.selectExpiredPage(java.time.LocalDateTime.now(), null, 0, 50).isEmpty());
        assertEquals(check.getId(), checks.selectDamagedPage(0, 50).get(0).getId());
        assertTrue(checks.selectDamagedPage(check.getId(), 50).isEmpty());
        maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(check.getId()));
        assertTrue(checks.selectDamagedPage(0, 50).isEmpty());
        players.updateSocialPoints(2L, 3);
        var second = begin("COINS", false);
        jdbc.update("UPDATE pending_game_check SET difficulty=NULL WHERE id=?", second.getId());
        assertEquals(second.getId(), checks.selectDamagedPage(0, 1).get(0).getId());
    }

    @Test
    void 未过期正常记录与重复完成扫描均不改变状态资源或版本() {
        var check = begin("COINS", false);
        long version = sessions.selectById(1L).getStateVersion();
        int eventCount = count("game_event_log");
        maintenanceTx.executeWithoutResult(status -> rolls.processExpiredCheck(check.getId()));
        maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(check.getId()));
        assertEquals("WAITING_ROLL", checks.selectById(check.getId()).getStatus());
        assertEquals(version, sessions.selectById(1L).getStateVersion());
        assertEquals(eventCount, count("game_event_log"));
        roll(check, 6, "complete-before-scan");
        version = sessions.selectById(1L).getStateVersion(); eventCount = count("game_event_log");
        maintenanceTx.executeWithoutResult(status -> rolls.processExpiredCheck(check.getId()));
        maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(check.getId()));
        assertEquals(version, sessions.selectById(1L).getStateVersion());
        assertEquals(eventCount, count("game_event_log"));
        assertEquals(14, players.selectById(2L).getCoins());
    }

    @Test
    void 损坏判定取消保留历史成功与目标且已结束对局不再增加版本() {
        roll(begin("COINS", true), 6, "previous-success");
        players.updateSocialPoints(2L, 3);
        var check = begin("PRESTIGE", true);
        jdbc.update("UPDATE pending_game_check SET difficulty=NULL WHERE id=?", check.getId());
        jdbc.update("UPDATE game_session SET status='FINISHED' WHERE id=1");
        long version = sessions.selectById(1L).getStateVersion();
        maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(check.getId()));
        assertEquals("CANCELLED", checks.selectById(check.getId()).getStatus());
        assertEquals(version, sessions.selectById(1L).getStateVersion());
        assertActive(1);
        assertEquals(14, players.selectById(2L).getCoins());
        var view = query.getAcceptedPlayerQuests(1L, 2L).getQuests().get(0);
        assertTrue(view.getObjectives().get(0).completed());
        assertEquals(1, view.getContinuousTask().recordedSuccessCount());
        assertEquals(1, view.getContinuousTask().recordedFinalCheckCount());
    }

    @Test
    void 兜底等待锁期间对局回合变化依据最新版本取消而非旧快照结算() throws Exception {
        var check = begin("COINS", true);
        jdbc.update("UPDATE pending_game_check SET expires_at=? WHERE id=?", java.time.LocalDateTime.now().minusMinutes(1), check.getId());
        var located = new CountDownLatch(1);
        doAnswer(inv -> {
            var snapshot = sql.getMapper(PendingGameCheckMapper.class).selectById(check.getId());
            located.countDown(); return snapshot;
        }).when(checks).selectById(check.getId());
        var pool = Executors.newSingleThreadExecutor();
        var future = new java.util.concurrent.atomic.AtomicReference<Future<?>>();
        try {
            tx.executeWithoutResult(status -> {
                sessions.selectByIdForUpdate(1L);
                future.set(pool.submit(() -> maintenanceTx.executeWithoutResult(inner -> rolls.processExpiredCheck(check.getId()))));
                try { assertTrue(located.await(5, TimeUnit.SECONDS)); }
                catch (InterruptedException interrupted) { throw new RuntimeException(interrupted); }
                jdbc.update("UPDATE game_session SET current_turn_user_id=4,state_version=state_version+1 WHERE id=1");
            });
            future.get().get(15, TimeUnit.SECONDS);
            assertEquals("CANCELLED", checks.selectById(check.getId()).getStatus());
            assertEquals("CONTEXT_INVALIDATED", checks.selectById(check.getId()).getCancellationReason());
            assertEquals(check.getStateVersion() + 2, sessions.selectById(1L).getStateVersion());
            assertEquals(10, players.selectById(2L).getCoins());
            assertActive(0);
            assertEquals(0, count("game_check_log"));
        } finally { pool.shutdownNow(); assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS)); }
    }

    @Test
    void 取消同局其他玩家旧损坏判定同步正常判定版本且刷新后只结算一次() throws Exception {
        var normal = begin("COINS", true);
        var old = otherPending(normal, 20L);
        jdbc.update("UPDATE pending_game_check SET modifier=NULL,state_version=1 WHERE id=?", old.getId());
        var before = pendingWithoutVersion(normal.getId());
        maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(old.getId()));
        var refreshed = checks.selectById(normal.getId());
        assertEquals("WAITING_ROLL", refreshed.getStatus());
        assertEquals(normal.getStateVersion() + 1, refreshed.getStateVersion());
        assertEquals(before, pendingWithoutVersion(normal.getId()));
        assertEquals(sessions.selectById(1L).getStateVersion(), rolls.getPendingCheck(1L, "Bearer test").getStateVersion());
        assertEquals(0, players.selectById(2L).getCurrentSocialPoints());
        assertEquals(com.ariaplume.es.common.enums.ErrorCode.GAME_STATE_VERSION_EXPIRED,
                assertThrows(BusinessException.class, () -> roll(normal, 6, "old-version-new-click")).getErrorCode());
        assertEquals("WAITING_ROLL", checks.selectById(normal.getId()).getStatus());
        var result = roll(refreshed, 6, "fresh-version");
        assertEquals(14, players.selectById(2L).getCoins());
        assertActive(1);
        assertEquals(1, count("game_check_log"));
        assertEquals(json.writeValueAsString(result), json.writeValueAsString(roll(refreshed, 6, "fresh-version")));
        assertEquals(14, players.selectById(2L).getCoins());
    }

    @Test
    void 回合变化或版本过期的提交不结算且幂等占位回滚() {
        var check = begin("COINS", true);
        jdbc.update("UPDATE game_session SET state_version=state_version+1");
        int dedupCount = count("game_request_dedup");
        assertThrows(BusinessException.class, () -> roll(check, 6, "expired"));
        assertEquals(dedupCount, count("game_request_dedup"));
        assertActive(0);
        assertEquals("WAITING_ROLL", checks.selectById(check.getId()).getStatus());
    }

    @Test
    void 正常到期判定在其他旧记录取消后继续兜底() {
        fixedDice.set(true);
        var normal = begin("COINS", true);
        var old = otherPending(normal, 20L);
        jdbc.update("UPDATE pending_game_check SET attribute_value=NULL WHERE id=?", old.getId());
        jdbc.update("UPDATE pending_game_check SET expires_at=? WHERE id=?", java.time.LocalDateTime.now().minusMinutes(1), normal.getId());
        maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(old.getId()));
        assertEquals(sessions.selectById(1L).getStateVersion(), checks.selectById(normal.getId()).getStateVersion());
        maintenanceTx.executeWithoutResult(status -> rolls.processExpiredCheck(normal.getId()));
        assertEquals("COMPLETED", checks.selectById(normal.getId()).getStatus());
        assertTrue(checks.selectById(normal.getId()).getFallbackUsed());
        assertEquals(14, players.selectById(2L).getCoins());
        assertActive(1);
        assertEquals(1, count("game_check_log"));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM game_event_log WHERE event_type='CHECK_CANCELLED'", Integer.class));
    }

    @Test
    void 重掷版本同步只改版本原请求重放保留旧响应且修改版本使用原ID冲突() throws Exception {
        reroll.set(true);
        var initial = begin("COINS", true);
        var firstResponse = roll(initial, 1, "reroll-first-response");
        var rerollCheck = checks.selectById(initial.getId());
        assertEquals("FREE_REROLL", rerollCheck.getRollType());
        var before = pendingWithoutVersion(initial.getId());
        String saved = jdbc.queryForObject("SELECT response_json FROM game_request_dedup WHERE request_id='reroll-first-response'", String.class);
        var old = otherPending(rerollCheck, 20L);
        jdbc.update("UPDATE pending_game_check SET modifier=NULL WHERE id=?", old.getId());
        maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(old.getId()));
        var refreshed = checks.selectById(initial.getId());
        assertEquals(rerollCheck.getStateVersion() + 1, refreshed.getStateVersion());
        assertEquals(before, pendingWithoutVersion(initial.getId()));
        assertEquals(json.writeValueAsString(firstResponse), json.writeValueAsString(roll(initial, 1, "reroll-first-response")));
        assertEquals(saved, jdbc.queryForObject("SELECT response_json FROM game_request_dedup WHERE request_id='reroll-first-response'", String.class));
        assertEquals(com.ariaplume.es.common.enums.ErrorCode.REQUEST_ID_CONFLICT,
                assertThrows(BusinessException.class, () -> roll(refreshed, 1, "reroll-first-response")).getErrorCode());
        assertEquals(0, players.selectById(2L).getCurrentSocialPoints());
        assertEquals(10, players.selectById(2L).getCoins());
        var completed = roll(refreshed, 6, "reroll-new-click-after-refresh");
        assertEquals("COMPLETED", completed.getPendingCheck().getStatus());
        assertEquals(14, players.selectById(2L).getCoins());
        assertActive(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"OLD_TURN", "OLD_VERSION", "WRONG_CELL", "MISSING_ATTRIBUTE", "MISSING_MODIFIER",
            "MISSING_DIFFICULTY", "MISSING_EXPIRY", "MISSING_ATTRIBUTE_TYPE", "WRONG_USER", "PLAYER_USER_MISMATCH",
            "PLAYER_OTHER_GAME", "PLAYER_MISSING", "OTHER_GAME", "COMPLETED", "CANCELLED"})
    void 无效或其他对局记录不能被版本同步救活(String invalid) {
        var normal = begin("COINS", false);
        var old = otherPending(normal, 20L);
        jdbc.update("UPDATE pending_game_check SET modifier=NULL WHERE id=?", old.getId());
        switch (invalid) {
            case "OLD_TURN" -> jdbc.update("UPDATE pending_game_check SET turn_seq=0 WHERE id=?", normal.getId());
            case "OLD_VERSION" -> jdbc.update("UPDATE pending_game_check SET state_version=1 WHERE id=?", normal.getId());
            case "WRONG_CELL" -> jdbc.update("UPDATE pending_game_check SET quest_point_cell_id=10 WHERE id=?", normal.getId());
            case "MISSING_ATTRIBUTE" -> jdbc.update("UPDATE pending_game_check SET attribute_value=NULL WHERE id=?", normal.getId());
            case "MISSING_MODIFIER" -> jdbc.update("UPDATE pending_game_check SET modifier=NULL WHERE id=?", normal.getId());
            case "MISSING_DIFFICULTY" -> jdbc.update("UPDATE pending_game_check SET difficulty=NULL WHERE id=?", normal.getId());
            case "MISSING_EXPIRY" -> jdbc.update("UPDATE pending_game_check SET expires_at=NULL WHERE id=?", normal.getId());
            case "MISSING_ATTRIBUTE_TYPE" -> jdbc.update("UPDATE pending_game_check SET attribute_type=NULL WHERE id=?", normal.getId());
            case "WRONG_USER" -> jdbc.update("UPDATE pending_game_check SET user_id=99 WHERE id=?", normal.getId());
            case "PLAYER_USER_MISMATCH" -> jdbc.update("UPDATE game_player SET user_id=99 WHERE id=2");
            case "PLAYER_OTHER_GAME" -> jdbc.update("UPDATE game_player SET game_id=2 WHERE id=2");
            case "PLAYER_MISSING" -> jdbc.update("UPDATE pending_game_check SET player_id=999 WHERE id=?", normal.getId());
            case "OTHER_GAME" -> jdbc.update("UPDATE pending_game_check SET game_id=2 WHERE id=?", normal.getId());
            case "COMPLETED", "CANCELLED" -> jdbc.update("UPDATE pending_game_check SET status=? WHERE id=?", invalid, normal.getId());
            default -> throw new IllegalArgumentException(invalid);
        }
        var before = jdbc.queryForMap("SELECT * FROM pending_game_check WHERE id=?", normal.getId());
        maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(old.getId()));
        assertEquals(before, jdbc.queryForMap("SELECT * FROM pending_game_check WHERE id=?", normal.getId()));
        verify(checks, never()).synchronizeWaitingVersion(eq(normal.getId()), any(), any(), any());
        assertEquals("CANCELLED", checks.selectById(old.getId()).getStatus());
    }

    @ParameterizedTest
    @ValueSource(strings = {"SYNC", "EVENT"})
    void 同步或取消事件失败回滚游戏异常判定正常判定及事件(String failAt) {
        var normal = begin("COINS", true);
        var old = otherPending(normal, 20L);
        jdbc.update("UPDATE pending_game_check SET modifier=NULL WHERE id=?", old.getId());
        var allBefore = jdbc.queryForList("SELECT * FROM pending_game_check ORDER BY id");
        var sessionBefore = jdbc.queryForMap("SELECT * FROM game_session WHERE id=1");
        int eventsBefore = count("game_event_log");
        if (failAt.equals("SYNC")) {
            doAnswer(inv -> {
                // 实际执行版本 UPDATE 后制造影响行数异常，确认之前的取消和同步都能回滚。
                sql.getMapper(PendingGameCheckMapper.class).synchronizeWaitingVersion(inv.getArgument(0), inv.getArgument(1), inv.getArgument(2), inv.getArgument(3));
                return 0;
            }).when(checks).synchronizeWaitingVersion(eq(normal.getId()), eq(1L), any(), any());
        } else failLateEvent.set(true);
        assertThrows(RuntimeException.class, () -> maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(old.getId())));
        assertEquals(allBefore, jdbc.queryForList("SELECT * FROM pending_game_check ORDER BY id"));
        assertEquals(sessionBefore, jdbc.queryForMap("SELECT * FROM game_session WHERE id=1"));
        assertEquals(eventsBefore, count("game_event_log"));
        assertEquals(10, players.selectById(2L).getCoins());
        assertActive(0);
        failLateEvent.set(false);
        doAnswer(inv -> sql.getMapper(PendingGameCheckMapper.class).synchronizeWaitingVersion(inv.getArgument(0), inv.getArgument(1), inv.getArgument(2), inv.getArgument(3)))
                .when(checks).synchronizeWaitingVersion(any(), any(), any(), any());
        maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(old.getId()));
        assertEquals(normal.getStateVersion() + 1, checks.selectById(normal.getId()).getStateVersion());
    }

    @Test
    void 多次取消不同旧记录连续同步且重复取消不更新正常记录() {
        var normal = begin("COINS", true);
        var first = otherPending(normal, 20L);
        var second = otherPending(normal, 21L);
        jdbc.update("UPDATE pending_game_check SET modifier=NULL WHERE id IN (?,?)", first.getId(), second.getId());
        var before = pendingWithoutVersion(normal.getId());
        maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(first.getId()));
        maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(second.getId()));
        assertEquals(normal.getStateVersion() + 2, checks.selectById(normal.getId()).getStateVersion());
        assertEquals(before, pendingWithoutVersion(normal.getId()));
        var allAfter = jdbc.queryForList("SELECT * FROM pending_game_check ORDER BY id");
        clearInvocations(checks);
        maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(first.getId()));
        maintenanceTx.executeWithoutResult(status -> rolls.processExpiredCheck(second.getId()));
        assertEquals(allAfter, jdbc.queryForList("SELECT * FROM pending_game_check ORDER BY id"));
        verify(checks, never()).synchronizeWaitingVersion(any(), any(), any(), any());
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM game_event_log WHERE event_type='CHECK_CANCELLED'", Integer.class));
        roll(checks.selectById(normal.getId()), 6, "after-two-cancellations");
        assertEquals(14, players.selectById(2L).getCoins());
        assertActive(1);
    }

    @Test
    void 同步SQL必须匹配原状态原版本与对局且仅更新版本() {
        var normal = begin("COINS", false);
        var before = jdbc.queryForMap("SELECT * FROM pending_game_check WHERE id=?", normal.getId());
        assertEquals(0, checks.synchronizeWaitingVersion(normal.getId(), 1L, normal.getStateVersion() - 1, 9L));
        assertEquals(0, checks.synchronizeWaitingVersion(normal.getId(), 2L, normal.getStateVersion(), 9L));
        assertEquals(before, jdbc.queryForMap("SELECT * FROM pending_game_check WHERE id=?", normal.getId()));
        jdbc.update("UPDATE pending_game_check SET status='CANCELLED' WHERE id=?", normal.getId());
        assertEquals(0, checks.synchronizeWaitingVersion(normal.getId(), 1L, normal.getStateVersion(), 9L));
    }

    @Test
    void 玩家提交与另一玩家旧记录取消并发不死锁不重复结算也不误取消() throws Exception {
        var normal = begin("COINS", true);
        var old = otherPending(normal, 20L);
        jdbc.update("UPDATE pending_game_check SET modifier=NULL WHERE id=?", old.getId());
        var gate = new CountDownLatch(1);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var player = pool.submit(() -> {
                gate.await();
                try { return roll(normal, 6, "concurrent-normal"); }
                catch (BusinessException error) {
                    assertEquals(com.ariaplume.es.common.enums.ErrorCode.GAME_STATE_VERSION_EXPIRED, error.getErrorCode());
                    return roll(checks.selectById(normal.getId()), 6, "concurrent-refreshed");
                }
            });
            var maintenance = pool.submit(() -> { gate.await(); maintenanceTx.executeWithoutResult(status -> rolls.cancelDamagedCheck(old.getId())); return true; });
            gate.countDown();
            assertEquals("COMPLETED", player.get(15, TimeUnit.SECONDS).getPendingCheck().getStatus());
            assertTrue(maintenance.get(15, TimeUnit.SECONDS));
            assertEquals("COMPLETED", checks.selectById(normal.getId()).getStatus());
            assertEquals("CANCELLED", checks.selectById(old.getId()).getStatus());
            assertEquals(normal.getStateVersion() + 2, sessions.selectById(1L).getStateVersion());
            assertEquals(14, players.selectById(2L).getCoins());
            assertEquals(0, players.selectById(2L).getCurrentSocialPoints());
            assertEquals(1, count("game_check_log"));
            assertActive(1);
        } finally { pool.shutdownNow(); assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS)); }
    }

    @Test
    void 原request重放与新request已结算查询均不会再次领奖() throws Exception {
        var check = begin("COINS", false);
        var first = roll(check, 6, "same-click");
        var replay = roll(check, 6, "same-click");
        assertEquals(json.writeValueAsString(first), json.writeValueAsString(replay));
        var other = roll(check, 6, "other-click");
        assertTrue(other.isIdempotentReplay());
        assertEquals(0, other.getQuestUpdates().get(0).getRewardCoins());
        assertEquals(14, players.selectById(2L).getCoins());
        assertEquals(1, count("game_check_log"));
        assertEquals(4, count("game_event_log"));
        assertThrows(BusinessException.class, () -> roll(check, 1, "same-click"));
    }

    @Test
    void 两线程相同或不同请求编号同时提交最终判定均只领奖一次() throws Exception {
        var check = begin("COINS", false);
        var gate = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            var one = pool.submit(() -> { gate.await(); return roll(check, 6, "parallel-one"); });
            var two = pool.submit(() -> { gate.await(); return roll(check, 6, "parallel-one"); });
            gate.countDown();
            assertEquals(json.writeValueAsString(one.get(15, TimeUnit.SECONDS)), json.writeValueAsString(two.get(15, TimeUnit.SECONDS)));
            assertEquals(14, players.selectById(2L).getCoins());
            assertEquals(1, count("game_check_log"));
        } finally { pool.shutdownNow(); assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS)); }
        players.updateSocialPoints(2L, 3);
        var secondCheck = begin("COINS", false);
        ExecutorService secondPool = Executors.newFixedThreadPool(2);
        try {
            var one = secondPool.submit(() -> roll(secondCheck, 6, "different-one"));
            var two = secondPool.submit(() -> roll(secondCheck, 6, "different-two"));
            var responses = List.of(one.get(15, TimeUnit.SECONDS), two.get(15, TimeUnit.SECONDS));
            assertEquals(1, responses.stream().filter(CheckRollResponse::isIdempotentReplay).count());
            assertEquals(18, players.selectById(2L).getCoins());
            assertEquals(2, count("game_check_log"));
        } finally { secondPool.shutdownNow(); assertTrue(secondPool.awaitTermination(5, TimeUnit.SECONDS)); }
    }

    @Test
    void 声望奖励达到二十正常结束对局且不宣告任务完成() {
        players.updatePrestige(2L, 18);
        var result = roll(begin("PRESTIGE", false), 6, "win");
        assertEquals("FINISHED", sessions.selectById(1L).getStatus());
        assertEquals(3L, sessions.selectById(1L).getWinnerUserId());
        assertEquals(20, result.getPlayerViewState().getPlayers().get(0).getPrestige());
        assertActive(1);
        verify(roomLifecycle).resetRoomAfterGame(1L);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void 后续事件失败资源结果目标进度幂等与事件全部回滚后可重试(boolean success) {
        var check = begin("COINS", true);
        long version = sessions.selectById(1L).getStateVersion();
        int requestCount = count("game_request_dedup");
        int eventCount = count("game_event_log");
        failLateEvent.set(true);
        assertThrows(IllegalStateException.class, () -> roll(check, success ? 6 : 1, "rollback"));
        assertEquals(10, players.selectById(2L).getCoins());
        assertActive(0);
        assertEquals("WAITING_ROLL", checks.selectById(check.getId()).getStatus());
        assertNull(checks.selectById(check.getId()).getQuestResolution());
        assertEquals(version, sessions.selectById(1L).getStateVersion());
        assertEquals(requestCount, count("game_request_dedup"));
        assertEquals(eventCount, count("game_event_log"));
        assertEquals(0, count("game_check_log"));
        failLateEvent.set(false);
        roll(check, success ? 6 : 1, "rollback");
        assertEquals(success ? 14 : 8, players.selectById(2L).getCoins());
    }

    @Test
    void 旧记录不会猜测已支付保留费且查询无副作用() {
        jdbc.update("INSERT INTO pending_game_check(game_id,player_id,player_quest_id,status,success) VALUES(1,2,100,'COMPLETED',FALSE)");
        var before = query.getAcceptedPlayerQuests(1L, 2L).getQuests().get(0);
        assertEquals("PARTIAL", before.getObjectivesStatus());
        assertFalse(before.getObjectives().get(0).stateAvailable());
        assertFalse(before.getContinuousTask().historyComplete());
        assertEquals(1, before.getContinuousTask().unclassifiedFinalCheckCount());
        assertEquals(0, before.getContinuousTask().recordedRetentionCount());
        assertEquals(before.getContinuousTask(), query.getAcceptedPlayerQuests(1L, 2L).getQuests().get(0).getContinuousTask());
        assertEquals(10, players.selectById(2L).getCoins());
        assertEquals(0, count("game_event_log"));
    }

    @Test
    void 奖励选项必须发起时保存且错误选项不扣社交() {
        assertThrows(BusinessException.class, () -> begin("PARTNER", false));
        assertEquals(3, players.selectById(2L).getCurrentSocialPoints());
        assertEquals(0, count("pending_game_check"));
        var check = begin("COINS", false);
        assertEquals("COINS", checks.selectById(check.getId()).getRewardChoice());
        var result = roll(check, 6, "saved-choice");
        assertEquals("SUCCESS_REWARDED", result.getPendingCheck().getQuestResolution());
        assertEquals(4, result.getQuestUpdates().get(0).getRewardCoins());
        assertEquals(0, result.getQuestUpdates().get(0).getRewardPrestige());
    }

    @ParameterizedTest
    @ValueSource(ints = {19, 43})
    void 任务019和043失败跳回合但任务仍进行中(int number) {
        ordinary(number, "SUCCESS_COUNT", 1, null, 1);
        var check = beginQuest(number, "PRESTIGE", false);
        var result = roll(check, 1, "ordinary-failure");
        assertEquals("IN_PROGRESS", result.getQuestUpdates().get(0).getStatus());
        assertEquals(0, count("game_quest_discard"));
        verify(effects).insert(any(PlayerEffectState.class));
        assertEquals(1, players.selectById(2L).getPrestige());
        assertFalse(eventTypes("ordinary-failure").contains("QUEST_COMPLETED"));
    }

    @Test
    void 普通任务仍完成发奖弃牌且074不会被通用完成路径推进() {
        ordinary(13, "SUCCESS_COUNT", 1, null, 0);
        roll(beginQuest(13, "PRESTIGE", false), 6, "ordinary-success");
        assertEquals("COMPLETED", quests.selectByGamePlayerAndQuest(1L, 2L, 13L).getStatus());
        assertEquals(1, count("game_quest_discard"));
        assertEquals(3, players.selectById(2L).getPrestige());
        assertActive(0);
        assertEquals(List.of("CHECK_ROLLED", "CHECK_RESOLVED", "PRESTIGE_GAINED", "QUEST_COMPLETED"), eventTypes("ordinary-success"));
        tx.execute(status -> trigger.triggerQuest(1L, players.selectById(2L), 74L, "FULL_SOCIAL_CHECK", 10, 3, 0, 3L));
        assertActive(0);
    }

    @Test
    void 掷骰任务奖励道具关联原操作并原样重放() {
        ordinaryItemReward();
        var check = beginQuest(13, "PRESTIGE", false);
        var result = roll(check, 6, "roll-item-reward");
        assertEquals(List.of("CHECK_ROLLED", "CHECK_RESOLVED", "ITEM_ACQUIRED", "PRESTIGE_GAINED", "QUEST_COMPLETED"), eventTypes("roll-item-reward"));
        assertEquals(1, count("player_item"));
        var metadata = json.readTree(jdbc.queryForObject("SELECT metadata FROM game_event_log WHERE event_type='ITEM_ACQUIRED'", String.class));
        assertEquals(113, metadata.get("playerQuestId").asLong());
        assertEquals(11, metadata.get("itemId").asLong());
        assertEquals(200, metadata.get("gameItemCardId").asLong());
        assertEquals(3, jdbc.queryForObject("SELECT event_sequence FROM game_event_log WHERE event_type='ITEM_ACQUIRED'", Integer.class));
        assertEquals(1, result.getQuestUpdates().get(0).getRewardItemCount());
        assertEquals(json.writeValueAsString(result), json.writeValueAsString(roll(check, 6, "roll-item-reward")));
        roll(check, 6, "completed-new-id");
        assertEquals(1, count("player_item")); assertEquals(1, count("game_quest_discard"));
    }

    @Test
    void 掷骰赠送事件失败回滚判定任务资源道具与幂等后可重试() {
        ordinaryItemReward();
        var check = beginQuest(13, "PRESTIGE", false);
        long version = sessions.selectById(1L).getStateVersion();
        int eventsBefore = count("game_event_log");
        int dedupBefore = count("game_request_dedup");
        failLateEvent.set(true);
        assertThrows(IllegalStateException.class, () -> roll(check, 6, "roll-reward-rollback"));
        assertEquals(version, sessions.selectById(1L).getStateVersion());
        assertEquals("WAITING_ROLL", checks.selectById(check.getId()).getStatus());
        assertEquals("IN_PROGRESS", quests.selectByGamePlayerAndQuest(1L, 2L, 13L).getStatus());
        assertEquals(1, players.selectById(2L).getPrestige());
        assertEquals(0, count("player_item")); assertEquals(0, count("game_quest_discard"));
        assertEquals(eventsBefore, count("game_event_log")); assertEquals(dedupBefore, count("game_request_dedup"));
        assertEquals("DECK", jdbc.queryForObject("SELECT card_status FROM game_item_card WHERE id=200", String.class));
        failLateEvent.set(false);
        roll(check, 6, "roll-reward-rollback"); assertEquals(1, count("player_item"));
    }

    private void ordinaryItemReward() {
        ordinary(13, "SUCCESS_COUNT", 1, null, 0);
        jdbc.update("UPDATE quest_config SET reward_item_count=1 WHERE id=13");
        jdbc.update("INSERT INTO item_config(id,item_name,item_type,enabled) VALUES(11,'掷骰奖励食品','CONSUMABLE',1)");
        jdbc.update("INSERT INTO game_item_card(id,game_id,item_id,card_status) VALUES(200,1,11,'DECK')");
    }

    @Test
    void 任务044六次尝试成功不足三次仍终止并发三金币不被旧结算复写() {
        ordinary(44, "CHECK_ATTEMPT_SUCCESS_THRESHOLD", 3, "STRENGTH,SPEED,SOCIAL,MAGIC,CHARM,MIND", 0);
        var progress = sql.getMapper(PlayerQuestCheckProgressMapper.class);
        for (String attribute : List.of("STRENGTH", "SPEED", "SOCIAL", "MAGIC", "CHARM")) progress.insertIgnore(1L, 144L, attribute, 0);
        var pending = beginQuest(44, "PRESTIGE", false);
        var result = roll(pending, 1, "cowboy-fail");
        assertEquals("TERMINATED", quests.selectByGamePlayerAndQuest(1L, 2L, 44L).getStatus());
        assertEquals(13, players.selectById(2L).getCoins());
        assertEquals("TERMINATED", result.getQuestUpdates().get(0).getStatus());
        assertEquals(3, result.getQuestUpdates().get(0).getRewardCoins());
        assertEquals(1, count("game_quest_discard"));
        assertEquals(List.of("CHECK_ROLLED", "COINS_GAINED", "QUEST_TERMINATED", "CHECK_RESOLVED"), eventTypes("cowboy-fail"));
        assertEquals(3, jdbc.queryForObject("SELECT change_amount FROM game_event_log WHERE operation_id='cowboy-fail' AND event_type='COINS_GAINED'", Integer.class));
        assertEquals(pending.getId(), Long.valueOf(jdbc.queryForObject("SELECT metadata FROM game_event_log WHERE operation_id='cowboy-fail' AND event_type='QUEST_TERMINATED'", String.class).split("checkId=")[1]));
    }

    @Test
    void 普通任务完成事件失败掷骰奖励判定事件和幂等一同回滚再重试() {
        ordinary(13, "SUCCESS_COUNT", 1, null, 0);
        var check = beginQuest(13, "PRESTIGE", false);
        long version = sessions.selectById(1L).getStateVersion();
        int requests = count("game_request_dedup");
        int eventCount = count("game_event_log");
        failLateEvent.set(true);
        assertThrows(IllegalStateException.class, () -> roll(check, 6, "complete-rollback"));
        assertEquals(version, sessions.selectById(1L).getStateVersion());
        assertEquals(requests, count("game_request_dedup")); assertEquals(eventCount, count("game_event_log"));
        assertEquals(0, count("game_check_log")); assertEquals(0, count("game_quest_discard"));
        assertEquals(1, players.selectById(2L).getPrestige());
        assertEquals("IN_PROGRESS", quests.selectByGamePlayerAndQuest(1L, 2L, 13L).getStatus());
        assertEquals("WAITING_ROLL", checks.selectById(check.getId()).getStatus());
        assertNull(GameOperationEventScope.current());
        failLateEvent.set(false);
        var response = roll(check, 6, "complete-rollback");
        assertEquals("COMPLETED", response.getQuestUpdates().get(0).getStatus());
        assertEquals(2, response.getQuestUpdates().get(0).getRewardPrestige());
        assertEquals(3, response.getPlayerViewState().getPlayers().get(0).getPrestige());
        String first = json.writeValueAsString(response);
        assertEquals(first, json.writeValueAsString(roll(check, 6, "complete-rollback")));
        roll(check, 6, "different-after-completion");
        assertEquals(3, players.selectById(2L).getPrestige());
        assertEquals(1, eventTypes("complete-rollback").stream().filter("QUEST_COMPLETED"::equals).count());
    }

    @Test
    void 最终判定监听任务链式奖励和日志进入响应并只结算一次() {
        ordinary(13, "SUCCESS_COUNT", 1, null, 0);
        ordinary(21, "SUCCESS_COUNT", 1, null, 0);
        jdbc.update("UPDATE quest_config SET quest_code='ISOLATED_ANY_CHECK',trigger_type='ANY_CHECK',reward_coins=3,reward_prestige=4 WHERE id=21");
        var check = beginQuest(13, "PRESTIGE", false);
        var response = roll(check, 6, "any-check-chain");
        assertEquals(13, players.selectById(2L).getCoins()); assertEquals(7, players.selectById(2L).getPrestige());
        assertEquals(13, response.getPlayerViewState().getPlayers().get(0).getCoins());
        assertEquals(7, response.getPlayerViewState().getPlayers().get(0).getPrestige());
        assertEquals(Set.of(113L, 121L), response.getQuestUpdates().stream().map(QuestUpdateVO::getPlayerQuestId).collect(java.util.stream.Collectors.toSet()));
        assertEquals(2, response.getQuestUpdates().size()); assertEquals(2, count("game_quest_discard"));
        assertEquals(2, eventTypes("any-check-chain").stream().filter("QUEST_COMPLETED"::equals).count());
        assertTrue(response.getPlayerFacingMessage().contains("任务"));
        int eventsBefore = count("game_event_log");
        assertEquals("COMPLETED", query.getQuestUpdateSnapshot(1L, 2L, 121L).getStatus());
        assertEquals(eventsBefore, count("game_event_log"));
        assertEquals(json.writeValueAsString(response), json.writeValueAsString(roll(check, 6, "any-check-chain")));
        roll(check, 6, "any-check-chain-new-id");
        assertEquals(eventsBefore, count("game_event_log"));
        assertEquals(13, players.selectById(2L).getCoins()); assertEquals(7, players.selectById(2L).getPrestige());
    }

    private void ordinary(int number, String mode, int target, String keys, int skip) {
        jdbc.update("INSERT INTO quest_config(id,quest_code,quest_name,enabled,trigger_type,progress_mode,target_count,check_attribute_types,difficulty_level,required_success_attributes,failure_skip_turns,reward_coins,reward_prestige,reward_item_count,quest_pool_type) VALUES(?,?,?,1,'FULL_SOCIAL_CHECK',?,?,'MIND',9,?,?,0,2,0,'PUBLIC')",
                number, String.format("OFFICIAL_QUEST_%03d", number), "回归任务", mode, target, keys, skip);
        jdbc.update("INSERT INTO player_quest(id,game_id,player_id,quest_id,progress,status) VALUES(?,1,2,?,0,'IN_PROGRESS')", number + 100, number);
    }

    private PendingGameCheck begin(String reward, boolean keep) { return beginQuest(74, reward, keep); }

    private PendingGameCheck otherPending(PendingGameCheck source, long playerId) {
        // 仅在隔离库建立另一位玩家的历史判定，保留真实活动判定唯一索引。
        jdbc.update("INSERT INTO game_player(id,game_id,user_id,initial_character_id,current_cell_id,coins,prestige,current_social_points,current_speed_points) VALUES(?,1,?,7,9,4,1,0,3)", playerId, playerId + 1000);
        jdbc.update("INSERT INTO player_quest(id,game_id,player_id,quest_id,progress,status) VALUES(?,1,?,74,0,'IN_PROGRESS')", 100 + playerId, playerId);
        var copy = new PendingGameCheck();
        org.springframework.beans.BeanUtils.copyProperties(source, copy);
        copy.setId(null); copy.setPlayerId(playerId); copy.setUserId(playerId + 1000);
        copy.setPlayerQuestId(100 + playerId); copy.setStatus("WAITING_ROLL");
        checks.insert(copy);
        return checks.selectById(copy.getId());
    }

    private Map<String, Object> pendingWithoutVersion(Long id) {
        var row = new HashMap<>(jdbc.queryForMap("SELECT * FROM pending_game_check WHERE id=?", id));
        row.remove("state_version"); row.remove("updated_at");
        return row;
    }

    private PendingGameCheck beginQuest(int number, String reward, boolean keep) {
        var req = action("QUEST_FULL_SOCIAL_CHECK", "begin-" + UUID.randomUUID(),
                Map.of("questId", number, "attributeType", "MIND", "rewardChoice", reward, "continueOnFailure", keep));
        var response = tx.execute(status -> actions.submitAction(1L, req, "Bearer test"));
        return checks.selectActiveByGameAndPlayer(1L, 2L);
    }

    private GameActionRequest action(String type, String requestId, Map<String, Object> payload) {
        var request = new GameActionRequest(); request.setPlayerId(2L); request.setStateVersion(sessions.selectById(1L).getStateVersion());
        request.setActionType(type); request.setRequestId(requestId); request.setPayload(payload); return request;
    }

    private CheckRollResponse roll(PendingGameCheck check, int dice, String requestId) {
        var request = new SubmitCheckRollRequest(); request.setDice(dice); request.setStateVersion(check.getStateVersion()); request.setRequestId(requestId);
        return tx.execute(status -> rolls.submitRoll(1L, check.getId(), request, "Bearer test"));
    }

    private void assertActive(int progress) {
        var quest = quests.selectByGamePlayerAndQuest(1L, 2L, 74L);
        assertEquals("IN_PROGRESS", quest.getStatus()); assertEquals(progress, quest.getProgress());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM game_quest_discard WHERE quest_id=74", Integer.class));
    }

    private List<String> eventTypes(String operation) {
        return jdbc.queryForList("SELECT event_type FROM game_event_log WHERE operation_id=? ORDER BY event_sequence", String.class, operation);
    }

    private int count(String table) { return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class); }

    private void table(String name, Class<?> type) {
        List<String> columns = new ArrayList<>();
        for (var field : type.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            String sqlType = field.getType() == Long.class ? "BIGINT" : field.getType() == Integer.class ? "INT"
                    : field.getType() == Boolean.class ? "BOOLEAN" : field.getType() == java.time.LocalDateTime.class ? "TIMESTAMP" : mysql ? "TEXT" : "VARCHAR(4000)";
            columns.add(field.getName().replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT)
                    + " " + sqlType + (field.getName().equals("id") ? " AUTO_INCREMENT PRIMARY KEY" : ""));
        }
        jdbc.execute("CREATE TABLE " + name + "(" + String.join(",", columns) + ")");
    }

    private <T> T construct(Class<T> type, Map<Class<?>, Object> bindings) throws Exception {
        var ctor = type.getConstructors()[0];
        return type.cast(ctor.newInstance(Arrays.stream(ctor.getParameterTypes())
                .map(p -> bindings.containsKey(p) ? bindings.get(p) : mock(p)).toArray()));
    }
}
