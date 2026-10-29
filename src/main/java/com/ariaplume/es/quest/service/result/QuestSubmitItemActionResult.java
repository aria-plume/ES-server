package com.ariaplume.es.quest.service.result;

import com.ariaplume.es.quest.vo.QuestTriggerResult;
import com.ariaplume.es.shop.vo.ItemUseResultVO;

public class QuestSubmitItemActionResult {

    private final ItemUseResultVO itemUse;
    private final QuestTriggerResult questTriggerResult;
    private final String message;
    private final Long questId;
    private final String questCode;

    public QuestSubmitItemActionResult(ItemUseResultVO itemUse,
                                       QuestTriggerResult questTriggerResult,
                                       String message,
                                       Long questId,
                                       String questCode) {
        this.itemUse = itemUse;
        this.questTriggerResult = questTriggerResult;
        this.message = message;
        this.questId = questId;
        this.questCode = questCode;
    }

    public ItemUseResultVO getItemUse() {
        return itemUse;
    }

    public QuestTriggerResult getQuestTriggerResult() {
        return questTriggerResult;
    }

    public String getMessage() {
        return message;
    }

    public Long getQuestId() { return questId; }

    public String getQuestCode() { return questCode; }
}
