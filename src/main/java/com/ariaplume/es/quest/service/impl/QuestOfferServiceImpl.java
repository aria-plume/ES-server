package com.ariaplume.es.quest.service.impl;

import com.ariaplume.es.quest.entity.PlayerQuestOffer;
import com.ariaplume.es.quest.entity.PlayerQuestOfferDetail;
import com.ariaplume.es.quest.entity.QuestConfig;
import com.ariaplume.es.quest.mapper.PlayerQuestOfferMapper;
import com.ariaplume.es.quest.mapper.QuestConfigMapper;
import com.ariaplume.es.quest.service.QuestOfferService;
import com.ariaplume.es.quest.vo.QuestOfferVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class QuestOfferServiceImpl implements QuestOfferService {

    private static final int QUEST_OFFER_COUNT = 3;

    private final QuestConfigMapper questConfigMapper;
    private final PlayerQuestOfferMapper playerQuestOfferMapper;

    public QuestOfferServiceImpl(QuestConfigMapper questConfigMapper,
                                 PlayerQuestOfferMapper playerQuestOfferMapper) {
        this.questConfigMapper = questConfigMapper;
        this.playerQuestOfferMapper = playerQuestOfferMapper;
    }

    @Override
    public void ensureQuestOffers(Long gameId) {
        int offerCount = playerQuestOfferMapper.countByGameAndPlayer(gameId, PUBLIC_QUEST_BOARD_PLAYER_ID);
        if (offerCount >= QUEST_OFFER_COUNT) {
            return;
        }

        List<PlayerQuestOfferDetail> currentOffers = playerQuestOfferMapper.selectDetailsByGameAndPlayer(
                gameId,
                PUBLIC_QUEST_BOARD_PLAYER_ID
        );
        List<Integer> usedSlots = new ArrayList<>();
        for (PlayerQuestOfferDetail offer : currentOffers) {
            usedSlots.add(offer.getSlotNo());
        }

        int missingCount = QUEST_OFFER_COUNT - offerCount;
        List<QuestConfig> availableQuests = questConfigMapper.selectAvailableForOffer(gameId, missingCount);

        int questIndex = 0;
        for (int slotNo = 1; slotNo <= QUEST_OFFER_COUNT && questIndex < availableQuests.size(); slotNo++) {
            if (usedSlots.contains(slotNo)) {
                continue;
            }

            QuestConfig questConfig = availableQuests.get(questIndex);
            PlayerQuestOffer offer = new PlayerQuestOffer();
            offer.setGameId(gameId);
            offer.setPlayerId(PUBLIC_QUEST_BOARD_PLAYER_ID);
            offer.setSlotNo(slotNo);
            offer.setQuestId(questConfig.getId());
            if (playerQuestOfferMapper.insert(offer) != 1 || offer.getId() == null) {
                throw new IllegalStateException("公共任务候选补位写入失败");
            }
            questIndex++;
        }
    }

    @Override
    public List<QuestOfferVO> getQuestOfferViews(Long gameId) {
        List<PlayerQuestOfferDetail> offerDetails = playerQuestOfferMapper.selectDetailsByGameAndPlayer(
                gameId,
                PUBLIC_QUEST_BOARD_PLAYER_ID
        );
        List<QuestOfferVO> offers = new ArrayList<>();
        for (PlayerQuestOfferDetail offerDetail : offerDetails) {
            offers.add(new QuestOfferVO(
                    offerDetail.getOfferId(),
                    offerDetail.getQuestId(),
                    offerDetail.getSlotNo(),
                    offerDetail.getQuestCode(),
                    offerDetail.getQuestName(),
                    offerDetail.getBackground(),
                    offerDetail.getDescription(),
                    offerDetail.getRewardText(),
                    offerDetail.getLocationText(),
                    offerDetail.getDifficultyLevel(),
                    offerDetail.getCheckAttributeTypes(),
                    offerDetail.getTriggerType(),
                    offerDetail.getTargetCount(),
                    offerDetail.getRewardCoins(),
                    offerDetail.getRewardPrestige(),
                    offerDetail.getRewardItemCount(),
                    offerDetail.getRequiredCellId(),
                    offerDetail.getRequiredCellTag(),
                    offerDetail.getRequiredQuestPointCode(),
                    offerDetail.getRequiredItemId(),
                    offerDetail.getRequiredItemCategory(),
                    offerDetail.getRequiredCoinCost(),
                    offerDetail.getRequiredSocialCost(),
                    offerDetail.getRequiredPrestigeCost(),
                    offerDetail.getRequiredAttributeType(),
                    offerDetail.getRequiredAttributeValue(),
                    offerDetail.getImplementationStatus(),
                    offerDetail.getImplementationNote()
            ));
        }
        return offers;
    }
}
