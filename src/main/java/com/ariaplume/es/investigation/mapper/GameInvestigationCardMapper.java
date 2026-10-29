package com.ariaplume.es.investigation.mapper;

import com.ariaplume.es.investigation.entity.GameInvestigationCard;
import com.ariaplume.es.investigation.entity.GameInvestigationCardDetail;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface GameInvestigationCardMapper {

    int insertInitialDeckCards(@Param("gameId") Long gameId);

    int countByGameId(@Param("gameId") Long gameId);

    GameInvestigationCard selectRandomDeckCard(@Param("gameId") Long gameId);

    int reshuffleDiscardIntoDeck(@Param("gameId") Long gameId);

    int moveToDrawn(@Param("gameCardId") Long gameCardId,
                    @Param("ownerPlayerId") Long ownerPlayerId);

    GameInvestigationCardDetail selectDetailByGameCardId(@Param("gameCardId") Long gameCardId);

    GameInvestigationCardDetail selectPendingDetailForPlayer(@Param("gameId") Long gameId,
                                                             @Param("playerId") Long playerId,
                                                             @Param("gameCardId") Long gameCardId);

    List<GameInvestigationCardDetail> selectPendingDetailsForPlayer(@Param("gameId") Long gameId,
                                                                    @Param("playerId") Long playerId);

    int countPendingByGameAndPlayer(@Param("gameId") Long gameId,
                                    @Param("playerId") Long playerId);

    int countResolvedByGameAndPlayer(@Param("gameId") Long gameId,
                                     @Param("playerId") Long playerId);

    int moveToResolved(@Param("gameCardId") Long gameCardId,
                       @Param("ownerPlayerId") Long ownerPlayerId);

    int movePendingToDiscard(@Param("gameCardId") Long gameCardId,
                             @Param("ownerPlayerId") Long ownerPlayerId);

    int discardOtherPendingCards(@Param("gameId") Long gameId,
                                 @Param("ownerPlayerId") Long ownerPlayerId,
                                 @Param("keptGameCardId") Long keptGameCardId);
}
