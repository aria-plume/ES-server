package com.ariaplume.es.map.mapper;

import com.ariaplume.es.map.entity.MapCell;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface MapCellMapper {

    MapCell selectById(@Param("id") Long id);

    List<MapCell> selectByMapId(@Param("mapId") Long mapId);

    MapCell selectFirstByMapAndTag(@Param("mapId") Long mapId,
                                   @Param("tag") String tag);

    List<MapCell> selectReachableCells(@Param("mapId") Long mapId,
                                       @Param("currentCellId") Long currentCellId);
}
