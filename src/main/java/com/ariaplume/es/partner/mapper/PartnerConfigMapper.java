package com.ariaplume.es.partner.mapper;

import com.ariaplume.es.partner.entity.PartnerConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PartnerConfigMapper {

    PartnerConfig selectById(@Param("id") Long id);

    List<PartnerConfig> selectEnabledByType(@Param("partnerType") String partnerType);

    List<PartnerConfig> selectEnabledAll();
}
