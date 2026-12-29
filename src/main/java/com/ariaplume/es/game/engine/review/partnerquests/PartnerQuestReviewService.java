package com.ariaplume.es.game.engine.review.partnerquests;

import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.action.PartnerRosterService;
import com.ariaplume.es.game.engine.partner.*;
import com.ariaplume.es.game.engine.pending.*;
import com.ariaplume.es.game.engine.quest.EngineQuests;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.attribute.AttributeCalculator;
import com.ariaplume.es.game.engine.review.ReviewModule;
import com.ariaplume.es.game.engine.turn.EngineSettlement;
import com.ariaplume.es.game.entity.GamePlayer;
import com.ariaplume.es.game.engine.review.economy.EconomyReviewService;
import com.ariaplume.es.game.engine.skill.SkillContext;
import com.ariaplume.es.game.engine.skill.SkillDispatcher;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.*;

import static com.ariaplume.es.game.engine.EngineStore.*;

import static com.ariaplume.es.game.engine.review.partnerquests.PartnerQuestRules.*;

// 未审核：只从局内副本、持有实例和已生效事实取证。达标和主动提交仍由原任务引擎处理。
@Service
public class PartnerQuestReviewService implements ReviewModule {
    public static final Set<String> CODES = RULES.keySet();
    private static final String EXCHANGE = "QUEST_EXCHANGE", VERIFY = "QUEST_VERIFY_PARTNER_STATE";
    private static final String RELEASE = "QUEST_FREE_RELEASE";
    private final EconomyReviewService economy;
    private final SkillDispatcher skills;
    private final EngineStore store;
    private final EngineFacts facts;
    private final EngineDecks decks;
    private final EngineQuests quests;
    private final PartnerIdentity identity;
    private final PartnerRosterService roster;
    private final EngineItemState states;
    private final EngineSettlement settlement;
    private final PartnerQuestRewards rewards;
    private final PartnerQuestExchange exchange;
    private final PartnerQuestContest contests;

    public PartnerQuestReviewService(@Lazy EconomyReviewService economy, @Lazy SkillDispatcher skills, EngineStore store, @Lazy EngineFacts facts, @Lazy EngineDecks decks,
            @Lazy EngineQuests quests, @Lazy PartnerIdentity identity, @Lazy PartnerRosterService roster,
            @Lazy EngineItemState states, @Lazy EngineSettlement settlement, @Lazy PartnerQuestRewards rewards,
            @Lazy PartnerQuestExchange exchange, @Lazy PartnerQuestContest contests) {
        this.economy=economy; this.skills=skills;
        this.store=store; this.facts=facts; this.decks=decks; this.quests=quests; this.identity=identity;
        this.roster=roster; this.states=states; this.settlement=settlement; this.rewards=rewards;
        this.exchange=exchange; this.contests=contests;
    }

    public static void verify(Map<String,Object> quest) { if(com.ariaplume.es.game.engine.review.investigation.TreasureQuests.supports(quest))com.ariaplume.es.game.engine.review.investigation.TreasureQuests.validate(quest);else PartnerQuestRules.validate(quest); }
    public static String eventType(Map<String,Object> quest) { return RULES.get(s(quest,"quest_code")).event(); }
    public static boolean requiresServerDice(Map<String,Object> quest) { return CONTESTS.contains(s(quest,"quest_code")); }
    public static boolean slotFree(Map<String,Object> quest) { return SOLO.equals(s(quest,"quest_code")) || "OFFICIAL_QUEST_072".equals(s(quest,"quest_code")); }
    public String key() { return "partnerQuests"; }
    public Set<String> actions() { return Set.of(EXCHANGE, VERIFY); }

    private static final String HELD = "SELECT p.*,q.logical_code AS quest_code FROM player_quest p "
            + "JOIN game_copy_quest q ON q.game_id=p.game_id AND q.source_id=p.quest_id AND q.admitted=1 "
            + "WHERE p.game_id=? AND p.player_id=? AND p.status IN ('IN_PROGRESS','READY_TO_SUBMIT','READY_TO_SETTLE')";
    private Map<String,Object> held(long game,long player,String code) {
        return store.optional(HELD+" AND q.logical_code=?",game,player,code);
    }
    private List<Map<String,Object>> held(long game,long player) {
        return store.rows(HELD+" ORDER BY p.id",game,player);
    }
    public boolean hasCapacity(long game,long player) {
        return held(game,player).stream().filter(q->!slotFree(q)).count()<economy.questLimit(game,player);
    }

