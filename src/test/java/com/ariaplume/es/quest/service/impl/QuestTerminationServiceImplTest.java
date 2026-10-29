package com.ariaplume.es.quest.service.impl;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.game.mapper.GamePlayerMapper;
import com.ariaplume.es.game.mapper.GameSessionMapper;
import com.ariaplume.es.history.service.StructuredGameEventService;
import com.ariaplume.es.quest.entity.PlayerQuestDetail;
import com.ariaplume.es.quest.mapper.PlayerQuestMapper;
import com.ariaplume.es.quest.mapper.QuestConfigMapper;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class QuestTerminationServiceImplTest {

    @Test
    void 系统终止044发三金币但不扣声望() {
        Fixture fixture = fixture();

        fixture.service.terminate(1L, fixture.player, fixture.quest, 0, 3,
                "FAILED", "check-44", 9L, "SYSTEM");

        verify(fixture.gamePlayerMapper).updateCoins(2L, 7);
        verify(fixture.gamePlayerMapper, never()).updatePrestige(any(), any());
        verify(fixture.playerQuestMapper).updateProgressAndStatus(10L, 0, "TERMINATED");
        verify(fixture.questConfigMapper).insertQuestDiscardIgnore(1L, 44L, "FAILED");
    }

    @Test
    void 系统终止074不扣声望也不发金币() {
        Fixture fixture = fixture();

        fixture.service.terminate(1L, fixture.player, fixture.quest, 0, 0,
                "FAILED", "check-74", 9L, "SYSTEM");

        verify(fixture.gamePlayerMapper, never()).updateCoins(any(), any());
        verify(fixture.gamePlayerMapper, never()).updatePrestige(any(), any());
        verify(fixture.playerQuestMapper).updateProgressAndStatus(10L, 0, "TERMINATED");
    }

    private Fixture fixture() {
        PlayerQuestMapper playerQuestMapper = mock(PlayerQuestMapper.class);
        QuestConfigMapper questConfigMapper = mock(QuestConfigMapper.class);
        GamePlayerMapper gamePlayerMapper = mock(GamePlayerMapper.class);
        StructuredGameEventService eventService = mock(StructuredGameEventService.class);
        GameSessionMapper gameSessionMapper = mock(GameSessionMapper.class);
        QuestTerminationServiceImpl service = new QuestTerminationServiceImpl(
                playerQuestMapper, questConfigMapper, gamePlayerMapper, eventService, gameSessionMapper);
        GamePlayer player = new GamePlayer();
        player.setId(2L);
        player.setUserId(3L);
        player.setCoins(4);
        player.setPrestige(5);
        PlayerQuestDetail quest = new PlayerQuestDetail();
        quest.setPlayerQuestId(10L);
        quest.setQuestId(44L);
        quest.setQuestCode("OFFICIAL_QUEST_044");
        quest.setProgress(0);
        when(playerQuestMapper.selectInProgressDetailById(10L)).thenReturn(quest);
        when(playerQuestMapper.updateProgressAndStatus(10L, 0, "TERMINATED")).thenReturn(1);
        when(gamePlayerMapper.updateCoins(any(), any())).thenReturn(1);
        when(gamePlayerMapper.updatePrestige(any(), any())).thenReturn(1);
        GameSession session = new GameSession();
        session.setId(1L);
        when(gameSessionMapper.selectById(1L)).thenReturn(session);
        return new Fixture(service, playerQuestMapper, questConfigMapper, gamePlayerMapper, player, quest);
    }

    private record Fixture(QuestTerminationServiceImpl service,
                           PlayerQuestMapper playerQuestMapper,
                           QuestConfigMapper questConfigMapper,
                           GamePlayerMapper gamePlayerMapper,
                           GamePlayer player,
                           PlayerQuestDetail quest) {
    }
}
