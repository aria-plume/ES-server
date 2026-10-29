package com.ariaplume.es.partner.service.result;

// 保存实际结算身份与变化量，事件入口不读取支付说明或中文日志。
public record PartnerActionChange(String eventType, Long affectedPlayerId, Long playerPartnerId,
                                  Long partnerId, String partnerCode, String partnerName,
                                  Long offerId, Long gamePartnerCardId, String fromStatus,
                                  String toStatus, String resource, Integer amount, String source,
                                  com.ariaplume.es.game.vo.CheckLogVO checkLog) {
    public PartnerActionChange(String eventType, Long affectedPlayerId, Long playerPartnerId,
                               Long partnerId, String partnerCode, String partnerName, Long offerId,
                               Long gamePartnerCardId, String fromStatus, String toStatus,
                               String resource, Integer amount, String source) {
        this(eventType, affectedPlayerId, playerPartnerId, partnerId, partnerCode, partnerName,
                offerId, gamePartnerCardId, fromStatus, toStatus, resource, amount, source, null);
    }

    public PartnerActionChange withIdentity(Long instanceId, Long configId, String code, String name,
                                            Long candidateId, Long cardId) {
        return new PartnerActionChange(eventType, affectedPlayerId, instanceId, configId, code, name,
                candidateId, cardId, fromStatus, toStatus, resource, amount, source, checkLog);
    }

    public static PartnerActionChange check(Long playerId, com.ariaplume.es.game.vo.CheckLogVO log, String source) {
        if (log == null) throw new IllegalStateException("招募判定缺少真实结果");
        return new PartnerActionChange("CHECK_RESOLVED", playerId, null, null, null, null,
                null, null, null, null, "FINAL_VALUE", log.getFinalValue(), source, log);
    }
    public static PartnerActionChange resource(Long playerId, String resource, int amount, String source) {
        String eventType = switch (resource) {
            case "COINS" -> amount < 0 ? "COINS_SPENT" : "COINS_GAINED";
            case "PRESTIGE" -> amount < 0 ? "PRESTIGE_SPENT" : "PRESTIGE_GAINED";
            case "SOCIAL" -> amount < 0 ? "SOCIAL_SPENT" : "SOCIAL_GAINED";
            default -> throw new IllegalArgumentException("未知招募资源：" + resource);
        };
        return new PartnerActionChange(eventType, playerId, null, null, null, null,
                null, null, null, null, resource, amount, source);
    }
}