    @Transactional(propagation=Propagation.MANDATORY)
    public void grantTreasureQuest(long game,long player,long questId) {
        var quest=store.admitted(game,ResourceKind.QUEST,questId);
        if(!TREASURES.contains(s(quest,"quest_code")) && !com.ariaplume.es.game.engine.review.investigation.TreasureQuests.supports(quest))throw unavailable("该任务不是已接入的调查宝藏");
        verify(quest);
        store.player(game,player);
        var card=store.optional("SELECT id,status FROM game_quest_deck WHERE game_id=? AND quest_id=? "
                +"AND status IN ('SPECIAL','SPECIAL_AVAILABLE') AND owner_player_id IS NULL AND player_quest_id IS NULL FOR UPDATE",game,questId);
        if(card==null)throw unavailable("调查任务实卡已发放或不在专属区");
        long id=n(card,"id");
        decks.lifecycle().transition(game,DeckKind.QUEST,id,s(card,"status"),"PENDING",Map.of("owner_player_id",player));
        if(slotFree(quest) || hasCapacity(game,player))quests.acceptReward(game,player,questId,id,"INVESTIGATION");
        else rewards.deferTreasure(game,player,questId,id);
    }

    private Map<String,Object> ticket(long game,long player) {
        return store.optional("SELECT id,payload_json FROM game_runtime_effect WHERE game_id=? AND player_id=? "
                +"AND source_code=? AND status='ACTIVE' ORDER BY id LIMIT 1",game,player,RELEASE);
    }
    public boolean hasFreeRelease(long game,long player) { return ticket(game,player)!=null; }

    @Transactional(propagation=Propagation.MANDATORY)
    public void consumeFreeRelease(long game,long player) {
        var row=ticket(game,player);
        if(row==null || !tag(store.config(game,ResourceKind.CELL,n(store.player(game,player),"current_cell_id")),"HELL"))
            throw unavailable("缺少释放反派资格或不在地狱");
        store.changed("UPDATE game_runtime_effect SET status='REMOVED' WHERE id=? AND game_id=? AND player_id=? AND status='ACTIVE'",
                n(row,"id"),game,player);
        var data=object(row.get("payload_json"));
        facts.event(game,player,"QUEST_RELEASE_USED","PLAYER_QUEST",n(data,"playerQuestId"),"QUEST",
                n(data,"questId"),"SUCCESS","FREE_RELEASE",-1,data);
    }

    private boolean lowest(long game,long player) {
        int own=roster.equivalentPrestige(game,player);
        boolean over=false;
        for(var row:store.rows("SELECT id FROM game_player WHERE game_id=?",game)) {
            int score=n(row,"id")==player?own:roster.equivalentPrestige(game,n(row,"id"));
            if(score<own)return false;
            over|=score>10;
        }
        return over;
    }

    private void arrival(long game,long player,Map<String,Object> data) {
        long cell=n(data,"targetCellId");
        if(cell<=0 || cell!=n(data,"cellId") || n(data,"fromCellId")<=0 || n(data,"fromCellId")==cell)return;
        var at=store.config(game,ResourceKind.CELL,cell);
        if(tag(at,"HELL")) {
            var release=held(game,player,HELL);
            if(inProgress(release) && lowest(game,player))
                evidence(game,player,release,Map.of("targetCellId",cell,"equivalentPrestige",roster.equivalentPrestige(game,player)));
        }
        if(tag(at,"OLD_CASTLE")) {
            var castle=held(game,player,CASTLE);
            if(inProgress(castle) && hasActivePartner(game,player))evidence(game,player,castle,Map.of("targetCellId",cell));
        }
    }

