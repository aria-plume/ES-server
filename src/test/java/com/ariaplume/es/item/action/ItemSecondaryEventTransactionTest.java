package com.ariaplume.es.item.action;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.boss.service.SombraService;
import com.ariaplume.es.character.entity.CharacterConfig;
import com.ariaplume.es.character.mapper.CharacterConfigMapper;
import com.ariaplume.es.character.service.CharacterSkillService;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.action.execution.*;
import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.idempotency.impl.GameRequestIdempotencyServiceImpl;
import com.ariaplume.es.game.idempotency.mapper.GameRequestDedupMapper;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.game.mapper.GameActionLogMapper;
import com.ariaplume.es.game.service.GameService;
import com.ariaplume.es.game.service.impl.GameServiceImpl;
import com.ariaplume.es.game.settlement.GameSettlementService;
import com.ariaplume.es.game.settlement.impl.GameSettlementServiceImpl;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import com.ariaplume.es.game.vo.PlayerViewPlayerVO;
import com.ariaplume.es.history.mapper.GameEventLogMapper;
import com.ariaplume.es.history.service.impl.StructuredGameEventServiceImpl;
import com.ariaplume.es.item.effect.ItemEffectEngine;
import com.ariaplume.es.item.effect.ItemEffectExecutionResult;
import com.ariaplume.es.item.effect.ItemSpecialEffectService;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectRegistry;
import com.ariaplume.es.item.effect.special.impl.GemSellDrawItemsEffectHandler;
import com.ariaplume.es.item.effect.special.impl.TelescopeReserveShopItemEffectHandler;
import com.ariaplume.es.item.service.impl.PlayerItemActionServiceImpl;
import com.ariaplume.es.item.service.impl.PlayerItemUseServiceImpl;
import com.ariaplume.es.item.skill.impl.ItemSkillServiceImpl;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.partner.mapper.PartnerSkillMapper;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import com.ariaplume.es.partner.service.PartnerSkillRuleService;
import com.ariaplume.es.partner.service.impl.PartnerItemEffectServiceImpl;
import com.ariaplume.es.quest.event.QuestEventObjectiveMapper;
import com.ariaplume.es.quest.event.QuestGameEventDispatcherImpl;
import com.ariaplume.es.quest.service.QuestTriggerService;
import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.quest.vo.QuestUpdateVO;
import com.ariaplume.es.shop.action.ShopGameActionHandler;
import com.ariaplume.es.shop.entity.ItemConfig;
import com.ariaplume.es.shop.mapper.*;
import com.ariaplume.es.shop.service.ItemDeckService;
import com.ariaplume.es.shop.service.PlayerInventoryService;
import com.ariaplume.es.shop.service.impl.ShopServiceImpl;
import com.ariaplume.es.room.lifecycle.RoomGameLifecycleService;
import org.apache.ibatis.builder.xml.XMLMapperBuilder;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.Configuration;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.h2.jdbcx.JdbcDataSource;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mybatis.spring.SqlSessionTemplate;
import org.mybatis.spring.transaction.SpringManagedTransactionFactory;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import tools.jackson.databind.json.JsonMapper;

import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// 真实 Spring 事务、生产 Mapper、结算服务、事件分发与幂等服务；只使用每例独立的 H2 内存库。
class ItemSecondaryEventTransactionTest {
    private JdbcDataSource dataSource;
    private JdbcTemplate jdbc;
    private GameService gameService;
    private GamePlayerMapper players;
    private PartnerSkillMapper partnerSkills;
    private ItemEffectEngine effects;
    private GameSettlementService settlement;
    private ItemConfigMapper configs;
    private SqlSessionTemplate sql;
    private ItemEffectStateMapper refreshCredits;
    private QuestTriggerService triggers;

