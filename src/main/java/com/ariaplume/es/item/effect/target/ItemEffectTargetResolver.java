package com.ariaplume.es.item.effect.target;

import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.entity.GameSession;
import com.ariaplume.es.item.effect.special.ItemSpecialEffectContext;

public interface ItemEffectTargetResolver {

    ItemEffectTarget requireTargetPlayerInRange(ItemSpecialEffectContext context,
                                                String payloadKey,
                                                int maxDistance,
                                                boolean allowSelf);

    ItemEffectTarget requireTargetCellInRange(GameSession gameSession,
                                              GamePlayer sourcePlayer,
                                              Long targetCellId,
                                              int maxDistance);
}
