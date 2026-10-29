package com.ariaplume.es.work.mapper;

import com.ariaplume.es.work.entity.WorkConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WorkConfigMapper {

    WorkConfig selectByCellId(@Param("cellId") Long cellId);
}
