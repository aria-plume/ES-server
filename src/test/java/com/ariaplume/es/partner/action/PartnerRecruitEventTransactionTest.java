package com.ariaplume.es.partner.action;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.boss.entity.BossConfig;
import com.ariaplume.es.boss.entity.GameBoss;
import com.ariaplume.es.boss.mapper.BossConfigMapper;
import com.ariaplume.es.boss.mapper.GameBossMapper;
import com.ariaplume.es.boss.service.BossRuntimeService;
import com.ariaplume.es.boss.service.impl.BossRuntimeServiceImpl;
import com.ariaplume.es.boss.effect.*;
import com.ariaplume.es.boss.effect.impl.*;
import com.ariaplume.es.boss.mainquest.BossMainQuestRegistry;
import com.ariaplume.es.effect.mapper.PlayerEffectStateMapper;
import com.ariaplume.es.character.service.CharacterSkillService;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.effect.entity.PlayerEffectState;
import com.ariaplume.es.game.action.AvailableActionService;
import com.ariaplume.es.game.action.execution.*;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.*;
import com.ariaplume.es.game.idempotency.GameRequestIdempotencyService;
import com.ariaplume.es.game.idempotency.impl.GameRequestIdempotencyServiceImpl;
import com.ariaplume.es.game.idempotency.mapper.GameRequestDedupMapper;
import com.ariaplume.es.game.mapper.*;
import com.ariaplume.es.game.service.GameService;
import com.ariaplume.es.game.service.impl.GameServiceImpl;
import com.ariaplume.es.game.settlement.impl.GameSettlementServiceImpl;
import com.ariaplume.es.game.view.PlayerViewPlayerAssembler;
import com.ariaplume.es.game.vo.*;
import com.ariaplume.es.history.entity.GameEventLog;
import com.ariaplume.es.history.mapper.GameEventLogMapper;
import com.ariaplume.es.history.service.GameOperationEventScope;
import com.ariaplume.es.investigation.action.InvestigationGameActionHandler;
import com.ariaplume.es.investigation.entity.*;
import com.ariaplume.es.investigation.mapper.GameInvestigationCardMapper;
import com.ariaplume.es.investigation.service.*;
import com.ariaplume.es.investigation.service.impl.*;
import com.ariaplume.es.history.service.impl.StructuredGameEventServiceImpl;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.partner.entity.*;
import com.ariaplume.es.partner.mapper.*;
import com.ariaplume.es.partner.service.*;
import com.ariaplume.es.partner.service.impl.*;
import com.ariaplume.es.quest.entity.*;
import com.ariaplume.es.quest.event.*;
import com.ariaplume.es.quest.mapper.*;
import com.ariaplume.es.quest.service.*;
import com.ariaplume.es.quest.service.impl.*;
import com.ariaplume.es.quest.service.result.QuestAcceptResult;
import com.ariaplume.es.quest.vo.*;
import com.ariaplume.es.room.lifecycle.RoomGameLifecycleService;
import com.ariaplume.es.rule.check.GameCheckService;
import com.ariaplume.es.rule.check.mapper.PendingGameCheckMapper;
import com.ariaplume.es.rule.check.vo.GameCheckResult;
import com.ariaplume.es.rule.condition.*;
import com.ariaplume.es.shop.entity.*;
import com.ariaplume.es.shop.mapper.*;
import com.ariaplume.es.shop.service.PlayerInventoryService;
import com.ariaplume.es.shop.service.impl.ItemDeckServiceImpl;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.*;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.mybatis.spring.SqlSessionTemplate;
import org.mockito.AdditionalAnswers;
import org.mybatis.spring.transaction.SpringManagedTransactionFactory;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.lang.reflect.Modifier;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// 使用真实 Mapper、招募/奖励/事件/幂等服务及事务代理；只写显式隔离库。
class PartnerRecruitEventTransactionTest {
    private JdbcTemplate jdbc;
    private SqlSessionTemplate sql;
    private boolean mysql;
    private GameService service;
    private GamePlayerMapper players;
    private GameSessionMapper sessions;
    private PartnerSkillRuleService rules;
    private GameCheckService checks;
    private QuestActionService questActions;
    private QuestActionServiceImpl realQuestActions;
    private QuestOfferService questBoard;
    private ConditionChecker conditions;
    private QuestRewardItemEventService questEvents;
    private MapCell currentCell;
    private PartnerOfferServiceImpl offers;
    private QuestTriggerServiceImpl trigger;
    private PartnerItemEffectServiceImpl partnerItems;
    private StructuredGameEventServiceImpl events;
    private List<com.ariaplume.es.partner.service.intercept.PartnerRecruitInterceptionService> interceptors;
    private TransactionTemplate tx;
    private BossRuntimeService bossRuntime;
    private boolean showObjectives;
    private PlayerQuestQueryService realQuestQuery;
    private int duelAttackAttribute = 5;
    private int duelDefendAttribute = 1;
    private Map<Class<?>,Object> bossBindings;
    private PartnerSkillMapper investigationSkills;
    private PlayerInventoryService investigationInventory;
    private InvestigationPointService investigationPoints;
    private com.ariaplume.es.character.entity.CharacterConfig investigationCharacter;
    private int investigationAttribute = 6;
    private int investigationDifficulty = 12;
    private final JsonMapper json = JsonMapper.builder().build();

    @BeforeEach
    void setUp() throws Exception {
        String isolatedUrl = System.getenv("ES_PENDING_ISOLATED_MYSQL_URL");
        mysql = isolatedUrl != null && !isolatedUrl.isBlank();
        DataSource ds;
        if (mysql) {
            if (!isolatedUrl.matches("jdbc:mysql://127\\.0\\.0\\.1:(?!3306/|33060/)\\d+/"))
                throw new IllegalArgumentException("必须使用独立本机 MySQL 端口和无库名根 URL");
            String name = "es_partner_isolated_" + UUID.randomUUID().toString().replace("-", "");
            new JdbcTemplate(new DriverManagerDataSource(isolatedUrl, "root", ""))
                    .execute("CREATE DATABASE " + name + " CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci");
            ds = new DriverManagerDataSource(isolatedUrl + name + "?useSSL=false&allowPublicKeyRetrieval=true&characterEncoding=UTF-8", "root", "");
        } else {
            var h2 = new JdbcDataSource();
            h2.setURL("jdbc:h2:mem:partner_events_" + UUID.randomUUID() + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000");
            ds = h2;
        }
        jdbc = new JdbcTemplate(ds);
        table("game_session", GameSession.class); table("game_player", GamePlayer.class);
        table("game_event_log", GameEventLog.class); table("game_action_log", GameActionLog.class);
        table("game_check_log", GameCheckLog.class);
        table("investigation_card_config", InvestigationCardConfig.class);
        table("game_investigation_card", GameInvestigationCard.class);
        table("boss_config", BossConfig.class); table("game_boss", GameBoss.class);
        jdbc.execute("CREATE UNIQUE INDEX boss_once ON game_boss(game_id,boss_id)");
        table("partner_config", PartnerConfig.class); table("player_partner", PlayerPartner.class);
        table("player_partner_offer", PlayerPartnerOffer.class); table("game_partner_card", GamePartnerCard.class);
        table("partner_recruit_condition", PartnerRecruitCondition.class); table("player_effect_state", PlayerEffectState.class);
        table("quest_config", QuestConfig.class); table("player_quest", PlayerQuest.class);
        table("player_quest_offer", PlayerQuestOffer.class);
        table("item_config", ItemConfig.class); table("player_item", PlayerItem.class); table("game_item_card", GameItemCard.class);
        jdbc.execute("ALTER TABLE player_partner_offer ADD resolved_at TIMESTAMP");
        jdbc.execute("CREATE UNIQUE INDEX partner_pool ON game_partner_card(game_id,partner_id)");
        jdbc.execute("CREATE TABLE partner_attribute(partner_id BIGINT PRIMARY KEY,attr_strength INT,attr_speed INT,attr_magic INT,attr_charm INT,attr_mind INT,attr_social INT)");
        jdbc.execute("CREATE TABLE partner_skill(id BIGINT AUTO_INCREMENT PRIMARY KEY,partner_id BIGINT,skill_type VARCHAR(32),skill_slot INT,enabled INT,sort_order INT,skill_text VARCHAR(200),effect_id VARCHAR(150))");
        jdbc.execute("CREATE TABLE game_quest_discard(game_id BIGINT,quest_id BIGINT,reason VARCHAR(32),UNIQUE(game_id,quest_id))");
        jdbc.execute("CREATE TABLE player_quest_check_progress(id BIGINT AUTO_INCREMENT PRIMARY KEY,game_id BIGINT,player_quest_id BIGINT,attribute_type VARCHAR(64),success INT,UNIQUE(player_quest_id,attribute_type))");
        jdbc.execute("CREATE TABLE game_request_dedup(id BIGINT AUTO_INCREMENT PRIMARY KEY,game_id BIGINT,player_id BIGINT,request_id VARCHAR(64),request_kind VARCHAR(32),request_hash VARCHAR(64),status VARCHAR(32),response_json TEXT,created_at TIMESTAMP DEFAULT NOW(),completed_at TIMESTAMP,UNIQUE(game_id,player_id,request_id))");
        jdbc.execute("CREATE TABLE quest_event_objective_config(id BIGINT AUTO_INCREMENT PRIMARY KEY,quest_id BIGINT,objective_no INT,event_type VARCHAR(64),required_result_type VARCHAR(64),required_cell_tag VARCHAR(64),required_object_type VARCHAR(64),required_object_code VARCHAR(64),target_count INT,enabled INT)");
        jdbc.execute("CREATE TABLE player_quest_objective_progress(id BIGINT AUTO_INCREMENT PRIMARY KEY,player_quest_id BIGINT,objective_id BIGINT,completed_count INT DEFAULT 0,internal_count INT DEFAULT 0,updated_at TIMESTAMP DEFAULT NOW(),UNIQUE(player_quest_id,objective_id))");
        jdbc.execute("CREATE TABLE quest_event_consumption(id BIGINT AUTO_INCREMENT PRIMARY KEY,event_id BIGINT,player_quest_id BIGINT,objective_id BIGINT,UNIQUE(event_id,player_quest_id,objective_id))");

        var cfg = new Configuration(new Environment("isolated-partner", new SpringManagedTransactionFactory(), ds));
        cfg.setMapUnderscoreToCamelCase(true);
        for (String mapper : List.of("game/GameSessionMapper", "game/GamePlayerMapper", "game/GameActionLogMapper",
                "game/GameRequestDedupMapper", "history/GameEventLogMapper", "partner/PartnerConfigMapper",
                "partner/PlayerPartnerMapper", "partner/GamePartnerCardMapper", "partner/PlayerPartnerOfferMapper",
                "partner/PartnerRecruitConditionMapper", "quest/QuestConfigMapper", "quest/PlayerQuestMapper",
                "quest/PlayerQuestCheckProgressMapper", "quest/QuestEventObjectiveMapper", "shop/ItemConfigMapper",
                "shop/PlayerItemMapper", "shop/GameItemCardMapper", "quest/PlayerQuestOfferMapper",
                "game/GameCheckLogMapper", "boss/BossConfigMapper", "boss/GameBossMapper",
                "effect/PlayerEffectStateMapper", "quest/QuestPresentationMapper",
                "Investigation/GameInvestigationCardMapper")) {
            String path = "mapper/" + mapper + ".xml";
            try (var input = getClass().getClassLoader().getResourceAsStream(path)) {
                new XMLMapperBuilder(input, cfg, path, cfg.getSqlFragments()).parse();
            }
        }
        sql = new SqlSessionTemplate(new SqlSessionFactoryBuilder().build(cfg));
        var transactionManager = new DataSourceTransactionManager(ds);
        tx = new TransactionTemplate(transactionManager);
        players = sql.getMapper(GamePlayerMapper.class); sessions = sql.getMapper(GameSessionMapper.class);
        var partnerMapper = sql.getMapper(PlayerPartnerMapper.class);
        var cards = sql.getMapper(GamePartnerCardMapper.class);
        var configs = sql.getMapper(PartnerConfigMapper.class);
        rules = mock(PartnerSkillRuleService.class);
        checks = mock(GameCheckService.class);
        when(checks.performCheck(any())).thenReturn(new GameCheckResult(new CheckLogVO(6, "SOCIAL", 3, 0, 9, 0, true), "SUCCESS"));
        var recruitConditions = construct(PartnerRecruitConditionServiceImpl.class, Map.of(
                GamePlayerMapper.class, players, PlayerPartnerMapper.class, partnerMapper,
                PlayerItemMapper.class, sql.getMapper(PlayerItemMapper.class), GameItemCardMapper.class, sql.getMapper(GameItemCardMapper.class),
                PartnerRecruitConditionMapper.class, sql.getMapper(PartnerRecruitConditionMapper.class),
                PartnerSkillRuleService.class, rules, GameCheckService.class, checks));
        interceptors = new ArrayList<>();
        offers = new PartnerOfferServiceImpl(cards, configs, partnerMapper, sql.getMapper(PlayerPartnerOfferMapper.class),
                players, checks, recruitConditions, rules, interceptors);
        var deck = new ItemDeckServiceImpl(sql.getMapper(GameItemCardMapper.class));
        partnerItems = new PartnerItemEffectServiceImpl(rules, mock(PartnerSkillMapper.class), partnerMapper, deck,
                sql.getMapper(ItemConfigMapper.class), sql.getMapper(PlayerItemMapper.class), sql.getMapper(GameItemCardMapper.class), mock(PlayerInventoryService.class));
        var rewards = new QuestRewardServiceImpl(deck, mock(PlayerInventoryService.class), sql.getMapper(PlayerItemMapper.class),
                sql.getMapper(ItemConfigMapper.class), sql.getMapper(GameItemCardMapper.class), mock(com.ariaplume.es.effect.mapper.GameMapEffectStateMapper.class),
                cards, sql.getMapper(PlayerPartnerOfferMapper.class));
        conditions = mock(ConditionChecker.class);
        when(conditions.checkQuest(any(), any(), any())).thenReturn(ConditionCheckResult.passed());
        questActions = mock(QuestActionService.class);
        when(rules.resolveActiveQuestLimit(any(), any())).thenReturn(3);
        var characters = mock(com.ariaplume.es.character.mapper.CharacterConfigMapper.class);
        var initialCharacter = new com.ariaplume.es.character.entity.CharacterConfig();
        initialCharacter.setAttrSocial(5);
        investigationCharacter = initialCharacter;
        when(characters.selectById(7L)).thenReturn(initialCharacter);
        questBoard = mock(QuestOfferService.class);
        realQuestActions = new QuestActionServiceImpl(questBoard, sql.getMapper(PlayerQuestOfferMapper.class),
                sql.getMapper(QuestConfigMapper.class), sql.getMapper(PlayerQuestMapper.class), players, sessions,
                characters, rules, mock(QuestLifecycleEffectService.class), mock(CharacterSkillService.class));
        var characterRules = mock(CharacterSkillService.class);
        when(characterRules.resolveWinTargetPrestige(any(), anyInt())).thenReturn(20);
        var settlement = new GameSettlementServiceImpl(sessions, mock(RoomGameLifecycleService.class), sql.getMapper(GameActionLogMapper.class), characterRules);
        var bindings = new HashMap<Class<?>, Object>();
        bindings.put(QuestConfigMapper.class, sql.getMapper(QuestConfigMapper.class));
        bindings.put(PlayerQuestMapper.class, sql.getMapper(PlayerQuestMapper.class));
        bindings.put(PlayerQuestCheckProgressMapper.class, sql.getMapper(PlayerQuestCheckProgressMapper.class));
        bindings.put(GamePlayerMapper.class, players); bindings.put(GameSessionMapper.class, sessions);
        bindings.put(GameActionLogMapper.class, sql.getMapper(GameActionLogMapper.class));
        bindings.put(ConditionChecker.class, conditions); bindings.put(PartnerSkillRuleService.class, rules);
        bindings.put(PartnerItemEffectService.class, partnerItems); bindings.put(QuestRewardService.class, rewards);
        bindings.put(PlayerPartnerMapper.class, partnerMapper);
        bindings.put(PlayerItemMapper.class, sql.getMapper(PlayerItemMapper.class));
        bindings.put(GameCheckService.class, checks);
        bindings.put(QuestActionService.class, questActions);
        trigger = construct(QuestTriggerServiceImpl.class, bindings);
        // 本批决斗采用真实最终判定写入与同步监听，准备值固定以稳定覆盖胜、负、平局。
        org.springframework.context.ApplicationEventPublisher publisher = event -> {
            if (event instanceof com.ariaplume.es.rule.check.event.GameCheckCompletedEvent completed)
                new com.ariaplume.es.quest.listener.QuestCheckCompletedListener(players, trigger).onGameCheckCompleted(completed);
        };
        var checkBindings = new HashMap<Class<?>,Object>(bindings);
        investigationSkills = mock(PartnerSkillMapper.class);
        checkBindings.put(PartnerSkillMapper.class, investigationSkills);
        checkBindings.put(PlayerEffectStateMapper.class, sql.getMapper(PlayerEffectStateMapper.class));
        checkBindings.put(GameCheckLogMapper.class, sql.getMapper(GameCheckLogMapper.class));
        checkBindings.put(org.springframework.context.ApplicationEventPublisher.class, publisher);
        var engine = construct(com.ariaplume.es.rule.check.impl.GameCheckServiceImpl.class, checkBindings);
        doAnswer(inv -> {
            com.ariaplume.es.rule.check.dto.GameCheckCommand command = inv.getArgument(0);
            if (command != null && "INVESTIGATION".equals(command.getSourceType())) {
                var preparation = new com.ariaplume.es.rule.check.vo.GameCheckPreparation(
                        command.getAttributeType(), investigationAttribute, 0, investigationDifficulty, null);
                var attempt = engine.submitPreparedRoll(command, preparation, 6);
                while (!attempt.finalResult()) attempt = engine.submitPreparedRoll(command, preparation, 6);
                return new GameCheckResult(attempt.checkLog(), attempt.resultType());
            }
            if (command == null || !command.getSourceType().startsWith("QUEST_DUEL_"))
                return new GameCheckResult(new CheckLogVO(6, "SOCIAL", 3, 0, 9, 0, true), "SUCCESS");
            int attribute = command.getPlayerId().equals(2L) ? duelAttackAttribute : duelDefendAttribute;
            var attempt = engine.submitPreparedRoll(command, new com.ariaplume.es.rule.check.vo.GameCheckPreparation(
                    command.getAttributeType(), attribute, 0, 0, null), 6);
            return new GameCheckResult(attempt.checkLog(), attempt.resultType());
        }).when(checks).performCheck(any());
        events = new StructuredGameEventServiceImpl(sql.getMapper(GameEventLogMapper.class),
                new QuestGameEventDispatcherImpl(sql.getMapper(QuestEventObjectiveMapper.class), players, mock(MapCellMapper.class), trigger));
        var partnerEvents = new PartnerChangeEvents(events, players);
        var auth = mock(CurrentUserProvider.class);
        when(auth.getCurrentUserId(any())).thenReturn(3L);
        var cells = mock(MapCellMapper.class);
        currentCell = new MapCell(); currentCell.setId(9L); currentCell.setInteractionTags("PARTNER_SUMMON");
        when(cells.selectById(9L)).thenReturn(currentCell);
        var assembler = mock(PlayerViewPlayerAssembler.class);
        when(assembler.assemble(any())).thenAnswer(inv -> {
            GamePlayer p = inv.getArgument(0);
            return new PlayerViewPlayerVO(p.getId(), p.getUserId(), p.getInitialCharacterId(), 1, p.getCurrentCellId(),
                    p.getCoins(), p.getPrestige(), p.getPrestige(), p.getCurrentSpeedPoints(), p.getCurrentSocialPoints(), 1);
        });
        var available = mock(AvailableActionService.class);
        var pending = mock(PendingGameCheckMapper.class);
        var support = new GameActionSupport(auth, sessions, players, cells, sql.getMapper(GameActionLogMapper.class), available, assembler, pending);
        var questBindings = new HashMap<Class<?>, Object>(bindings);
        questBindings.put(GameActionSupport.class, support);
        questBindings.put(QuestActionService.class, realQuestActions);
        questBindings.put(QuestTriggerService.class, trigger);
        questBindings.put(MapCellMapper.class, cells);
        questBindings.put(GameItemCardMapper.class, sql.getMapper(GameItemCardMapper.class));
        questBindings.put(GamePartnerCardMapper.class, cards);
        questBindings.put(PartnerRecruitConditionMapper.class, sql.getMapper(PartnerRecruitConditionMapper.class));
        questBindings.put(ItemConfigMapper.class, sql.getMapper(ItemConfigMapper.class));
        questBindings.put(PartnerConfigMapper.class, configs);
        questBindings.put(QuestPayResourceActionService.class, construct(QuestPayResourceActionServiceImpl.class, questBindings));
        questBindings.put(QuestExchangeActionService.class, construct(QuestExchangeActionServiceImpl.class, questBindings));
        questBindings.put(com.ariaplume.es.character.mapper.CharacterConfigMapper.class, characters);
        questBindings.put(GameCheckLogMapper.class, sql.getMapper(GameCheckLogMapper.class));
        questBindings.put(QuestDuelActionService.class, construct(QuestDuelActionServiceImpl.class, questBindings));
        questBindings.put(BossConfigMapper.class, sql.getMapper(BossConfigMapper.class));
        questBindings.put(GameBossMapper.class, sql.getMapper(GameBossMapper.class));
        questBindings.put(PlayerEffectStateMapper.class, sql.getMapper(PlayerEffectStateMapper.class));
        var starlight = construct(com.ariaplume.es.boss.service.impl.StarlightBossServiceImpl.class, questBindings);
        questBindings.put(BossEffectService.class, new BossEffectService(new BossEffectRegistry(List.of(
                new NightmareFearEffectHandler(), new NightmareEternalNightEffectHandler(),
                new StarlightEqualizationEffectHandler(starlight)))));
        questBindings.put(BossMainQuestRegistry.class, new BossMainQuestRegistry(List.of()));
        bossBindings = new HashMap<>(questBindings);
        bossRuntime = construct(BossRuntimeServiceImpl.class, bossBindings);
        questBindings.put(BossRuntimeService.class, bossRuntime);
        questBindings.put(QuestReleaseBossActionService.class, construct(QuestReleaseBossActionServiceImpl.class, questBindings));
        var objectiveBindings = new HashMap<Class<?>,Object>(questBindings);
        objectiveBindings.put(QuestPresentationMapper.class, sql.getMapper(QuestPresentationMapper.class));
        realQuestQuery = new PlayerQuestQueryServiceImpl(sql.getMapper(PlayerQuestMapper.class),
                construct(QuestObjectiveViewService.class, objectiveBindings));
        var query = mock(PlayerQuestQueryService.class);
        when(query.captureQuestStates(any(),any())).thenAnswer(inv -> showObjectives
                ? realQuestQuery.captureQuestStates(inv.getArgument(0),inv.getArgument(1)) : List.of());
        doAnswer(inv -> { if(showObjectives) realQuestQuery.appendChangedQuestSnapshots(
                inv.getArgument(0),inv.getArgument(1),inv.getArgument(2),inv.getArgument(3));return null; })
                .when(query).appendChangedQuestSnapshots(any(),any(),any(),any());
        doAnswer(inv -> { if (showObjectives) realQuestQuery.populateQuestUpdates(inv.getArgument(0), inv.getArgument(1), inv.getArgument(2)); return null; })
                .when(query).populateQuestUpdates(any(),any(),any());
        questBindings.put(PlayerQuestQueryService.class, query);
        questBindings.put(com.ariaplume.es.game.settlement.GameSettlementService.class, settlement);
        // 调查使用真实卡片、奖励、判定日志和任务结算；地点及准备值隔离，不改实际地图规则。
        investigationInventory = mock(PlayerInventoryService.class);
        investigationPoints = mock(InvestigationPointService.class);
        var investigationBindings = new HashMap<Class<?>,Object>(questBindings);
        investigationBindings.put(PartnerSkillMapper.class, investigationSkills);
        investigationBindings.put(PlayerInventoryService.class, investigationInventory);
        investigationBindings.put(InvestigationPointService.class, investigationPoints);
        investigationBindings.put(GameInvestigationCardMapper.class, sql.getMapper(GameInvestigationCardMapper.class));
        investigationBindings.put(InvestigationCardDeckService.class, construct(InvestigationCardDeckServiceImpl.class, investigationBindings));
        investigationBindings.put(InvestigationSocialCostService.class, construct(InvestigationSocialCostServiceImpl.class, investigationBindings));
        investigationBindings.put(InvestigationRewardService.class, construct(InvestigationRewardServiceImpl.class, investigationBindings));
        investigationBindings.put(InvestigationActionService.class, construct(InvestigationActionServiceImpl.class, investigationBindings));
        var registry = new GameActionHandlerRegistry(List.of(
                new PartnerGameActionHandler(support, new PartnerRecruitServiceImpl(configs, partnerMapper), rules, questActions,
                        trigger, settlement, partnerEvents, players),
                new PartnerOfferGameActionHandler(support, offers, rules, questActions, trigger, settlement, partnerEvents, events, players),
                construct(com.ariaplume.es.quest.action.QuestGameActionHandler.class, questBindings),
                construct(InvestigationGameActionHandler.class, investigationBindings)));
        bindings.put(CurrentUserProvider.class, auth); bindings.put(MapCellMapper.class, cells);
        bindings.put(GameActionHandlerRegistry.class, registry); bindings.put(PendingGameCheckMapper.class, pending);
        bindings.put(PlayerViewPlayerAssembler.class, assembler); bindings.put(AvailableActionService.class, available);
        bindings.put(GameRequestIdempotencyService.class, new GameRequestIdempotencyServiceImpl(sql.getMapper(GameRequestDedupMapper.class), json));
        questEvents = new QuestRewardItemEventService(events, players, settlement);
        bindings.put(QuestRewardItemEventService.class, questEvents);
        bindings.put(PlayerQuestQueryService.class, query);
        var proxy = new ProxyFactory(construct(GameServiceImpl.class, bindings));
        proxy.addAdvice(new TransactionInterceptor(transactionManager, new AnnotationTransactionAttributeSource()));
        service = (GameService) proxy.getProxy();
        jdbc.update("INSERT INTO game_session(id,status,current_round,current_turn_user_id,current_turn_seq,state_version) VALUES(1,'RUNNING',1,3,1,1)");
        jdbc.update("INSERT INTO game_player(id,game_id,user_id,initial_character_id,current_cell_id,coins,prestige,current_social_points,current_speed_points) VALUES(2,1,3,7,9,10,5,5,3)");
        for (int i = 1; i <= 5; i++) {
            jdbc.update("INSERT INTO partner_config(id,partner_code,partner_name,partner_type,source_deck,enabled) VALUES(?,?,?,'NORMAL','NORMAL',1)", i, "PARTNER_" + i, "测试伙伴" + i);
        }
        jdbc.update("INSERT INTO item_config(id,item_name,item_type,enabled) VALUES(11,'测试食品','CONSUMABLE',1)");
        for (int i = 100; i < 106; i++) jdbc.update("INSERT INTO game_item_card(id,game_id,item_id,card_status) VALUES(?,1,11,'DECK')", i);
        quest(901, "TEST_RECRUIT", "RECRUIT_PARTNER", 2, 0);
    }

    @AfterEach
    void contextMustBeReleased() { assertNull(GameOperationEventScope.current()); }

    @Test
    void 直接招募真实实例与旧招募任务只完成一次() {
        var response = act("RECRUIT_PARTNER", Map.of("partnerId", 1L));
        assertEquals(List.of("PARTNER_RECRUITED", "PRESTIGE_GAINED", "QUEST_COMPLETED"), eventTypes());
        assertEquals(1, count("player_partner")); assertEquals(7, players.selectById(2L).getPrestige());
        var metadata = metadata("PARTNER_RECRUITED");
        assertEquals(response.getPartnerRecruit().getPlayerPartnerId().longValue(), metadata.get("playerPartnerId").asLong());
        assertEquals(1, metadata.get("partnerId").asLong());
        assertEquals("PARTNER_1", metadata.get("partnerCode").asString());
        assertEquals(1, count("game_quest_discard")); assertEquals(1, response.getQuestUpdates().size());
        assertSequence();
    }

    @Test
    void 候选抽取与旧候选逐卡返回身份正确() {
        offer();
        var response = act("DRAW_PARTNER_OFFER", Map.of());
        assertEquals(2, eventTypes().stream().filter("PARTNER_OFFER_RETURNED"::equals).count());
        assertEquals(4, response.getPartnerOffer().getCards().size());
        assertEquals(4, eventTypes().stream().filter("PARTNER_OFFER_REVEALED"::equals).count());
        assertEquals(3, players.selectById(2L).getCurrentSocialPoints());
        assertEquals("RETURNED", jdbc.queryForObject("SELECT status FROM player_partner_offer WHERE id=10", String.class));
        assertEquals(-2, jdbc.queryForObject("SELECT change_amount FROM game_event_log WHERE event_type='SOCIAL_SPENT'", Integer.class));
        assertSequence();
    }

    @ParameterizedTest
    @ValueSource(strings = {"FREE", "DEFAULT_PRESTIGE", "COINS_SPEND"})
    void 付费及免费招募只记录真实支付(String type) {
        offer();
        if (!type.equals("FREE")) condition(type, 2, 3, 0);
        var response = act("RECRUIT_PARTNER_FROM_OFFER", Map.of("offerId", 10L, "partnerCardId", 200L));
        assertTrue(response.getPartnerRecruit().getRecruited());
        assertEquals(1, eventTypes().stream().filter("PARTNER_RECRUITED"::equals).count());
        assertEquals(1, eventTypes().stream().filter("PARTNER_OFFER_RETURNED"::equals).count());
        assertEquals(type.equals("DEFAULT_PRESTIGE") ? 5 : 7, players.selectById(2L).getPrestige());
        assertEquals(type.equals("COINS_SPEND") ? 7 : 10, players.selectById(2L).getCoins());
        assertEquals(type.equals("FREE") ? 0 : 1, eventTypes().stream().filter(t -> t.endsWith("_SPENT")).count());
        var recruited = metadata("PARTNER_RECRUITED");
        assertEquals(10, recruited.get("offerId").asLong()); assertEquals(200, recruited.get("gamePartnerCardId").asLong());
        assertEquals("PENDING_ACTIVE", response.getPartnerRecruit().getStatus()); assertSequence();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 2})
    void 辞退替换及免辞退费不伪造支出(int cost) {
        offer(); replacement(cost); condition("DEFAULT_PRESTIGE", 2, 0, 0);
        when(rules.resolvePartnerDismissPrestigeRefund(1L, 2L)).thenReturn(1);
        var response = act("RECRUIT_PARTNER_FROM_OFFER", Map.of("offerId", 10L, "partnerCardId", 200L, "dismissPlayerPartnerId", 30L));
        assertEquals("DISMISSED", jdbc.queryForObject("SELECT status FROM player_partner WHERE id=30", String.class));
        assertEquals("DECK", jdbc.queryForObject("SELECT card_status FROM game_partner_card WHERE id=203", String.class));
        assertEquals(6, response.getPartnerRecruit().getPrestigeAfter());
        assertEquals(5 - cost, response.getPartnerRecruit().getSocialAfter());
        assertEquals(1, eventTypes().stream().filter("PARTNER_DISMISSED"::equals).count());
        assertEquals(cost == 0 ? 0 : 1, eventTypes().stream().filter("SOCIAL_SPENT"::equals).count());
        assertEquals(30, metadata("PARTNER_DISMISSED").get("playerPartnerId").asLong());
        assertEquals(203, metadata("PARTNER_DISMISSED").get("gamePartnerCardId").asLong()); assertSequence();
    }

