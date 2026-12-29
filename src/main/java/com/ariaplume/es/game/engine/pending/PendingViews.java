package com.ariaplume.es.game.engine.pending;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.action.PartnerRosterService;
import com.ariaplume.es.game.engine.reward.EngineItemChoices;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;
@Service
public class PendingViews {
    @org.springframework.beans.factory.annotation.Autowired private PendingOptionDisplay options;
    @org.springframework.beans.factory.annotation.Autowired private com.ariaplume.es.game.engine.partner.PartnerTeam team;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.partner.PartnerRecruitmentRules recruitmentRules;
    @org.springframework.beans.factory.annotation.Autowired private EngineStore store;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private PendingService rewards;
    @org.springframework.beans.factory.annotation.Autowired private EngineInventory inventory;
    @org.springframework.beans.factory.annotation.Autowired private PendingEffects pendingEffects;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private PartnerRosterService roster;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private EngineItemChoices itemChoices;
    public Map<String,Object> view(long gameId,long viewer) {
        var head=rewards.head(gameId);if(head==null)return null;
        var view=new LinkedHashMap<String,Object>();view.put("rewardId",n(head,"id"));view.put("playerId",n(head,"player_id"));view.put("kind",s(head,"kind"));view.put("sourceType",s(head,"source_type"));
        if(n(head,"player_id")==viewer && head.get("draw_summary_json")!=null)view.put("drawResult",object(head.get("draw_summary_json")));
        boolean authority=n(head,"player_id")==viewer;String kind=s(head,"kind");String capacityReason=authority?inventory.unavailable(gameId,viewer,kind):null;
        String reason=!authority?"等待队首所属玩家处理":capacityReason;
        boolean replacement="PARTNER".equals(kind) && !"THEFT_TRANSFER".equals(s(head,"source_type")) && objects(head.get("candidates_json")).stream().allMatch(c->!team.canReceive(gameId,n(head,"player_id"),n(c,"partnerId"),null));
        if(authority && replacement && n(store.player(gameId,viewer),"current_social_points")>=2)reason=null;
        var actualCandidates=objects(head.get("candidates_json"));
        if(authority && "PARTNER".equals(kind) && actualCandidates.stream().anyMatch(c->rewards.candidateCapacityReason(gameId,head,c)==null))reason=null;
        if(authority && "ITEM".equals(kind) && actualCandidates.stream().anyMatch(c->rewards.candidateCapacityReason(gameId,head,c)==null))reason=null;
        if(authority && actualCandidates.stream().noneMatch(c->rewards.candidateExecutionReason(gameId,head,c)==null))reason=actualCandidates.stream().map(c->rewards.candidateExecutionReason(gameId,head,c)).filter(Objects::nonNull).findFirst().orElse("没有可执行候选");
        if(authority && "FORCED_TARGET".equals(kind) && pendingEffects.legalForcedCandidates(gameId,head).isEmpty())reason="当前没有合法目标，由系统记录跳过后继续";
        boolean running="RUNNING".equals(s(store.one("SELECT status FROM game_session WHERE id=?",gameId),"status"));
        boolean pending=!store.rows("SELECT id FROM pending_game_check WHERE game_id=? AND player_id=? AND status='WAITING_ROLL'",gameId,n(head,"player_id")).isEmpty();
        var state=store.state(gameId);
        EngineAdmission.partnerRecruitment(state);
        var timing=authority?PendingPolicy.action(state,head,viewer,"RESOLVE_TURN_START_EFFECT",pending,false,false,true):null;
        if(!running)reason="对局已结束";else if(pending)reason="先完成待掷骰判定";
        else if(timing!=null)reason=timing.text();
        view.put("canResolve",authority);view.put("hasAuthority",authority);view.put("capacitySatisfied",authority?actualCandidates.stream().anyMatch(c->rewards.candidateCapacityReason(gameId,head,c)==null):null);view.put("requiresReplacement",replacement);
        view.put("canExecute",authority && reason==null);view.put("executeUnavailableReason",reason);view.put("unavailableReason",reason);
        boolean abandon=authority && running && !pending && timing==null && rewards.canAbandon(kind);view.put("canAbandon",abandon);
        view.put("abandonUnavailableReason",abandon?null:!authority?"无权处理他人的队首":!rewards.canAbandon(kind)?"强制待办不能放弃":reason);
        if(Set.of("CHARACTER_START","FORCED_ORGANIZE").contains(kind)){
            view.put("reasonCode","CHARACTER_START".equals(kind)?"BRIAN_ATTRIBUTE_REQUIRED":"LOAD_CAPACITY_EXCEEDED");
            view.put("heldCount",inventory.itemCount(gameId,n(head,"player_id")));view.put("loadCapacity",inventory.capacity(gameId,n(head,"player_id")));
            view.put("needsOrganization","FORCED_ORGANIZE".equals(kind));
            view.put("organizationSocialCost",0);view.put("organizationOutOfTurn",PendingPolicy.passiveOrganization(head));
            view.put("partnerSlotsUsed",team.current(gameId,n(head,"player_id")).used());view.put("partnerCapacity",team.current(gameId,n(head,"player_id")).capacity());
        }
        if(n(head,"player_id")==viewer) {
            var candidates=new ArrayList<Map<String,Object>>();
            for(var candidate:objects(head.get("candidates_json"))) {
                var data=new LinkedHashMap<String,Object>(itemChoices.display(gameId,viewer,kind,candidate));
                String candidateReason=rewards.candidateExecutionReason(gameId,head,candidate);data.put("canExecute",candidateReason==null);data.put("executeUnavailableReason",candidateReason);data.put("capacitySatisfied",rewards.candidateCapacityReason(gameId,head,candidate)==null);
                if(Set.of("ITEM","PARTNER").contains(s(head,"kind"))) {
                    ResourceKind resourceKind="ITEM".equals(s(head,"kind"))?ResourceKind.ITEM:ResourceKind.PARTNER;
                    data.put("configuration",store.admitted(gameId,resourceKind,n(candidate,resourceKind==ResourceKind.ITEM?"itemId":"partnerId")));
                    if(resourceKind==ResourceKind.PARTNER) {
                        long partner=n(candidate,"partnerId");data.put("attributes",store.config(gameId,ResourceKind.PARTNER_ATTRIBUTE,partner));
                        data.put("skills",store.configs(gameId,ResourceKind.PARTNER_SKILL,false).stream().filter(r->n(r,"partner_id")==partner && n(r,"enabled")==1).toList());
                        data.put("recruitConditions","THEFT_TRANSFER".equals(s(head,"source_type"))?List.of():recruitmentRules.recruitOptions(gameId,viewer,head,candidate,running,pending));
                    }
                } else {data.remove("effectPayload");if("FORCED_TARGET".equals(kind))data.put("eligible",pendingEffects.forcedTargetValid(gameId,head,candidate));}
                if(!running || pending || timing!=null){data.put("canExecute",false);data.put("executeUnavailableReason",reason);}
                options.decorate(gameId,viewer,head,data);
                candidates.add(data);
            }
            view.put("candidates",candidates);
        } else view.put("candidates",List.of());
        return view;
    }
}
