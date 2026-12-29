package com.ariaplume.es.game.vo;

public class MovementResultVO {

    public MovementResultVO() {
    }

    private Long fromCellId;
    private String fromCellCode;
    private String fromCellName;
    private Long requestedTargetCellId;
    private String requestedTargetCellCode;
    private String requestedTargetCellName;
    private Long actualTargetCellId;
    private String actualTargetCellCode;
    private String actualTargetCellName;
    private Integer costSpeed;
    private Integer remainingSpeed;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Integer costCoins;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Integer coinsAfter;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private String movementOutcome;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private String stayReason;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private String railwayFareSource;
    public String getRailwayFareSource(){return railwayFareSource;}
    public void setRailwayFareSource(String source){railwayFareSource=source;}

    public Integer getCostCoins(){return costCoins;}
    public Integer getCoinsAfter(){return coinsAfter;}
    public String getMovementOutcome(){return movementOutcome;}
    public String getStayReason(){return stayReason;}
    public void setSettlement(int cost,int coins,String outcome,String reason){costCoins=cost;coinsAfter=coins;movementOutcome=outcome;stayReason=reason;}
    public void refreshBalances(int speed,int coins){remainingSpeed=speed;coinsAfter=coins;}

    public MovementResultVO(Long fromCellId,
                            Long requestedTargetCellId,
                            Long actualTargetCellId,
                            Integer costSpeed,
                            Integer remainingSpeed) {
        this.fromCellId = fromCellId;
        this.requestedTargetCellId = requestedTargetCellId;
        this.actualTargetCellId = actualTargetCellId;
        this.costSpeed = costSpeed;
        this.remainingSpeed = remainingSpeed;
    }

    public MovementResultVO(Long fromCellId,
                            String fromCellCode,
                            String fromCellName,
                            Long requestedTargetCellId,
                            String requestedTargetCellCode,
                            String requestedTargetCellName,
                            Long actualTargetCellId,
                            String actualTargetCellCode,
                            String actualTargetCellName,
                            Integer costSpeed,
                            Integer remainingSpeed) {
        this(fromCellId, requestedTargetCellId, actualTargetCellId, costSpeed, remainingSpeed);
        this.fromCellCode = fromCellCode;
        this.fromCellName = fromCellName;
        this.requestedTargetCellCode = requestedTargetCellCode;
        this.requestedTargetCellName = requestedTargetCellName;
        this.actualTargetCellCode = actualTargetCellCode;
        this.actualTargetCellName = actualTargetCellName;
    }

    public Long getFromCellId() {
        return fromCellId;
    }

    public String getFromCellCode() {
        return fromCellCode;
    }

    public String getFromCellName() {
        return fromCellName;
    }

    public Long getRequestedTargetCellId() {
        return requestedTargetCellId;
    }

    public String getRequestedTargetCellCode() {
        return requestedTargetCellCode;
    }

    public String getRequestedTargetCellName() {
        return requestedTargetCellName;
    }

    public Long getActualTargetCellId() {
        return actualTargetCellId;
    }

    public String getActualTargetCellCode() {
        return actualTargetCellCode;
    }

    public String getActualTargetCellName() {
        return actualTargetCellName;
    }

    public Integer getCostSpeed() {
        return costSpeed;
    }

    public Integer getRemainingSpeed() {
        return remainingSpeed;
    }
}
