package com.ariaplume.es.auth.service;

import com.ariaplume.es.auth.support.CurrentUserProvider;
import com.ariaplume.es.auth.token.TokenProvider;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GameAuthRenewalService {
    private final CurrentUserProvider users;
    private final TokenProvider tokens;
    private final JdbcTemplate jdbc;
    private final java.time.Clock clock;
    public GameAuthRenewalService(CurrentUserProvider users,TokenProvider tokens,JdbcTemplate jdbc,
            @org.springframework.beans.factory.annotation.Qualifier("engineClock") java.time.Clock clock){this.users=users;this.tokens=tokens;this.jdbc=jdbc;this.clock=clock;}

    @Transactional(readOnly=true,isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public TokenProvider.AccessGrant renew(long game,String authorization){
        if(game<=0)throw new BusinessException(ErrorCode.PARAM_INVALID);
        return tokens.renewAccessToken(users.requireAccessToken(authorization),user->requireMembership(game,user));
    }
    private void requireMembership(long game,long user){
        // 不借用游戏行动入口；本人、当前房间和在局身份用同一只读快照核验。
        var membership=jdbc.queryForList("""
                SELECT p.id FROM game_session s JOIN game_player p ON p.game_id=s.id
                JOIN room r ON r.current_game_id=s.id AND r.status='IN_GAME'
                JOIN room_member m ON m.room_id=r.id AND m.user_id=p.user_id AND m.left_at IS NULL
                WHERE s.id=? AND p.user_id=? AND s.status='RUNNING'
                """,game,user);
        if(membership.size()!=1)throw new BusinessException(ErrorCode.AUTH_PERMISSION_DENIED);
        long player=((Number)membership.get(0).get("id")).longValue();
        int leases=jdbc.queryForObject("""
                SELECT COUNT(*) FROM game_player_connection c JOIN game_player p ON p.id=c.player_id AND p.game_id=c.game_id
                WHERE c.game_id=? AND c.player_id=? AND p.is_connected=1 AND c.closed_at IS NULL AND c.expires_at>?
                """,Integer.class,game,player,java.time.LocalDateTime.now(clock).truncatedTo(java.time.temporal.ChronoUnit.MICROS));
        if(leases==0)throw new BusinessException(ErrorCode.AUTH_RENEWAL_CONNECTION_REQUIRED);
    }
}