    @Test
    void 合法拒绝招募仍回收候选且不伪造招募或失败判定() {
        offer(); replacement(2); jdbc.update("UPDATE game_player SET current_social_points=1 WHERE id=2");
        var response = act("RECRUIT_PARTNER_FROM_OFFER", Map.of("offerId", 10L, "partnerCardId", 200L, "dismissPlayerPartnerId", 30L));
        assertFalse(response.getPartnerRecruit().getRecruited());
        assertEquals(List.of("PARTNER_OFFER_RETURNED", "PARTNER_OFFER_RETURNED"), eventTypes());
        assertEquals("ACTIVE", jdbc.queryForObject("SELECT status FROM player_partner WHERE id=30", String.class));
        assertEquals(1, players.selectById(2L).getCurrentSocialPoints()); assertSequence();
    }

    @Test
    void 条件失败保留原候选而非法请求无事件无幂等记录() {
        offer(); condition("COINS_SPEND", 0, 20, 0);
        var response = act("RECRUIT_PARTNER_FROM_OFFER", Map.of("offerId", 10L, "partnerCardId", 200L, "conditionIndex", 1));
        assertFalse(response.getPartnerRecruit().getRecruited()); assertEquals(List.of(), eventTypes());
        assertEquals("OPEN", jdbc.queryForObject("SELECT status FROM player_partner_offer WHERE id=10", String.class));
        var invalid = request("RECRUIT_PARTNER_FROM_OFFER", Map.of("offerId", 10L, "partnerCardId", 999L), "invalid", 2L);
        assertThrows(BusinessException.class, () -> service.submitAction(1L, invalid, "Bearer test"));
        assertEquals(0, count("game_event_log")); assertEquals(1, count("game_request_dedup"));
    }

    @Test
    void 用道具支付记录真实实例与弃牌() {
        offer(); condition("ITEM_SPEND", 0, 0, 0);
        jdbc.update("UPDATE partner_recruit_condition SET required_item_id=11,required_item_quantity=1,consume_item=1");
        jdbc.update("INSERT INTO player_item(id,game_id,player_id,item_id,item_card_id,location) VALUES(40,1,2,11,100,'HAND')");
        jdbc.update("UPDATE game_item_card SET card_status='HAND',player_item_id=40,owner_player_id=2 WHERE id=100");
        act("RECRUIT_PARTNER_FROM_OFFER", Map.of("offerId", 10L, "partnerCardId", 200L));
        assertEquals("DISCARD", jdbc.queryForObject("SELECT location FROM player_item WHERE id=40", String.class));
        assertEquals(40, metadata("ITEM_DISCARDED").get("playerItemId").asLong());
        assertEquals(100, metadata("ITEM_DISCARDED").get("itemCardId").asLong()); assertSequence();
        assertEquals(List.of("ITEM_DISCARDED", "PARTNER_RECRUITED", "PARTNER_OFFER_RETURNED", "PRESTIGE_GAINED", "QUEST_COMPLETED"), eventTypes());
    }

    @Test
    void 普通及伙伴赠送各记录一次且来源任务实例正确() {
        jdbc.update("UPDATE quest_config SET reward_item_count=1 WHERE id=901");
        when(rules.resolveQuestCompleteItemDraws(1L, 2L)).thenReturn(1);
        var response = act("RECRUIT_PARTNER", Map.of("partnerId", 1L));
        assertEquals(2, count("player_item"));
        var acquired = jdbc.queryForList("SELECT * FROM game_event_log WHERE event_type='ITEM_ACQUIRED' ORDER BY event_sequence");
        assertEquals(2, acquired.size());
        var sources = new HashSet<String>();
        for (var row : acquired) {
            var m = json.readTree(row.get("metadata").toString());
            assertEquals(901, m.get("playerQuestId").asLong()); assertEquals(11, m.get("itemId").asLong());
            assertTrue(m.get("gameItemCardId").asLong() >= 100); assertTrue(m.get("itemCode").isNull());
            assertEquals(row.get("target_id"), Long.valueOf(m.get("playerItemId").asLong()));
            sources.add(m.get("source").asString());
        }
        assertEquals(Set.of("PARTNER_QUEST_BONUS", "QUEST_REWARD"), sources);
        assertEquals(1, response.getQuestUpdates().size()); assertSequence();
    }

    @Test
    void 奖励抑制既不抽牌也不产生获得事件() {
        jdbc.update("UPDATE quest_config SET reward_item_count=1 WHERE id=901");
        when(rules.resolveQuestCompleteItemDraws(1L, 2L)).thenReturn(1);
        quest(972, "OFFICIAL_QUEST_072", "UNRELATED", 0, 0);
        act("RECRUIT_PARTNER", Map.of("partnerId", 1L));
        assertEquals(0, count("player_item")); assertEquals(List.of("PARTNER_RECRUITED", "QUEST_COMPLETED"), eventTypes());
        assertEquals(5, players.selectById(2L).getPrestige());
        verify(rules, never()).resolveQuestCompleteItemDraws(any(), any());
    }

    @Test
    void 伙伴抽牌空堆或无效配置没有获得事件() {
        when(rules.resolveQuestCompleteItemDraws(1L, 2L)).thenReturn(1);
        jdbc.update("UPDATE game_item_card SET card_status='UNAVAILABLE'");
        var response = act("RECRUIT_PARTNER", Map.of("partnerId", 1L));
        assertEquals(0, count("player_item")); assertEquals(List.of("PARTNER_RECRUITED", "PRESTIGE_GAINED", "QUEST_COMPLETED"), eventTypes());
        assertTrue(response.getLogs().stream().anyMatch(l -> l.contains("item deck is empty")));
    }

    @Test
    void 普通奖励抽牌失败整体回滚招募任务事件与幂等() {
        jdbc.update("UPDATE quest_config SET reward_item_count=1 WHERE id=901");
        jdbc.update("UPDATE game_item_card SET card_status='UNAVAILABLE'");
        assertThrows(BusinessException.class, () -> act("RECRUIT_PARTNER", Map.of("partnerId", 1L)));
        assertUnchanged();
    }

    @Test
    void 赠送事件分发任务奖励进入响应且最新资源达到胜利() {
        jdbc.update("UPDATE quest_config SET reward_item_count=1 WHERE id=901");
        quest(999, "ISOLATED_ITEM_OBJECTIVE", "ISOLATED_ITEM", 13, 1);
        jdbc.update("INSERT INTO quest_event_objective_config(id,quest_id,objective_no,event_type,required_result_type,target_count,enabled) VALUES(999,999,1,'ITEM_ACQUIRED','SUCCESS',1,1)");
        var response = act("RECRUIT_PARTNER", Map.of("partnerId", 1L));
        assertEquals(20, players.selectById(2L).getPrestige());
        assertEquals(20, response.getPartnerRecruit().getPrestigeAfter());
        assertEquals("FINISHED", response.getPlayerViewState().getGameStatus());
        assertEquals(20, response.getPlayerViewState().getPlayers().get(0).getPrestige());
        assertEquals(2, response.getQuestUpdates().size()); assertEquals(2, count("player_item"));
        assertEquals(1, count("quest_event_consumption")); assertEquals(2, count("game_quest_discard"));
        assertEquals(2, eventTypes().stream().filter("ITEM_ACQUIRED"::equals).count()); assertSequence();
    }

