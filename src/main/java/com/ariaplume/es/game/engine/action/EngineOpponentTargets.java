package com.ariaplume.es.game.engine.action;

import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.attribute.EngineAttributes;
import com.ariaplume.es.game.engine.resource.EngineItemState;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 仅用于主动指定对手的效果；不拦查看、自用、地点或非指向性效果。
@Service
public class EngineOpponentTargets {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.steal.StealReviewService steal;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.skill.SkillDispatcher skills;
    public static final String PROTECTED="TARGET_BOW_PROTECTED";
    private final EngineStore store;private final EngineItemState items;private final EngineAttributes attributes;
    public EngineOpponentTargets(EngineStore store,EngineItemState items,EngineAttributes attributes){this.store=store;this.items=items;this.attributes=attributes;}
    public String reason(long game,long actor,long target){
        if(actor==target)return null;
        if(store.optional("SELECT id FROM game_player WHERE game_id=? AND id=?",game,target)==null)return "TARGET_NOT_IN_GAME";
        String passive=skills.actionReason(game,target,"OPPONENT_TARGET",Map.of("actorPlayerId",actor,"targetPlayerId",target));if(passive!=null)return passive;
        return items.equippedCount(game,target,1028)>0 && attributes.calculate(game,target).highest().get("mind")>=5 && !steal.ignoresBow(game,actor)?PROTECTED:null;
    }
    public void require(long game,long actor,long target){String reason=reason(game,actor,target);if(reason!=null)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,reason);}
    public Map<String,Object> decorate(long game,long actor,long target,Map<String,Object> candidate){
        var out=new LinkedHashMap<>(candidate);String reason=reason(game,actor,target);out.put("canExecute",reason==null);out.put("unavailableReasonCode",reason);out.put("unavailableReason",reason==null?null:"目标受生效蝴蝶结保护");return out;
    }
}
