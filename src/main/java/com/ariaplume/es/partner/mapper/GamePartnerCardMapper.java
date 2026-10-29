package com.ariaplume.es.partner.mapper;

import com.ariaplume.es.partner.entity.GamePartnerCard;
import com.ariaplume.es.partner.entity.PartnerOfferCardDetail;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface GamePartnerCardMapper {

    int insert(GamePartnerCard gamePartnerCard);

    int insertDeckCardsForGame(@Param("gameId") Long gameId);

    GamePartnerCard selectById(@Param("id") Long id);

    List<GamePartnerCard> selectDeckCardsRandom(@Param("gameId") Long gameId,
                                                @Param("limit") Integer limit);

    List<GamePartnerCard> selectByOfferId(@Param("offerId") Long offerId);

    GamePartnerCard selectOfferCardForPlayer(@Param("gameId") Long gameId,
                                             @Param("playerId") Long playerId,
                                             @Param("offerId") Long offerId,
                                             @Param("partnerCardId") Long partnerCardId);

    GamePartnerCard selectOpenOfferCard(@Param("gameId") Long gameId,
                                        @Param("offerId") Long offerId,
                                        @Param("partnerCardId") Long partnerCardId);

    GamePartnerCard selectDeckCardByPartnerCode(@Param("gameId") Long gameId,
                                                @Param("partnerCode") String partnerCode);

    List<GamePartnerCard> selectTokenHoldCards(@Param("gameId") Long gameId,
                                               @Param("playerId") Long playerId);

    List<PartnerOfferCardDetail> selectOfferDetails(@Param("offerId") Long offerId);

    int moveToOffer(@Param("id") Long id,
                    @Param("offerId") Long offerId,
                    @Param("offerSlotNo") Integer offerSlotNo);

    int moveHeldCardToOffer(@Param("id") Long id,
                            @Param("offerId") Long offerId,
                            @Param("offerSlotNo") Integer offerSlotNo);

    int moveDeckCardToTokenHold(@Param("id") Long id,
                                @Param("ownerPlayerId") Long ownerPlayerId);

    int moveToTokenHold(@Param("id") Long id,
                        @Param("ownerPlayerId") Long ownerPlayerId);

    int moveOfferCardsToDeck(@Param("offerId") Long offerId);

    int moveOfferCardsToDeckExcept(@Param("offerId") Long offerId,
                                   @Param("excludedCardId") Long excludedCardId);

    int moveToPlayer(@Param("id") Long id,
                     @Param("ownerPlayerId") Long ownerPlayerId,
                     @Param("playerPartnerId") Long playerPartnerId);

    int movePlayerCardToDeck(@Param("playerPartnerId") Long playerPartnerId);

    int moveCardToDeck(@Param("id") Long id);
}
