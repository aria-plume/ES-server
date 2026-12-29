package com.ariaplume.es.map.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

import java.util.List;

public class MapCellVO {
    private Boolean investigationAvailable;
    public Boolean getInvestigationAvailable(){return investigationAvailable;}
    public void setInvestigationAvailable(Boolean available){this.investigationAvailable=available;}

    private Long cellId;
    private String cellCode;
    private String cellName;
    private String cellNameText;
    private Integer q;
    private Integer r;
    private List<String> interactionTags;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Integer costSpeed;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Integer costCoins;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private Boolean requiresRoll;
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    private String railwayFareSource;
    public String getRailwayFareSource(){return railwayFareSource;}
    public void setRailwayFareSource(String source){railwayFareSource=source;}
    public Integer getCostSpeed(){return costSpeed;}
    public Integer getCostCoins(){return costCoins;}
    public Boolean getRequiresRoll(){return requiresRoll;}
    public void setMovementCosts(int speed,int coins,boolean roll){costSpeed=speed;costCoins=coins;requiresRoll=roll;}

    public MapCellVO() {
    }

    public MapCellVO(Long cellId, String cellCode, String cellName) {
        this.cellId = cellId;
        this.cellCode = cellCode;
        this.cellName = cellName;
        this.cellNameText = ChineseTextMapper.mapCellNameText(cellName);
    }

    public MapCellVO(Long cellId,
                     String cellCode,
                     String cellName,
                     Integer q,
                     Integer r,
                     List<String> interactionTags) {
        this.cellId = cellId;
        this.cellCode = cellCode;
        this.cellName = cellName;
        this.cellNameText = ChineseTextMapper.mapCellNameText(cellName);
        this.q = q;
        this.r = r;
        this.interactionTags = interactionTags;
    }

    public Long getCellId() {
        return cellId;
    }

    public String getCellCode() {
        return cellCode;
    }

    public String getBoardCode() {
        if (cellCode == null || cellCode.isEmpty()) {
            return null;
        }
        char prefix = cellCode.charAt(0);
        return prefix >= 'A' && prefix <= 'L' ? String.valueOf(prefix) : null;
    }

    public String getCellName() {
        return cellName;
    }

    public String getCellNameText() {
        return cellNameText;
    }

    public Integer getQ() {
        return q;
    }

    public Integer getR() {
        return r;
    }

    public List<String> getInteractionTags() {
        return interactionTags;
    }
}