    @ParameterizedTest
    @ValueSource(strings = {"PARTNER_RECRUITED", "PARTNER_OFFER_RETURNED", "ITEM_ACQUIRED"})
    void 后续事件SQL失败所有状态与幂等整体回滚(String eventType) {
        offer(); replacement(2); condition("DEFAULT_PRESTIGE", 2, 0, 0);
        jdbc.update("UPDATE quest_config SET reward_item_count=1 WHERE id=901");
        var before = snapshot();
        jdbc.execute("ALTER TABLE game_event_log ADD CONSTRAINT fail_event CHECK(event_type <> '" + eventType + "')");
        assertThrows(RuntimeException.class, () -> act("RECRUIT_PARTNER_FROM_OFFER", Map.of("offerId", 10L, "partnerCardId", 200L, "dismissPlayerPartnerId", 30L)));
        assertEquals(before, snapshot()); assertEquals(0, count("game_request_dedup"));
        jdbc.execute("ALTER TABLE game_event_log DROP " + (mysql ? "CHECK" : "CONSTRAINT") + " fail_event");
        act("RECRUIT_PARTNER_FROM_OFFER", Map.of("offerId", 10L, "partnerCardId", 200L, "dismissPlayerPartnerId", 30L));
        assertEquals(1, count("game_request_dedup"));
    }

    @Test
    void 原请求重放保留旧版本且改版本同ID拒绝() {
        jdbc.update("UPDATE quest_config SET reward_item_count=1 WHERE id=901");
        var original = request("RECRUIT_PARTNER", Map.of("partnerId", 1L), "retry", 1L);
        var first = service.submitAction(1L, original, "Bearer test");
        var second = service.submitAction(1L, original, "Bearer test");
        assertEquals(json.writeValueAsString(first), json.writeValueAsString(second));
        assertEquals(1, count("player_partner")); assertEquals(1, count("player_item"));
        assertEquals(4, count("game_event_log")); assertEquals(1, count("game_request_dedup"));
        var changed = request("RECRUIT_PARTNER", Map.of("partnerId", 1L), "retry", 2L);
        assertEquals(ErrorCode.REQUEST_ID_CONFLICT, assertThrows(BusinessException.class,
                () -> service.submitAction(1L, changed, "Bearer test")).getErrorCode());
    }

    @ParameterizedTest
    @ValueSource(strings = {"DRAW_PARTNER_OFFER", "RECRUIT_PARTNER_FROM_OFFER"})
    void 候选行动首次响应丢失后可原样重放(String type) {
        offer();
        Map<String, Object> payload = type.equals("DRAW_PARTNER_OFFER") ? Map.of()
                : Map.of("offerId", 10L, "partnerCardId", 200L);
        var request = request(type, payload, "candidate-retry", 1L);
        String first = json.writeValueAsString(service.submitAction(1L, request, "Bearer test"));
        var state = snapshot();
        assertEquals(first, json.writeValueAsString(service.submitAction(1L, request, "Bearer test")));
        assertEquals(state, snapshot());
        assertFalse(first.contains("\"itemChanges\""));
        assertFalse(first.contains("\"changes\""));
    }

    @Test
    void 候选判定实际付费重掷消耗不漏记() {
        when(checks.performCheck(any())).thenAnswer(inv -> {
            players.updateSocialPoints(2L, 2);
            return new GameCheckResult(new CheckLogVO(6, "SOCIAL", 3, 0, 9, 0, true), "SUCCESS");
        });
        var response = act("DRAW_PARTNER_OFFER", Map.of("sweetiePaidRerollIfNeeded", true));
        assertEquals(2, response.getPartnerOffer().getSocialAfter());
        assertEquals(-3, jdbc.queryForObject("SELECT SUM(change_amount) FROM game_event_log WHERE event_type='SOCIAL_SPENT'", Integer.class));
        assertEquals(1, eventTypes().stream().filter("CHECK_RESOLVED"::equals).count()); assertSequence();
    }

    @Test
    void 招募判定失败支付保留候选且不伪造招募() {
        offer(); condition("SOCIAL_CHECK", 0, 0, 2);
        jdbc.update("UPDATE partner_recruit_condition SET check_attribute_type='SPEED',check_difficulty=9");
        when(checks.performCheck(any())).thenAnswer(inv -> {
            players.updateSocialPoints(2L, 2);
            return new GameCheckResult(new CheckLogVO(1, "SPEED", 3, 0, 4, 9, false), "FAILURE");
        });
        var response = act("RECRUIT_PARTNER_FROM_OFFER", Map.of("offerId", 10L, "partnerCardId", 200L));
        assertFalse(response.getPartnerRecruit().getRecruited());
        assertEquals(List.of("SOCIAL_SPENT", "CHECK_RESOLVED"), eventTypes());
        assertEquals(-3, jdbc.queryForObject("SELECT change_amount FROM game_event_log WHERE event_type='SOCIAL_SPENT'", Integer.class));
        assertEquals("FAILURE", jdbc.queryForObject("SELECT result_type FROM game_event_log WHERE event_type='CHECK_RESOLVED'", String.class));
        assertEquals(200, metadata("SOCIAL_SPENT").get("gamePartnerCardId").asLong());
        assertEquals("OPEN", jdbc.queryForObject("SELECT status FROM player_partner_offer WHERE id=10", String.class)); assertSequence();
    }

    @Test
    void 支付后辞退费用不足仍记录真实支付和候选返回() {
        offer(); replacement(2); condition("SOCIAL_CHECK", 0, 0, 4);
        jdbc.update("UPDATE partner_recruit_condition SET check_attribute_type='SOCIAL',check_difficulty=1");
        var response = act("RECRUIT_PARTNER_FROM_OFFER", Map.of("offerId", 10L, "partnerCardId", 200L, "dismissPlayerPartnerId", 30L));
        assertFalse(response.getPartnerRecruit().getRecruited());
        assertEquals(List.of("SOCIAL_SPENT", "CHECK_RESOLVED", "PARTNER_OFFER_RETURNED", "PARTNER_OFFER_RETURNED"), eventTypes());
        assertEquals(1, players.selectById(2L).getCurrentSocialPoints());
        assertEquals("ACTIVE", jdbc.queryForObject("SELECT status FROM player_partner WHERE id=30", String.class)); assertSequence();
    }

    @Test
    void 金币折抵声望只记录实际两种支出() {
        offer(); condition("DEFAULT_PRESTIGE", 7, 0, 0);
        when(rules.resolveRecruitPrestigeCoinSubstitutionRate(1L, 2L)).thenReturn(2);
        act("RECRUIT_PARTNER_FROM_OFFER", Map.of("offerId", 10L, "partnerCardId", 200L));
        assertEquals(6, players.selectById(2L).getCoins());
        assertEquals(-5, jdbc.queryForObject("SELECT change_amount FROM game_event_log WHERE event_type='PRESTIGE_SPENT'", Integer.class));
        assertEquals(-4, jdbc.queryForObject("SELECT change_amount FROM game_event_log WHERE event_type='COINS_SPENT'", Integer.class)); assertSequence();
    }

    @Test
    void 奖励事件分发完成另一任务后第二个事件失败也全部回滚() {
        jdbc.update("UPDATE quest_config SET reward_item_count=1 WHERE id=901");
        quest(999, "ISOLATED_ITEM_OBJECTIVE", "ISOLATED_ITEM", 13, 1);
        jdbc.update("INSERT INTO quest_event_objective_config(id,quest_id,objective_no,event_type,required_result_type,target_count,enabled) VALUES(999,999,1,'ITEM_ACQUIRED','SUCCESS',1,1)");
        jdbc.execute("ALTER TABLE game_event_log ADD CONSTRAINT fail_second_reward CHECK(event_type <> 'ITEM_ACQUIRED' OR metadata NOT LIKE '%ISOLATED_ITEM_OBJECTIVE%')");
        var before = snapshot();
        assertThrows(RuntimeException.class, () -> act("RECRUIT_PARTNER", Map.of("partnerId", 1L)));
        assertEquals(before, snapshot());
    }

