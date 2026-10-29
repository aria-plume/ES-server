package com.ariaplume.es.partner.service.impl;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.partner.constant.PartnerConstants;
import com.ariaplume.es.partner.entity.PartnerConfig;
import com.ariaplume.es.partner.entity.PlayerPartner;
import com.ariaplume.es.partner.mapper.PartnerConfigMapper;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import com.ariaplume.es.partner.service.PartnerRecruitService;
import com.ariaplume.es.partner.service.result.PartnerRecruitExecutionResult;
import org.springframework.stereotype.Service;

@Service
public class PartnerRecruitServiceImpl implements PartnerRecruitService {

    private final PartnerConfigMapper partnerConfigMapper;
    private final PlayerPartnerMapper playerPartnerMapper;

    public PartnerRecruitServiceImpl(PartnerConfigMapper partnerConfigMapper,
                                     PlayerPartnerMapper playerPartnerMapper) {
        this.partnerConfigMapper = partnerConfigMapper;
        this.playerPartnerMapper = playerPartnerMapper;
    }

    @Override
    public PartnerRecruitExecutionResult recruitPartner(Long gameId, GamePlayer gamePlayer, Long partnerId) {
        PartnerConfig partnerConfig = partnerConfigMapper.selectById(partnerId);
        if (partnerConfig == null || partnerConfig.getEnabled() == null || partnerConfig.getEnabled() != 1) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "partner is not available");
        }

        PlayerPartner existingPartner = playerPartnerMapper.selectByGamePlayerAndPartner(
                gameId,
                gamePlayer.getId(),
                partnerId
        );
        if (existingPartner != null) {
            throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE, "partner already recruited");
        }

        PlayerPartner playerPartner = new PlayerPartner();
        playerPartner.setGameId(gameId);
        playerPartner.setPlayerId(gamePlayer.getId());
        playerPartner.setPartnerId(partnerId);
        playerPartner.setStatus(PartnerConstants.PARTNER_STATUS_ACTIVE);
        if (playerPartnerMapper.insert(playerPartner) != 1 || playerPartner.getId() == null) {
            throw new IllegalStateException("直接招募未生成伙伴实例");
        }

        String message = "Player " + gamePlayer.getId() + " recruited partner " + partnerConfig.getPartnerName();
        return new PartnerRecruitExecutionResult(partnerConfig, playerPartner, message);
    }
}
