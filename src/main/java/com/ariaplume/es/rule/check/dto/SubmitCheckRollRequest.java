package com.ariaplume.es.rule.check.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class SubmitCheckRollRequest {

    private String requestId;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    @tools.jackson.databind.annotation.JsonDeserialize(using=CheckIntegerDeserializer.Authorization.class)
    private Integer authorizationRound;

    public Integer getAuthorizationRound() { return authorizationRound; }
    public void setAuthorizationRound(Integer authorizationRound) { this.authorizationRound = authorizationRound; }

    @NotNull
    @Min(1)
    @Max(6)
    @tools.jackson.databind.annotation.JsonDeserialize(using=CheckIntegerDeserializer.Dice.class)
    private Integer dice;

    @NotNull
    private Long stateVersion;

    public String getRequestId() { return requestId; }

    public void setRequestId(String requestId) { this.requestId = requestId; }

    public Integer getDice() { return dice; }
    public void setDice(Integer dice) { this.dice = dice; }
    public Long getStateVersion() { return stateVersion; }
    public void setStateVersion(Long stateVersion) { this.stateVersion = stateVersion; }
}
