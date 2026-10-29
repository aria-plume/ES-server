package com.ariaplume.es.quest.service;

import com.ariaplume.es.quest.vo.PlayerQuestListResponse;
import com.ariaplume.es.quest.vo.QuestUpdateVO;
import java.util.List;
import com.ariaplume.es.quest.mapper.QuestPresentationMapper.QuestState;

public interface PlayerQuestQueryService {

    PlayerQuestListResponse getAcceptedPlayerQuests(Long gameId, Long playerId);

    void populateQuestUpdates(Long gameId, Long playerId, List<QuestUpdateVO> updates);

    QuestUpdateVO getQuestUpdateSnapshot(Long gameId, Long playerId, Long playerQuestId);

    List<QuestState> captureQuestStates(Long gameId, Long playerId);

    void appendChangedQuestSnapshots(Long gameId, Long playerId, List<QuestState> before, List<QuestUpdateVO> updates);
}
