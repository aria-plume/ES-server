package com.ariaplume.es.partner.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

public class PartnerRecruitResultVO {

    private Long playerPartnerId;
    private Long partnerId;
    private String partnerName;
    private String status;
    private String statusText;
    private Integer coinsAfter;
    private Integer prestigeAfter;
    private Integer socialAfter;
    private String paymentDescription;
    private Boolean recruited;
    private Long dismissedPlayerPartnerId;
    private String message;
    private String messageText;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private PartnerRecruitPaymentVO payment;
    public PartnerRecruitPaymentVO getPayment(){return payment;}
    public void setPayment(PartnerRecruitPaymentVO payment){this.payment=payment;}

    // 幂等响应重放需要恢复首次返回的数据，不重新执行招募。
    public PartnerRecruitResultVO() { }

    public void refreshResources(Integer coins, Integer prestige, Integer social) {
        this.coinsAfter = coins;
        this.prestigeAfter = prestige;
        this.socialAfter = social;
    }

    public PartnerRecruitResultVO(Long playerPartnerId,
                                  Long partnerId,
                                  String partnerName,
                                  String status,
                                  Integer coinsAfter,
                                  Integer prestigeAfter) {
        this(playerPartnerId,
                partnerId,
                partnerName,
                status,
                coinsAfter,
                prestigeAfter,
                null,
                null,
                true,
                null,
                null);
    }

    public PartnerRecruitResultVO(Long playerPartnerId,
                                  Long partnerId,
                                  String partnerName,
                                  String status,
                                  Integer coinsAfter,
                                  Integer prestigeAfter,
                                  Integer socialAfter,
                                  String paymentDescription,
                                  Boolean recruited,
                                  Long dismissedPlayerPartnerId,
                                  String message) {
        this.playerPartnerId = playerPartnerId;
        this.partnerId = partnerId;
        this.partnerName = partnerName;
        this.status = status;
        this.statusText = ChineseTextMapper.statusText(status);
        this.coinsAfter = coinsAfter;
        this.prestigeAfter = prestigeAfter;
        this.socialAfter = socialAfter;
        this.paymentDescription = paymentDescription;
        this.recruited = recruited;
        this.dismissedPlayerPartnerId = dismissedPlayerPartnerId;
        this.message = message;
        this.messageText = ChineseTextMapper.rawMessageText(message);
    }

    public Long getPlayerPartnerId() {
        return playerPartnerId;
    }

    public Long getPartnerId() {
        return partnerId;
    }

    public String getPartnerName() {
        return partnerName;
    }

    public String getStatus() {
        return status;
    }

    public String getStatusText() {
        return statusText;
    }

    public Integer getCoinsAfter() {
        return coinsAfter;
    }

    public Integer getPrestigeAfter() {
        return prestigeAfter;
    }

    public Integer getSocialAfter() {
        return socialAfter;
    }

    public String getPaymentDescription() {
        return paymentDescription;
    }

    public Boolean getRecruited() {
        return recruited;
    }

    public Long getDismissedPlayerPartnerId() {
        return dismissedPlayerPartnerId;
    }

    public String getMessage() {
        return message;
    }

    public String getMessageText() {
        return messageText;
    }
}
