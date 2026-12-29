package com.ariaplume.es.game.engine.action;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.pending.PendingQueue;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 只转移原任务实卡；不走偷窃费用、对抗骰、冷却或失败处罚。
@Service
public class EnginePaperPen {
    @org.springframework.beans.factory.annotation.Autowired private EngineOpponentTargets opponentTargets;
    private final EngineStore store;private final EngineDecks decks;private final PendingQueue rewards;private final EngineFacts facts;
    public EnginePaperPen(EngineStore store,EngineDecks decks,@org.springframework.context.annotation.Lazy PendingQueue rewards,EngineFacts facts){this.store=store;this.decks=decks;this.rewards=rewards;this.facts=facts;}
    public List<Map<String,Object>> targets(long game,long player){
        long cell=n(store.player(game,player),"current_cell_id");var result=new ArrayList<Map<String,Object>>();
        for(var target:store.rows("SELECT id,user_id FROM game_player WHERE game_id=? AND id<>? AND current_cell_id=? ORDER BY id",game,player,cell)) {
            var tasks=transferable(game,n(target,"id"));
            if(!tasks.isEmpty())result.add(opponentTargets.decorate(game,player,n(target,"id"),Map.of("targetPlayerId",n(target,"id"),"quests",tasks.stream().map(task->Map.<String,Object>of("playerQuestId",n(task,"playerQuestId"),"questId",n(task,"questId"),"gameQuestCardId",n(task,"gameQuestCardId"),"progress",n(task,"progress"),"status",s(task,"status"),"configuration",store.admitted(game,ResourceKind.QUEST,n(task,"questId")))).toList())));
        }
        return result;
    }
    // 纸笔与横行霸道只共享普通任务实卡的筛选与移交；各自的目标、费用、判定仍由原入口负责。
    public List<Map<String,Object>> transferable(long game,long target){
        return store.rows("SELECT q.id AS playerQuestId,q.quest_id AS questId,q.progress,q.status,c.id AS gameQuestCardId "+
                "FROM player_quest q JOIN game_quest_deck c ON c.game_id=q.game_id AND c.quest_id=q.quest_id "+
                "AND c.player_quest_id=q.id AND c.owner_player_id=q.player_id AND c.status='HELD' "+
                "WHERE q.game_id=? AND q.player_id=? AND q.status IN('IN_PROGRESS','READY_TO_SUBMIT') ORDER BY q.id",game,target)
                .stream().filter(task->"PUBLIC".equals(s(store.admitted(game,ResourceKind.QUEST,n(task,"questId")),"quest_pool_type"))).toList();
    }
    public void transfer(long game,long player,Map<String,Object> payload){
        if(!payload.keySet().equals(Set.of("playerItemId","targetPlayerId","playerQuestId")))throw new BusinessException(ErrorCode.PARAM_INVALID,"纸笔必须选择目标玩家和任务实例");
        for(String key:List.of("playerItemId","targetPlayerId","playerQuestId"))if(!(payload.get(key) instanceof Integer || payload.get(key) instanceof Long) || n(payload,key)<=0)throw new BusinessException(ErrorCode.PARAM_INVALID);
        long target=n(payload,"targetPlayerId"),instance=n(payload,"playerQuestId");
        opponentTargets.require(game,player,target);
        var candidate=targets(game,player).stream().filter(value->n(value,"targetPlayerId")==target).flatMap(value->((List<Map<String,Object>>)value.get("quests")).stream()).filter(task->n(task,"playerQuestId")==instance).findFirst().orElseThrow(()->new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"目标或任务已不满足纸笔转移条件"));
        moveToPending(game,player,target,candidate,null);
    }
    public long moveToPending(long game,long player,long target,Map<String,Object> candidate,Long theftId){
        long instance=n(candidate,"playerQuestId");
        if(!store.rows("SELECT id FROM pending_game_check WHERE game_id=? AND player_quest_id=? AND status='WAITING_ROLL'",game,instance).isEmpty())throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"目标任务仍有待判定");
        store.changed("UPDATE player_quest SET status='TRANSFERRED' WHERE game_id=? AND player_id=? AND id=? AND status IN('IN_PROGRESS','READY_TO_SUBMIT')",game,target,instance);
        var bindings=new LinkedHashMap<String,Object>();bindings.put("owner_player_id",player);bindings.put("player_quest_id",null);
        long card=n(candidate,"gameQuestCardId"),quest=n(candidate,"questId");
        decks.lifecycle().transition(game,DeckKind.QUEST,card,"HELD","PENDING",bindings);
        long reward=rewards.enqueue(game,player,"QUEST",theftId==null?"PAPER_PEN":"THEFT_TRANSFER",theftId==null?instance:theftId,
                List.of(Map.of("cardId",card,"questId",quest,"fromPlayerId",target,"fromPlayerQuestId",instance)));
        var data=new LinkedHashMap<String,Object>(Map.of("fromPlayerId",target,"toPlayerId",player,"fromPlayerQuestId",instance,"questId",quest,"gameQuestCardId",card,"rewardId",reward,"progressResetOnClaim",true));
        if(theftId!=null)data.put("theftId",theftId);
        facts.event(game,player,"QUEST_TRANSFERRED","PLAYER_QUEST",instance,"QUEST_CARD",card,"SUCCESS","OWNER",null,data);
        return reward;
    }
}
