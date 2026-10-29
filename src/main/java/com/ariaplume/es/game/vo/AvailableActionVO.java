package com.ariaplume.es.game.vo;

import com.ariaplume.es.common.localization.ChineseTextMapper;

public class AvailableActionVO {

    private String actionType;
    private String actionTypeText;
    private Boolean available;
    private String reason;
    private String reasonText;

    public AvailableActionVO(String actionType, Boolean available, String reason) {
        this.actionType = actionType;
        this.actionTypeText = ChineseTextMapper.actionText(actionType);
        this.available = available;
        this.reason = reason;
        this.reasonText = ChineseTextMapper.reasonText(reason);
    }

    public String getActionType() {
        return actionType;
    }

    public String getActionTypeText() {
        return actionTypeText;
    }

    public Boolean getAvailable() {
        return available;
    }

    public String getReason() {
        return reason;
    }

    public String getReasonText() {
        return reasonText;
    }
}
