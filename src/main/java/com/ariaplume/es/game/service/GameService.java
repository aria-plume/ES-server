package com.ariaplume.es.game.service;

import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.vo.ActionLogVO;
import com.ariaplume.es.game.vo.AvailableActionVO;
import com.ariaplume.es.game.vo.CheckLogDetailVO;
import com.ariaplume.es.game.vo.GameActionResponse;
import com.ariaplume.es.game.vo.PlayerViewResponse;
import com.ariaplume.es.map.vo.MapCellVO;
import com.ariaplume.es.partner.vo.PlayerPartnerListResponse;
import com.ariaplume.es.quest.vo.QuestOfferListResponse;
import com.ariaplume.es.shop.vo.CurrentShopResponse;
import com.ariaplume.es.shop.vo.PlayerInventoryResponse;
import com.ariaplume.es.quest.vo.PlayerQuestListResponse;
import com.ariaplume.es.work.vo.CurrentWorkResponse;

import java.util.List;

public interface GameService {

    PlayerViewResponse getPlayerView(Long gameId, String authorizationHeader);

    com.ariaplume.es.game.vo.PlayerPublicDetailVO getPlayerPublicDetail(Long gameId, Long playerId, String authorizationHeader);

    List<ActionLogVO> getActionLogs(Long gameId, Integer limit, String authorizationHeader);

    List<CheckLogDetailVO> getCheckLogs(Long gameId, Integer limit, String authorizationHeader);

    CurrentWorkResponse getCurrentWork(Long gameId, Long playerId, String authorizationHeader);

    CurrentShopResponse getCurrentShop(Long gameId, Long playerId, String authorizationHeader);

    PlayerInventoryResponse getPlayerInventory(Long gameId, Long playerId, String authorizationHeader);

    PlayerQuestListResponse getPlayerQuests(Long gameId, Long playerId, String authorizationHeader);

    QuestOfferListResponse getQuestOffers(Long gameId, Long playerId, String authorizationHeader);

    PlayerPartnerListResponse getPlayerPartners(Long gameId, Long playerId, String authorizationHeader);

    List<AvailableActionVO> getAvailableActions(Long gameId, Long playerId, String authorizationHeader);

    List<MapCellVO> getMovableCells(Long gameId, Long playerId, String authorizationHeader);
    default List<MapCellVO> getMovableCells(Long gameId,Long playerId,String authorizationHeader,String actionType){
        if(!"MOVE_ONE_STEP".equals(actionType))throw new com.ariaplume.es.common.exception.BusinessException(com.ariaplume.es.common.enums.ErrorCode.PARAM_INVALID);
        return getMovableCells(gameId,playerId,authorizationHeader);
    }

    PlayerViewResponse updatePlayerConnection(Long gameId, Long playerId, Boolean connected, String authorizationHeader);
    PlayerViewResponse updatePlayerConnection(Long gameId, Long playerId, Boolean connected, com.ariaplume.es.game.dto.PlayerConnectionRequest request, String authorizationHeader);

    GameActionResponse submitAction(Long gameId, GameActionRequest request, String authorizationHeader);
}
