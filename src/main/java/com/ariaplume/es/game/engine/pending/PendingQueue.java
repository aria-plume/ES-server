package com.ariaplume.es.game.engine.pending;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.history.service.GameOperationEventScope;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
// 业务只依赖入队/读取，不反向依赖处理器分发。
@Service
public class PendingQueue {
    private final EngineStore store;private final PendingRepository rows;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.publicoperation.GamePublicOperations publicOperations;
    public PendingQueue(EngineStore store,PendingRepository rows){this.store=store;this.rows=rows;}
    public Map<String,Object> head(long game){return store.optional("SELECT * FROM game_pending_reward WHERE game_id=? AND status='PENDING' ORDER BY queue_seq,id LIMIT 1",game);}
    public long enqueue(long game,long player,String kind,String source,Long sourceId,List<Map<String,Object>> candidates){if(candidates.isEmpty())return 0;var scope=GameOperationEventScope.current();long id=rows.create(game,player,kind,source,sourceId,candidates,scope.operationId());scope.recordCreatedReward(player,id);var draws=scope.deckDraws(player).stream().filter(d->d.deckType().equals(kind)).toList();if(!draws.isEmpty())rows.drawSummary(game,id,draws.get(draws.size()-1));if(publicKind(kind) && !"THEFT_TRANSFER".equals(source))publicOperations.revealed(game,player,id);return id;}
    public static boolean publicKind(String kind){return !Set.of("TELESCOPE","STAFF_START","TRAILER_START","STORYBOOK_TRIGGER","QUEST","CHARACTER_START","FORCED_ORGANIZE","THEFT_SELECTION","THEFT_PENALTY","TOKEN_CHOICE").contains(kind);}
}
