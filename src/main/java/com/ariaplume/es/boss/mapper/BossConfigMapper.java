package com.ariaplume.es.boss.mapper;

import com.ariaplume.es.boss.entity.BossConfig;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface BossConfigMapper {

    BossConfig selectById(@Param("id") Long id);

    BossConfig selectByCode(@Param("bossCode") String bossCode);

    List<BossConfig> selectEnabled();

    BossConfig selectRandomUnreleasedForGame(@Param("gameId") Long gameId);
}
