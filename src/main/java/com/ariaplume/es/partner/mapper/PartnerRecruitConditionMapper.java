package com.ariaplume.es.partner.mapper;

import com.ariaplume.es.partner.entity.PartnerRecruitCondition;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PartnerRecruitConditionMapper {

    List<PartnerRecruitCondition> selectEnabledByPartnerId(@Param("partnerId") Long partnerId);

    Integer sumDefaultPrestigeCostByGamePlayer(@Param("gameId") Long gameId,
                                               @Param("playerId") Long playerId);
}
