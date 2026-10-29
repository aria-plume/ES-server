package com.ariaplume.es.game.action;

import com.ariaplume.es.game.vo.AvailableActionVO;

import java.util.List;

public interface AvailableActionProvider {

    List<AvailableActionVO> getAvailableActions(AvailableActionContext context);
}