    private boolean hasActivePartner(long game,long player) {
        return PartnerSnapshot.load(store,identity,game,player,Set.of()).members().stream().anyMatch(m->m.identity().partner());
    }
    private static final int CASTLE_DELTA=-3;
    public int investigationDelta(long game,long player,long cellId) {
        return tag(store.config(game,ResourceKind.CELL,cellId),"OLD_CASTLE") && states.row(game,player,"QUEST_OLD_CASTLE","CELL:"+cellId)!=null?CASTLE_DELTA:0;
    }
    public Map<Long,Integer> castleDiscounts(long game,long player){
        var result=new LinkedHashMap<Long,Integer>();
        for(var row:store.rows("""
                SELECT c.cell_id FROM game_runtime_effect e JOIN game_cell_runtime c ON c.game_id=e.game_id
                    AND e.source_key=CONCAT('QUEST_OLD_CASTLE:CELL:',c.cell_id)
                WHERE e.game_id=? AND e.player_id=? AND e.source_code='QUEST_OLD_CASTLE' AND e.status='ACTIVE'
                """,game,player)){
            long cell=n(row,"cell_id");
            if(tag(store.config(game,ResourceKind.CELL,cell),"OLD_CASTLE"))result.put(cell,CASTLE_DELTA);
        }
        return result;
    }

    private void evidence(long game,long player,Map<String,Object> instance,Map<String,Object> details) {
        long id=n(instance,"id"), questId=n(instance,"quest_id");
        var config=store.admitted(game,ResourceKind.QUEST,questId);
        verify(config);
        var proof=new LinkedHashMap<>(details);
        proof.put("questId",questId); proof.put("playerQuestId",id); proof.put("source","PARTNER_QUEST");
        facts.event(game,player,eventType(config),"PLAYER_QUEST",id,"QUEST",questId,"SUCCESS","QUEST_PROGRESS",1,proof);
    }

    public void fact(long game,long player,String event,Map<String,Object> data) {
        switch(event) {
            case "ARRIVE_CELL" -> arrival(game,player,data);
            case "CHECK_RESOLVED" -> {
                if(!"V2_QUEST".equals(s(data,"source")) || n(data,"playerQuestId")<=0)return;
                var q=store.optional(HELD+" AND p.id=?",game,player,n(data,"playerQuestId"));
                if(inProgress(q) && CONTESTS.contains(s(q,"quest_code"))) {
                    var result=contests.finalResult(game,player,q,n(data,"checkId"));
                    if(result!=null)evidence(game,player,q,result);
                }
            }
            case "QUEST_COMPLETED" -> completed(game,player,data);
        }
    }

    private void completed(long game,long player,Map<String,Object> data) {
        long id=n(data,"playerQuestId"), questId=n(data,"questId");
        String code=s(data,"questCode");
        if(id<=0 || questId<=0 || code==null)return;
        var solo=held(game,player,SOLO);
        if(!CODES.contains(code) && !inProgress(solo))return;
        var q=store.one("SELECT * FROM player_quest WHERE id=? AND player_id=? AND game_id=? AND quest_id=? AND status='COMPLETED'",
                id,player,game,questId);
        var config=store.admitted(game,ResourceKind.QUEST,questId);
        var frozen=quests.submissionSnapshot(game,player,q);
        if(!code.equals(s(config,"quest_code")) || !code.equals(s(frozen,"questCode")))throw unavailable("提交任务与达标快照不符");
        if(CODES.contains(code))verify(config);
        var proof=store.one("SELECT metadata,event_type FROM game_event_log WHERE id=? AND game_id=? AND player_id=?",n(frozen,"evidenceEventId"),game,player);
        var meta=object(proof.get("metadata"));
        if(CODES.contains(code) && (!eventType(config).equals(s(proof,"event_type")) || n(meta,"playerQuestId")!=id))
            throw unavailable("任务达标事实不匹配");
        // 每次提交仅消费一次；同一配置重新接取以新实例为准。
        String key="INSTANCE:"+id;
        if(Boolean.TRUE.equals(frozen.get("partnerQuestPaid")))return;
        frozen.put("partnerQuestPaid",true);
        store.changed("UPDATE game_quest_runtime SET settlement_json=? WHERE game_id=? AND player_quest_id=?",json(frozen),game,id);
        boolean suppressed=Boolean.TRUE.equals(data.get("rewardSuppressed")) || Boolean.TRUE.equals(frozen.get("rewardSuppressed"));
        boolean doubled=inProgress(solo) && "PUBLIC".equals(s(config,"quest_pool_type")) && !hasActivePartner(game,player);
        if(doubled) {
            evidence(game,player,solo,Map.of("completedPlayerQuestId",id));
            if(!suppressed)rewards.repeatOrdinary(game,player,frozen,n(solo,"id"));
        }
        if(suppressed)return;
        switch(code) {
            case HELL -> {
                states.save(game,player,RELEASE,key,Map.of("playerQuestId",id,"questId",questId),null);
                facts.event(game,player,"QUEST_RELEASE_GRANTED","PLAYER_QUEST",id,"QUEST",questId,"SUCCESS","FREE_RELEASE",1,data);
            }
            case CASTLE -> {
                long target=n(meta,"targetCellId");
                int previous=investigationDelta(game,player,target);
                states.save(game,player,"QUEST_OLD_CASTLE","CELL:"+target,Map.of("playerQuestId",id),null);
                var cell=store.config(game,ResourceKind.CELL,target);
                if(tag(cell,"OLD_CASTLE"))facts.investigationDiscount(game,player,id,code,cell,previous,CASTLE_DELTA);
            }
            case BALL, RODEO, PAY -> rewards.contestOrPayment(game,player,config,id,meta,doubled);
            case ALICORN, SIX -> {
                var winner=new GamePlayer(); winner.setId(player); winner.setUserId(n(store.player(game,player),"user_id"));
                if(settlement.finishGameImmediately(game,winner,null,s(config,"quest_name"))==null)throw unavailable("对局已结束");
            }
        }
    }

