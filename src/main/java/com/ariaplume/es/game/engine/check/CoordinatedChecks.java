package com.ariaplume.es.game.engine.check;

import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

@Service
public class CoordinatedChecks {
    private final ObjectProvider<CoordinatedCheck> handlers;
    public CoordinatedChecks(ObjectProvider<CoordinatedCheck> handlers){this.handlers=handlers;}
    private CoordinatedCheck owner(PendingGameCheck check){var matches=handlers.orderedStream().filter(h->h.ownsCheck(check)).toList();if(matches.size()>1)throw new IllegalStateException("成组判定归属冲突");return matches.isEmpty()?null:matches.get(0);}
    public boolean owns(PendingGameCheck check){return owner(check)!=null;}
    public boolean allowsPhase(PendingGameCheck check,String phase){var handler=owner(check);return handler!=null && handler.checkPhases().contains(phase);}
    public boolean valid(PendingGameCheck check){var handler=owner(check);return handler!=null && handler.validCheck(check);}
    public void cancelled(PendingGameCheck check){var handler=owner(check);if(handler!=null)handler.checkCancelled(check);}
}
