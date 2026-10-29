package com.ariaplume.es.rule.attribute;

public interface TeamAttributeService {

    int resolveBestAttribute(Long gameId,
                             Long playerId,
                             Long characterId,
                             String attributeType);

    int resolveLowestMind(Long gameId,
                          Long playerId,
                          Long characterId);
}
