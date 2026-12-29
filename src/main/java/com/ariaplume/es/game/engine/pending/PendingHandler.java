package com.ariaplume.es.game.engine.pending;
import java.util.*;
import com.ariaplume.es.partner.vo.PartnerRecruitPaymentVO;
@FunctionalInterface
public interface PendingHandler {PendingHandling handle(PendingRequest request);}
