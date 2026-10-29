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
        // 旧报告仅审计模板覆盖；实际运行权限以新引擎清单为准。
        report.setRuntimeAdmission(com.ariaplume.es.game.engine.EngineAdmission.manifest());
        return Result.success(report);
    }
}