    public int recruitPrestige(long game,long player,long partnerId,int cost) {
        if(cost<=0 || held(game,player,ALICORN)==null)return cost;
        var config=store.admitted(game,ResourceKind.PARTNER,partnerId);
        return ALICORNS.contains(s(config,"partner_code"))?Math.max(0,cost-3):cost;
    }

    public void applyMagic(long game,long player,Map<Long,Map<String,Object>> members) {
        if(!members.isEmpty() && held(game,player,MAGIC)!=null)
            for(var row:members.values())addMagic(row,2);
    }
    private static void addMagic(Map<String,Object> row,int delta) {
        if(row!=null && AttributeCalculator.provides(row.get("attr_magic")))
            row.put("attr_magic",Math.addExact(Integer.parseInt(row.get("attr_magic").toString()),delta));
    }

    private int panelSum(long game,long player,PartnerSnapshot snapshot) {
        var panels=new LinkedHashMap<Long,Map<String,Object>>();
        for(var member:snapshot.members())if(member.identity().attributes()) {
            var raw=store.config(game,ResourceKind.PARTNER_ATTRIBUTE,n(member.owned(),"partner_id"));
            panels.put(member.instance(),new LinkedHashMap<>(raw));
        }
        // 与成员层相同，横杠不能补成 2；不把装备、角色或团队最高值重复计入各成员。
        snapshot.applyTeamAttributes(panels);
        var input=Map.<String,Object>of("_partnerSnapshot",snapshot,"turn",n(store.clock(game,player),"personal_turn_no"));
        for(var change:skills.dispatch(SkillContext.of(game,player,SkillContext.Timing.MEMBER_ATTRIBUTES,input))) {
            var values=change.values();
            if("CHARACTER".equals(s(values,"memberType")))continue;
            var panel=panels.get(n(values,"memberId"));
            if(panel==null)throw unavailable("自身魔法修正指向非生效成员");
            if(values.get("deltas")!=null)addMagic(panel,Math.toIntExact(n(object(values.get("deltas")),"magic")));
            if(values.get("set")!=null && object(values.get("set")).get("magic") instanceof Number magic)
                panel.put("attr_magic",magic.intValue());
        }
        applyMagic(game,player,panels);
        return panels.values().stream().map(m->m.get("attr_magic")).filter(AttributeCalculator::provides)
                .mapToInt(v->Integer.parseInt(v.toString())).sum();
    }

    private Map<String,Object> progress(long game,long player,String code) {
        var snapshot=PartnerSnapshot.load(store,identity,game,player,Set.of());
        var partners=snapshot.members().stream().filter(m->m.identity().partner()).toList();
        return switch(code) {
            case ALICORN -> {
                long count=partners.stream().filter(m->ALICORNS.contains(m.code())).count();
                yield Map.of("activeAlicorns",count,"met",count>=3);
            }
            case MAGIC -> {
                int total=panelSum(game,player,snapshot);
                yield Map.of("magicSum",total,"met",total>=18);
            }
            case SIX -> {
                int score=roster.equivalentPrestige(game,player);
                yield Map.of("activePartners",partners.size(),"equivalentPrestige",score,"met",partners.size()>=6 && score>20);
            }
            default -> throw unavailable("该任务不能通过伙伴状态核验");
        };
    }

