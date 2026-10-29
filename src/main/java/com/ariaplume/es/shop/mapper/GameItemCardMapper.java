package com.ariaplume.es.shop.mapper;

import com.ariaplume.es.shop.entity.GameItemCard;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface GameItemCardMapper {

    int insertInitialDeckCards(@Param("gameId") Long gameId);

    int countByGameId(@Param("gameId") Long gameId);

    GameItemCard selectById(@Param("cardId") Long cardId);

    GameItemCard selectRandomDeckCard(@Param("gameId") Long gameId);

    List<GameItemCard> selectPlayerCardsByStatus(@Param("gameId") Long gameId,
                                                 @Param("ownerPlayerId") Long ownerPlayerId,
                                                 @Param("cardStatus") String cardStatus);

    int reshuffleDiscardIntoDeck(@Param("gameId") Long gameId);

    int moveToShelf(@Param("cardId") Long cardId,
                    @Param("shopShelfId") Long shopShelfId);

    int moveToPlayer(@Param("cardId") Long cardId,
                     @Param("ownerPlayerId") Long ownerPlayerId,
                     @Param("playerItemId") Long playerItemId,
                     @Param("cardStatus") String cardStatus);

    int moveShelfCardToPlayer(@Param("cardId") Long cardId,
                              @Param("ownerPlayerId") Long ownerPlayerId,
                              @Param("playerItemId") Long playerItemId,
                              @Param("cardStatus") String cardStatus);

    int moveShelfCardToReserved(@Param("cardId") Long cardId,
                                @Param("ownerPlayerId") Long ownerPlayerId);

    int movePlayerCardStatus(@Param("cardId") Long cardId,
                             @Param("cardStatus") String cardStatus);

    int movePlayerCardsToDeckExcept(@Param("gameId") Long gameId,
                                    @Param("ownerPlayerId") Long ownerPlayerId,
                                    @Param("cardStatus") String cardStatus,
                                    @Param("exceptCardId") Long exceptCardId);

    int discardCard(@Param("cardId") Long cardId,
                    @Param("discardReason") String discardReason);

    int insertDiscardTurn(@Param("gameId") Long gameId,
                          @Param("playerId") Long playerId,
                          @Param("roundNo") Integer roundNo);

    int countDiscardTurn(@Param("gameId") Long gameId,
                         @Param("playerId") Long playerId,
                         @Param("roundNo") Integer roundNo);
}
