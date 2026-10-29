package com.ariaplume.es.shop.vo;

import java.util.List;

public class PlayerInventoryResponse {

    private Long gameId;
    private Long playerId;
    private Integer totalCount;
    private List<PlayerItemVO> items;
    private List<PendingItemChoiceVO> pendingChoices;

    public PlayerInventoryResponse(Long gameId,
                                   Long playerId,
                                   Integer totalCount,
                                   List<PlayerItemVO> items) {
        this(gameId, playerId, totalCount, items, java.util.Collections.emptyList());
    }

    public PlayerInventoryResponse(Long gameId,
                                   Long playerId,
                                   Integer totalCount,
                                   List<PlayerItemVO> items,
                                   List<PendingItemChoiceVO> pendingChoices) {
        this.gameId = gameId;
        this.playerId = playerId;
        this.totalCount = totalCount;
        this.items = items;
        this.pendingChoices = pendingChoices;
    }

    public Long getGameId() {
        return gameId;
    }

    public Long getPlayerId() {
        return playerId;
    }

    public Integer getTotalCount() {
        return totalCount;
    }

    public List<PlayerItemVO> getItems() {
        return items;
    }

    public List<PendingItemChoiceVO> getPendingChoices() {
        return pendingChoices;
    }
}
