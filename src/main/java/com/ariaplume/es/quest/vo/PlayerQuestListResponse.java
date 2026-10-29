package com.ariaplume.es.quest.vo;

import java.util.List;

public class PlayerQuestListResponse {

    private Long gameId;
    private Long playerId;
    private List<PlayerQuestVO> quests;
    private List<QuestUpdateVO> completedQuests = List.of();

    public PlayerQuestListResponse(Long gameId, Long playerId, List<PlayerQuestVO> quests) {
        this.gameId = gameId;
        this.playerId = playerId;
        this.quests = quests;
    }

    public Long getGameId() {
        return gameId;
    }

    public Long getPlayerId() {
        return playerId;
    }

    public List<PlayerQuestVO> getQuests() {
        return quests;
    }

    public List<QuestUpdateVO> getCompletedQuests() { return completedQuests; }
    public void setCompletedQuests(List<QuestUpdateVO> completedQuests) { this.completedQuests = List.copyOf(completedQuests); }
}
