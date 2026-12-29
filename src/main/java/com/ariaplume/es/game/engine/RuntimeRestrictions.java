package com.ariaplume.es.game.engine;

import org.springframework.stereotype.Service;
import org.springframework.beans.factory.ObjectProvider;

@Service
public class RuntimeRestrictions {
    private final ObjectProvider<RuntimeRestriction> sources;
    public RuntimeRestrictions(ObjectProvider<RuntimeRestriction> sources){this.sources=sources;}
    public boolean blocks(long game,long player,long cell){return sources.orderedStream().anyMatch(source->source.blocks(game,player,cell));}
    public boolean forbiddenShopCard(long game,long player,long card){return sources.orderedStream().anyMatch(source->source.forbiddenShopCard(game,player,card));}
}
