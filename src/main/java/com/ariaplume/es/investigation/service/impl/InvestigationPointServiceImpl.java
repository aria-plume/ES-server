package com.ariaplume.es.investigation.service.impl;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.investigation.entity.InvestigationConfig;
import com.ariaplume.es.investigation.mapper.InvestigationConfigMapper;
import com.ariaplume.es.investigation.service.InvestigationPointService;
import com.ariaplume.es.map.entity.MapCell;
import com.ariaplume.es.map.mapper.MapCellMapper;
import com.ariaplume.es.partner.constant.PartnerSkillEffectIds;
import com.ariaplume.es.partner.mapper.PartnerSkillMapper;
import org.springframework.stereotype.Service;

@Service
public class InvestigationPointServiceImpl implements InvestigationPointService {

    private static final int ROYAL_CITY_DEFAULT_INVESTIGATION_DIFFICULTY = 8;
    private static final String ROYAL_CITY_TAG = "ROYAL_CITY";
    private static final String ROYAL_CITY_NAME = "RoyalCity";
    private static final String CANTERLOT_NAME = "Canterlot";

    private final InvestigationConfigMapper investigationConfigMapper;
    private final MapCellMapper mapCellMapper;
    private final PartnerSkillMapper partnerSkillMapper;

    public InvestigationPointServiceImpl(InvestigationConfigMapper investigationConfigMapper,
                                         MapCellMapper mapCellMapper,
                                         PartnerSkillMapper partnerSkillMapper) {
        this.investigationConfigMapper = investigationConfigMapper;
        this.mapCellMapper = mapCellMapper;
        this.partnerSkillMapper = partnerSkillMapper;
    }

    @Override
    public InvestigationConfig resolveInvestigationPoint(GamePlayer gamePlayer) {
        if (gamePlayer == null || gamePlayer.getCurrentCellId() == null) {
            return null;
        }

        InvestigationConfig configuredPoint = investigationConfigMapper.selectEnabledByCellId(
                gamePlayer.getCurrentCellId()
        );
        if (configuredPoint != null) {
            return configuredPoint;
        }

        MapCell currentCell = mapCellMapper.selectById(gamePlayer.getCurrentCellId());
        if (!isRoyalCity(currentCell) || !hasBonBonInvestigationEffect(gamePlayer)) {
            return null;
        }

        InvestigationConfig virtualPoint = new InvestigationConfig();
        virtualPoint.setCellId(currentCell.getId());
        virtualPoint.setPointCode("BON_BON_ROYAL_CITY_INVESTIGATION");
        virtualPoint.setPointName("Royal City Investigation");
        virtualPoint.setDifficulty(ROYAL_CITY_DEFAULT_INVESTIGATION_DIFFICULTY);
        virtualPoint.setSocialCostMode("FULL");
        virtualPoint.setEnabled(1);
        return virtualPoint;
    }

    private boolean hasBonBonInvestigationEffect(GamePlayer gamePlayer) {
        return partnerSkillMapper.countActivePlayerEffect(
                gamePlayer.getGameId(),
                gamePlayer.getId(),
                PartnerSkillEffectIds.BON_BON_ROYAL_CITY_INVESTIGATION_DIFFICULTY_MINUS_1
        ) > 0;
    }

    private boolean isRoyalCity(MapCell mapCell) {
        if (mapCell == null) {
            return false;
        }
        String tags = mapCell.getInteractionTags();
        if (tags != null && tags.contains(ROYAL_CITY_TAG)) {
            return true;
        }
        String cellName = mapCell.getCellName();
        return ROYAL_CITY_NAME.equalsIgnoreCase(cellName) || CANTERLOT_NAME.equalsIgnoreCase(cellName);
    }
}
