package com.ariaplume.es.game.engine.partner;

import java.util.*;

// 正式准入和可扩展规则分开登记；本批生产环境不登记任何新卡或新技能。
public interface PartnerExtensions {
    default Set<String> recruitMethods(){return Set.of();}
    default Set<String> identityCodes(){return Set.of();}
}
