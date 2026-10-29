package com.ariaplume.es.quest.service.impl;

import com.ariaplume.es.quest.entity.PlayerQuestDetail;
import com.ariaplume.es.quest.mapper.PlayerQuestMapper;
import com.ariaplume.es.quest.service.PlayerQuestQueryService;
import com.ariaplume.es.quest.service.QuestObjectiveViewService;
import com.ariaplume.es.quest.vo.QuestUpdateVO;
import com.ariaplume.es.quest.vo.PlayerQuestListResponse;
import com.ariaplume.es.quest.vo.PlayerQuestVO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class PlayerQuestQueryServiceImpl implements PlayerQuestQueryService {

    private final PlayerQuestMapper playerQuestMapper;
    private final QuestObjectiveViewService objectiveViewService;

    public PlayerQuestQueryServiceImpl(PlayerQuestMapper playerQuestMapper, QuestObjectiveViewService objectiveViewService) {
        this.playerQuestMapper = playerQuestMapper;
        this.objectiveViewService = objectiveViewService;
    }

    @Override
    @Transactional(readOnly = true)
    public PlayerQuestListResponse getAcceptedPlayerQuests(Long gameId, Long playerId) {
        List<PlayerQuestDetail> questDetails = playerQuestMapper.selectAcceptedDetailsByGameAndPlayer(
                gameId,
                playerId
        );

        List<PlayerQuestVO> quests = new ArrayList<>();
        for (PlayerQuestDetail questDetail : questDetails) {
            PlayerQuestVO view = toPlayerQuestVO(questDetail);
            view.setAttemptedAttributes(questDetail.getAttemptedAttributes());
            view.applyPresentation(objectiveViewService.describe(gameId, playerId, questDetail.getPlayerQuestId()));
            quests.add(view);
        }

        return new PlayerQuestListResponse(gameId, playerId, quests);
    }

    @Override
    public void populateQuestUpdates(Long gameId, Long playerId, List<QuestUpdateVO> updates) {
        if (updates == null) return;
        for (QuestUpdateVO update : updates) {
            update.applyPresentation(objectiveViewService.describe(gameId, playerId, update.getPlayerQuestId()));
        }
    }

    @Override
    public QuestUpdateVO getQuestUpdateSnapshot(Long gameId, Long playerId, Long playerQuestId) {
        var quest = objectiveViewService.requireOwnedQuest(gameId, playerId, playerQuestId);
        QuestUpdateVO update = objectiveViewService.snapshot(quest);
        update.applyPresentation(objectiveViewService.describe(gameId, playerId, playerQuestId));
        return update;
    }

    @Override
    public List<com.ariaplume.es.quest.mapper.QuestPresentationMapper.QuestState> captureQuestStates(Long gameId, Long playerId) {
        return objectiveViewService.captureStates(gameId, playerId);
    }

    @Override
    public void appendChangedQuestSnapshots(Long gameId, Long playerId,
            List<com.ariaplume.es.quest.mapper.QuestPresentationMapper.QuestState> before, List<QuestUpdateVO> updates) {
        var previous = before.stream().collect(java.util.stream.Collectors.toMap(
                com.ariaplume.es.quest.mapper.QuestPresentationMapper.QuestState::playerQuestId, state -> state));
        var included = updates.stream().map(QuestUpdateVO::getPlayerQuestId).collect(java.util.stream.Collectors.toSet());
        for (var state : objectiveViewService.captureStates(gameId, playerId)) {
            if (!included.contains(state.playerQuestId()) && !state.equals(previous.get(state.playerQuestId()))) {
                // 补回旧同步监听器遗漏的最终状态，不重放奖励或事件。
                updates.add(getQuestUpdateSnapshot(gameId, playerId, state.playerQuestId()));
            }
        }
    }

    public static PlayerQuestVO toPlayerQuestVO(PlayerQuestDetail questDetail) {
        return new PlayerQuestVO(
                questDetail.getPlayerQuestId(),
                questDetail.getQuestId(),
                questDetail.getQuestCode(),
                questDetail.getQuestName(),
                questDetail.getBackground(),
                questDetail.getDescription(),
                questDetail.getRewardText(),
                questDetail.getLocationText(),
                questDetail.getDifficultyLevel(),
                questDetail.getCheckAttributeTypes(),
                questDetail.getTriggerType(),
                questDetail.getProgress(),
                questDetail.getTargetCount(),
                questDetail.getProgressMode(),
                questDetail.getStatus(),
                questDetail.getRewardCoins(),
                questDetail.getRewardPrestige(),
                questDetail.getRewardItemCount(),
                questDetail.getRequiredCellId(),
                questDetail.getRequiredCellTag(),
                questDetail.getRequiredQuestPointCode(),
                questDetail.getRequiredItemId(),
                questDetail.getRequiredItemCategory(),
                questDetail.getRequiredCoinCost(),
                questDetail.getRequiredSocialCost(),
                questDetail.getRequiredPrestigeCost(),
                questDetail.getRequiredSuccessAttributes(),
                questDetail.getRequiredAttributeType(),
                questDetail.getRequiredAttributeValue(),
                questDetail.getCompletedSuccessAttributes(),
                questDetail.getImplementationStatus(),
                questDetail.getImplementationNote(),
                questDetail.getCompletedAt()
        );
    }
}
