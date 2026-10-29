package com.ariaplume.es.partner.mapper;

import com.ariaplume.es.partner.entity.PartnerSkillEffect;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PartnerSkillMapper {

    int countActivePlayerEffect(@Param("gameId") Long gameId,
                                @Param("playerId") Long playerId,
                                @Param("effectId") String effectId);

    int countPartnerEffect(@Param("partnerId") Long partnerId,
                           @Param("effectId") String effectId);

    int countActivePlayerPartnerByCode(@Param("gameId") Long gameId,
                                       @Param("playerId") Long playerId,
                                       @Param("partnerCode") String partnerCode);

    List<PartnerSkillEffect> selectEnabledEffectsByPartnerId(@Param("partnerId") Long partnerId);

    List<PartnerSkillEffect> selectActivePlayerBondEffects(@Param("gameId") Long gameId,
                                                           @Param("playerId") Long playerId);

    List<PartnerSkillEffect> selectEnabledConfigEffects();
}
