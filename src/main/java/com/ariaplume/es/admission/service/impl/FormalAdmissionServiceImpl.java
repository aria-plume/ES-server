package com.ariaplume.es.admission.service.impl;

import com.ariaplume.es.admission.service.FormalAdmissionService;
import com.ariaplume.es.admission.vo.*;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class FormalAdmissionServiceImpl implements FormalAdmissionService {
    private final EngineStore store;
    private final EngineAdmission admission;
    private final GameResourceCopies copies;
    private final long mapId;
    public FormalAdmissionServiceImpl(EngineStore store,EngineAdmission admission,GameResourceCopies copies,
                                      @Value("${es.engine.map-id:1}") long mapId) {
        this.store=store;this.admission=admission;this.copies=copies;this.mapId=mapId;
    }
    @Override public FormalAdmissionReportVO inspectFormalReadiness() {
        var issues=new ArrayList<String>();
        try {copies.validateTemplates(mapId);} catch(BusinessException invalid) {issues.add(invalid.getMessage());}
        var entries=new ArrayList<FormalAdmissionEntryVO>();
        for(var kind:List.of(ResourceKind.ITEM,ResourceKind.CHARACTER,ResourceKind.QUEST,ResourceKind.PARTNER,ResourceKind.BOSS)) {
            for(var row:store.rows("SELECT * FROM "+kind.template+" WHERE enabled=1 ORDER BY id")) {
                boolean allowed=admission.admitted(kind,row);
                List<String> blockers=allowed?List.copyOf(issues):List.of("该公共配置未准入正式 CORE_9，不存在运行处理器");
                String code=s(row,switch(kind){case CHARACTER->"code";case QUEST->"quest_code";case PARTNER->"partner_code";case BOSS->"boss_code";default->"item_tag";});
                String name=s(row,switch(kind){case CHARACTER->"name";case QUEST->"quest_name";case PARTNER->"partner_name";case BOSS->"boss_name";default->"item_name";});
                entries.add(new FormalAdmissionEntryVO(kind.name(),n(row,"id"),code,name,s(row,"deck_type"),
                        blockers.isEmpty()?"READY":"BLOCKED",blockers.isEmpty(),blockers,List.of()));
            }
        }
        var summaries=new ArrayList<FormalAdmissionSummaryVO>();
        for(var kind:List.of("ITEM","CHARACTER","QUEST","PARTNER","BOSS")) {
            var group=entries.stream().filter(e->kind.equals(e.getResourceType())).toList();
            int ready=(int)group.stream().filter(e->Boolean.TRUE.equals(e.getReady())).count();
            summaries.add(new FormalAdmissionSummaryVO(kind,group.size(),ready,group.size()-ready,0));
        }
        var report=new FormalAdmissionReportVO(entries.stream().allMatch(e->Boolean.TRUE.equals(e.getReady())),summaries,entries);
        report.setRuntimeAdmission(EngineAdmission.manifest());return report;
    }
}
