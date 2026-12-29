package com.ariaplume.es.game.service.impl;

import com.ariaplume.es.game.dto.GameActionRequest;
import com.ariaplume.es.game.dto.PlayerConnectionRequest;
import com.ariaplume.es.game.engine.EngineGameFacade;
import com.ariaplume.es.game.engine.EngineQueries;
import com.ariaplume.es.game.log.GameActionLogLocalizer;
import com.ariaplume.es.game.mapper.GameActionLogMapper;
import com.ariaplume.es.game.mapper.GameCheckLogMapper;
import com.ariaplume.es.game.service.GameService;
import com.ariaplume.es.game.vo.*;
import com.ariaplume.es.map.vo.MapCellVO;
import com.ariaplume.es.partner.vo.PlayerPartnerListResponse;
import com.ariaplume.es.quest.vo.*;
import com.ariaplume.es.shop.vo.*;
import com.ariaplume.es.work.vo.CurrentWorkResponse;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class GameServiceImpl implements GameService {
    private final EngineGameFacade engine;
    private final EngineQueries queries;
    private final GameActionLogMapper actions;
    private final GameCheckLogMapper checks;
    private final GameActionLogLocalizer localizer;

    public GameServiceImpl(EngineGameFacade engine, EngineQueries queries, GameActionLogMapper actions,
                           GameCheckLogMapper checks, GameActionLogLocalizer localizer) {
        this.engine=engine;this.queries=queries;this.actions=actions;this.checks=checks;this.localizer=localizer;
    }

    @Override public PlayerViewResponse getPlayerView(Long game, String auth) {
        return queries.view(game,queries.authorize(game,auth));
    }
    @Override public PlayerPublicDetailVO getPlayerPublicDetail(Long game,Long player,String auth) {
        return queries.publicDetail(game,player,auth);
    }
    @Override public List<ActionLogVO> getActionLogs(Long game,Integer limit,String auth) {
        queries.authorize(game,auth);
        return localizer.toLocalizedViews(actions.selectRecentByGameId(game,limit(limit)));
    }
    @Override public List<CheckLogDetailVO> getCheckLogs(Long game,Integer limit,String auth) {
        queries.authorize(game,auth);
        return checks.selectRecentByGameId(game,limit(limit)).stream().map(c->new CheckLogDetailVO(
                c.getId(),c.getGameId(),c.getPlayerId(),c.getStateVersion(),c.getSourceType(),c.getDice(),
                c.getAttributeType(),c.getAttributeValue(),c.getModifier(),c.getFinalValue(),c.getDifficulty(),
                c.getResultType(),c.getCreatedAt())).toList();
    }
    private int limit(Integer value){return value==null||value<=0?50:Math.min(value,100);}
    @Override public List<AvailableActionVO> getAvailableActions(Long game,Long player,String auth) {
        queries.own(game,player,auth);return queries.actions(game,player);
    }
    @Override public CurrentWorkResponse getCurrentWork(Long game,Long player,String auth) {
        queries.own(game,player,auth);return queries.work(game,player);
    }
    @Override public CurrentShopResponse getCurrentShop(Long game,Long player,String auth) {
        queries.own(game,player,auth);return queries.shop(game,player);
    }
    @Override public PlayerInventoryResponse getPlayerInventory(Long game,Long player,String auth) {
        queries.own(game,player,auth);return queries.inventory(game,player);
    }
    @Override public PlayerQuestListResponse getPlayerQuests(Long game,Long player,String auth) {
        queries.own(game,player,auth);return queries.playerQuests(game,player);
    }
    @Override public QuestOfferListResponse getQuestOffers(Long game,Long player,String auth) {
        queries.own(game,player,auth);return queries.offers(game,player);
    }
    @Override public PlayerPartnerListResponse getPlayerPartners(Long game,Long player,String auth) {
        queries.own(game,player,auth);return queries.partners(game,player);
    }
    @Override public List<MapCellVO> getMovableCells(Long game,Long player,String auth) {
        return getMovableCells(game,player,auth,"MOVE_ONE_STEP");
    }
    @Override public List<MapCellVO> getMovableCells(Long game,Long player,String auth,String action) {
        queries.own(game,player,auth);return queries.movable(game,player,action);
    }
    @Override public PlayerViewResponse updatePlayerConnection(Long game,Long player,Boolean connected,String auth) {
        return updatePlayerConnection(game,player,connected,null,auth);
    }
    @Override public PlayerViewResponse updatePlayerConnection(Long game,Long player,Boolean connected,PlayerConnectionRequest request,String auth) {
        return engine.connection(game,player,Boolean.TRUE.equals(connected),request,auth);
    }
    @Override public GameActionResponse submitAction(Long game,GameActionRequest request,String auth) {
        return engine.submit(game,request,auth);
    }
}