    @Test
    void 伙伴奖励遇到无效卡配置不发布获得() {
        when(rules.resolveQuestCompleteItemDraws(1L, 2L)).thenReturn(1);
        jdbc.update("UPDATE item_config SET enabled=0 WHERE id=11");
        act("RECRUIT_PARTNER", Map.of("partnerId", 1L));
        assertEquals(0, count("player_item"));
        assertEquals(List.of("PARTNER_RECRUITED", "PRESTIGE_GAINED", "QUEST_COMPLETED"), eventTypes());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM game_item_card WHERE card_status='DISCARD'", Integer.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"RECRUIT_PARTNER", "DRAW_PARTNER_OFFER", "RECRUIT_PARTNER_FROM_OFFER"})
    void 并发原样重试只招募领奖写事件一次(String type) throws Exception {
        jdbc.update("UPDATE quest_config SET reward_item_count=1 WHERE id=901");
        if (!type.equals("RECRUIT_PARTNER")) offer();
        Map<String, Object> payload = switch (type) {
            case "RECRUIT_PARTNER" -> Map.of("partnerId", 1L);
            case "RECRUIT_PARTNER_FROM_OFFER" -> Map.of("offerId", 10L, "partnerCardId", 200L);
            default -> Map.of();
        };
        var pool = Executors.newFixedThreadPool(2); var gate = new CountDownLatch(1);
        try {
            Callable<GameActionResponse> call = () -> { gate.await(); return service.submitAction(1L,
                    request(type, payload, "parallel", 1L), "Bearer test"); };
            var first = pool.submit(call); var second = pool.submit(call); gate.countDown();
            assertEquals(json.writeValueAsString(first.get(15, TimeUnit.SECONDS)), json.writeValueAsString(second.get(15, TimeUnit.SECONDS)));
            boolean draw = type.equals("DRAW_PARTNER_OFFER");
            assertEquals(draw ? 0 : 1, count("player_partner")); assertEquals(draw ? 0 : 1, count("player_item"));
            assertEquals(draw ? 8 : type.equals("RECRUIT_PARTNER") ? 4 : 5, count("game_event_log"));
            assertEquals(draw ? 5 : 7, players.selectById(2L).getPrestige());
            assertEquals(1, count("game_request_dedup")); assertEquals(2, sessions.selectById(1L).getStateVersion());
        } finally { pool.shutdownNow(); assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS)); }
    }

    @Test
    void 自动接取未实际插入的替代结果不伪造接取事件() {
        when(rules.shouldAutoAcceptQuestAfterRecruit(1L, 2L, 1L)).thenReturn(true);
        when(questActions.acceptFirstAvailableQuestIfPossible(any(), any(), anyString())).thenReturn(new QuestAcceptResult(
                new QuestUpdateVO(888L, 888L, "自动接取测试", 0, 1, "IN_PROGRESS", 0, 0), "自动接取测试"));
        var response = act("RECRUIT_PARTNER", Map.of("partnerId", 1L));
        assertEquals(2, response.getQuestUpdates().size());
        assertTrue(response.getLogs().stream().anyMatch(l -> l.contains("自动接取测试")));
        assertEquals(List.of("PARTNER_RECRUITED", "PRESTIGE_GAINED", "QUEST_COMPLETED"), eventTypes());
    }

    @Test
    void 受影响玩家与操作者分别记录() {
        jdbc.update("INSERT INTO game_player(id,game_id,user_id,coins,prestige) VALUES(4,1,5,8,1)");
        tx.executeWithoutResult(status -> {
            sessions.selectByIdForUpdate(1L);
            players.updateCoins(4L, 9);
            try (var scope = GameOperationEventScope.open(1L, "affected", "RECRUIT_PARTNER_FROM_OFFER", "PLAYER", 3L)) {
                new PartnerChangeEvents(events, players).publish(sessions.selectById(1L),
                        request("RECRUIT_PARTNER_FROM_OFFER", Map.of(), "affected", 1L), 1L,
                        List.of(com.ariaplume.es.partner.service.result.PartnerActionChange.resource(4L, "COINS", 1, "ISOLATED_AFFECTED")));
            }
        });
        var row = jdbc.queryForMap("SELECT player_id,actor_user_id FROM game_event_log");
        assertEquals(4L, row.get("player_id")); assertEquals(3L, row.get("actor_user_id"));
    }

    @Test
    void 伙伴招募费用完全减免没有声望支出() {
        offer(); condition("DEFAULT_PRESTIGE", 2, 0, 0);
        when(rules.resolveRecruitPrestigeCostReduction(1L, 2L)).thenReturn(2);
        act("RECRUIT_PARTNER_FROM_OFFER", Map.of("offerId", 10L, "partnerCardId", 200L));
        assertFalse(eventTypes().contains("PRESTIGE_SPENT")); assertEquals(7, players.selectById(2L).getPrestige());
    }

    @Test
    void 招募拦截返还费用和回收候选不冒充已招募() {
        offer();
        interceptors.add((session, player, offerId, selected, config, version, payload) -> {
            players.updateCoins(2L, 7); players.updateCoins(2L, 10);
            sql.getMapper(GamePartnerCardMapper.class).moveOfferCardsToDeckExcept(offerId, selected.getId());
            sql.getMapper(PlayerPartnerOfferMapper.class).updateStatus(offerId, "RECRUITED");
            var changes = List.of(
                    com.ariaplume.es.partner.service.result.PartnerActionChange.resource(2L, "COINS", -3, "PARTNER_RECRUIT_COST"),
                    com.ariaplume.es.partner.service.result.PartnerActionChange.resource(2L, "COINS", 3, "RECRUIT_INTERCEPTION_REFUND"));
            return new com.ariaplume.es.partner.service.result.PartnerOfferRecruitResult(config, null,
                    10, 5, 5, "仅展示", null, "拦截等待后续选择").withChanges(changes, List.of());
        });
        var response = act("RECRUIT_PARTNER_FROM_OFFER", Map.of("offerId", 10L, "partnerCardId", 200L));
        assertFalse(response.getPartnerRecruit().getRecruited()); assertEquals(0, count("player_partner"));
        assertEquals(List.of("COINS_SPENT", "COINS_GAINED", "PARTNER_OFFER_RETURNED"), eventTypes());
        assertEquals(0, jdbc.queryForObject("SELECT SUM(change_amount) FROM game_event_log WHERE change_type='COINS'", Integer.class));
        assertEquals(200, metadata("COINS_GAINED").get("gamePartnerCardId").asLong()); assertSequence();
    }

    @Test
    void 保留卡展示身份与来源状态准确() {
        jdbc.update("INSERT INTO game_partner_card(id,game_id,partner_id,card_status,owner_player_id) VALUES(210,1,5,'TOKEN_HOLD',2)");
        var response = act("DRAW_PARTNER_OFFER", Map.of());
        assertEquals(5, response.getPartnerOffer().getCards().size());
        var m = json.readTree(jdbc.queryForObject("SELECT metadata FROM game_event_log WHERE event_type='PARTNER_OFFER_REVEALED' AND object_id=5", String.class));
        assertEquals("TOKEN_HOLD", m.get("fromStatus").asString()); assertEquals(210, m.get("gamePartnerCardId").asLong()); assertSequence();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 2, 5})
    void 主动接取使用真实实例且只记录实际社交费用(int cost) {
        publicQuest();
        currentCell.setInteractionTags(cost == 0 ? "QUEST_BOARD" : "PARTNER_SUMMON");
        when(rules.canAcceptQuestAnywhere(1L, 2L)).thenReturn(true);
        if (cost == 2) when(rules.resolveAcceptQuestAnywhereSocialCost(1L, 2L)).thenReturn(2);
        if (cost == 5) when(rules.resolveAcceptQuestAnywhereSocialCost(1L, 2L)).thenReturn(null);
        var response = act("ACCEPT_QUEST", Map.of("slotNo", 1));
        assertEquals(cost == 0 ? List.of("QUEST_ACCEPTED") : List.of("SOCIAL_SPENT", "QUEST_ACCEPTED"), eventTypes());
        long instanceId = response.getQuestUpdates().get(0).getPlayerQuestId();
        assertEquals(instanceId, metadata("QUEST_ACCEPTED").get("playerQuestId").asLong());
        assertEquals(902, metadata("QUEST_ACCEPTED").get("questId").asLong());
        assertEquals("TEST_ACCEPT", metadata("QUEST_ACCEPTED").get("questCode").asString());
        assertEquals("PLAYER_ACCEPT", metadata("QUEST_ACCEPTED").get("source").asString());
        assertEquals(5 - cost, players.selectById(2L).getCurrentSocialPoints());
        if (cost > 0) assertEquals(-cost, jdbc.queryForObject("SELECT change_amount FROM game_event_log WHERE event_type='SOCIAL_SPENT'", Integer.class));
        assertEquals(0, count("player_quest_offer")); assertSequence();
        assertNull(GameOperationEventScope.current());
    }

    @Test
    void 伙伴自动接取同一操作免费且只发布一次真实实例() {
        publicQuest();
        when(rules.shouldAutoAcceptQuestAfterRecruit(1L, 2L, 1L)).thenReturn(true);
        when(questActions.acceptFirstAvailableQuestIfPossible(any(), any(), anyString())).thenAnswer(inv ->
                realQuestActions.acceptFirstAvailableQuestIfPossible(inv.getArgument(0), inv.getArgument(1), inv.getArgument(2)));
        var original = request("RECRUIT_PARTNER", Map.of("partnerId", 1L), "operation", 1L);
        var first = service.submitAction(1L, original, "Bearer test");
        var after = snapshot();
        assertEquals(json.writeValueAsString(first), json.writeValueAsString(service.submitAction(1L, original, "Bearer test")));
        assertEquals(after, snapshot());
        assertEquals(List.of("PARTNER_RECRUITED", "PRESTIGE_GAINED", "QUEST_COMPLETED", "QUEST_ACCEPTED"), eventTypes());
        assertEquals("PARTNER_AUTO_ACCEPT", metadata("QUEST_ACCEPTED").get("source").asString());
        assertEquals(5, players.selectById(2L).getCurrentSocialPoints());
        assertEquals(2, first.getQuestUpdates().size()); assertSequence();
    }

    @ParameterizedTest
    @ValueSource(strings = {"FULL", "EMPTY", "DENIED"})
    void 未实际接取不得生成接取或费用事件(String reason) {
        publicQuest();
        if (reason.equals("FULL")) when(rules.resolveActiveQuestLimit(any(), any())).thenReturn(1);
        if (reason.equals("EMPTY")) jdbc.update("DELETE FROM player_quest_offer");
        var before = snapshot();
        if (reason.equals("DENIED")) {
            assertThrows(BusinessException.class, () -> act("ACCEPT_QUEST", Map.of("slotNo", 1)));
        } else {
            questOperation(() -> assertNull(realQuestActions.acceptFirstAvailableQuestIfPossible(1L, players.selectById(2L))));
        }
        assertEquals(before, snapshot()); assertTrue(eventTypes().isEmpty());
        assertNull(GameOperationEventScope.current());
    }

    @Test
    void 自动接取不能倒算同一操作中接取之前已经获得的奖励道具() {
        publicQuest();
        jdbc.update("UPDATE quest_config SET reward_item_count=1 WHERE id=901");
        jdbc.update("INSERT INTO quest_event_objective_config(quest_id,objective_no,event_type,required_result_type,target_count,enabled) VALUES(902,1,'ITEM_ACQUIRED','SUCCESS',1,1)");
        when(rules.shouldAutoAcceptQuestAfterRecruit(1L, 2L, 1L)).thenReturn(true);
        when(questActions.acceptFirstAvailableQuestIfPossible(any(), any(), anyString())).thenAnswer(inv ->
                realQuestActions.acceptFirstAvailableQuestIfPossible(inv.getArgument(0), inv.getArgument(1), inv.getArgument(2)));
        var response = act("RECRUIT_PARTNER", Map.of("partnerId", 1L));
        assertEquals(1, count("player_item")); assertEquals(7, players.selectById(2L).getPrestige());
        var accepted = sql.getMapper(PlayerQuestMapper.class).selectByGamePlayerAndQuest(1L, 2L, 902L);
        assertEquals("IN_PROGRESS", accepted.getStatus()); assertEquals(0, accepted.getProgress());
        assertEquals(0, count("quest_event_consumption"));
        assertEquals(2, response.getQuestUpdates().size());
        assertEquals(List.of("PARTNER_RECRUITED", "ITEM_ACQUIRED", "PRESTIGE_GAINED", "QUEST_COMPLETED", "QUEST_ACCEPTED"), eventTypes());
        assertSequence();
    }

    @ParameterizedTest
    @ValueSource(strings = {"QUEST_ACCEPTED", "SOCIAL_SPENT"})
    void 接取后事件SQL失败回滚实例费用候选版本和请求(String failedType) {
        publicQuest();
        when(rules.canAcceptQuestAnywhere(1L, 2L)).thenReturn(true);
        when(rules.resolveAcceptQuestAnywhereSocialCost(1L, 2L)).thenReturn(2);
        var before = snapshot();
        jdbc.execute("ALTER TABLE game_event_log ADD CONSTRAINT fail_accept CHECK(event_type <> '" + failedType + "')");
        assertThrows(RuntimeException.class, () -> act("ACCEPT_QUEST", Map.of("slotNo", 1)));
        assertEquals(before, snapshot()); assertNull(GameOperationEventScope.current());
    }

    @Test
    void 接取后既有条件立即完成保留接取与完成顺序() {
        publicQuest();
        questOperation(() -> {
            var player = players.selectById(2L);
            var accepted = realQuestActions.acceptQuest(1L, player, 1, false);
            var result = trigger.triggerQuest(1L, player, 902L, "TEST_IMMEDIATE",
                    player.getCoins(), player.getPrestige(), player.getCurrentSocialPoints(), 1L);
            assertEquals(accepted.getQuestUpdate().getPlayerQuestId(), result.getQuestUpdates().get(0).getPlayerQuestId());
        });
        assertEquals(List.of("QUEST_ACCEPTED", "PRESTIGE_GAINED", "QUEST_COMPLETED"), eventTypes());
        assertEquals("COMPLETED", jdbc.queryForObject("SELECT status FROM player_quest WHERE quest_id=902", String.class));
        assertEquals(metadata("QUEST_ACCEPTED").get("playerQuestId").asLong(), metadata("QUEST_COMPLETED").get("playerQuestId").asLong());
        assertSequence();
    }

    @ParameterizedTest
    @ValueSource(strings = {"OFFICIAL_QUEST_071", "OFFICIAL_QUEST_072"})
    void 完成其他任务由旧入口仅推进一次即使存在生命周期目标配置(String code) {
        quest(971, code, "QUEST_COMPLETED", 0, 0);
        jdbc.update("UPDATE quest_config SET quest_pool_type='TREASURE',target_count=2 WHERE id=971");
        jdbc.update("INSERT INTO quest_event_objective_config(quest_id,objective_no,event_type,required_result_type,target_count,enabled) VALUES(971,1,'QUEST_COMPLETED','SUCCESS',2,1)");
        var response = act("RECRUIT_PARTNER", Map.of("partnerId", 1L));
        assertEquals(1, jdbc.queryForObject("SELECT progress FROM player_quest WHERE id=971", Integer.class));
        assertEquals("IN_PROGRESS", jdbc.queryForObject("SELECT status FROM player_quest WHERE id=971", String.class));
        assertEquals(0, count("quest_event_consumption"));
        assertEquals(1, eventTypes().stream().filter("QUEST_COMPLETED"::equals).count());
        assertEquals(2, response.getQuestUpdates().size()); assertSequence();
    }

    @ParameterizedTest
    @ValueSource(strings = {"PARTNER", "PRESTIGE"})
    void 特殊奖励选择只记录实际候选或实际声望(String choice) {
        jdbc.update("UPDATE quest_config SET reward_special_effect_id='CHOICE_PARTNER_OFFER_1_OR_PRESTIGE_4',reward_prestige=0 WHERE id=901");
        questOperation(() -> {
            var player = players.selectById(2L);
            trigger.triggerQuest(1L, player, 901L, "RECRUIT_PARTNER", player.getCoins(), player.getPrestige(),
                    player.getCurrentSocialPoints(), 1L, new com.ariaplume.es.quest.service.result.QuestRewardContext(null, choice));
        });
        if (choice.equals("PARTNER")) {
            assertEquals(List.of("PARTNER_OFFER_REVEALED", "QUEST_COMPLETED"), eventTypes());
            var metadata = metadata("PARTNER_OFFER_REVEALED");
            var card = jdbc.queryForMap("SELECT * FROM game_partner_card WHERE card_status='OFFER'");
            assertEquals(card.get("id"), Long.valueOf(metadata.get("gamePartnerCardId").asLong()));
            assertEquals(card.get("offer_id"), Long.valueOf(metadata.get("offerId").asLong()));
            assertEquals(card.get("partner_id"), Long.valueOf(metadata.get("partnerId").asLong()));
            assertTrue(metadata.get("partnerCode").asString().startsWith("PARTNER_"));
            assertEquals(901, metadata.get("playerQuestId").asLong());
            assertEquals("DECK", metadata.get("fromStatus").asString());
            assertEquals("OFFER", metadata.get("toStatus").asString());
            assertEquals(0, count("player_partner")); assertEquals(5, players.selectById(2L).getPrestige());
        } else {
            assertEquals(List.of("PRESTIGE_GAINED", "QUEST_COMPLETED"), eventTypes());
            assertEquals(9, players.selectById(2L).getPrestige()); assertEquals(0, count("player_partner_offer"));
            assertEquals(4, jdbc.queryForObject("SELECT change_amount FROM game_event_log WHERE event_type='PRESTIGE_GAINED'", Integer.class));
        }
        assertSequence();
    }

    @ParameterizedTest
    @ValueSource(strings = {"OFFER_CONFLICT", "EMPTY_POOL", "LATE_EVENT"})
    void 任务候选奖励失败保持任务资源实卡完整回滚(String reason) {
        jdbc.update("UPDATE quest_config SET reward_special_effect_id='CHOICE_PARTNER_OFFER_1_OR_PRESTIGE_4' WHERE id=901");
        if (reason.equals("OFFER_CONFLICT")) offer();
        if (reason.equals("EMPTY_POOL")) jdbc.update("UPDATE partner_config SET enabled=0");
        if (reason.equals("LATE_EVENT")) jdbc.execute("ALTER TABLE game_event_log ADD CONSTRAINT fail_reward_offer CHECK(event_type <> 'PARTNER_OFFER_REVEALED')");
        var before = snapshot();
        assertThrows(RuntimeException.class, () -> questOperation(() -> {
            var player = players.selectById(2L);
            trigger.triggerQuest(1L, player, 901L, "RECRUIT_PARTNER", player.getCoins(), player.getPrestige(),
                    player.getCurrentSocialPoints(), 1L, new com.ariaplume.es.quest.service.result.QuestRewardContext(null, "PARTNER"));
        }));
        assertEquals(before, snapshot()); assertNull(GameOperationEventScope.current());
    }

    @ParameterizedTest
    @ValueSource(strings = {"PRESTIGE_GAINED", "QUEST_COMPLETED"})
    void 链式任务后续生命周期事件失败全部回滚并可重试(String type) {
        quest(973, "FOLLOWER", "QUEST_COMPLETED", 13, 0);
        jdbc.update("UPDATE quest_config SET quest_pool_type='TREASURE' WHERE id=973");
        var before = snapshot();
        jdbc.execute("ALTER TABLE game_event_log ADD CONSTRAINT fail_chain CHECK(event_type <> '" + type + "' OR target_id <> 973)");
        assertThrows(RuntimeException.class, () -> act("RECRUIT_PARTNER", Map.of("partnerId", 1L)));
        assertEquals(before, snapshot()); assertNull(GameOperationEventScope.current());
        jdbc.execute("ALTER TABLE game_event_log DROP " + (mysql ? "CHECK" : "CONSTRAINT") + " fail_chain");
        var response = act("RECRUIT_PARTNER", Map.of("partnerId", 1L));
        assertEquals(20, response.getPartnerRecruit().getPrestigeAfter());
        assertEquals(20, players.selectById(2L).getPrestige());
        assertEquals("FINISHED", response.getPlayerViewState().getGameStatus());
        assertEquals(2, response.getQuestUpdates().size());
        assertEquals(2, eventTypes().stream().filter("QUEST_COMPLETED"::equals).count());
        assertEquals(2, eventTypes().stream().filter("PRESTIGE_GAINED"::equals).count()); assertSequence();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 2, -2})
    void 普通与伙伴金币加成按实际落库增减记录(int coins) {
        jdbc.update("UPDATE quest_config SET reward_coins=?,reward_prestige=0 WHERE id=901", coins);
        when(rules.resolveQuestCompleteCoinBonus(1L, 2L)).thenReturn(coins == 2 ? 1 : 0);
        var response = act("RECRUIT_PARTNER", Map.of("partnerId", 1L));
        int delta = coins == 2 ? 3 : coins;
        assertEquals(10 + delta, players.selectById(2L).getCoins());
        assertEquals(10 + delta, response.getPartnerRecruit().getCoinsAfter());
        assertEquals(delta == 0 ? List.of("PARTNER_RECRUITED", "QUEST_COMPLETED")
                : List.of("PARTNER_RECRUITED", delta > 0 ? "COINS_GAINED" : "COINS_SPENT", "QUEST_COMPLETED"), eventTypes());
        if (delta != 0) {
            var metadata = metadata(delta > 0 ? "COINS_GAINED" : "COINS_SPENT");
            assertEquals(10, metadata.get("beforeValue").asInt());
            assertEquals(10 + delta, metadata.get("afterValue").asInt());
        }
        assertSequence();
    }

    @Test
    void 按既有失败规则完成明确标记失败且只发真实失败奖励() {
        jdbc.update("UPDATE quest_config SET progress_mode='CHECK_ATTEMPT_SUCCESS_THRESHOLD',target_count=2,required_success_attributes='MAGIC,MIND',reward_failure_coins=3,reward_failure_prestige=1 WHERE id=901");
        sql.getMapper(PlayerQuestCheckProgressMapper.class).insertIgnore(1L, 901L, "MAGIC", 0);
        questOperation(() -> {
            var player = players.selectById(2L);
            var result = trigger.triggerQuest(1L, player, 901L, "RECRUIT_PARTNER", player.getCoins(), player.getPrestige(),
                    player.getCurrentSocialPoints(), 1L,
                    new com.ariaplume.es.quest.service.result.QuestRewardContext(9, 9, "MIND", 6, true));
            assertEquals("COMPLETED", result.getQuestUpdates().get(0).getStatus());
            assertEquals(3, result.getQuestUpdates().get(0).getRewardCoins());
            assertEquals(1, result.getQuestUpdates().get(0).getRewardPrestige());
        });
        assertEquals(13, players.selectById(2L).getCoins()); assertEquals(6, players.selectById(2L).getPrestige());
        assertEquals(List.of("COINS_GAINED", "PRESTIGE_GAINED", "QUEST_COMPLETED"), eventTypes());
        assertEquals("FAILURE", jdbc.queryForObject("SELECT result_type FROM game_event_log WHERE event_type='QUEST_COMPLETED'", String.class));
        assertEquals("FAILURE_RULE_COMPLETED", metadata("QUEST_COMPLETED").get("source").asString());
        assertEquals("QUEST_FAILURE_REWARD", metadata("COINS_GAINED").get("source").asString());
        assertEquals(1, count("game_quest_discard")); assertSequence();
    }

    @Test
    void 主动接取并发重试原样重放不再次扣费或写接取事件() throws Exception {
        publicQuest();
        when(rules.canAcceptQuestAnywhere(1L, 2L)).thenReturn(true);
        when(rules.resolveAcceptQuestAnywhereSocialCost(1L, 2L)).thenReturn(2);
        var req = request("ACCEPT_QUEST", Map.of("slotNo", 1), "operation", 1L);
        var pool = Executors.newFixedThreadPool(2); var gate = new CountDownLatch(1);
        try {
            Callable<String> call = () -> { gate.await(); return json.writeValueAsString(service.submitAction(1L, req, "Bearer test")); };
            var a = pool.submit(call); var b = pool.submit(call); gate.countDown();
            String first = a.get(15, TimeUnit.SECONDS);
            assertEquals(first, b.get(15, TimeUnit.SECONDS));
            var after = snapshot();
            assertEquals(first, json.writeValueAsString(service.submitAction(1L, req, "Bearer test")));
            assertEquals(after, snapshot());
            assertEquals(List.of("SOCIAL_SPENT", "QUEST_ACCEPTED"), eventTypes());
            assertEquals(1, count("game_request_dedup")); assertEquals(2, count("player_quest"));
            assertEquals(3, players.selectById(2L).getCurrentSocialPoints()); assertSequence();
        } finally { pool.shutdownNow(); assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS)); }
    }

    @Test
    void 生命周期事件仅审计接取目标不能触发新结算() {
        publicQuest(); currentCell.setInteractionTags("QUEST_BOARD");
        jdbc.update("INSERT INTO quest_event_objective_config(quest_id,objective_no,event_type,required_result_type,target_count,enabled) VALUES(901,1,'QUEST_ACCEPTED','SUCCESS',1,1)");
        var response = act("ACCEPT_QUEST", Map.of("slotNo", 1));
        assertEquals(1, response.getQuestUpdates().size()); assertEquals(0, count("quest_event_consumption"));
        assertEquals(5, players.selectById(2L).getPrestige());
        assertEquals("IN_PROGRESS", jdbc.queryForObject("SELECT status FROM player_quest WHERE id=901", String.class));
        assertEquals(List.of("QUEST_ACCEPTED"), eventTypes());
    }

    @Test
    void 完成后附加判定的监听奖励不被旧资源覆盖并保留自动接取来源() {
        publicQuest();
        quest(998, "ISOLATED_ANY_CHECK", "ANY_CHECK", 3, 0);
        jdbc.update("UPDATE quest_config SET reward_coins=2 WHERE id=998");
        jdbc.update("INSERT INTO item_config(id,item_name,item_type,enabled,special_effect_id) VALUES(12,'附加判定测试','EQUIPMENT',1,'STORYBOOK_AFTER_QUEST_MAGIC_REVEAL')");
        jdbc.update("INSERT INTO player_item(id,game_id,player_id,item_id,location) VALUES(90,1,2,12,'EQUIPPED')");
        when(questActions.acceptFirstAvailableQuestIfPossible(any(), any(), anyString())).thenAnswer(inv ->
                realQuestActions.acceptFirstAvailableQuestIfPossible(inv.getArgument(0), inv.getArgument(1), inv.getArgument(2)));
        when(checks.performCheck(any())).thenAnswer(inv -> {
            var command = (com.ariaplume.es.rule.check.dto.GameCheckCommand) inv.getArgument(0);
            var log = new CheckLogVO(6, "MAGIC", 3, 0, 9, 7, true);
            new com.ariaplume.es.quest.listener.QuestCheckCompletedListener(players, trigger).onGameCheckCompleted(
                    new com.ariaplume.es.rule.check.event.GameCheckCompletedEvent(1L, 2L, command.getStateVersion(), "ITEM_STORYBOOK_AFTER_QUEST", log));
            return new GameCheckResult(log, "SUCCESS");
        });
        var response = act("RECRUIT_PARTNER", Map.of("partnerId", 1L));
        assertEquals(12, players.selectById(2L).getCoins()); assertEquals(10, players.selectById(2L).getPrestige());
        assertEquals(12, response.getPartnerRecruit().getCoinsAfter()); assertEquals(10, response.getPartnerRecruit().getPrestigeAfter());
        assertEquals(3, response.getQuestUpdates().size());
        assertEquals(2, eventTypes().stream().filter("QUEST_COMPLETED"::equals).count());
        assertEquals(1, eventTypes().stream().filter("QUEST_ACCEPTED"::equals).count());
        assertEquals("STORYBOOK_AUTO_ACCEPT", metadata("QUEST_ACCEPTED").get("source").asString());
        assertEquals(5, jdbc.queryForObject("SELECT SUM(change_amount) FROM game_event_log WHERE event_type='PRESTIGE_GAINED'", Integer.class));
        assertEquals(2, jdbc.queryForObject("SELECT SUM(change_amount) FROM game_event_log WHERE event_type='COINS_GAINED'", Integer.class));
        assertSequence();
    }

    @ParameterizedTest
    @CsvSource({"2,0,0", "0,1,0", "0,0,1", "2,1,1"})
    void 任务支付单项组合及奖励抵消仍保留真实两笔变化(int coins, int social, int prestige) {
        paymentQuest(coins, social, prestige);
        jdbc.update("UPDATE quest_config SET reward_coins=?,reward_prestige=? WHERE id=901", coins, prestige);
        var response = act("PAY_QUEST_RESOURCE", Map.of("questId", 901L));
        var expected = new ArrayList<String>();
        if (coins > 0) expected.add("COINS_SPENT");
        if (social > 0) expected.add("SOCIAL_SPENT");
        if (prestige > 0) expected.add("PRESTIGE_SPENT");
        expected.add("QUEST_RESOURCE_PAID");
        if (coins > 0) expected.add("COINS_GAINED");
        if (prestige > 0) expected.add("PRESTIGE_GAINED");
        expected.add("QUEST_COMPLETED");
        assertEquals(expected, eventTypes()); assertSequence();
        assertEquals(10, players.selectById(2L).getCoins()); assertEquals(5, players.selectById(2L).getPrestige());
        assertEquals(5 - social, players.selectById(2L).getCurrentSocialPoints());
        assertEquals(1, jdbc.queryForObject("SELECT progress FROM player_quest WHERE id=901", Integer.class));
        assertEquals(1, response.getQuestUpdates().size());
        if (coins > 0) {
            assertEquals(10, metadata("COINS_SPENT").get("beforeValue").asInt());
            assertEquals(10 - coins, metadata("COINS_SPENT").get("afterValue").asInt());
            assertEquals(901, metadata("COINS_SPENT").get("playerQuestId").asInt());
        }
        assertFalse(json.writeValueAsString(response).contains("affectedPlayerId"));
    }

    @ParameterizedTest
    @ValueSource(strings={"ZERO", "INSUFFICIENT", "NO_SETTLEMENT", "WRONG_CELL"})
    void 非法或无法结算的支付费用任务与请求全部不变(String reason) {
        paymentQuest(reason.equals("ZERO") ? 0 : 2, 0, 0);
        if (reason.equals("INSUFFICIENT")) jdbc.update("UPDATE game_player SET coins=1 WHERE id=2");
        if (reason.equals("NO_SETTLEMENT")) when(conditions.checkQuest(any(), any(), any()))
                .thenReturn(ConditionCheckResult.passed(), ConditionCheckResult.failed("隔离条件不满足"));
        if (reason.equals("WRONG_CELL")) when(conditions.checkQuest(any(), any(), any()))
                .thenReturn(ConditionCheckResult.failed("隔离地点不满足"));
        var before = snapshot();
        assertThrows(BusinessException.class, () -> act("PAY_QUEST_RESOURCE", Map.of("questId", 901L)));
        assertEquals(before, snapshot());
    }

    @ParameterizedTest
    @ValueSource(ints={0,1,3})
    void 刷新记录实际移除弃牌补位数量且公共候选不是玩家任务(int newCount) {
        refreshBoard(newCount);
        act("REFRESH_QUEST_OFFERS", Map.of());
        assertEquals(4, players.selectById(2L).getCurrentSocialPoints());
        assertEquals(3, count("game_quest_discard")); assertEquals(newCount, count("player_quest_offer"));
        assertEquals(3, eventTypes().stream().filter("QUEST_OFFER_REMOVED"::equals).count());
        assertEquals(3, eventTypes().stream().filter("QUEST_OFFER_DISCARDED"::equals).count());
        assertEquals(newCount, eventTypes().stream().filter("QUEST_OFFER_REVEALED"::equals).count());
        assertFalse(eventTypes().contains("QUEST_ABANDONED")); assertSequence();
        var result = metadata("QUEST_OFFERS_REFRESHED");
        assertEquals(3, result.get("removedCount").asInt()); assertEquals(newCount, result.get("revealedCount").asInt());
        assertEquals(0, metadata("QUEST_OFFER_REMOVED").get("boardPlayerId").asInt());
        assertNotNull(metadata("QUEST_OFFER_REMOVED").get("offerId"));
        assertFalse(metadata("QUEST_OFFER_REMOVED").has("taskCardId"));
        var before = snapshot();
        new QuestOfferServiceImpl(sql.getMapper(QuestConfigMapper.class), sql.getMapper(PlayerQuestOfferMapper.class)).getQuestOfferViews(1L);
        assertEquals(before, snapshot());
    }

    @Test
    void 已有弃牌不伪造新弃牌且免费刷新不写社交支出() {
        refreshBoard(1);
        jdbc.update("INSERT INTO game_quest_discard(game_id,quest_id,reason) VALUES(1,902,'REFRESHED')");
        questOperation(() -> realQuestActions.refreshQuestOffers(1L, players.selectById(2L), 0));
        assertEquals(5, players.selectById(2L).getCurrentSocialPoints());
        assertFalse(eventTypes().contains("SOCIAL_SPENT"));
        assertEquals(2, eventTypes().stream().filter("QUEST_OFFER_DISCARDED"::equals).count());
    }

    @ParameterizedTest
    @ValueSource(strings={"INSUFFICIENT", "WRONG_CELL"})
    void 刷新非法请求不扣费不移除候选(String reason) {
        refreshBoard(3);
        if (reason.equals("INSUFFICIENT")) jdbc.update("UPDATE game_player SET current_social_points=0 WHERE id=2");
        else currentCell.setInteractionTags("ORDINARY");
        var before = snapshot();
        assertThrows(BusinessException.class, () -> act("REFRESH_QUEST_OFFERS", Map.of()));
        assertEquals(before, snapshot());
    }

    @ParameterizedTest
    @CsvSource({"ITEM,0", "ITEM,1", "PARTNER,0", "PARTNER,1"})
    void 双向交换保留实例实卡装备和生效事实不伪造获得或招募(String type, int fee) {
        var payload = exchangeSetup(type, fee);
        if (type.equals("PARTNER")) {
            quest(976,"ISOLATED_RECRUIT_GUARD","RECRUIT_PARTNER",0,0);
            jdbc.update("INSERT INTO quest_event_objective_config(quest_id,objective_no,event_type,target_count,enabled) VALUES(976,1,'PARTNER_TRANSFERRED',1,1)");
        }
        var response = act("QUEST_EXCHANGE", payload);
        assertEquals(5 - fee, players.selectById(2L).getCurrentSocialPoints());
        assertEquals(5, players.selectById(4L).getCurrentSocialPoints());
        String eventType = type + "_TRANSFERRED";
        var rows = jdbc.queryForList("SELECT * FROM game_event_log WHERE event_type=? ORDER BY id", eventType);
        assertEquals(2, rows.size()); assertEquals(4L, rows.get(0).get("player_id")); assertEquals(2L, rows.get(1).get("player_id"));
        assertEquals(3L, rows.get(0).get("actor_user_id"));
        assertEquals(2, metadata(eventType).get("fromOwnerPlayerId").asInt());
        assertEquals(4, metadata(eventType).get("toOwnerPlayerId").asInt());
        assertEquals(901, metadata(eventType).get("playerQuestId").asInt());
        if (type.equals("ITEM")) {
            assertEquals(4, sql.getMapper(PlayerItemMapper.class).selectById(70L).getPlayerId());
            assertEquals("HAND", sql.getMapper(PlayerItemMapper.class).selectById(70L).getLocation());
            assertEquals(4, sql.getMapper(GameItemCardMapper.class).selectById(100L).getOwnerPlayerId());
            assertEquals("EQUIPPED", metadata(eventType).get("fromLocation").asText());
            assertEquals("HAND", metadata(eventType).get("toLocation").asText());
            assertEquals(100, metadata(eventType).get("gameItemCardId").asInt());
            assertEquals("EQUIPPED",metadata(eventType).get("fromCardStatus").asText());
            assertEquals("HAND",metadata(eventType).get("toCardStatus").asText());
            assertEquals(2,sql.getMapper(GameItemCardMapper.class).selectById(101L).getOwnerPlayerId());
        } else {
            var p = sql.getMapper(PlayerPartnerMapper.class).selectOwnedById(1L,4L,70L);
            assertEquals("PENDING_ACTIVE", p.getStatus()); assertEquals(8, p.getEffectiveTurnSeq());
            assertEquals(4, sql.getMapper(GamePartnerCardMapper.class).selectById(203L).getOwnerPlayerId());
            assertEquals(8, metadata(eventType).get("effectiveTurnSeqAfter").asInt());
            assertEquals(2,sql.getMapper(GamePartnerCardMapper.class).selectById(204L).getOwnerPlayerId());
            assertEquals(0,jdbc.queryForObject("SELECT progress FROM player_quest WHERE id=976",Integer.class));
            assertEquals(0,count("quest_event_consumption"));
        }
        assertFalse(eventTypes().contains("ITEM_ACQUIRED")); assertFalse(eventTypes().contains("PARTNER_RECRUITED"));
        assertEquals(fee, eventTypes().stream().filter("SOCIAL_SPENT"::equals).count());
        assertEquals(1, response.getQuestUpdates().size());
        assertEquals(1, jdbc.queryForObject("SELECT progress FROM player_quest WHERE id=901", Integer.class));
        assertEquals(List.of(1,2,3,4,5).subList(0, rowsCount()), jdbc.queryForList("SELECT event_sequence FROM game_event_log ORDER BY id", Integer.class));
        assertFalse(json.writeValueAsString(response).contains("gamePartnerCardId"));
    }

    @ParameterizedTest
    @ValueSource(strings={"WRONG_OWNER", "CROSS_GAME", "WRONG_CELL", "WRONG_TAG", "CARD_CROSS_GAME", "HIGHER_STAR"})
    void 交换校验失败双方费用归属与任务不变(String reason) {
        String type = reason.equals("HIGHER_STAR") ? "PARTNER" : "ITEM";
        var payload = exchangeSetup(type, 1);
        switch (reason) {
            case "WRONG_OWNER" -> jdbc.update("UPDATE player_item SET player_id=2 WHERE id=71");
            case "CROSS_GAME" -> jdbc.update("UPDATE game_player SET game_id=2 WHERE id=4");
            case "WRONG_CELL" -> jdbc.update("UPDATE game_player SET current_cell_id=10 WHERE id=4");
            case "WRONG_TAG" -> currentCell.setInteractionTags("OTHER");
            case "CARD_CROSS_GAME" -> jdbc.update("UPDATE game_item_card SET game_id=2 WHERE id=101");
            case "HIGHER_STAR" -> jdbc.update("INSERT INTO partner_recruit_condition(partner_id,condition_type,cost_prestige,enabled) VALUES(2,'DEFAULT_PRESTIGE',4,1)");
        }
        var before = snapshot();
        assertThrows(BusinessException.class, () -> act("QUEST_EXCHANGE", payload));
        assertEquals(before, snapshot());
    }

    @ParameterizedTest
    @ValueSource(strings={"PAY", "REFRESH", "ITEM", "PARTNER"})
    void 本批行动并发重试及旧版本原响应重放不重复(String type) throws Exception {
        var payload = batchSetup(type);
        var action = batchAction(type);
        var request = request(action, payload, "operation", 1L);
        var pool = Executors.newFixedThreadPool(2); var gate = new CountDownLatch(1);
        try {
            var a = pool.submit(() -> { gate.await(); return service.submitAction(1L,request,"Bearer test"); });
            var b = pool.submit(() -> { gate.await(); return service.submitAction(1L,request,"Bearer test"); });
            gate.countDown(); var first = a.get(30,TimeUnit.SECONDS); var second=b.get(30,TimeUnit.SECONDS);
            assertEquals(json.writeValueAsString(first), json.writeValueAsString(second));
            var after = snapshot();
            assertEquals(json.writeValueAsString(first), json.writeValueAsString(service.submitAction(1L,request,"Bearer test")));
            assertEquals(after, snapshot()); assertEquals(2, sessions.selectById(1L).getStateVersion());
            assertEquals(1,count("game_request_dedup"));
            assertEquals(ErrorCode.REQUEST_ID_CONFLICT, assertThrows(BusinessException.class, () ->
                    service.submitAction(1L,request(action,payload,"operation",2L),"Bearer test")).getErrorCode());
        } finally { pool.shutdownNow(); }
    }

    @ParameterizedTest
    @CsvSource({"PAY,COINS_GAINED", "PAY,QUEST_RESOURCE_PAID", "REFRESH,QUEST_OFFERS_REFRESHED", "REFRESH,QUEST_OFFER_REVEALED", "ITEM,ITEM_TRANSFERRED", "PARTNER,PARTNER_TRANSFERRED"})
    void 后续事件SQL失败本批所有状态整体回滚并可重试(String type, String failedEvent) {
        var payload = batchSetup(type); var before = snapshot();
        jdbc.execute("ALTER TABLE game_event_log ADD CONSTRAINT fail_batch CHECK(event_type <> '" + failedEvent + "')");
        assertThrows(RuntimeException.class, () -> act(batchAction(type),payload));
        assertEquals(before,snapshot()); assertNull(GameOperationEventScope.current());
        jdbc.execute("ALTER TABLE game_event_log DROP " + (mysql ? "CHECK" : "CONSTRAINT") + " fail_batch");
        act(batchAction(type),payload); assertEquals(1,count("game_request_dedup"));
    }

    @Test
    void 本批审计事件误配目标也不再次推进原支付任务() {
        paymentQuest(2,0,0);
        jdbc.update("INSERT INTO quest_event_objective_config(quest_id,objective_no,event_type,target_count,enabled) VALUES(901,1,'QUEST_RESOURCE_PAID',1,1)");
        act("PAY_QUEST_RESOURCE",Map.of("questId",901L));
        assertEquals(1,jdbc.queryForObject("SELECT progress FROM player_quest WHERE id=901",Integer.class));
        assertEquals(0,count("quest_event_consumption"));
    }

    @Test
    void 支付事件分发奖励进入响应并以最终资源判断胜利() {
        paymentQuest(2,0,0);
        quest(975,"ISOLATED_PAYMENT_OBJECTIVE","TEST_SPEND",15,0);
        jdbc.update("INSERT INTO quest_event_objective_config(quest_id,objective_no,event_type,target_count,enabled) VALUES(975,1,'COINS_SPENT',2,1)");
        var response=act("PAY_QUEST_RESOURCE",Map.of("questId",901L));
        assertEquals(22,players.selectById(2L).getPrestige()); assertEquals("FINISHED",sessions.selectById(1L).getStatus());
        assertEquals(2,response.getQuestUpdates().size());
        assertEquals(22,response.getPlayerViewState().getPlayers().get(0).getPrestige());
    }

    @Test
    void 支付事件已经推进附加任务后后续事件失败进度消费奖励和幂等一起回滚() {
        paymentQuest(2,0,0);
        quest(975,"ISOLATED_PAYMENT_OBJECTIVE","TEST_SPEND",15,0);
        jdbc.update("INSERT INTO quest_event_objective_config(quest_id,objective_no,event_type,target_count,enabled) VALUES(975,1,'COINS_SPENT',2,1)");
        var before=snapshot();
        jdbc.execute("ALTER TABLE game_event_log ADD CONSTRAINT fail_after_dispatch CHECK(event_type <> 'QUEST_RESOURCE_PAID')");
        assertThrows(RuntimeException.class, () -> act("PAY_QUEST_RESOURCE",Map.of("questId",901L)));
        assertEquals(before,snapshot()); assertNull(GameOperationEventScope.current());
    }

    @Test
    void 公共候选初始化和查询不伪造玩家刷新事件() {
        refreshBoard(3);
        jdbc.update("DELETE FROM player_quest_offer WHERE game_id=1 AND player_id=0");
        var board=new QuestOfferServiceImpl(sql.getMapper(QuestConfigMapper.class),sql.getMapper(PlayerQuestOfferMapper.class));
        board.ensureQuestOffers(1L); var before=snapshot(); board.getQuestOfferViews(1L); board.ensureQuestOffers(1L);
        assertEquals(3,count("player_quest_offer")); assertEquals(0,count("game_event_log"));
        assertEquals(5,players.selectById(2L).getCurrentSocialPoints()); assertEquals(before,snapshot());
    }

    @Test
    void 支付前事实不倒算给完成后自动接取的新任务() {
        paymentQuest(2,0,0); publicQuest();
        jdbc.update("INSERT INTO item_config(id,item_name,item_type,enabled,special_effect_id) VALUES(12,'接取保护测试','EQUIPMENT',1,'STORYBOOK_AFTER_QUEST_MAGIC_REVEAL')");
        jdbc.update("INSERT INTO player_item(id,game_id,player_id,item_id,location) VALUES(90,1,2,12,'EQUIPPED')");
        when(questActions.acceptFirstAvailableQuestIfPossible(any(),any(),anyString())).thenAnswer(inv ->
                realQuestActions.acceptFirstAvailableQuestIfPossible(inv.getArgument(0),inv.getArgument(1),inv.getArgument(2)));
        jdbc.update("INSERT INTO quest_event_objective_config(quest_id,objective_no,event_type,target_count,enabled) VALUES(902,1,'COINS_SPENT',1,1)");
        act("PAY_QUEST_RESOURCE",Map.of("questId",901L));
        var accepted=sql.getMapper(PlayerQuestMapper.class).selectByGamePlayerAndQuest(1L,2L,902L);
        assertNotNull(accepted); assertEquals(0,accepted.getProgress()); assertEquals(0,count("quest_event_consumption"));
    }

    @ParameterizedTest
    @ValueSource(strings={"PAY", "ITEM", "PARTNER"})
    void 资源或第二笔转移影响行数为零时不发布成功且回滚第一笔(String type) throws Exception {
        var payload=batchSetup(type); var before=snapshot();
        if (type.equals("PAY")) {
            var zero=mock(GamePlayerMapper.class,AdditionalAnswers.delegatesTo(players));
            doReturn(0).when(zero).updateCoinsPrestigeAndSocialPoints(any(),any(),any(),any());
            var pay=new QuestPayResourceActionServiceImpl(sql.getMapper(PlayerQuestMapper.class),sql.getMapper(QuestConfigMapper.class),zero,conditions,trigger,sessions);
            assertThrows(IllegalStateException.class, () -> questOperation(() -> pay.payResource(1L,players.selectById(2L),1L,payload)));
        } else {
            var itemMapper=sql.getMapper(PlayerItemMapper.class);
            var partnerMapper=sql.getMapper(PlayerPartnerMapper.class);
            if (type.equals("ITEM")) {
                itemMapper=mock(PlayerItemMapper.class,AdditionalAnswers.delegatesTo(itemMapper));
                doReturn(0).when(itemMapper).transferOwner(71L,2L,"HAND");
            } else {
                partnerMapper=mock(PlayerPartnerMapper.class,AdditionalAnswers.delegatesTo(partnerMapper));
                doReturn(0).when(partnerMapper).transferOwner(71L,2L);
            }
            var exchange=new QuestExchangeActionServiceImpl(players,mock(MapCellMapper.class),sql.getMapper(PlayerQuestMapper.class),
                    itemMapper,sql.getMapper(GameItemCardMapper.class),partnerMapper,sql.getMapper(GamePartnerCardMapper.class),
                    sql.getMapper(PartnerRecruitConditionMapper.class),trigger,rules,sessions,sql.getMapper(ItemConfigMapper.class),sql.getMapper(PartnerConfigMapper.class));
            // 本项只注入写入影响行数失败，地点使用原实例ID条件满足的路径。
            jdbc.update("UPDATE quest_config SET required_cell_tag=NULL WHERE id=901");
            before=snapshot();
            assertThrows(IllegalStateException.class, () -> questOperation(() -> exchange.exchange(1L,players.selectById(2L),1L,payload)));
        }
        assertEquals(before,snapshot());
    }

    @Test
    void 任务补位写入零行不能被伪装为刷新成功() {
        refreshBoard(1);
        var offers=mock(PlayerQuestOfferMapper.class,AdditionalAnswers.delegatesTo(sql.getMapper(PlayerQuestOfferMapper.class)));
        doReturn(0).when(offers).insert(any());
        var board=new QuestOfferServiceImpl(sql.getMapper(QuestConfigMapper.class),offers);
        doAnswer(inv -> { board.ensureQuestOffers(inv.getArgument(0)); return null; }).when(questBoard).ensureQuestOffers(any());
        var before=snapshot();
        assertThrows(IllegalStateException.class, () -> act("REFRESH_QUEST_OFFERS",Map.of()));
        assertEquals(before,snapshot());
    }

    @Test
    void 交换原入口部分推进一次误配转移目标不双重推进() {
        var payload=exchangeSetup("ITEM",1);
        jdbc.update("UPDATE quest_config SET target_count=2 WHERE id=901");
        jdbc.update("INSERT INTO quest_event_objective_config(quest_id,objective_no,event_type,target_count,enabled) VALUES(901,1,'ITEM_TRANSFERRED',1,1)");
        act("QUEST_EXCHANGE",payload);
        assertEquals(1,jdbc.queryForObject("SELECT progress FROM player_quest WHERE id=901",Integer.class));
        assertEquals("IN_PROGRESS",jdbc.queryForObject("SELECT status FROM player_quest WHERE id=901",String.class));
        assertEquals(0,count("quest_event_consumption"));
    }

    @Test
    void 支付原入口部分推进一次误配支付目标不双重推进() {
        paymentQuest(2,0,0); jdbc.update("UPDATE quest_config SET target_count=2 WHERE id=901");
        jdbc.update("INSERT INTO quest_event_objective_config(quest_id,objective_no,event_type,target_count,enabled) VALUES(901,1,'QUEST_RESOURCE_PAID',1,1)");
        act("PAY_QUEST_RESOURCE",Map.of("questId",901L));
        assertEquals(1,jdbc.queryForObject("SELECT progress FROM player_quest WHERE id=901",Integer.class));
        assertEquals("IN_PROGRESS",jdbc.queryForObject("SELECT status FROM player_quest WHERE id=901",String.class));
        assertEquals(0,count("quest_event_consumption"));
    }

    private int rowsCount() { return count("game_event_log"); }

    private void paymentQuest(int coins,int social,int prestige) {
        jdbc.update("UPDATE quest_config SET trigger_type='PAY_RESOURCE',required_coin_cost=?,required_social_cost=?,required_prestige_cost=? WHERE id=901",coins,social,prestige);
    }

    private void refreshBoard(int available) {
        currentCell.setInteractionTags("QUEST_BOARD");
        for (int i=902;i<905+available;i++) {
            quest(i,"BOARD_"+i,"WORK",0,0);
            jdbc.update("DELETE FROM player_quest WHERE id=?",i);
            jdbc.update("UPDATE quest_config SET quest_pool_type='PUBLIC' WHERE id=?",i);
            if (i<905) jdbc.update("INSERT INTO player_quest_offer(game_id,player_id,slot_no,quest_id) VALUES(1,0,?,?)",i-901,i);
        }
        doAnswer(inv -> { new QuestOfferServiceImpl(sql.getMapper(QuestConfigMapper.class),sql.getMapper(PlayerQuestOfferMapper.class)).ensureQuestOffers(inv.getArgument(0)); return null; })
                .when(questBoard).ensureQuestOffers(any());
    }

    private Map<String,Object> exchangeSetup(String type,int socialCost) {
        currentCell.setInteractionTags("EXCHANGE_TEST");
        jdbc.update("UPDATE quest_config SET trigger_type='QUEST_EXCHANGE',required_cell_tag='EXCHANGE_TEST' WHERE id=901");
        jdbc.update("INSERT INTO game_player(id,game_id,user_id,current_cell_id,coins,prestige,current_social_points) VALUES(4,1,5,9,3,2,5)");
        when(rules.resolveQuestExchangeSocialCost(1L,2L,1)).thenReturn(socialCost);
        if (type.equals("ITEM")) {
            jdbc.update("INSERT INTO player_item(id,game_id,player_id,item_id,item_card_id,location) VALUES(70,1,2,11,100,'EQUIPPED'),(71,1,4,11,101,'HAND')");
            jdbc.update("UPDATE game_item_card SET card_status='EQUIPPED',owner_player_id=2,player_item_id=70 WHERE id=100");
            jdbc.update("UPDATE game_item_card SET card_status='HAND',owner_player_id=4,player_item_id=71 WHERE id=101");
            return Map.of("questId",901L,"targetPlayerId",4L,"exchangeType",type,"playerItemId",70L,"targetPlayerItemId",71L);
        }
        jdbc.update("INSERT INTO player_partner(id,game_id,player_id,partner_id,partner_card_id,status,effective_turn_seq) VALUES(70,1,2,1,203,'PENDING_ACTIVE',8),(71,1,4,2,204,'ACTIVE',1)");
        jdbc.update("INSERT INTO game_partner_card(id,game_id,partner_id,card_status,owner_player_id,player_partner_id) VALUES(203,1,1,'PLAYER',2,70),(204,1,2,'PLAYER',4,71)");
        return Map.of("questId",901L,"targetPlayerId",4L,"exchangeType",type,"playerPartnerId",70L,"targetPlayerPartnerId",71L);
    }

    private Map<String,Object> batchSetup(String type) {
        if (type.equals("PAY")) { paymentQuest(2,0,0); jdbc.update("UPDATE quest_config SET reward_coins=2 WHERE id=901"); return Map.of("questId",901L); }
        if (type.equals("REFRESH")) { refreshBoard(3); return Map.of(); }
        return exchangeSetup(type,1);
    }

    private String batchAction(String type) {
        return type.equals("PAY") ? "PAY_QUEST_RESOURCE" : type.equals("REFRESH") ? "REFRESH_QUEST_OFFERS" : "QUEST_EXCHANGE";
    }

    @ParameterizedTest
    @ValueSource(ints = {0,1,2,5})
    void 决斗成功按实际声望转移且不恢复社交(int prestige) {
        var payload = duelSetup(); jdbc.update("UPDATE game_player SET prestige=? WHERE id=4",prestige);
        var response = act("QUEST_DUEL",payload);
        int stolen = Math.min(2,prestige);
        assertEquals(7+stolen,players.selectById(2L).getPrestige());
        assertEquals(prestige-stolen,players.selectById(4L).getPrestige());
        assertEquals(0,players.selectById(2L).getCurrentSocialPoints());
        assertEquals(-5,jdbc.queryForObject("SELECT change_amount FROM game_event_log WHERE event_type='SOCIAL_SPENT'",Integer.class));
        assertEquals(stolen==0?0:1,jdbc.queryForObject("SELECT COUNT(*) FROM game_event_log WHERE event_type='PRESTIGE_SPENT'",Integer.class));
        if (stolen>0) {
            assertEquals(4L,jdbc.queryForObject("SELECT player_id FROM game_event_log WHERE event_type='PRESTIGE_SPENT'",Long.class));
            assertEquals(-stolen,jdbc.queryForObject("SELECT change_amount FROM game_event_log WHERE event_type='PRESTIGE_SPENT'",Integer.class));
        }
        assertEquals(2,count("game_check_log"));
        assertEquals(1,Collections.frequency(eventTypes(),"QUEST_DUEL_RESOLVED"));
        assertEquals("SUCCESS",jdbc.queryForObject("SELECT result_type FROM game_event_log WHERE event_type='QUEST_DUEL_RESOLVED'",String.class));
        var data=metadata("QUEST_DUEL_RESOLVED");
        assertEquals(stolen,data.get("stolenPrestige").asInt());
        assertEquals(901,data.get("playerQuestId").asLong());
        assertEquals("MAGIC",data.get("attackerAttribute").asString());
        assertEquals("MIND",data.get("defenderAttribute").asString());
        for (String field:List.of("attackerCheckLogId","defenderCheckLogId"))
            assertNotNull(sql.getMapper(GameCheckLogMapper.class).selectRecentByGameId(1L,10).stream()
                    .filter(log->log.getId()==data.get(field).asLong()).findFirst().orElse(null));
        assertEquals(0,Collections.frequency(eventTypes(),"CHECK_RESOLVED"));
        assertEquals(7+stolen,response.getPlayerViewState().getPlayers().stream().filter(p->p.getPlayerId()==2).findFirst().orElseThrow().getPrestige());
        assertOperationOrder("QUEST_DUEL");
    }

    @ParameterizedTest
    @ValueSource(strings={"FAILURE","DRAW"})
    void 决斗失败和平局不是请求异常且不转移声望(String outcome) {
        var payload=duelSetup(); duelAttackAttribute=outcome.equals("DRAW")?1:0;
        act("QUEST_DUEL",payload);
        assertEquals(outcome,jdbc.queryForObject("SELECT result_type FROM game_event_log WHERE event_type='QUEST_DUEL_RESOLVED'",String.class));
        assertEquals(List.of("SOCIAL_SPENT","QUEST_DUEL_RESOLVED"),eventTypes());
        assertEquals(5,players.selectById(2L).getPrestige()); assertEquals(2,players.selectById(4L).getPrestige());
        assertEquals("IN_PROGRESS",jdbc.queryForObject("SELECT status FROM player_quest WHERE id=901",String.class));
        assertEquals(2,count("game_check_log")); assertEquals(0,players.selectById(2L).getCurrentSocialPoints());
    }

    @Test
    void 决斗双方判定附加任务奖励与最新状态不被覆盖() {
        var payload=duelSetup(); showObjectives=true; quest(902,"ISOLATED_ANY_CHECK","ANY_CHECK",3,0);
        jdbc.update("UPDATE quest_config SET reward_coins=4,reward_item_count=1 WHERE id=902");
        jdbc.update("INSERT INTO player_quest(id,game_id,player_id,quest_id,progress,status) VALUES(904,1,4,902,0,'IN_PROGRESS')");
        var response=act("QUEST_DUEL",payload);
        assertEquals(12,players.selectById(2L).getPrestige()); assertEquals(3,players.selectById(4L).getPrestige());
        assertEquals(14,players.selectById(2L).getCoins()); assertEquals(7,players.selectById(4L).getCoins());
        assertEquals(2,response.getQuestUpdates().size());
        assertTrue(response.getQuestUpdates().stream().noneMatch(update->update.getPlayerQuestId()==904));
        assertEquals("COMPLETED",jdbc.queryForObject("SELECT status FROM player_quest WHERE id=904",String.class));
        assertTrue(realQuestQuery.getQuestUpdateSnapshot(1L,4L,904L).getObjectives().get(0).completed());
        assertEquals(2,count("player_item"));
        assertTrue(response.getLogs().stream().anyMatch(log->log.contains("quest reward items")));
        assertEquals(12,response.getPlayerViewState().getPlayers().stream().filter(p->p.getPlayerId()==2).findFirst().orElseThrow().getPrestige());
        assertEquals(2,metadata("QUEST_DUEL_RESOLVED").get("stolenPrestige").asInt());
        assertOperationOrder("QUEST_DUEL");
    }

    @ParameterizedTest
    @ValueSource(strings={"SELF","CELL","GAME","ATTRIBUTE","SOCIAL","QUEST"})
    void 决斗非法请求整体不执行不留失败事件(String reason) {
        var payload=new HashMap<String,Object>(duelSetup());
        switch(reason) {
            case "SELF" -> payload.put("targetPlayerId",2L);
            case "CELL" -> jdbc.update("UPDATE game_player SET current_cell_id=10 WHERE id=4");
            case "GAME" -> jdbc.update("UPDATE game_player SET game_id=2 WHERE id=4");
            case "ATTRIBUTE" -> payload.put("attributeType","INVALID");
            case "SOCIAL" -> jdbc.update("UPDATE game_player SET current_social_points=4 WHERE id=2");
            case "QUEST" -> jdbc.update("UPDATE player_quest SET status='COMPLETED' WHERE id=901");
        }
        var before=snapshot(); assertThrows(BusinessException.class,()->act("QUEST_DUEL",payload));
        assertEquals(before,snapshot()); assertTrue(eventTypes().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings={"QUEST_DUEL","QUEST_RELEASE_BOSS"})
    void 本批审计目标即使误配也不推进第二张任务(String action) {
        var payload=duelBossSetup(action);
        String event=action.equals("QUEST_DUEL")?"QUEST_DUEL_RESOLVED":"QUEST_BOSS_RELEASED";
        quest(902,"AUDIT_TARGET",action.equals("QUEST_DUEL")?"QUEST_DUEL":"RELEASE_BOSS",4,0);
        jdbc.update("INSERT INTO quest_event_objective_config(quest_id,objective_no,event_type,target_count,enabled) VALUES(902,1,?,1,1)",event);
        act(action,payload);
        assertEquals(0,jdbc.queryForObject("SELECT progress FROM player_quest WHERE id=902",Integer.class));
        assertEquals("IN_PROGRESS",jdbc.queryForObject("SELECT status FROM player_quest WHERE id=902",String.class));
        assertEquals(0,count("quest_event_consumption")); assertEquals(1,count("game_quest_discard"));
    }

    @ParameterizedTest
    @ValueSource(strings={"QUEST_DUEL","QUEST_RELEASE_BOSS"})
    void 本批完整响应目标与胜利及重放一致(String action) {
        var payload=duelBossSetup(action); showObjectives=true;
        jdbc.update("UPDATE game_player SET prestige=18 WHERE id=2");
        var response=act(action,payload);
        assertEquals("FINISHED",sessions.selectById(1L).getStatus());
        assertEquals("FINISHED",response.getPlayerViewState().getGameStatus());
        var update=response.getQuestUpdates().stream().filter(u->u.getPlayerQuestId()==901).findFirst().orElseThrow();
        assertFalse(update.getObjectives().isEmpty()); assertTrue(update.getObjectives().get(0).completed());
        var before=snapshot();
        var replay=act(action,payload);
        assertEquals(json.writeValueAsString(response),json.writeValueAsString(replay)); assertEquals(before,snapshot());
        assertEquals(json.writeValueAsString(update.getObjectives()),json.writeValueAsString(realQuestQuery.getQuestUpdateSnapshot(1L,2L,901L).getObjectives()));
    }

    @ParameterizedTest
    @ValueSource(strings={"QUEST_DUEL","QUEST_RELEASE_BOSS"})
    void 本批并发原样请求只执行一次旧版本仍重放(String action) throws Exception {
        var payload=duelBossSetup(action); var executor=Executors.newFixedThreadPool(2);
        var barrier=new CyclicBarrier(2);
        try {
            Callable<String> call=()->{barrier.await(5,TimeUnit.SECONDS);return json.writeValueAsString(act(action,payload));};
            var first=executor.submit(call); var second=executor.submit(call);
            assertEquals(first.get(30,TimeUnit.SECONDS),second.get(30,TimeUnit.SECONDS));
            assertEquals(1,count("game_request_dedup")); assertEquals(2,sessions.selectById(1L).getStateVersion());
            assertEquals(action.equals("QUEST_DUEL")?2:0,count("game_check_log"));
            assertEquals(action.equals("QUEST_RELEASE_BOSS")?1:0,count("game_boss"));
            var state=snapshot(); act(action,payload); assertEquals(state,snapshot());
        } finally {executor.shutdownNow();}
    }

    @ParameterizedTest
    @CsvSource({"QUEST_DUEL,SOCIAL_SPENT","QUEST_DUEL,QUEST_DUEL_RESOLVED","QUEST_DUEL,QUEST_COMPLETED",
            "QUEST_RELEASE_BOSS,QUEST_BOSS_RELEASED","QUEST_RELEASE_BOSS,PRESTIGE_GAINED","QUEST_RELEASE_BOSS,QUEST_COMPLETED"})
    void 本批后续事件失败所有数据库状态和幂等整体回滚可重试(String action,String failed) {
        var payload=duelBossSetup(action);
        if (action.equals("QUEST_DUEL")) quest(902,"ANY_CHECK_REWARD","ANY_CHECK",3,1);
        var before=snapshot();
        jdbc.execute("ALTER TABLE game_event_log ADD CONSTRAINT fail_duel_boss CHECK(event_type <> '"+failed+"')");
        assertThrows(RuntimeException.class,()->act(action,payload)); assertEquals(before,snapshot());
        assertNull(GameOperationEventScope.current());
        jdbc.execute("ALTER TABLE game_event_log DROP "+(mysql?"CHECK":"CONSTRAINT")+" fail_duel_boss");
        act(action,payload); assertEquals(1,count("game_request_dedup"));
    }

    @Test
    void 任务释放真实身份即时状态与资源不伪造() {
        var payload=bossSetup(); var response=act("QUEST_RELEASE_BOSS",payload);
        var data=metadata("QUEST_BOSS_RELEASED");
        assertEquals(901,data.get("playerQuestId").asLong()); assertEquals(21,data.get("bossId").asLong());
        assertEquals(2,data.get("releasedByPlayerId").asLong()); assertEquals("ACTIVE",data.get("status").asString());
        assertEquals(response.getBossProgress().getBoss().getGameBossId().longValue(),data.get("gameBossId").asLong());
        assertEquals(1,count("player_effect_state"));
        assertEquals("STARLIGHT_PARTNERS_DISABLED_STATE",jdbc.queryForObject("SELECT special_effect_id FROM player_effect_state",String.class));
        assertEquals(4,jdbc.queryForObject("SELECT target_player_id FROM player_effect_state",Long.class));
        assertEquals(List.of("QUEST_BOSS_RELEASED","PRESTIGE_GAINED","QUEST_COMPLETED"),eventTypes());
        assertEquals(10,players.selectById(2L).getCoins()); assertEquals(5,players.selectById(2L).getCurrentSocialPoints());
        assertTrue(response.getLogs().stream().anyMatch(log->log.contains("伙伴暂时失效")));
        assertOperationOrder("QUEST_RELEASE_BOSS");
    }

    @Test
    void 共享释放已有实例不重复即时效果也不伪造任务释放() {
        bossSetup();
        tx.executeWithoutResult(status->{
            sessions.selectByIdForUpdate(1L);
            var first=bossRuntime.releaseBossResult(sessions.selectById(1L),players.selectById(2L),21L,null,new ArrayList<>());
            assertTrue(first.created());
            var state=snapshot();
            var again=bossRuntime.releaseBossResult(sessions.selectById(1L),players.selectById(2L),21L,null,new ArrayList<>());
            assertFalse(again.created()); assertEquals(first.boss().getGameBossId(),again.boss().getGameBossId());
            assertEquals(state,snapshot());
            assertEquals(first.boss().getGameBossId(),bossRuntime.releaseBoss(sessions.selectById(1L),players.selectById(2L),21L,null,new ArrayList<>()).getGameBossId());
        });
        assertEquals(0,count("game_event_log")); var state=snapshot();
        assertThrows(BusinessException.class,()->act("QUEST_RELEASE_BOSS",Map.of("questId",901L,"bossId",21L)));
        assertEquals(state,snapshot());
    }

    @ParameterizedTest
    @ValueSource(strings={"DISABLED","CONDITION","INSERT","EFFECT"})
    void 任务释放失败插入或即时效果异常完整回滚(String reason) {
        var payload=bossSetup();
        if (reason.equals("DISABLED")) jdbc.update("UPDATE boss_config SET enabled=0 WHERE id=21");
        if (reason.equals("CONDITION")) when(conditions.checkQuest(any(),any(),any())).thenReturn(ConditionCheckResult.failed("地点条件不满足"));
        if (reason.equals("INSERT")) jdbc.execute("ALTER TABLE game_boss ADD CONSTRAINT fail_boss CHECK(boss_id <> 21)");
        if (reason.equals("EFFECT")) jdbc.execute("ALTER TABLE player_effect_state ADD CONSTRAINT fail_effect CHECK(special_effect_id <> 'STARLIGHT_PARTNERS_DISABLED_STATE')");
        var state=snapshot(); assertThrows(RuntimeException.class,()->act("QUEST_RELEASE_BOSS",payload));
        assertEquals(state,snapshot()); assertNull(GameOperationEventScope.current());
    }

    @ParameterizedTest
    @ValueSource(booleans={false,true})
    void 决斗事件分发奖励进入响应及胜利或后续失败一起回滚(boolean failLate) {
        var payload=duelSetup(); quest(902,"ISOLATED_DUEL_SOCIAL_EVENT","PAY_RESOURCE",15,0);
        jdbc.update("INSERT INTO quest_event_objective_config(quest_id,objective_no,event_type,target_count,enabled) VALUES(902,1,'SOCIAL_SPENT',5,1)");
        var before=snapshot();
        if (failLate) {
            jdbc.execute("ALTER TABLE game_event_log ADD CONSTRAINT fail_after_duel_dispatch CHECK(event_type <> 'QUEST_DUEL_RESOLVED')");
            assertThrows(RuntimeException.class,()->act("QUEST_DUEL",payload)); assertEquals(before,snapshot());
        } else {
            var response=act("QUEST_DUEL",payload);
            assertEquals(24,players.selectById(2L).getPrestige());
            assertEquals(2,response.getQuestUpdates().size()); assertEquals("FINISHED",response.getPlayerViewState().getGameStatus());
            assertEquals(24,response.getPlayerViewState().getPlayers().stream().filter(p->p.getPlayerId()==2).findFirst().orElseThrow().getPrestige());
            assertEquals(1,count("quest_event_consumption"));
            var state=snapshot(); assertEquals(json.writeValueAsString(response),json.writeValueAsString(act("QUEST_DUEL",payload)));
            assertEquals(state,snapshot());
        }
    }

    @Test
    void 零满社交费用不伪造资源事件且条件依据仍正确() {
        var payload=duelSetup();
        jdbc.update("UPDATE game_player SET current_social_points=0 WHERE id=2");
        var character=new com.ariaplume.es.character.entity.CharacterConfig(); character.setAttrSocial(0);
        var characters=(com.ariaplume.es.character.mapper.CharacterConfigMapper)bossBindings.get(com.ariaplume.es.character.mapper.CharacterConfigMapper.class);
        when(characters.selectById(7L)).thenReturn(character);
        doReturn(ConditionCheckResult.passed()).when(conditions).checkQuest(any(),any(),any());
        act("QUEST_DUEL",payload);
        assertEquals(0,Collections.frequency(eventTypes(),"SOCIAL_SPENT"));
        assertEquals(0,players.selectById(2L).getCurrentSocialPoints());
    }

    @ParameterizedTest
    @ValueSource(strings={"ZERO_ROWS","NO_KEY","NO_DETAIL"})
    void 共享Boss释放异常落库结果必须回滚不能伪装成功(String reason) throws Exception {
        bossSetup(); var actual=sql.getMapper(GameBossMapper.class);
        var guarded=mock(GameBossMapper.class,AdditionalAnswers.delegatesTo(actual));
        if (reason.equals("ZERO_ROWS")) doReturn(0).when(guarded).insert(any());
        if (reason.equals("NO_KEY")) doAnswer(inv->{GameBoss boss=inv.getArgument(0); int n=actual.insert(boss); boss.setId(null); return n;}).when(guarded).insert(any());
        if (reason.equals("NO_DETAIL")) doReturn(null).when(guarded).selectDetailById(any());
        var bindings=new HashMap<Class<?>,Object>(bossBindings); bindings.put(GameBossMapper.class,guarded);
        var guardedRuntime=construct(BossRuntimeServiceImpl.class,bindings); var before=snapshot();
        assertThrows(IllegalStateException.class,()->questOperation(()->guardedRuntime.releaseBossResult(
                sessions.selectById(1L),players.selectById(2L),21L,null,new ArrayList<>())));
        assertEquals(before,snapshot());
    }

    @Test
    void 调查成功唯一历史真实费用抽卡道具及任务奖励() {
        investigationSetup("ITEM", 11L);
        showObjectives = true;
        var response = act("INVESTIGATE", Map.of("attributeType", "MAGIC"));
        assertTrue(response.getInvestigation().getSuccess());
        assertEquals(0, players.selectById(2L).getCurrentSocialPoints());
        assertEquals(7, players.selectById(2L).getPrestige());
        assertEquals(1, response.getQuestUpdates().size());
        assertFalse(response.getQuestUpdates().get(0).getObjectives().isEmpty());
        assertEquals(1, count("player_item"));
        assertEquals("RESOLVED", investigationStatus());
        assertEquals(1, eventTypes().stream().filter("INVESTIGATION_SUCCESS"::equals).count());
        assertEquals(1, eventTypes().stream().filter("CHECK_SUCCESS"::equals).count());
        var fact = metadata("INVESTIGATION_SUCCESS");
        assertEquals(9, fact.get("cellId").asLong());
        assertEquals(jdbc.queryForObject("SELECT id FROM game_check_log", Long.class).longValue(), fact.get("checkLogId").asLong());
        assertEquals("MAGIC", fact.get("attributeType").asString());
        assertEquals(800, metadata("ITEM_ACQUIRED").get("gameInvestigationCardId").asLong());
        assertTrue(metadata("ITEM_ACQUIRED").get("gameItemCardId").isNull());
        assertEquals(1, metadata("ITEM_ACQUIRED").get("playerItemId").asLong());
        assertEquals("DECK", metadata("INVESTIGATION_CARD_DRAWN").get("fromStatus").asString());
        assertEquals("DRAWN", metadata("INVESTIGATION_CARD_DRAWN").get("toStatus").asString());
        assertSequence();
    }

    @Test
    void 调查失败仍支付但不推进不抽卡() {
        investigationSetup("ITEM", 11L); investigationAttribute = 0;
        var response = act("INVESTIGATE", Map.of());
        assertFalse(response.getInvestigation().getSuccess());
        assertEquals(List.of("SOCIAL_SPENT", "INVESTIGATION_FAILED"), eventTypes());
        assertEquals(0, players.selectById(2L).getCurrentSocialPoints());
        assertEquals(5, players.selectById(2L).getPrestige());
        assertEquals("DECK", investigationStatus()); assertEquals(0, count("player_item"));
        assertEquals("FAILURE", jdbc.queryForObject("SELECT result_type FROM game_event_log WHERE event_type='INVESTIGATION_FAILED'", String.class));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 2})
    void 调查免费及减费只记录实际支付(int cost) {
        investigationSetup("ITEM", 11L);
        if (cost == 0) {
            investigationCharacter.setAttrSocial(0);
            jdbc.update("UPDATE game_player SET current_social_points=0 WHERE id=2");
        } else {
            investigationEffect(com.ariaplume.es.partner.constant.PartnerSkillEffectIds.BOND_FLASH_SHINING_INVESTIGATION_SOCIAL_COST_2);
            when(investigationSkills.countActivePlayerPartnerByCode(1L, 2L, "SHINING_ARMOR")).thenReturn(1);
        }
        act("INVESTIGATE", Map.of());
        assertEquals(cost == 0 ? 0 : 1, eventTypes().stream().filter("SOCIAL_SPENT"::equals).count());
        assertEquals(cost == 0 ? 0 : 3, players.selectById(2L).getCurrentSocialPoints());
        if (cost != 0) assertEquals(-2, jdbc.queryForObject("SELECT change_amount FROM game_event_log WHERE event_type='SOCIAL_SPENT'", Integer.class));
    }

    @Test
    void 判定任务附加奖励不被调查旧状态覆盖() {
        investigationSetup("ITEM", 11L);
        quest(902, "CHECK_BONUS", "ANY_CHECK", 3, 0);
        var response = act("INVESTIGATE", Map.of());
        assertEquals(10, players.selectById(2L).getPrestige());
        assertEquals(2, response.getQuestUpdates().size());
        assertEquals(10, response.getPlayerViewState().getPlayers().get(0).getPrestige());
        assertEquals(2, eventTypes().stream().filter("PRESTIGE_GAINED"::equals).count());
    }

    @Test
    void 调查奖励抑制不抽卡且空牌堆不伪造获得() {
        investigationSetup("ITEM", 11L);
        jdbc.update("UPDATE quest_config SET quest_code='OFFICIAL_QUEST_069' WHERE id=901");
        var response = act("INVESTIGATE", Map.of());
        assertTrue(response.getInvestigation().getRewardResolved());
        assertNull(response.getInvestigation().getDrawnCard());
        assertEquals("DECK", investigationStatus());
        assertFalse(eventTypes().contains("INVESTIGATION_CARD_DRAWN"));
        assertFalse(eventTypes().contains("ITEM_ACQUIRED"));
    }

    @Test
    void 调查空牌堆不伪造卡片或奖励() {
        investigationSetup("ITEM", 11L);
        jdbc.update("DELETE FROM game_investigation_card");
        var response = act("INVESTIGATE", Map.of());
        assertNull(response.getInvestigation().getDrawnCard());
        assertFalse(eventTypes().contains("INVESTIGATION_CARD_DRAWN"));
        assertFalse(eventTypes().contains("ITEM_ACQUIRED"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"ITEM", "PARTNER", "TREASURE_QUEST", "BOSS"})
    void 调查卡各即时奖励保留真实身份(String type) {
        long target = switch (type) { case "ITEM" -> 11; case "PARTNER" -> 1; case "TREASURE_QUEST" -> 902; default -> 21; };
        investigationSetup(type, target);
        if (type.equals("TREASURE_QUEST")) {
            quest(902, "TREASURE_TEST", "TEST_LATER", 0, 0);
            jdbc.update("DELETE FROM player_quest WHERE id=902");
        }
        if (type.equals("BOSS")) investigationBoss();
        act("INVESTIGATE", Map.of());
        assertEquals("RESOLVED", investigationStatus());
        String event = switch (type) { case "ITEM" -> "ITEM_ACQUIRED"; case "PARTNER" -> "PARTNER_RECRUITED";
            case "TREASURE_QUEST" -> "QUEST_ACCEPTED"; default -> "INVESTIGATION_BOSS_RELEASED"; };
        assertEquals(1, eventTypes().stream().filter(event::equals).count());
        if (type.equals("PARTNER")) {
            assertEquals(1, metadata(event).get("partnerId").asLong());
            assertEquals("PARTNER_1", metadata(event).get("partnerCode").asString());
            assertTrue(metadata(event).get("gamePartnerCardId").isNull());
            assertEquals("PENDING_ACTIVE", jdbc.queryForObject("SELECT status FROM player_partner", String.class));
            assertEquals(2L, jdbc.queryForObject("SELECT effective_turn_seq FROM player_partner", Long.class));
        }
        if (type.equals("BOSS")) {
            assertEquals(800, metadata(event).get("gameInvestigationCardId").asLong());
            assertEquals(2, metadata(event).get("releasedByPlayerId").asLong());
            assertFalse(eventTypes().contains("QUEST_BOSS_RELEASED"));
            assertEquals(1, count("player_effect_state"));
        }
        assertOperationOrder("INVESTIGATE");
    }

    @ParameterizedTest
    @ValueSource(strings = {"ITEM", "PARTNER"})
    void 容量不足待选择随后真实结算及丢弃其他候选(String type) {
        investigationSetup(type, type.equals("ITEM") ? 11L : 1L);
        if (type.equals("ITEM")) doThrow(new BusinessException(ErrorCode.PLAYER_NEED_ORGANIZE_ITEMS)).when(investigationInventory).validateCanGainItem(any(),eq(1));
        else when(rules.wouldExceedPartnerSlotLimit(1L,2L,1L)).thenReturn(true);
        var drawn = act("INVESTIGATE", Map.of());
        assertFalse(drawn.getInvestigation().getRewardResolved()); assertEquals("DRAWN", investigationStatus());
        assertFalse(eventTypes().contains(type.equals("ITEM") ? "ITEM_ACQUIRED" : "PARTNER_RECRUITED"));
        doNothing().when(investigationInventory).validateCanGainItem(any(),eq(1));
        when(rules.wouldExceedPartnerSlotLimit(1L,2L,1L)).thenReturn(false);
        investigationCard(801, 701, "ITEM", 11, "DRAWN");
        var response = service.submitAction(1L,request("RESOLVE_INVESTIGATION_CARD",Map.of("gameCardId",800L),"resolve",2L),"Bearer test");
        assertTrue(response.getInvestigation().getRewardResolved()); assertEquals("RESOLVED", investigationStatus());
        assertEquals("DISCARD", jdbc.queryForObject("SELECT card_status FROM game_investigation_card WHERE id=801",String.class));
        assertEquals(1,eventTypes().stream().filter("INVESTIGATION_CARD_DISCARDED"::equals).count());
        assertTrue(jdbc.queryForObject("SELECT owner_player_id IS NULL FROM game_investigation_card WHERE id=801",Boolean.class));
        var state=snapshot();
        assertEquals(json.writeValueAsString(response),json.writeValueAsString(service.submitAction(1L,
                request("RESOLVE_INVESTIGATION_CARD",Map.of("gameCardId",800L),"resolve",2L),"Bearer test")));
        assertEquals(state,snapshot());
    }

    @ParameterizedTest
    @ValueSource(strings = {"CARD", "PRESTIGE", "COINS"})
    void 星璇三种选择真实获得与卡片状态(String choice) {
        investigationSetup("ITEM",11L);
        investigationEffect(com.ariaplume.es.partner.constant.PartnerSkillEffectIds.STARSWIRL_INVESTIGATION_SKIP_CARD_REWARD);
        var pending=act("INVESTIGATE",Map.of());
        assertFalse(pending.getInvestigation().getRewardResolved()); assertEquals("DRAWN",investigationStatus());
        assertFalse(eventTypes().contains("ITEM_ACQUIRED"));
        var response=service.submitAction(1L,request("RESOLVE_INVESTIGATION_CARD",
                Map.of("gameCardId",800L,"starswirlReward",choice),"resolve",2L),"Bearer test");
        assertTrue(response.getInvestigation().getRewardResolved());
        assertEquals(choice.equals("CARD")?"RESOLVED":"DISCARD",investigationStatus());
        assertEquals(choice.equals("CARD")?1:0,count("player_item"));
        assertEquals(choice.equals("COINS")?20:10,players.selectById(2L).getCoins());
        assertEquals(choice.equals("PRESTIGE")?12:7,players.selectById(2L).getPrestige());
    }

    @Test
    void 闪耀暮光奖励与调查任务奖励分别记录并触发胜利() {
        investigationSetup("ITEM",11L); jdbc.update("UPDATE game_player SET prestige=16 WHERE id=2");
        investigationEffect(com.ariaplume.es.partner.constant.PartnerSkillEffectIds.BOND_SHINING_TWILIGHT_INVESTIGATION_PRESTIGE_PLUS_2);
        when(investigationSkills.countActivePlayerPartnerByCode(1L,2L,"TWILIGHT_SPARKLE")).thenReturn(1);
        var response=act("INVESTIGATE",Map.of());
        assertEquals(20,players.selectById(2L).getPrestige()); assertEquals("FINISHED",sessions.selectById(1L).getStatus());
        assertEquals("FINISHED",response.getPlayerViewState().getGameStatus());
        assertEquals(2,eventTypes().stream().filter("PRESTIGE_GAINED"::equals).count());
        assertEquals("SHINING_TWILIGHT_INVESTIGATION",json.readTree(jdbc.queryForObject(
                "SELECT metadata FROM game_event_log WHERE event_type='PRESTIGE_GAINED' ORDER BY id DESC LIMIT 1",String.class)).get("source").asString());
    }

    @Test
    void 调查已有反派不重新释放不重复即时效果() {
        investigationSetup("BOSS",21L); investigationBoss();
        tx.executeWithoutResult(s->bossRuntime.releaseBossResult(sessions.selectById(1L),players.selectById(2L),21L,null,new ArrayList<>()));
        act("INVESTIGATE",Map.of());
        assertEquals(1,count("game_boss")); assertEquals(1,count("player_effect_state"));
        assertFalse(eventTypes().contains("INVESTIGATION_BOSS_RELEASED"));
        assertEquals("RESOLVED",investigationStatus());
    }

    @ParameterizedTest
    @ValueSource(strings = {"INVESTIGATION_SUCCESS", "INVESTIGATION_FAILED", "INVESTIGATION_CARD_DRAWN",
            "INVESTIGATION_CARD_RESOLVED", "INVESTIGATION_CARD_DISCARDED", "INVESTIGATION_BOSS_RELEASED"})
    void 调查审计事件误配置不触发目标(String type) {
        investigationSetup("ITEM",11L);
        jdbc.update("INSERT INTO quest_event_objective_config(quest_id,objective_no,event_type,target_count,enabled) VALUES(901,1,?,1,1)",type);
        tx.executeWithoutResult(s->{
            try(var scope=GameOperationEventScope.open(1L,"audit","INVESTIGATE","PLAYER",3L)) {
                events.publish(sessions.selectById(1L),players.selectById(2L),
                        new com.ariaplume.es.history.service.StructuredGameEventService.EventDraft("audit","INVESTIGATE",type,"PLAYER",1,
                                null,null,null,null,null,null,null,"SUCCESS",null,null,"{}",1L));
            }
        });
        assertEquals(0,count("quest_event_consumption"));
        assertEquals(0,jdbc.queryForObject("SELECT progress FROM player_quest WHERE id=901",Integer.class));
        assertEquals(5,players.selectById(2L).getPrestige());
    }

    @ParameterizedTest
    @ValueSource(strings = {"LOCATION", "ATTRIBUTE", "RESOURCES", "CARD_OWNER", "CHOICE"})
    void 非法调查请求整体不执行(String invalid) {
        investigationSetup("ITEM",11L); String action="INVESTIGATE"; Map<String,Object> payload=Map.of();
        switch(invalid) {
            case "LOCATION" -> when(investigationPoints.resolveInvestigationPoint(any())).thenReturn(null);
            case "ATTRIBUTE" -> payload=Map.of("attributeType","INVALID");
            case "RESOURCES" -> jdbc.update("UPDATE game_player SET current_social_points=4 WHERE id=2");
            case "CARD_OWNER" -> { action="RESOLVE_INVESTIGATION_CARD"; payload=Map.of("gameCardId",800L); }
            case "CHOICE" -> { action="RESOLVE_INVESTIGATION_CARD"; payload=Map.of("gameCardId",800L,"starswirlReward","BAD");
                jdbc.update("UPDATE game_investigation_card SET card_status='DRAWN',owner_player_id=2 WHERE id=800"); }
        }
        var before=snapshot(); var req=request(action,payload,"invalid",1L);
        assertThrows(BusinessException.class,()->service.submitAction(1L,req,"Bearer test"));
        assertEquals(before,snapshot());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ITEM", "PARTNER", "TREASURE_QUEST", "BOSS"})
    void 调查后续事件失败全部回滚并安全重试(String type) {
        long target=switch(type){case "ITEM"->11;case "PARTNER"->1;case "TREASURE_QUEST"->902;default->21;};
        investigationSetup(type,target);
        if(type.equals("BOSS")) investigationBoss();
        if(type.equals("TREASURE_QUEST")){quest(902,"TREASURE_TEST","TEST_LATER",0,0);jdbc.update("DELETE FROM player_quest WHERE id=902");}
        jdbc.execute("ALTER TABLE game_event_log ADD CONSTRAINT fail_investigation CHECK(event_type <> 'INVESTIGATION_CARD_RESOLVED')");
        var before=snapshot();
        assertThrows(RuntimeException.class,()->act("INVESTIGATE",Map.of()));
        assertEquals(before,snapshot());
        jdbc.execute("ALTER TABLE game_event_log DROP " + (mysql?"CHECK":"CONSTRAINT") + " fail_investigation");
        var response=act("INVESTIGATE",Map.of()); var after=snapshot();
        assertEquals(json.writeValueAsString(response),json.writeValueAsString(act("INVESTIGATE",Map.of())));
        assertEquals(after,snapshot());
    }

    @Test
    void 调查并发原请求只判定扣费抽卡发奖一次() throws Exception {
        investigationSetup("ITEM",11L); var barrier=new CyclicBarrier(2); var pool=Executors.newFixedThreadPool(2);
        try {
            Callable<GameActionResponse> call=()->{barrier.await(10,TimeUnit.SECONDS);return act("INVESTIGATE",Map.of());};
            var first=pool.submit(call); var second=pool.submit(call);
            assertEquals(json.writeValueAsString(first.get(20,TimeUnit.SECONDS)),json.writeValueAsString(second.get(20,TimeUnit.SECONDS)));
            assertEquals(1,count("game_check_log"));assertEquals(1,count("player_item"));assertEquals(1,count("game_request_dedup"));
            assertEquals(7,players.selectById(2L).getPrestige());assertEquals(2,sessions.selectById(1L).getStateVersion());
            assertEquals(1,eventTypes().stream().filter("INVESTIGATION_SUCCESS"::equals).count());
        } finally {pool.shutdownNow();}
    }

    @ParameterizedTest
    @ValueSource(strings={"ITEM", "PARTNER", "TREASURE_QUEST"})
    void 调查结算失败分支不伪造奖励且保留卡(String type) {
        long target=type.equals("ITEM")?11:type.equals("PARTNER")?1:901;
        investigationSetup(type,target);
        if(type.equals("ITEM")) doThrow(new BusinessException(ErrorCode.PLAYER_NEED_ORGANIZE_ITEMS))
                .when(investigationInventory).validateCanGainItem(any(),eq(1));
        if(type.equals("PARTNER")) jdbc.update("INSERT INTO player_partner(game_id,player_id,partner_id,status) VALUES(1,2,1,'ACTIVE')");
        var response=act("INVESTIGATE",Map.of());
        assertFalse(response.getInvestigation().getRewardResolved());assertEquals("DRAWN",investigationStatus());
        assertFalse(eventTypes().contains("ITEM_ACQUIRED"));assertFalse(eventTypes().contains("PARTNER_RECRUITED"));
        assertFalse(eventTypes().contains("QUEST_ACCEPTED"));assertFalse(eventTypes().contains("INVESTIGATION_CARD_RESOLVED"));
    }

    @ParameterizedTest
    @ValueSource(strings={"CARD", "PRESTIGE", "COINS"})
    void 调查待选择结算并发及后续失败回滚(String choice) throws Exception {
        investigationSetup("ITEM",11L);
        investigationEffect(com.ariaplume.es.partner.constant.PartnerSkillEffectIds.STARSWIRL_INVESTIGATION_SKIP_CARD_REWARD);
        act("INVESTIGATE",Map.of());
        String failing=choice.equals("CARD")?"INVESTIGATION_CARD_RESOLVED":"INVESTIGATION_CARD_DISCARDED";
        jdbc.execute("ALTER TABLE game_event_log ADD CONSTRAINT fail_resolve CHECK(event_type <> '"+failing+"')");
        var before=snapshot();var payload=Map.<String,Object>of("gameCardId",800L,"starswirlReward",choice);
        var req=request("RESOLVE_INVESTIGATION_CARD",payload,"resolve",2L);
        assertThrows(RuntimeException.class,()->service.submitAction(1L,req,"Bearer test"));assertEquals(before,snapshot());
        jdbc.execute("ALTER TABLE game_event_log DROP "+(mysql?"CHECK":"CONSTRAINT")+" fail_resolve");
        var pool=Executors.newFixedThreadPool(2);var barrier=new CyclicBarrier(2);
        try {
            Callable<GameActionResponse> call=()->{barrier.await(10,TimeUnit.SECONDS);return service.submitAction(1L,
                    request("RESOLVE_INVESTIGATION_CARD",payload,"resolve",2L),"Bearer test");};
            var a=pool.submit(call);var b=pool.submit(call);
            assertEquals(json.writeValueAsString(a.get(20,TimeUnit.SECONDS)),json.writeValueAsString(b.get(20,TimeUnit.SECONDS)));
            assertEquals(choice.equals("CARD")?1:0,count("player_item"));
            assertEquals(choice.equals("PRESTIGE")?12:7,players.selectById(2L).getPrestige());
            assertEquals(choice.equals("COINS")?20:10,players.selectById(2L).getCoins());
            var state=snapshot();
            var newRequest=request("RESOLVE_INVESTIGATION_CARD",payload,"resolve-again",3L);
            assertThrows(BusinessException.class,()->service.submitAction(1L,newRequest,"Bearer test"));assertEquals(state,snapshot());
        } finally {pool.shutdownNow();}
    }

    @Test
    void 调查判定其他玩家奖励保存但更新不混入请求者() {
        investigationSetup("ITEM",11L);
        jdbc.update("INSERT INTO game_player(id,game_id,user_id,coins,prestige,current_social_points,current_cell_id) VALUES(4,1,5,10,2,5,9)");
        quest(902,"OTHER_CHECK","ANY_CHECK",3,0);
        jdbc.update("UPDATE player_quest SET player_id=4 WHERE id=902");
        var original=checks;
        doAnswer(inv->{
            com.ariaplume.es.rule.check.dto.GameCheckCommand cmd=inv.getArgument(0);
            var log=new GameCheckLog();log.setGameId(1L);log.setPlayerId(2L);log.setStateVersion(cmd.getStateVersion());
            log.setSourceType("INVESTIGATION");log.setDice(6);log.setAttributeType(cmd.getAttributeType());
            log.setAttributeValue(6);log.setModifier(0);log.setFinalValue(12);log.setDifficulty(12);log.setResultType("CHECK_SUCCESS");
            sql.getMapper(GameCheckLogMapper.class).insert(log);
            var defender=players.selectById(4L);
            var result=trigger.triggerQuests(1L,defender,"ANY_CHECK",defender.getCoins(),defender.getPrestige(),
                    defender.getCurrentSocialPoints(),cmd.getStateVersion(),new com.ariaplume.es.quest.service.result.QuestRewardContext(1));
            GameOperationEventScope.current().collect(defender,result);
            return new GameCheckResult(new CheckLogVO(6,cmd.getAttributeType(),6,0,12,12,true),"CHECK_SUCCESS");
        }).when(original).performCheck(any());
        var response=act("INVESTIGATE",Map.of());
        assertEquals(5,players.selectById(4L).getPrestige());assertEquals(7,players.selectById(2L).getPrestige());
        assertEquals(1,response.getQuestUpdates().size());assertEquals(901L,response.getQuestUpdates().get(0).getQuestId());
        assertTrue(jdbc.queryForObject("SELECT COUNT(*) FROM game_event_log WHERE player_id=4",Integer.class)>0);
    }

    @Test
    void 调查道具事件分发任务奖励进入最终响应并获胜() {
        investigationSetup("ITEM",11L);showObjectives=true;
        quest(902,"ITEM_EVENT_BONUS","TEST_EVENT",13,0);
        jdbc.update("INSERT INTO quest_event_objective_config(quest_id,objective_no,event_type,required_result_type,required_object_type,target_count,enabled) VALUES(902,1,'ITEM_ACQUIRED','SUCCESS','ITEM',1,1)");
        var response=act("INVESTIGATE",Map.of());
        assertEquals(20,players.selectById(2L).getPrestige());assertEquals("FINISHED",sessions.selectById(1L).getStatus());
        assertEquals(20,response.getPlayerViewState().getPlayers().get(0).getPrestige());
        assertEquals(2,response.getQuestUpdates().size());assertEquals(1,count("quest_event_consumption"));
        assertTrue(response.getQuestUpdates().stream().allMatch(q->"COMPLETED".equals(q.getStatus()) && !q.getObjectives().isEmpty()));
        var state=snapshot();assertEquals(json.writeValueAsString(response),json.writeValueAsString(act("INVESTIGATE",Map.of())));
        assertEquals(state,snapshot());
    }

    @Test
    void 调查新接宝藏任务不倒算之前的费用事实() {
        investigationSetup("TREASURE_QUEST",902L);showObjectives=true;
        quest(902,"TREASURE_TEST","TEST_EVENT",3,0);jdbc.update("DELETE FROM player_quest WHERE id=902");
        jdbc.update("INSERT INTO quest_event_objective_config(quest_id,objective_no,event_type,required_result_type,required_object_type,target_count,enabled) VALUES(902,1,'SOCIAL_SPENT','SUCCESS','RESOURCE',1,1)");
        var response=act("INVESTIGATE",Map.of());
        assertEquals(0,count("quest_event_consumption"));
        assertEquals(0,jdbc.queryForObject("SELECT progress FROM player_quest WHERE quest_id=902",Integer.class));
        assertTrue(response.getQuestUpdates().stream().anyMatch(q->q.getQuestId().equals(902L) && "IN_PROGRESS".equals(q.getStatus())));
    }

    @Test
    void 调查自动重掷真实费用单独记录不冒充调查费用() {
        investigationSetup("ITEM",11L);investigationAttribute=0;
        investigationEffect(com.ariaplume.es.partner.constant.PartnerSkillEffectIds.SWEETIE_BELLE_FREE_REROLL_ON_FAILED_CHECK);
        investigationEffect(com.ariaplume.es.partner.constant.PartnerSkillEffectIds.BOND_FLASH_SHINING_INVESTIGATION_SOCIAL_COST_2);
        when(investigationSkills.countActivePlayerPartnerByCode(1L,2L,"SHINING_ARMOR")).thenReturn(1);
        var response=act("INVESTIGATE",Map.of("sweetiePaidRerollIfNeeded",true));
        assertFalse(response.getInvestigation().getSuccess());
        assertEquals(2,players.selectById(2L).getCurrentSocialPoints());
        assertEquals(2,eventTypes().stream().filter("SOCIAL_SPENT"::equals).count());
        assertEquals(1,count("game_check_log"));
        var facts=jdbc.queryForList("SELECT metadata,change_amount FROM game_event_log WHERE event_type='SOCIAL_SPENT' ORDER BY id");
        assertEquals(-1,facts.get(0).get("change_amount"));assertEquals("INVESTIGATION_PAID_REROLL",json.readTree((String)facts.get(0).get("metadata")).get("source").asString());
        assertEquals(-2,facts.get(1).get("change_amount"));assertEquals("INVESTIGATION_COST",json.readTree((String)facts.get(1).get("metadata")).get("source").asString());
    }

    @Test
    void 调查成功历史误配不重复推进旧入口() {
        investigationSetup("ITEM",11L);
        jdbc.update("INSERT INTO quest_event_objective_config(quest_id,objective_no,event_type,target_count,enabled) VALUES(901,1,'CHECK_SUCCESS',1,1),(901,2,'INVESTIGATION_SUCCESS',1,1)");
        var response=act("INVESTIGATE",Map.of());
        assertEquals(7,players.selectById(2L).getPrestige());assertEquals(1,response.getQuestUpdates().size());
        assertEquals(0,count("quest_event_consumption"));assertEquals(1,count("game_quest_discard"));
    }

    private void investigationSetup(String type, long target) {
        jdbc.update("UPDATE quest_config SET trigger_type='INVESTIGATION_SUCCESS' WHERE id=901");
        var point=new InvestigationConfig();point.setId(90L);point.setCellId(9L);point.setPointCode("TEST_POINT");
        point.setPointName("隔离调查点");point.setDifficulty(12);point.setSocialCostMode("FULL");point.setEnabled(1);
        when(investigationPoints.resolveInvestigationPoint(any())).thenReturn(point);
        investigationCard(800,700,type,target,"DECK");
    }

    private void investigationCard(long id,long config,String type,long target,String status) {
        jdbc.update("INSERT INTO investigation_card_config(id,card_code,card_name,card_type,target_type,target_id,enabled) VALUES(?,?,?, ?,?,?,1)",
                config,"INV_"+config,"隔离调查卡"+config,type,type.equals("TREASURE_QUEST")?"QUEST":type,target);
        jdbc.update("INSERT INTO game_investigation_card(id,game_id,investigation_card_id,card_status,owner_player_id) VALUES(?,1,?,?,?)",
                id,config,status,status.equals("DRAWN")?2L:null);
    }

    private String investigationStatus(){return jdbc.queryForObject("SELECT card_status FROM game_investigation_card WHERE id=800",String.class);}

    private void investigationEffect(String effect){when(investigationSkills.countActivePlayerEffect(1L,2L,effect)).thenReturn(1);}

    private void investigationBoss(){
        jdbc.update("INSERT INTO boss_config(id,boss_code,boss_name,enabled,suppression_effect_id) VALUES(21,'STARLIGHT_GLIMMER_BOSS','星光',1,'STARLIGHT_EQUALIZATION_DISABLE_PARTNERS')");
        jdbc.update("INSERT INTO game_player(id,game_id,user_id,current_cell_id,coins,prestige,current_social_points) VALUES(4,1,5,9,3,2,5)");
        jdbc.update("INSERT INTO player_partner(id,game_id,player_id,partner_id,status) VALUES(30,1,4,1,'ACTIVE')");
    }

    private Map<String,Object> duelSetup() {
        jdbc.update("UPDATE quest_config SET trigger_type='QUEST_DUEL',require_full_social=1 WHERE id=901");
        jdbc.update("INSERT INTO game_player(id,game_id,user_id,initial_character_id,current_cell_id,coins,prestige,current_social_points) VALUES(4,1,5,7,9,3,2,5)");
        when(conditions.checkQuest(any(),any(),any())).thenAnswer(inv->{
            QuestConfig config=inv.getArgument(1); Integer social=inv.getArgument(2);
            return Integer.valueOf(1).equals(config.getRequireFullSocial()) && !Integer.valueOf(5).equals(social)
                    ? ConditionCheckResult.failed("必须满社交") : ConditionCheckResult.passed();
        });
        return Map.of("questId",901L,"targetPlayerId",4L,"attributeType","MAGIC","targetAttributeType","MIND");
    }

    private Map<String,Object> bossSetup() {
        jdbc.update("UPDATE quest_config SET trigger_type='RELEASE_BOSS',required_cell_tag='HELL' WHERE id=901");
        currentCell.setInteractionTags("HELL");
        jdbc.update("INSERT INTO boss_config(id,boss_code,boss_name,enabled,suppression_effect_id) VALUES(21,'STARLIGHT_GLIMMER_BOSS','星光',1,'STARLIGHT_EQUALIZATION_DISABLE_PARTNERS')");
        jdbc.update("INSERT INTO game_player(id,game_id,user_id,current_cell_id,coins,prestige,current_social_points) VALUES(4,1,5,9,3,2,5)");
        jdbc.update("INSERT INTO player_partner(id,game_id,player_id,partner_id,status) VALUES(30,1,4,1,'ACTIVE')");
        return Map.of("questId",901L,"bossId",21L);
    }

    private Map<String,Object> duelBossSetup(String action) {return action.equals("QUEST_DUEL")?duelSetup():bossSetup();}

    private void assertOperationOrder(String action) {
        var rows=jdbc.queryForList("SELECT * FROM game_event_log ORDER BY id");
        for (int i=0;i<rows.size();i++) {
            var row=rows.get(i); assertEquals(i+1,((Number)row.get("event_sequence")).intValue());
            assertEquals("operation",row.get("operation_id")); assertEquals(action,row.get("action_type"));
            assertEquals(3L,row.get("actor_user_id"));
        }
    }

    private void publicQuest() {
        quest(902, "TEST_ACCEPT", "TEST_IMMEDIATE", 1, 0);
        jdbc.update("DELETE FROM player_quest WHERE id=902");
        jdbc.update("INSERT INTO player_quest_offer(game_id,player_id,quest_id,slot_no) VALUES(1,0,902,1)");
    }

    private void questOperation(Runnable action) {
        tx.executeWithoutResult(status -> {
            sessions.selectByIdForUpdate(1L);
            try (var scope = GameOperationEventScope.open(1L, "operation", "RECRUIT_PARTNER", "PLAYER", 3L)) {
                action.run();
                questEvents.flush(scope);
                assertFalse(scope.hasDeferredEvents());
            }
        });
    }

    private void offer() {
        jdbc.update("INSERT INTO player_partner_offer(id,game_id,player_id,status,created_round,created_turn_seq) VALUES(10,1,2,'OPEN',1,1)");
        jdbc.update("INSERT INTO game_partner_card(id,game_id,partner_id,card_status,offer_id,offer_slot_no) VALUES(200,1,1,'OFFER',10,1),(201,1,2,'OFFER',10,2)");
    }

    private void replacement(int cost) {
        jdbc.update("INSERT INTO player_partner(id,game_id,player_id,partner_id,partner_card_id,status) VALUES(30,1,2,4,203,'ACTIVE')");
        jdbc.update("INSERT INTO game_partner_card(id,game_id,partner_id,card_status,owner_player_id,player_partner_id) VALUES(203,1,4,'PLAYER',2,30)");
        when(rules.wouldExceedPartnerSlotLimit(1L, 2L, 1L)).thenReturn(true);
        when(rules.resolvePartnerDismissSocialCost(1L, 2L, 2)).thenReturn(cost);
    }

    private void condition(String type, int prestige, int coins, int social) {
        jdbc.update("INSERT INTO partner_recruit_condition(partner_id,condition_type,cost_prestige,cost_coins,cost_social,enabled,sort_order) VALUES(1,?,?,?,?,1,1)", type, prestige, coins, social);
    }

    private void quest(long id, String code, String triggerType, int prestige, int items) {
        jdbc.update("INSERT INTO quest_config(id,quest_code,quest_name,trigger_type,quest_pool_type,progress_mode,target_count,reward_coins,reward_prestige,reward_item_count,enabled) VALUES(?,?,?,?,'NORMAL','COUNT',1,0,?,?,1)", id, code, "隔离任务" + id, triggerType, prestige, items);
        jdbc.update("INSERT INTO player_quest(id,game_id,player_id,quest_id,progress,status) VALUES(?,1,2,?,0,'IN_PROGRESS')", id, id);
    }

    private GameActionResponse act(String type, Map<String, Object> payload) {
        return service.submitAction(1L, request(type, payload, "operation", 1L), "Bearer test");
    }

    private GameActionRequest request(String type, Map<String, Object> payload, String id, Long version) {
        var request = new GameActionRequest(); request.setActionType(type); request.setPayload(payload);
        request.setPlayerId(2L); request.setStateVersion(version); request.setRequestId(id); return request;
    }

    private List<String> eventTypes() { return jdbc.queryForList("SELECT event_type FROM game_event_log ORDER BY id", String.class); }
    private tools.jackson.databind.JsonNode metadata(String type) {
        return json.readTree(jdbc.queryForObject("SELECT metadata FROM game_event_log WHERE event_type=? ORDER BY id LIMIT 1", String.class, type));
    }

    private void assertSequence() {
        var rows = jdbc.queryForList("SELECT game_id,player_id,actor_user_id,operation_id,action_type,event_sequence FROM game_event_log ORDER BY id");
        for (int i = 0; i < rows.size(); i++) {
            assertEquals(i + 1, ((Number) rows.get(i).get("event_sequence")).intValue());
            assertEquals(1L, rows.get(i).get("game_id")); assertEquals(2L, rows.get(i).get("player_id"));
            assertEquals(3L, rows.get(i).get("actor_user_id")); assertEquals("operation", rows.get(i).get("operation_id"));
        }
    }

    private Map<String, List<Map<String, Object>>> snapshot() {
        var snapshot = new LinkedHashMap<String, List<Map<String, Object>>>();
        for (String table : List.of("game_session", "game_player", "player_partner", "player_partner_offer",
                "game_partner_card", "player_quest", "player_item", "game_item_card", "game_event_log", "game_quest_discard",
                "game_request_dedup", "quest_event_consumption", "player_quest_objective_progress", "player_quest_offer",
                "game_check_log", "game_boss", "player_effect_state", "game_investigation_card", "game_action_log")) {
            snapshot.put(table, jdbc.queryForList("SELECT * FROM " + table));
        }
        return snapshot;
    }

    private void assertUnchanged() {
        assertEquals(1, sessions.selectById(1L).getStateVersion()); assertEquals(5, players.selectById(2L).getPrestige());
        for (String table : List.of("player_partner", "player_item", "game_event_log", "game_quest_discard", "game_request_dedup")) assertEquals(0, count(table));
        assertEquals("IN_PROGRESS", jdbc.queryForObject("SELECT status FROM player_quest WHERE id=901", String.class));
    }

    private int count(String table) { return jdbc.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class); }
    private void table(String name, Class<?> entity) {
        var columns = new ArrayList<String>();
        for (var field : entity.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            String type = field.getType() == Long.class ? "BIGINT" : field.getType() == Integer.class ? "INT"
                    : field.getType() == Boolean.class ? "BOOLEAN" : field.getType() == java.time.LocalDateTime.class ? "TIMESTAMP" : mysql ? "TEXT" : "VARCHAR(4000)";
            columns.add(field.getName().replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT) + " " + type
                    + (field.getName().equals("id") ? " AUTO_INCREMENT PRIMARY KEY" : ""));
        }
        jdbc.execute("CREATE TABLE " + name + "(" + String.join(",", columns) + ")");
    }

    private <T> T construct(Class<T> type, Map<Class<?>, Object> bindings) throws Exception {
        var constructor = type.getConstructors()[0];
        return type.cast(constructor.newInstance(Arrays.stream(constructor.getParameterTypes())
                .map(dependency -> bindings.containsKey(dependency) ? bindings.get(dependency) : mock(dependency)).toArray()));
    }
}
