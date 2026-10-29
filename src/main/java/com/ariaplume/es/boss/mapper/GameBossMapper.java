package com.ariaplume.es.boss.mapper;

import com.ariaplume.es.boss.entity.GameBoss;
import com.ariaplume.es.boss.entity.GameBossDetail;
import com.ariaplume.es.boss.entity.GameBossRuntimeMarker;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface GameBossMapper {

    int insert(GameBoss gameBoss);

    GameBoss selectByGameAndBoss(@Param("gameId") Long gameId, @Param("bossId") Long bossId);

    GameBossDetail selectDetailById(@Param("id") Long id);

    GameBossDetail selectActiveDetailForGame(@Param("gameId") Long gameId, @Param("gameBossId") Long gameBossId);

    List<GameBossDetail> selectDetailsByGame(@Param("gameId") Long gameId);

    int countActiveByGame(@Param("gameId") Long gameId);

    int countActiveChallengeableByGameAndPlayer(@Param("gameId") Long gameId, @Param("playerId") Long playerId);

    int incrementProgress(@Param("id") Long id);

    int countProgressMarker(@Param("gameBossId") Long gameBossId,
                            @Param("markerType") String markerType,
                            @Param("markerValue") String markerValue);

    int insertProgressMarker(@Param("gameBossId") Long gameBossId,
                             @Param("playerId") Long playerId,
                             @Param("markerType") String markerType,
                             @Param("markerValue") String markerValue);

    List<Long> selectTopProgressPlayerIds(@Param("gameBossId") Long gameBossId);

    Integer selectRuntimeCounterAmount(@Param("gameBossId") Long gameBossId,
                                       @Param("playerId") Long playerId,
                                       @Param("counterType") String counterType,
                                       @Param("turnSeq") Long turnSeq);

    int addRuntimeCounterAmount(@Param("gameId") Long gameId,
                                @Param("gameBossId") Long gameBossId,
                                @Param("playerId") Long playerId,
                                @Param("counterType") String counterType,
                                @Param("turnSeq") Long turnSeq,
                                @Param("amount") Integer amount);

    GameBossRuntimeMarker selectActiveRuntimeMarkerByValue(@Param("gameId") Long gameId,
                                                           @Param("markerType") String markerType,
                                                           @Param("markerValue") String markerValue);

    int insertRuntimeMarker(@Param("gameId") Long gameId,
                            @Param("gameBossId") Long gameBossId,
                            @Param("sourcePlayerId") Long sourcePlayerId,
                            @Param("markerType") String markerType,
                            @Param("markerValue") String markerValue);

    int resolveRuntimeMarker(@Param("id") Long id);

    int clearActiveRuntimeMarkers(@Param("gameBossId") Long gameBossId,
                                  @Param("sourcePlayerId") Long sourcePlayerId,
                                  @Param("markerType") String markerType);

    int countActiveRuntimeMarkers(@Param("gameBossId") Long gameBossId,
                                  @Param("sourcePlayerId") Long sourcePlayerId,
                                  @Param("markerType") String markerType);

    int markDefeated(@Param("id") Long id);
}
