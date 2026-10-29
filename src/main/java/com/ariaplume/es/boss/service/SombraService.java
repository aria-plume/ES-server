package com.ariaplume.es.boss.service;

import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.boss.service.result.SombraDefeatRewardResult;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;

import java.util.List;

public interface SombraService {

    List<String> applyShopPurchaseTax(GameSession gameSession, GamePlayer buyer, int paidCoins);

    default List<String> applyRailwayTravelTax(GameSession gameSession, GamePlayer traveler, int paidCoins) {
        return applyShopPurchaseTax(gameSession, traveler, paidCoins);
    }

    boolean canUseStormBlock(GameSession gameSession, GamePlayer gamePlayer);

    String useStormBlock(GameSession gameSession, GamePlayer gamePlayer, Long targetCellId);

    boolean isCellBlockedForPlayer(GameSession gameSession, GamePlayer gamePlayer, Long targetCellId);

    boolean canClaimCrystalHeart(GameSession gameSession, GamePlayer gamePlayer);

    String claimCrystalHeart(GameSession gameSession, GamePlayer gamePlayer);

    void validateCrystalHeartChallenge(GameSession gameSession, GamePlayer gamePlayer, GameBossDetail boss);

    SombraDefeatRewardResult applyDefeatRewards(GameSession gameSession, GamePlayer challenger, GameBossDetail boss);
}
