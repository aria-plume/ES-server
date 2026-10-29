package com.ariaplume.es.rule.check.vo;

public record GameCheckPreparation(
        String attributeType,
        int attributeValue,
        int modifier,
        int difficulty,
        Integer diceOverride
) {
}
