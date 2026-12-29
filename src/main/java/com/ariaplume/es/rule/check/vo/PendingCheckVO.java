package com.ariaplume.es.rule.check.vo;

import com.ariaplume.es.rule.check.entity.PendingGameCheck;

import java.time.LocalDateTime;

public class PendingCheckVO {
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private java.util.Map<String,Object> theft;
    public java.util.Map<String,Object> getTheft(){return theft;}
    public void setTheft(java.util.Map<String,Object> value){theft=value;}

    private Long checkId;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private String diceProtocol;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private String diceState;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private java.util.Map<String,Object> currentRoll;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Boolean canDraw;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private String drawUnavailableReason;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Integer pendingFixedDice;
    public String getDiceProtocol(){return diceProtocol;}
    public String getDiceState(){return diceState;}
    public java.util.Map<String,Object> getCurrentRoll(){return currentRoll;}
    public Boolean getCanDraw(){return canDraw;}
    public String getDrawUnavailableReason(){return drawUnavailableReason;}
    public Integer getPendingFixedDice(){return pendingFixedDice;}
    public void setDrawCapability(boolean can,String reason,Integer fixed){canDraw=can;drawUnavailableReason=reason;pendingFixedDice=fixed;}
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private String businessType;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long businessSourceId;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private java.util.Map<String,Object> preparation;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Long personalTurnNo;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Integer authorizationRound;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Integer fixedDice;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Boolean canReroll;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Boolean canConfirm;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private String confirmUnavailableReason;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Integer nextRerollSocialCost;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private String rerollUnavailableReason;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private java.util.Map<String,Object> rerollChain;
    private Long gameId;
    private Long playerId;
    private Long questId;
    private String status;
    private String rollType;
    private Integer attemptNo;
    private String attributeType;
    private Integer attributeValue;
    private Integer modifier;
    private Integer difficulty;
    private Integer socialCost;
    private Integer remainingSocial;
    private Long stateVersion;
    private LocalDateTime expiresAt;
    private Boolean fallbackUsed;
    private String questResolution;
    private String settlementOperationId;
    private String cancellationReason;

    public PendingCheckVO() { this(new PendingGameCheck()); }

    public PendingCheckVO(PendingGameCheck check) {
        this.checkId = check.getId();
        if(check.getId()!=null)try{
            boolean server=com.ariaplume.es.game.engine.check.EngineServerDice.enabled(check);
            diceProtocol=server?com.ariaplume.es.game.engine.check.EngineServerDice.PROTOCOL:"CLIENT_DICE_V1";
            diceState=server?com.ariaplume.es.game.engine.EngineStore.s(com.ariaplume.es.game.engine.check.EngineServerDice.state(check),"phase"):null;
            var point=com.ariaplume.es.game.engine.check.EngineServerDice.current(check);currentRoll=point.isEmpty()?null:point;
        }catch(tools.jackson.core.JacksonException | IllegalArgumentException invalid){diceState="DAMAGED";}
        this.businessType = check.getBusinessType();this.businessSourceId = check.getBusinessSourceId();
        try{this.preparation = check.getPreparationJson()==null?null:com.ariaplume.es.game.engine.EngineStore.object(check.getPreparationJson());}
        catch(tools.jackson.core.JacksonException | IllegalArgumentException invalid){this.preparation=java.util.Map.of();}
        this.personalTurnNo=check.getPersonalTurnNo();this.authorizationRound=check.getAuthorizationRound();this.fixedDice=check.getDiceOverride();
        this.gameId = check.getGameId();
        this.playerId = check.getPlayerId();
        this.questId = check.getQuestId();
        this.status = check.getStatus();
        this.rollType = check.getRollType();
        this.attemptNo = check.getAttemptNo();
        this.attributeType = ("FOREST_MOVE".equals(check.getBusinessType()) || "TRIAL_ATTRIBUTE".equals(check.getBusinessType()))?null:check.getAttributeType();
        this.attributeValue = check.getAttributeValue();
        this.modifier = check.getModifier();
        this.difficulty = check.getDifficulty();
        this.socialCost = check.getSocialCost();
        this.remainingSocial = check.getRemainingSocial();
        this.stateVersion = check.getStateVersion();
        this.expiresAt = check.getExpiresAt();
        this.fallbackUsed = check.getFallbackUsed();
        this.questResolution = check.getQuestResolution();
        this.settlementOperationId = check.getSettlementOperationId();
        this.cancellationReason = check.getCancellationReason();
    }

    public Long getCheckId() { return checkId; }
    public String getBusinessType() { return businessType; }
    public Long getBusinessSourceId() { return businessSourceId; }
    public java.util.Map<String,Object> getPreparation() { return preparation; }
    public Long getPersonalTurnNo() { return personalTurnNo; }
    public Integer getAuthorizationRound() { return authorizationRound; }
    public Integer getFixedDice() { return fixedDice; }
    public Boolean getCanReroll() { return canReroll; }
    public Boolean getCanConfirm() { return canConfirm; }
    public String getConfirmUnavailableReason() { return confirmUnavailableReason; }
    public void setConfirmationCapability(boolean can,String reason) { canConfirm=can;confirmUnavailableReason=reason; }
    public Integer getNextRerollSocialCost() { return nextRerollSocialCost; }
    public String getRerollUnavailableReason() { return rerollUnavailableReason; }
    public java.util.Map<String,Object> getRerollChain() { return rerollChain; }
    public void setRerollCapability(boolean can,Integer cost,String reason,java.util.Map<String,Object> chain) {canReroll=can;nextRerollSocialCost=cost;rerollUnavailableReason=reason;rerollChain=chain;}
    public Long getGameId() { return gameId; }
    public Long getPlayerId() { return playerId; }
    public Long getQuestId() { return questId; }
    public String getStatus() { return status; }
    public String getRollType() { return rollType; }
    public Integer getAttemptNo() { return attemptNo; }
    public String getAttributeType() { return attributeType; }
    public Integer getAttributeValue() { return attributeValue; }
    public Integer getModifier() { return modifier; }
    public Integer getDifficulty() { return theft!=null && theft.get("defenderPlayerId")!=null?null:difficulty; }
    public Integer getSocialCost() { return socialCost; }
    public Integer getRemainingSocial() { return remainingSocial; }
    public Long getStateVersion() { return stateVersion; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public Boolean getFallbackUsed() { return fallbackUsed; }
    public String getQuestResolution() { return questResolution; }
    public String getSettlementOperationId() { return settlementOperationId; }
    public String getCancellationReason() { return cancellationReason; }
}
