package com.ariaplume.es.game.engine.pending;
import java.util.*;
import org.springframework.stereotype.Service;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import static com.ariaplume.es.game.engine.EngineStore.*;
@Service
public class PendingDispatcher {
    @org.springframework.beans.factory.annotation.Autowired private PendingBusinessHandlers business;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.boss.BossReviewService boss;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.investigation.InvestigationReviewService investigation;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.partnerquests.PartnerQuestReviewService partnerQuests;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.investigation.TreasureQuests treasureQuests;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.relics.RelicEffects relics;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.duel.QuestDuel duel;
    @jakarta.annotation.PostConstruct void registerPack(){register("OPTIONAL","TREASURE_CONTINUE",r->treasureQuests.resolve(r));register("OPTIONAL","RELIC_BADGE",r->relics.resolve(r));register("OPTIONAL","QUEST_DUEL_ATTRIBUTE",r->duel.resolve(r));}
    private record Key(String kind,String source){}
    private final Map<Key,PendingHandler> handlers=new HashMap<>();
    public PendingDispatcher(PendingBusinessHandlers b){register("ITEM","*",b::item);register("PARTNER","*",b::partnerOffer);register("PARTNER","PARTNER_RECRUIT",b::partnerOffer);register("ITEM","THEFT_TRANSFER",b::transfer);register("PARTNER","THEFT_TRANSFER",b::transfer);register("QUEST","*",b::quest);register("QUEST","PAPER_PEN",b::paper);register("QUEST","STORYBOOK",b::quest);for(String k:List.of("TELESCOPE","STAFF_START","TRAILER_START","STORYBOOK_TRIGGER"))register(k,"*",b::itemChoice);register("CHARACTER_START","*",b::character);register("FORCED_ORGANIZE","*",b::organize);register("THEFT_SELECTION","*",b::theftSelection);register("THEFT_PENALTY","*",b::penalty);register("TOKEN_CHOICE","*",b::token);register("OPTIONAL","*",b::optional);register("FORCED_TARGET","*",b::forced);}
    @jakarta.annotation.PostConstruct void registerReview(){for(String source:List.of("INVESTIGATION","CADANCE_TREASURE","THORAX_REPLACE","ROCKHOOF_SWAP"))register("OPTIONAL",source,r->investigation.resolve(r));register("OPTIONAL","PARTNER_QUEST_CHOICE",r->partnerQuests.resolve(r));register("OPTIONAL","REVIEW_BOSS_DEFEAT",r->boss.resolveReward(r));register("OPTIONAL","REVIEW_BOSS_CHOICE",r->boss.resolveChoice(r));register("QUEST","THEFT_TRANSFER",business::transfer);}
    private void register(String kind,String source,PendingHandler handler){if(handlers.putIfAbsent(new Key(kind,source),handler)!=null)throw new IllegalStateException("重复待办处理器");}
    public PendingHandler handler(Map<String,Object> head){var h=handlers.get(new Key(s(head,"kind"),s(head,"source_type")));if(h==null)h=handlers.get(new Key(s(head,"kind"),"*"));if(h==null)throw new BusinessException(ErrorCode.GAME_RESOURCE_NOT_ADMITTED,"待办类型尚未开放："+s(head,"kind"));return h;}
}