    @BeforeEach
    void setUp() throws Exception {
        dataSource = new JdbcDataSource();
        dataSource.setURL("jdbc:h2:mem:secondary_" + UUID.randomUUID()
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE");
        jdbc = new JdbcTemplate(dataSource);
        new ResourceDatabasePopulator(new ClassPathResource("db/item_secondary_event_fixture.sql")).execute(dataSource);
        Configuration configuration = new Configuration(new Environment("isolated-h2",
                new SpringManagedTransactionFactory(), dataSource));
        configuration.setMapUnderscoreToCamelCase(true);
        for (String resource : List.of("shop/PlayerItemMapper", "shop/GameItemCardMapper", "shop/ShopShelfMapper",
                "shop/ItemEffectStateMapper", "game/GamePlayerMapper", "game/GameSessionMapper",
                "history/GameEventLogMapper", "game/GameRequestDedupMapper", "quest/QuestEventObjectiveMapper",
                "shop/PlayerReservedShopItemMapper")) {
            String path = "mapper/" + resource + ".xml";
            try (var input = new ClassPathResource(path).getInputStream()) {
                new XMLMapperBuilder(input, configuration, path, configuration.getSqlFragments()).parse();
            }
        }
        sql = new SqlSessionTemplate(new SqlSessionFactoryBuilder().build(configuration));
        players = sql.getMapper(GamePlayerMapper.class);
        var sessions = sql.getMapper(GameSessionMapper.class);
        var items = sql.getMapper(PlayerItemMapper.class);
        var cards = sql.getMapper(GameItemCardMapper.class);
        refreshCredits = spy(sql.getMapper(ItemEffectStateMapper.class));
        configs = mock(ItemConfigMapper.class);
        when(configs.selectById(anyLong())).thenAnswer(inv -> config(inv.getArgument(0)));
        partnerSkills = mock(PartnerSkillMapper.class);
        when(partnerSkills.countActivePlayerEffect(any(), any(), any())).thenReturn(1);
        var partnerRules = mock(PartnerSkillRuleService.class);
        var deck = mock(ItemDeckService.class);
        when(deck.drawItemCard(1L)).thenAnswer(inv -> cards.selectRandomDeckCard(1L));
        var partnerEffects = new PartnerItemEffectServiceImpl(partnerRules, partnerSkills,
                mock(PlayerPartnerMapper.class), deck, configs, items, cards, mock(PlayerInventoryService.class));
        var characters = mock(CharacterConfigMapper.class);
        var initialCharacter = new CharacterConfig();
        initialCharacter.setAttrStrength(10);
        initialCharacter.setAttrSocial(6);
        when(characters.selectById(101L)).thenReturn(initialCharacter);
        var specialRegistry = new ItemSpecialEffectRegistry(List.of(
                new GemSellDrawItemsEffectHandler(cards, configs, items, characters),
                new TelescopeReserveShopItemEffectHandler(sql.getMapper(ShopShelfMapper.class), cards,
                        sql.getMapper(PlayerReservedShopItemMapper.class))));
        effects = new ItemEffectEngine(refreshCredits, players,
                new ItemSpecialEffectService(specialRegistry, items, configs));
        var actions = new PlayerItemActionServiceImpl(items, configs, cards, partnerEffects);
        var cell = new MapCell();
        cell.setId(9L);
        cell.setCellName("隔离商店");
        cell.setInteractionTags("SHOP");
        var cellMapper = mock(MapCellMapper.class);
        when(cellMapper.selectById(9L)).thenReturn(cell);
        var destination = new MapCell();
        destination.setId(10L);
        destination.setCellName("隔离目标格");
        when(cellMapper.selectById(10L)).thenReturn(destination);
        var use = new PlayerItemUseServiceImpl(items, configs, cards,
                new ItemSkillServiceImpl(players, characters, cellMapper), effects, partnerEffects);
        triggers = mock(QuestTriggerService.class);
        when(triggers.triggerArrivalQuestPoint(any(), any(), any(), any())).thenAnswer(inv -> {
            GamePlayer current = players.selectById(2L);
            return new QuestTriggerResult(current.getCoins(), current.getPrestige(), List.of(), List.of());
        });
        // 奖励依赖用测试实现写入同一数据库；目标推进与消费去重仍执行真实生产 SQL。
        when(triggers.triggerQuest(any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenAnswer(inv -> {
                    GamePlayer beforeReward = players.selectById(2L);
                    players.updatePrestige(2L, beforeReward.getPrestige() + 1);
                    jdbc.update("UPDATE player_quest SET status='COMPLETED' WHERE id=901");
                    GamePlayer p = players.selectById(2L);
                    return new QuestTriggerResult(p.getCoins(), p.getPrestige(),
                            List.of(new QuestUpdateVO(901L, 900L, "隔离目标", 1, 1, "COMPLETED", 0, 1)),
                            List.of("测试奖励已写入"));
                });
        var dispatcher = new QuestGameEventDispatcherImpl(sql.getMapper(QuestEventObjectiveMapper.class),
                players, cellMapper, triggers);
        var events = new StructuredGameEventServiceImpl(sql.getMapper(GameEventLogMapper.class), dispatcher);
        var shop = new ShopServiceImpl(cellMapper, sql.getMapper(ShopShelfMapper.class), players, cards,
                refreshCredits, configs, items, mock(PlayerReservedShopItemMapper.class),
                deck, mock(PlayerInventoryService.class), effects, partnerRules, partnerEffects, mock(SombraService.class));
        var support = mock(GameActionSupport.class);
        when(support.loadCurrentTurnContext(any(), any(), any())).thenAnswer(inv ->
                new GameActionExecutionContext(3L, sessions.selectById(1L), players.selectById(2L)));
        when(support.requireCurrentCell(any())).thenReturn(cell);
        when(support.resolveRequiredLong(any(), anyString())).thenAnswer(inv ->
                ((Number) ((Map<?, ?>) inv.getArgument(0)).get(inv.getArgument(1))).longValue());
        when(support.incrementStateVersion(any(), any())).thenAnswer(inv -> {
            Long version = inv.getArgument(1);
            if (sessions.incrementStateVersion(1L, version) != 1) {
                throw new IllegalStateException("测试状态版本过期");
            }
            return version + 1;
        });
        when(support.buildPlayerView(1L)).thenAnswer(inv -> {
            var s = sessions.selectById(1L);
            var p = players.selectById(2L);
            return new PlayerViewResponse(1L, null, s.getStatus(), 1, 3L, 1L, s.getStateVersion(),
                    s.getWinnerUserId(), List.of(new PlayerViewPlayerVO(p.getId(), p.getUserId(),
                    p.getInitialCharacterId(), 1, p.getCurrentCellId(), p.getCoins(), p.getPrestige(),
                    p.getPrestige(), p.getCurrentSpeedPoints(), p.getCurrentSocialPoints(), 1)));
        });
        var characterSkills = mock(CharacterSkillService.class);
        when(characterSkills.resolveWinTargetPrestige(any(), anyInt())).thenReturn(20);
        settlement = spy(new GameSettlementServiceImpl(sessions, mock(RoomGameLifecycleService.class),
                mock(GameActionLogMapper.class), characterSkills));
        var registry = new GameActionHandlerRegistry(List.of(
                new ItemGameActionHandler(support, use, actions, triggers, settlement, cellMapper, players, events),
                new ShopGameActionHandler(support, shop, settlement, triggers, players, events)));
        var auth = mock(CurrentUserProvider.class);
        when(auth.getCurrentUserId(anyString())).thenReturn(3L);
        var idempotency = new GameRequestIdempotencyServiceImpl(sql.getMapper(GameRequestDedupMapper.class),
                JsonMapper.builder().build());
        var assembler = mock(com.ariaplume.es.game.view.PlayerViewPlayerAssembler.class);
        when(assembler.assemble(any())).thenAnswer(inv -> {
            GamePlayer p = inv.getArgument(0);
            return new PlayerViewPlayerVO(p.getId(), p.getUserId(), p.getInitialCharacterId(), 1,
                    p.getCurrentCellId(), p.getCoins(), p.getPrestige(), p.getPrestige(),
                    p.getCurrentSpeedPoints(), p.getCurrentSocialPoints(), 1);
        });
        Map<Class<?>, Object> bindings = Map.of(GameSessionMapper.class, sessions, GamePlayerMapper.class, players,
                GameActionHandlerRegistry.class, registry, CurrentUserProvider.class, auth,
                com.ariaplume.es.game.view.PlayerViewPlayerAssembler.class, assembler,
                com.ariaplume.es.game.idempotency.GameRequestIdempotencyService.class, idempotency);
        var constructor = GameServiceImpl.class.getConstructors()[0];
        Object[] dependencies = Arrays.stream(constructor.getParameterTypes())
                .map(type -> bindings.containsKey(type) ? bindings.get(type) : mock(type)).toArray();
        var target = (GameServiceImpl) constructor.newInstance(dependencies);
        var proxy = new ProxyFactory(target);
        proxy.addAdvice(new TransactionInterceptor(new DataSourceTransactionManager(dataSource),
                new AnnotationTransactionAttributeSource()));
        gameService = (GameService) proxy.getProxy();
    }

    @AfterEach
    void closeIsolatedDatabase() {
        assertTrue(dataSource.getURL().startsWith("jdbc:h2:mem:secondary_"));
        jdbc.execute("DROP ALL OBJECTS");
    }

    @ParameterizedTest
    @ValueSource(strings = {"PLAY_ITEM", "USE_ITEM", "DISCARD_ITEM", "SHOP_REFRESH", "SHOP_SELL_ITEM"})
    void 岩蹄所有入口真实换牌事件身份正确且原请求重试不重复(String action) {
        GameActionRequest request = request(action, true, 7L);
        GameActionResponse first = gameService.submitAction(1L, request, "Bearer test");
        assertSwap(action);
        var rows = jdbc.queryForList("SELECT * FROM game_event_log ORDER BY event_sequence");
        assertFalse(rows.isEmpty());
        for (int i = 0; i < rows.size(); i++) {
            assertEquals(i + 1, rows.get(i).get("event_sequence"));
            assertEquals(request.getRequestId(), rows.get(i).get("operation_id"));
        }
        int count = number("SELECT COUNT(*) FROM game_event_log");
        String originalJson = jdbc.queryForObject("SELECT response_json FROM game_request_dedup", String.class);
        GameActionResponse replay = gameService.submitAction(1L, request, "Bearer test");
        assertEquals(first.getNewStateVersion(), replay.getNewStateVersion());
        assertEquals(originalJson, JsonMapper.builder().build().writeValueAsString(replay));
        assertEquals(count, number("SELECT COUNT(*) FROM game_event_log"));
        assertEquals(3, number("SELECT COUNT(*) FROM player_item"));
        assertEquals(1, number("SELECT COUNT(*) FROM game_request_dedup WHERE status='COMPLETED'"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"USE_ITEM", "DISCARD_ITEM", "SHOP_REFRESH", "SHOP_SELL_ITEM"})
    void 未请求岩蹄不产生附加变化(String action) {
        gameService.submitAction(1L, request(action, false, 7L), "Bearer test");
        assertEquals(2, number("SELECT COUNT(*) FROM player_item"));
        assertEquals("EQUIPPED", jdbc.queryForObject("SELECT location FROM player_item WHERE id=21", String.class));
        assertEquals(0, number("SELECT COUNT(*) FROM game_event_log WHERE target_code='ROCKHOOF_SWAP'"));
    }

    @Test
    void 免费刷新实际额度消耗一次付费刷新仅支付社交() {
        gameService.submitAction(1L, request("SHOP_REFRESH", false, 7L), "Bearer test");
        assertEquals(0, number("SELECT credits FROM player_shop_refresh_credit"));
        assertEquals(4, number("SELECT current_social_points FROM game_player"));
        assertEquals(-1, number("SELECT change_amount FROM game_event_log WHERE event_type='SHOP_REFRESH_CREDIT_SPENT'"));
        assertEquals("PLAYER_SHOP_REFRESH_CREDIT", jdbc.queryForObject(
                "SELECT object_code FROM game_event_log WHERE event_type='SHOP_REFRESH_CREDIT_SPENT'", String.class));
        assertEquals(0, number("SELECT COUNT(*) FROM game_event_log WHERE event_type='SOCIAL_SPENT'"));
        // 新的一次点击先放入隔离牌堆，避免牌堆空影响付费路径验证。
        jdbc.update("INSERT INTO game_item_card(id,game_id,item_id,card_status) VALUES(104,1,11,'DECK')");
        gameService.submitAction(1L, request("SHOP_REFRESH", false, 8L), "Bearer test");
        assertEquals(2, number("SELECT current_social_points FROM game_player"));
        assertEquals(1, number("SELECT COUNT(*) FROM game_event_log WHERE event_type='SHOP_REFRESH_CREDIT_SPENT'"));
        assertEquals(-2, number("SELECT change_amount FROM game_event_log WHERE event_type='SOCIAL_SPENT'"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"USE_ITEM", "DISCARD_ITEM", "SHOP_REFRESH", "SHOP_SELL_ITEM"})
    void 附加事件任务奖励状态日志和胜利进入响应且重试不再发奖(String action) {
        addObjective("ITEM_ACQUIRED");
        jdbc.update("UPDATE game_player SET prestige=19 WHERE id=2");
        var request = request(action, true, 7L);
        var response = gameService.submitAction(1L, request, "Bearer test");
        assertEquals(1, response.getQuestUpdates().size());
        assertEquals(1, response.getQuestUpdates().get(0).getRewardPrestige());
        assertTrue(response.getLogs().contains("测试奖励已写入"));
        assertEquals(20, response.getPlayerViewState().getPlayers().get(0).getPrestige());
        assertEquals(number("SELECT coins FROM game_player"), response.getPlayerViewState().getPlayers().get(0).getCoins());
        assertEquals("FINISHED", response.getPlayerViewState().getGameStatus());
        assertEquals("FINISHED", jdbc.queryForObject("SELECT status FROM game_session", String.class));
        assertEquals(3, number("SELECT winner_user_id FROM game_session"));
        assertEquals(1, number("SELECT completed_count FROM player_quest_objective_progress"));
        var replay = gameService.submitAction(1L, request, "Bearer test");
        assertEquals(20, replay.getPlayerViewState().getPlayers().get(0).getPrestige());
        assertEquals(20, number("SELECT prestige FROM game_player"));
        verify(settlement, times(1)).finishGameIfPrestigeReached(any(), any(), any(), any());
    }

    @Test
    void 出售宝石实际抽到两张牌身份和事件一致且重试不重复() {
        prepareGemSale();
        var request = request("SHOP_SELL_ITEM", false, 7L);
        gameService.submitAction(1L, request, "Bearer test");
        assertEquals(4, number("SELECT COUNT(*) FROM player_item"));
        assertEquals(2, number("SELECT COUNT(*) FROM game_event_log WHERE event_type='ITEM_ACQUIRED'"));
        assertEquals(2, number("SELECT COUNT(*) FROM player_item WHERE item_card_id IN (102,104) AND location='HAND'"));
        gameService.submitAction(1L, request, "Bearer test");
        assertEquals(4, number("SELECT COUNT(*) FROM player_item"));
        assertEquals(2, number("SELECT COUNT(*) FROM game_event_log WHERE event_type='ITEM_ACQUIRED'"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"GEM_SELL", "TELESCOPE_USE"})
    void 关联抽牌或预留的后续事件失败状态与奖励一并回滚(String path) {
        GameActionRequest request;
        if (path.equals("GEM_SELL")) {
            prepareGemSale();
            addObjective("ITEM_SOLD");
            request = request("SHOP_SELL_ITEM", false, 7L);
            // 社交、金币、出售、第一张获得均已写入，拒绝第二张获得。
            jdbc.execute("ALTER TABLE game_event_log ADD CONSTRAINT fail_last CHECK(event_sequence < 5)");
        } else {
            ItemConfig telescope = config(11L);
            telescope.setSpecialEffectId("TELESCOPE_PRIVATE_BUY_REMOVED_SHOP_ITEM");
            when(configs.selectById(11L)).thenReturn(telescope);
            addObjective("ITEM_USED");
            request = request("USE_ITEM", false, 7L);
            request.setPayload(Map.of("playerItemId", 20L, "shelfSlotId", 30L));
            jdbc.execute("ALTER TABLE game_event_log ADD CONSTRAINT fail_last CHECK(event_type <> 'ITEM_RESERVED')");
        }
        assertThrows(RuntimeException.class, () -> gameService.submitAction(1L, request, "Bearer test"));
        assertEquals("HAND", jdbc.queryForObject("SELECT location FROM player_item WHERE id=20", String.class));
        assertEquals(2, number("SELECT COUNT(*) FROM player_item"));
        assertEquals(0, number("SELECT COUNT(*) FROM player_reserved_shop_item"));
        assertEquals(1, number("SELECT COUNT(*) FROM shop_shelf"));
        assertEquals("SHELF", jdbc.queryForObject("SELECT card_status FROM game_item_card WHERE id=103", String.class));
        assertEquals("DECK", jdbc.queryForObject("SELECT card_status FROM game_item_card WHERE id=102", String.class));
        assertEquals(10, number("SELECT coins FROM game_player"));
        assertEquals(4, number("SELECT current_social_points FROM game_player"));
        assertEquals(0, number("SELECT prestige FROM game_player"));
        for (String table : List.of("game_event_log", "game_request_dedup", "quest_event_consumption",
                "player_quest_objective_progress")) {
            assertEquals(0, number("SELECT COUNT(*) FROM " + table), table);
        }
    }

    @Test
    void 望远镜实际预留货架牌不虚报获得手牌且可重放() {
        ItemConfig telescope = config(11L);
        telescope.setSpecialEffectId("TELESCOPE_PRIVATE_BUY_REMOVED_SHOP_ITEM");
        when(configs.selectById(11L)).thenReturn(telescope);
        var request = request("USE_ITEM", false, 7L);
        request.setPayload(Map.of("playerItemId", 20L, "shelfSlotId", 30L));
        gameService.submitAction(1L, request, "Bearer test");
        assertEquals(1, number("SELECT COUNT(*) FROM player_reserved_shop_item WHERE item_card_id=103"));
        assertEquals(0, number("SELECT COUNT(*) FROM shop_shelf"));
        assertEquals("RESERVED", jdbc.queryForObject("SELECT card_status FROM game_item_card WHERE id=103", String.class));
        assertEquals(List.of("ITEM_USED", "ITEM_RESERVED"),
                jdbc.queryForList("SELECT event_type FROM game_event_log ORDER BY event_sequence", String.class));
        assertEquals(103, number("SELECT target_id FROM game_event_log WHERE event_type='ITEM_RESERVED'"));
        assertEquals(0, number("SELECT COUNT(*) FROM game_event_log WHERE event_type='ITEM_ACQUIRED'"));
        gameService.submitAction(1L, request, "Bearer test");
        assertEquals(1, number("SELECT COUNT(*) FROM player_reserved_shop_item"));
    }

    @Test
    void 技能道具实际移动与岩蹄换牌同操作只记录一次到达() {
        var teleport = config(11L);
        teleport.setItemType("SKILL");
        teleport.setEffectType("TELEPORT_TO_CELL");
        when(configs.selectById(11L)).thenReturn(teleport);
        var request = request("USE_ITEM", true, 7L);
        var payload = new HashMap<>(request.getPayload());
        payload.put("targetCellId", 10L);
        request.setPayload(payload);
        var first = gameService.submitAction(1L, request, "Bearer test");
        assertEquals(10, number("SELECT current_cell_id FROM game_player"));
        assertEquals(List.of("ITEM_USED", "ARRIVE_CELL", "ITEM_DISCARDED", "ITEM_ACQUIRED"),
                jdbc.queryForList("SELECT event_type FROM game_event_log ORDER BY event_sequence", String.class));
        assertEquals(10L, first.getMovement().getActualTargetCellId());
        var replay = gameService.submitAction(1L, request, "Bearer test");
        assertEquals(first.getMovement().getActualTargetCellId(), replay.getMovement().getActualTargetCellId());
        assertEquals(1, number("SELECT COUNT(*) FROM game_event_log WHERE event_type='ARRIVE_CELL'"));
        verify(triggers, times(1)).triggerArrivalQuestPoint(any(), any(), any(), any());
    }

    @Test
    void 道具实际增加资源与换牌事件不漏记不重复() {
        var potion = config(11L);
        potion.setAttrSpeedDelta(2);
        potion.setAttrSocialDelta(1);
        when(configs.selectById(11L)).thenReturn(potion);
        var request = request("USE_ITEM", true, 7L);
        var response = gameService.submitAction(1L, request, "Bearer test");
        assertEquals(6, number("SELECT current_speed_points FROM game_player"));
        assertEquals(5, number("SELECT current_social_points FROM game_player"));
        assertEquals(6, response.getPlayerViewState().getPlayers().get(0).getCurrentSpeedPoints());
        assertEquals(5, response.getPlayerViewState().getPlayers().get(0).getCurrentSocialPoints());
        assertEquals(List.of("ITEM_USED", "SPEED_GAINED", "SOCIAL_GAINED", "ITEM_DISCARDED", "ITEM_ACQUIRED"),
                jdbc.queryForList("SELECT event_type FROM game_event_log ORDER BY event_sequence", String.class));
        assertEquals(2, number("SELECT change_amount FROM game_event_log WHERE event_type='SPEED_GAINED'"));
        assertEquals(1, number("SELECT change_amount FROM game_event_log WHERE event_type='SOCIAL_GAINED'"));
        gameService.submitAction(1L, request, "Bearer test");
        assertEquals(2, number("SELECT COUNT(*) FROM game_player_turn_bonus"));
        assertEquals(5, number("SELECT COUNT(*) FROM game_event_log"));
        assertEquals(6, number("SELECT current_speed_points FROM game_player"));
        assertEquals(5, number("SELECT current_social_points FROM game_player"));
    }

    @Test
    void 装备更换先卸旧再装备新两件都有事件() {
        gameService.submitAction(1L, requestWithItem("UNEQUIP_ITEM", 21L, 7L), "Bearer test");
        jdbc.update("INSERT INTO player_item(id,game_id,player_id,item_id,item_card_id,location) VALUES(22,1,2,13,102,'HAND')");
        jdbc.update("UPDATE game_item_card SET card_status='HAND',owner_player_id=2,player_item_id=22 WHERE id=102");
        gameService.submitAction(1L, requestWithItem("EQUIP_ITEM", 22L, 8L), "Bearer test");
        assertEquals(List.of("ITEM_UNEQUIPPED", "ITEM_EQUIPPED"),
                jdbc.queryForList("SELECT event_type FROM game_event_log ORDER BY id", String.class));
        assertEquals(List.of(21L, 22L), jdbc.queryForList("SELECT target_id FROM game_event_log ORDER BY id", Long.class));
        assertEquals("HAND", jdbc.queryForObject("SELECT location FROM player_item WHERE id=21", String.class));
        assertEquals("EQUIPPED", jdbc.queryForObject("SELECT location FROM player_item WHERE id=22", String.class));
    }

    @Test
    void 装备栏满不会偷偷替换旧装备或留下事件() {
        jdbc.update("INSERT INTO player_item(id,game_id,player_id,item_id,item_card_id,location) VALUES(22,1,2,13,102,'HAND')");
        jdbc.update("INSERT INTO player_item(id,game_id,player_id,item_id,location) VALUES(23,1,2,12,'EQUIPPED')");
        assertThrows(BusinessException.class, () -> gameService.submitAction(1L,
                requestWithItem("EQUIP_ITEM", 22L, 7L), "Bearer test"));
        assertEquals(2, number("SELECT COUNT(*) FROM player_item WHERE location='EQUIPPED'"));
        assertEquals("HAND", jdbc.queryForObject("SELECT location FROM player_item WHERE id=22", String.class));
        assertEquals(0, number("SELECT COUNT(*) FROM game_event_log"));
        assertEquals(0, number("SELECT COUNT(*) FROM game_request_dedup"));
        assertEquals(7, number("SELECT state_version FROM game_session"));
    }

    @Test
    void 额度读取后已不存在条件扣减失败不伪造消耗事件() {
        jdbc.update("DELETE FROM player_shop_refresh_credit");
        doReturn(1).when(refreshCredits).selectShopRefreshCredits(1L, 2L);
        assertThrows(BusinessException.class, () -> gameService.submitAction(1L,
                request("SHOP_REFRESH", false, 7L), "Bearer test"));
        assertEquals(0, number("SELECT COUNT(*) FROM game_event_log"));
        assertEquals(0, number("SELECT COUNT(*) FROM game_request_dedup"));
        assertEquals(4, number("SELECT current_social_points FROM game_player"));
        assertEquals(103, number("SELECT item_card_id FROM shop_shelf"));
        assertEquals(7, number("SELECT state_version FROM game_session"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"USE_ITEM", "DISCARD_ITEM", "SHOP_REFRESH", "SHOP_SELL_ITEM"})
    void 后续事件写入失败整体回滚再原样重试成功(String action) {
        addObjective(action.equals("SHOP_REFRESH") ? "SHOP_REFRESH_CREDIT_SPENT"
                : action.equals("SHOP_SELL_ITEM") ? "ITEM_SOLD"
                : action.equals("DISCARD_ITEM") ? "ITEM_DISCARDED" : "ITEM_USED");
        // 在目标已推进、岩蹄已换牌后，最后一条获得事件由真实数据库约束拒绝。
        jdbc.execute("ALTER TABLE game_event_log ADD CONSTRAINT fail_acquire CHECK(event_type <> 'ITEM_ACQUIRED')");
        GameActionRequest request = request(action, true, 7L);
        assertThrows(RuntimeException.class, () -> gameService.submitAction(1L, request, "Bearer test"));
        assertEquals(7, number("SELECT state_version FROM game_session"));
        assertEquals(2, number("SELECT COUNT(*) FROM player_item"));
        assertEquals("HAND", jdbc.queryForObject("SELECT location FROM player_item WHERE id=20", String.class));
        assertEquals("EQUIPPED", jdbc.queryForObject("SELECT location FROM player_item WHERE id=21", String.class));
        assertEquals("EQUIPPED", jdbc.queryForObject("SELECT card_status FROM game_item_card WHERE id=101", String.class));
        assertEquals(1, number("SELECT credits FROM player_shop_refresh_credit"));
        assertEquals(10, number("SELECT coins FROM game_player"));
        assertEquals(4, number("SELECT current_social_points FROM game_player"));
        assertEquals(0, number("SELECT prestige FROM game_player"));
        for (String table : List.of("game_event_log", "game_request_dedup", "quest_event_consumption",
                "player_quest_objective_progress", "player_item_discard_turn")) {
            assertEquals(0, number("SELECT COUNT(*) FROM " + table), table);
        }
        assertEquals(103, number("SELECT item_card_id FROM shop_shelf"));
        jdbc.execute("ALTER TABLE game_event_log DROP CONSTRAINT fail_acquire");
        gameService.submitAction(1L, request, "Bearer test");
        assertSwap(action);
        assertEquals(1, number("SELECT completed_count FROM player_quest_objective_progress"));
        assertEquals(1, number("SELECT prestige FROM game_player"));
    }

    @Test
    void 并发原样重试只换牌一次() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch start = new CountDownLatch(1);
            Callable<GameActionResponse> call = () -> {
                start.await();
                return gameService.submitAction(1L, request("USE_ITEM", true, 7L), "Bearer test");
            };
            Future<GameActionResponse> first = executor.submit(call);
            Future<GameActionResponse> second = executor.submit(call);
            start.countDown();
            assertEquals(first.get(15, TimeUnit.SECONDS).getNewStateVersion(),
                    second.get(15, TimeUnit.SECONDS).getNewStateVersion());
            assertEquals(3, number("SELECT COUNT(*) FROM game_event_log"));
            assertEquals(3, number("SELECT COUNT(*) FROM player_item"));
            assertEquals(1, number("SELECT COUNT(*) FROM game_request_dedup"));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void 岩蹄条件不满足失败且无事件无扣费() {
        when(partnerSkills.countActivePlayerEffect(any(), any(), any())).thenReturn(0);
        assertThrows(BusinessException.class, () -> gameService.submitAction(1L,
                request("SHOP_SELL_ITEM", true, 7L), "Bearer test"));
        assertEquals(10, number("SELECT coins FROM game_player"));
        assertEquals("HAND", jdbc.queryForObject("SELECT location FROM player_item WHERE id=20", String.class));
        assertEquals(0, number("SELECT COUNT(*) FROM game_event_log"));
        assertEquals(0, number("SELECT COUNT(*) FROM game_request_dedup"));
    }

    private void assertSwap(String action) {
        assertEquals("DISCARD", jdbc.queryForObject("SELECT location FROM player_item WHERE id=21", String.class));
        assertEquals("DISCARD", jdbc.queryForObject("SELECT card_status FROM game_item_card WHERE id=101", String.class));
        long gainedCard = action.equals("SHOP_REFRESH") ? 103L : 100L;
        assertEquals(1, number("SELECT COUNT(*) FROM player_item WHERE item_card_id=" + gainedCard + " AND location='HAND'"));
        var rows = jdbc.queryForList("SELECT * FROM game_event_log WHERE target_code='ROCKHOOF_SWAP' ORDER BY event_sequence");
        assertEquals(2, rows.size());
        assertEquals("ITEM_DISCARDED", rows.get(0).get("event_type"));
        assertEquals(21L, rows.get(0).get("target_id"));
        assertEquals(12L, rows.get(0).get("object_id"));
        assertEquals("ITEM_ACQUIRED", rows.get(1).get("event_type"));
        var json = JsonMapper.builder().build();
        var discarded = json.readTree(rows.get(0).get("metadata").toString());
        var gained = json.readTree(rows.get(1).get("metadata").toString());
        assertEquals(101L, discarded.get("itemCardId").asLong());
        assertEquals("EQUIPPED", discarded.get("fromLocation").asString());
        assertEquals(gainedCard, gained.get("itemCardId").asLong());
        assertEquals(11L, gained.get("itemId").asLong());
        assertEquals(rows.get(1).get("target_id"), gained.get("playerItemId").asLong());
    }

    private GameActionRequest request(String action, boolean swap, long version) {
        GameActionRequest request = requestWithItem(action, 20L, version);
        if (swap) {
            request.setPayload(Map.of("playerItemId", 20L, "rockhoofSwapPlayerItemId", 21L,
                    "rockhoofSwapDiscardedCardId", action.equals("SHOP_REFRESH") ? 103L : 100L));
        }
        return request;
    }

    private GameActionRequest requestWithItem(String action, Long itemId, long version) {
        var request = new GameActionRequest();
        request.setPlayerId(2L);
        request.setStateVersion(version);
        request.setRequestId(action + "-" + version);
        request.setActionType(action);
        request.setPayload(Map.of("playerItemId", itemId));
        return request;
    }

    private ItemConfig config(long id) {
        ItemConfig item = new ItemConfig();
        item.setId(id);
        item.setItemName(id == 11 ? "旧卡" : id == 12 ? "换出装备" : "新商品");
        item.setItemType(id == 11 || id == 1030 ? "CONSUMABLE" : "EQUIPMENT");
        if (id == 1030) {
            item.setSpecialEffectId("GEM_SELL_DRAW_ITEMS_2");
        }
        item.setEnabled(1);
        item.setSellPrice(1);
        return item;
    }

    private void addObjective(String eventType) {
        jdbc.update("INSERT INTO quest_config VALUES(900,'TEST_SECONDARY_EVENT','TEST')");
        jdbc.update("INSERT INTO player_quest VALUES(901,1,2,900,'IN_PROGRESS')");
        jdbc.update("INSERT INTO quest_event_objective_config(id,quest_id,objective_no,event_type,target_count,enabled)"
                + " VALUES(902,900,1,?,1,1)", eventType);
    }

    private void prepareGemSale() {
        jdbc.update("UPDATE player_item SET item_id=1030 WHERE id=20");
        jdbc.update("UPDATE game_item_card SET item_id=1030 WHERE id=100");
        jdbc.update("INSERT INTO game_item_card(id,game_id,item_id,card_status) VALUES(104,1,12,'DECK')");
    }

    private int number(String sql) { return jdbc.queryForObject(sql, Integer.class); }
}