    public void start(long game,long player) {
        for(var q:held(game,player)) {
            String code=s(q,"quest_code");
            if(!inProgress(q) || !STATE.contains(code))continue;
            var proof=progress(game,player,code);
            if(Boolean.TRUE.equals(proof.get("met")))evidence(game,player,q,proof);
        }
    }

    public String reason(long game,long player,String action) {
        if(EXCHANGE.equals(action)) {
            if(!inProgress(held(game,player,MARKET)))return "没有进行中的物有所值任务";
            return tag(store.config(game,ResourceKind.CELL,n(store.player(game,player),"current_cell_id")),RULES.get(MARKET).tag())
                    ?null:"未到达彩虹瀑布镇";
        }
        if(VERIFY.equals(action)) {
            for(var q:held(game,player)) {
                String code=s(q,"quest_code");
                if(inProgress(q) && STATE.contains(code) && Boolean.TRUE.equals(progress(game,player,code).get("met")))return null;
            }
            return "当前没有达到条件的伙伴状态任务";
        }
        return "非本组任务行动";
    }

    public Map<String,Object> execute(long game,long player,String action,Map<String,Object> payload) {
        long instance=id(payload,"questInstanceId");
        var q=quests.held(game,player,instance);
        if(!inProgress(q))throw unavailable("任务已达标或已离栏");
        var config=store.admitted(game,ResourceKind.QUEST,n(q,"quest_id"));
        verify(config);
        quests.validateLocation(game,player,q);
        String code=s(config,"quest_code");
        Map<String,Object> proof;
        if(EXCHANGE.equals(action) && MARKET.equals(code))proof=exchange.perform(game,player,payload);
        else if(VERIFY.equals(action) && STATE.contains(code)) {
            if(!payload.keySet().equals(Set.of("questInstanceId")))throw unavailable("状态核验只接受任务实例");
            proof=progress(game,player,code);
            if(!Boolean.TRUE.equals(proof.get("met")))throw unavailable("尚未达到伙伴任务条件");
        } else throw unavailable("任务与行动不匹配");
        evidence(game,player,q,proof);
        return Map.of("questInstanceId",instance,"questCode",code,"evidence",proof);
    }

    public int fullCheckCost(long game,long player,Map<String,Object> instance,String attribute) {
        return contests.cost(game,player,instance,attribute);
    }
    public void validateAttempt(long game,long player,Map<String,Object> instance,String attribute) {
        contests.validateAttempt(game,player,instance,attribute);
    }
    public boolean continuingContest(long game,long player) {
        var cell=store.config(game,ResourceKind.CELL,n(store.player(game,player),"current_cell_id"));
        return held(game,player).stream().anyMatch(q->inProgress(q) && CONTESTS.contains(s(q,"quest_code"))
                && tag(cell,RULES.get(s(q,"quest_code")).tag()) && !contests.attempts(game,player,q).isEmpty());
    }
    public PendingHandling resolve(PendingRequest request) { return rewards.resolve(request); }

    public Map<String,Object> view(long game,long player) {
        var list=new ArrayList<Map<String,Object>>();
        for(var q:held(game,player)) {
            String code=s(q,"quest_code");
            if(!CODES.contains(code))continue;
            var entry=new LinkedHashMap<String,Object>();
            entry.put("questCode",code); entry.put("questId",n(q,"quest_id")); entry.put("questInstanceId",n(q,"id"));
            entry.put("slotFree",slotFree(q)); entry.put("status",s(q,"status")); entry.put("progress",n(q,"progress"));
            if(STATE.contains(code))entry.put("condition",progress(game,player,code));
            if(CONTESTS.contains(code))entry.put("attempts",contests.attempts(game,player,q));
            if(MARKET.equals(code) && inProgress(q) && reason(game,player,EXCHANGE)==null)
                entry.put("exchangeOptions",exchange.options(game,player));
            list.add(entry);
        }
        return Map.of("reviewStatus","UNREVIEWED_LOCAL","held",list,"freeRelease",hasFreeRelease(game,player));
    }
}
