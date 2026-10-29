package com.ariaplume.es.map.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

import java.util.List;

public class CellDetailResponse {

    private Long cellId;
    private String cellCode;
    private String cellName;
    private String cellNameText;
    private Integer q;
    private Integer r;
    private List<String> interactionTags;
    private List<Long> playersOnCell;

    public CellDetailResponse(Long cellId,
                              String cellCode,
                              String cellName,
                              Integer q,
                              Integer r,
                              List<String> interactionTags,
                              List<Long> playersOnCell) {
        this.cellId = cellId;
        this.cellCode = cellCode;
        this.cellName = cellName;
        this.cellNameText = ChineseTextMapper.mapCellNameText(cellName);
        this.q = q;
        this.r = r;
        this.interactionTags = interactionTags;
        this.playersOnCell = playersOnCell;
    }

    public Long getCellId() {
        return cellId;
    }

    public String getCellCode() {
        return cellCode;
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

    public List<Long> getPlayersOnCell() {
        return playersOnCell;
    }
}
