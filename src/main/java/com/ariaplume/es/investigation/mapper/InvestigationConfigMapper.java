package com.ariaplume.es.investigation.mapper;

import com.ariaplume.es.investigation.entity.InvestigationConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface InvestigationConfigMapper {

    InvestigationConfig selectEnabledByCellId(@Param("cellId") Long cellId);
}
