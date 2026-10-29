package com.ariaplume.es.quest.service;

import com.ariaplume.es.quest.vo.QuestOfferVO;

import java.util.List;

public interface QuestOfferService {

    long PUBLIC_QUEST_BOARD_PLAYER_ID = 0L;

    void ensureQuestOffers(Long gameId);

    List<QuestOfferVO> getQuestOfferViews(Long gameId);
}
