package com.ariaplume.es.map.mapper;

import com.ariaplume.es.map.entity.MapEdge;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface MapEdgeMapper {

    List<MapEdge> selectByMapId(@Param("mapId") Long mapId);

    MapEdge selectBetweenCells(@Param("mapId") Long mapId,
                               @Param("fromCellId") Long fromCellId,
                               @Param("toCellId") Long toCellId);
}
