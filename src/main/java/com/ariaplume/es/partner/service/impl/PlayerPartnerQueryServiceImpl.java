package com.ariaplume.es.partner.service.impl;

import com.ariaplume.es.partner.entity.PlayerPartnerDetail;
import com.ariaplume.es.partner.mapper.PlayerPartnerMapper;
import com.ariaplume.es.partner.service.PlayerPartnerQueryService;
import com.ariaplume.es.partner.vo.PlayerPartnerListResponse;
import com.ariaplume.es.partner.vo.PlayerPartnerVO;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class PlayerPartnerQueryServiceImpl implements PlayerPartnerQueryService {

    private final PlayerPartnerMapper playerPartnerMapper;

    public PlayerPartnerQueryServiceImpl(PlayerPartnerMapper playerPartnerMapper) {
        this.playerPartnerMapper = playerPartnerMapper;
    }

    @Override
    public PlayerPartnerListResponse getPlayerPartners(Long gameId, Long playerId) {
        List<PlayerPartnerDetail> partnerDetails = playerPartnerMapper.selectDetailsByGameAndPlayer(
                gameId,
                playerId
        );

        List<PlayerPartnerVO> partners = new ArrayList<>();
        for (PlayerPartnerDetail partnerDetail : partnerDetails) {
            partners.add(new PlayerPartnerVO(
                    partnerDetail.getPlayerPartnerId(),
                    partnerDetail.getPartnerId(),
                    partnerDetail.getPartnerCode(),
                    partnerDetail.getPartnerName(),
                    partnerDetail.getPartnerType(),
                    partnerDetail.getDescription(),
                    partnerDetail.getAttrStrength(),
                    partnerDetail.getAttrSpeed(),
                    partnerDetail.getAttrMagic(),
                    partnerDetail.getAttrCharm(),
                    partnerDetail.getAttrMind(),
                    partnerDetail.getAttrSocial(),
                    partnerDetail.getRecruitCondition(),
                    partnerDetail.getSkillOne(),
                    partnerDetail.getSkillTwo(),
                    partnerDetail.getBondSkill(),
                    partnerDetail.getStatus()
            ));
        }

        return new PlayerPartnerListResponse(gameId, playerId, partners);
    }
}
