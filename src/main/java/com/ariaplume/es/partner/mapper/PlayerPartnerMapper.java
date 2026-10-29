package com.ariaplume.es.partner.mapper;

import com.ariaplume.es.partner.entity.PlayerPartner;
import com.ariaplume.es.partner.entity.PlayerPartnerDetail;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PlayerPartnerMapper {

    int insert(PlayerPartner playerPartner);

    PlayerPartner selectByGamePlayerAndPartner(@Param("gameId") Long gameId,
                                               @Param("playerId") Long playerId,
                                               @Param("partnerId") Long partnerId);

    List<PlayerPartnerDetail> selectDetailsByGameAndPlayer(@Param("gameId") Long gameId,
                                                           @Param("playerId") Long playerId);

    List<PlayerPartnerDetail> selectActiveDetailsByGameAndPlayer(@Param("gameId") Long gameId,
                                                                 @Param("playerId") Long playerId);

    PlayerPartner selectStealablePartner(@Param("gameId") Long gameId,
                                         @Param("playerId") Long playerId,
                                         @Param("playerPartnerId") Long playerPartnerId);

    int countActiveByGameAndPlayer(@Param("gameId") Long gameId,
                                   @Param("playerId") Long playerId);

    int countActiveConsideredByGameAndPlayer(@Param("gameId") Long gameId,
                                             @Param("playerId") Long playerId);

    int countOwnedByGameAndPlayer(@Param("gameId") Long gameId,
                                  @Param("playerId") Long playerId);

    int countOwnedConsideredByGameAndPlayer(@Param("gameId") Long gameId,
                                            @Param("playerId") Long playerId);

    int countOwnedSlotOccupyingByGameAndPlayer(@Param("gameId") Long gameId,
                                               @Param("playerId") Long playerId);

    int countOwnedByPartnerCode(@Param("gameId") Long gameId,
                                @Param("playerId") Long playerId,
                                @Param("partnerCode") String partnerCode);

    int countOwnedByPartnerCodeInGame(@Param("gameId") Long gameId,
                                      @Param("partnerCode") String partnerCode);

    PlayerPartner selectOwnedById(@Param("gameId") Long gameId,
                                  @Param("playerId") Long playerId,
                                  @Param("playerPartnerId") Long playerPartnerId);

    int countActiveByGamePlayerAndType(@Param("gameId") Long gameId,
                                       @Param("playerId") Long playerId,
                                       @Param("partnerType") String partnerType);

    int countActiveAlicornPartners(@Param("gameId") Long gameId,
                                   @Param("playerId") Long playerId);

    int sumActiveMagicPanelWithQuestBonus(@Param("gameId") Long gameId,
                                          @Param("playerId") Long playerId,
                                          @Param("magicBonus") Integer magicBonus);

    PlayerPartner selectActiveByGamePlayerAndType(@Param("gameId") Long gameId,
                                                  @Param("playerId") Long playerId,
                                                  @Param("partnerType") String partnerType,
                                                  @Param("playerPartnerId") Long playerPartnerId);

    int transferOwner(@Param("id") Long id,
                      @Param("playerId") Long playerId);

    int updateStatus(@Param("id") Long id,
                     @Param("status") String status);

    int activatePendingByGamePlayer(@Param("gameId") Long gameId,
                                    @Param("playerId") Long playerId,
                                    @Param("turnSeq") Long turnSeq);
}
