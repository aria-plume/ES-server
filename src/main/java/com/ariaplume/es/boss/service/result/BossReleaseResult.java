package com.ariaplume.es.boss.service.result;

import com.ariaplume.es.boss.vo.GameBossVO;

// 仅内部执行结果，明确区分实际插入和返回既有实例。
public record BossReleaseResult(GameBossVO boss, boolean created) { }
