package com.ariaplume.es.partner.service;

import com.ariaplume.es.partner.vo.PlayerPartnerListResponse;

public interface PlayerPartnerQueryService {

    PlayerPartnerListResponse getPlayerPartners(Long gameId, Long playerId);
}
