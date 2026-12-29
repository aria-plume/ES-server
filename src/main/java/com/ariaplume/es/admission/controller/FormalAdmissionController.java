package com.ariaplume.es.admission.controller;

import com.ariaplume.es.admission.service.FormalAdmissionService;
import com.ariaplume.es.admission.vo.FormalAdmissionReportVO;
import com.ariaplume.es.common.result.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class FormalAdmissionController {

    private final FormalAdmissionService formalAdmissionService;

    public FormalAdmissionController(FormalAdmissionService formalAdmissionService) {
        this.formalAdmissionService = formalAdmissionService;
    }

    @GetMapping("/api/v1/admission/formal-readiness")
    public Result<FormalAdmissionReportVO> getFormalReadiness() {
        var report=formalAdmissionService.inspectFormalReadiness();
        // 公共模板仍保留未准入卡牌；报告与实际开局共用正式规则校验。
        report.setRuntimeAdmission(com.ariaplume.es.game.engine.EngineAdmission.manifest());
        return Result.success(report);
    }
}
