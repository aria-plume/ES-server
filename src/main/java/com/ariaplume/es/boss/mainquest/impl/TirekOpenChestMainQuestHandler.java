package com.ariaplume.es.boss.mainquest.impl;

import com.ariaplume.es.boss.mainquest.BossMainQuestContext;
import com.ariaplume.es.boss.mainquest.BossMainQuestHandler;
import com.ariaplume.es.boss.mainquest.BossMainQuestRule;
import com.ariaplume.es.boss.service.TirekService;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import org.springframework.stereotype.Component;

@Component
public class TirekOpenChestMainQuestHandler implements BossMainQuestHandler {

    private static final String MAIN_QUEST_TYPE = "TIREK_OPEN_CHEST";
    private static final String PROGRESS_MARKER_TYPE_ITEM = "ITEM";
    private static final String REQUIRED_CELL_TAG = "TREE_OF_HARMONY";

    private final TirekService tirekService;
    private final MapCellMapper mapCellMapper;

    public TirekOpenChestMainQuestHandler(TirekService tirekService,
                                          MapCellMapper mapCellMapper) {
        this.tirekService = tirekService;
        this.mapCellMapper = mapCellMapper;
    }

    @Override
    public String mainQuestType() {
        return MAIN_QUEST_TYPE;
    }

    @Override
    public BossMainQuestRule resolveRule(BossMainQuestContext context, BossMainQuestRule defaultRule) {
        if (context.getGameBoss() != null) {
            MapCell currentCell = mapCellMapper.selectById(context.getGamePlayer().getCurrentCellId());
            if (!hasInteractionTag(currentCell, REQUIRED_CELL_TAG)) {
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "提雷克主线需要在谐律之树提交道具");
            }
        }
        int requiredItems = tirekService.resolveRequiredSubmittedItems(context.getGameSession());
        context.addLog("提雷克主线生效：需要正派玩家合计提交" + requiredItems + "个道具");
        return new BossMainQuestRule(
                0,
                requiredItems,
                false,
                0,
                0,
                PROGRESS_MARKER_TYPE_ITEM,
                null,
                null,
                false,
                false,
                false,
                false,
                true,
                0
        );
    }

    private boolean hasInteractionTag(MapCell cell, String expectedTag) {
        if (cell == null || cell.getInteractionTags() == null || cell.getInteractionTags().isBlank()) {
            return false;
        }
        String[] tags = cell.getInteractionTags().split(",");
        for (String tag : tags) {
            if (expectedTag.equals(tag.trim())) {
                return true;
            }
        }
        return false;
    }
}
