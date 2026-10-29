package com.ariaplume.es.boss.mainquest.impl;

import com.ariaplume.es.boss.mainquest.BossMainQuestContext;
import com.ariaplume.es.boss.mainquest.BossMainQuestHandler;
import com.ariaplume.es.boss.mainquest.BossMainQuestRule;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import org.springframework.stereotype.Component;

@Component
public class NightmareNightAllChecksMainQuestHandler implements BossMainQuestHandler {

    private static final String MAIN_QUEST_TYPE = "NIGHTMARE_NIGHT_ALL_CHECKS";
    private static final String PROGRESS_MARKER_TYPE_ATTRIBUTE = "ATTRIBUTE";
    private static final String REQUIRED_CELL_TAG = "OLD_CASTLE";
    private static final int DIFFICULTY = 7;
    private static final int REQUIRED_ATTRIBUTE_SUCCESSES = 6;

    private final MapCellMapper mapCellMapper;

    public NightmareNightAllChecksMainQuestHandler(MapCellMapper mapCellMapper) {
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
                throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "梦魇之月主线需要在旧城堡进行");
            }
        }
        context.addLog("梦魇之月主线生效：每种属性判定成功只推进一次进度，成功后不消耗社交点，可继续判定");
        return new BossMainQuestRule(
                DIFFICULTY,
                REQUIRED_ATTRIBUTE_SUCCESSES,
                false,
                0,
                0,
                PROGRESS_MARKER_TYPE_ATTRIBUTE,
                null,
                null,
                false,
                true,
                false,
                true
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
