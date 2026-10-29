package com.ariaplume.es.rule.check.mapper;

import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.time.LocalDateTime;

@Mapper
public interface PendingGameCheckMapper {

    int insert(PendingGameCheck pendingCheck);

    PendingGameCheck selectById(@Param("id") Long id);

    PendingGameCheck selectByIdForUpdate(@Param("id") Long id);

    List<PendingGameCheck> selectOtherWaitingByGameForUpdate(@Param("gameId") Long gameId,
                                                           @Param("excludedId") Long excludedId);

    int synchronizeWaitingVersion(@Param("id") Long id, @Param("gameId") Long gameId,
                                  @Param("oldVersion") Long oldVersion, @Param("newVersion") Long newVersion);

    PendingGameCheck selectActiveByGameAndPlayer(@Param("gameId") Long gameId,
                                                  @Param("playerId") Long playerId);

    PendingGameCheck selectActiveByGameAndUser(@Param("gameId") Long gameId,
                                                @Param("userId") Long userId);

    int countActiveByGameAndPlayer(@Param("gameId") Long gameId,
                                    @Param("playerId") Long playerId);

    List<PendingGameCheck> selectExpiredPage(@Param("cutoff") LocalDateTime cutoff,
            @Param("afterExpiry") LocalDateTime afterExpiry, @Param("afterId") long afterId,
            @Param("limit") int limit);

    List<PendingGameCheck> selectDamagedPage(@Param("afterId") long afterId, @Param("limit") int limit);

    int updatePrepared(PendingGameCheck pendingCheck);

    int updateWaitingReroll(PendingGameCheck pendingCheck);

    int complete(PendingGameCheck pendingCheck);

    int cancelWithReason(@Param("id") Long id, @Param("stateVersion") Long stateVersion,
                        @Param("operationId") String operationId, @Param("reason") String reason);
}
