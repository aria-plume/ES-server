package com.ariaplume.es.game.engine.review.investigation;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.check.*;
import com.ariaplume.es.game.engine.pending.*;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.review.ReviewModule;
import com.ariaplume.es.game.engine.review.partnerquests.PartnerQuestReviewService;
import com.ariaplume.es.game.vo.CheckLogVO;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import com.ariaplume.es.rule.check.vo.PendingCheckVO;
import com.ariaplume.es.game.publicoperation.GamePublicOperations;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 本地未审核：这里只负责调查业务，进行中判定、确认、重投和版本都归原引擎。
@Service
public class InvestigationReviewService implements ReviewModule {
    @org.springframework.beans.factory.annotation.Autowired @Lazy private TreasureQuests treasureQuests;
    @org.springframework.beans.factory.annotation.Autowired @Lazy private com.ariaplume.es.game.engine.review.journey.JourneyQuests journeys;
    private static final String ACTION = "INVESTIGATE";
    private static final String BUSINESS = "INVESTIGATION";
    private static final List<String> ATTRIBUTES = List.of("STRENGTH","SPEED","SOCIAL","CHARM","MAGIC","MIND");
    private final EngineStore store;
    private final EngineChecks checks;
    private final EngineServerDice dice;
    private final EngineFacts facts;
    private final InvestigationCards cards;
    private final InvestigationPartners partners;
    private final PartnerQuestReviewService quests;
    private final GamePublicOperations operations;

    public InvestigationReviewService(EngineStore store, @Lazy EngineChecks checks, @Lazy EngineServerDice dice,
                                      @Lazy EngineFacts facts, InvestigationCards cards, InvestigationPartners partners,
                                      @Lazy PartnerQuestReviewService quests, @Lazy GamePublicOperations operations) {
        this.store=store;
        this.checks=checks;
        this.dice=dice;
        this.facts=facts;
        this.cards=cards;
        this.partners=partners;
        this.quests=quests;
        this.operations=operations;
    }

    public static boolean admit(ResourceKind kind, Map<String,Object> config) {
        if (config.get("enabled") instanceof Number enabled && enabled.intValue()!=1) return false;
        if (kind==ResourceKind.INVESTIGATION)
            return "FORMAL_INVESTIGATION_POINT".equals(s(config,"point_code"))
                    && BUSINESS.equals(s(config,"required_cell_tag")) && "FULL".equals(s(config,"social_cost_mode"))
                    && n(config,"difficulty")>0;
        return kind==ResourceKind.TREASURE && InvestigationCards.admit(config);
    }

    @Override public String key() {return "investigation";}
    @Override public Set<String> actions() {return Set.of(ACTION);}

    private record Rule(long point, long cell, int difficulty, int cost, int before, int questDelta,
                        boolean royal, boolean shining, boolean guard) {
        Map<String,Object> details() {
            return Map.of("pointId",point,"cellId",cell,"investigationDifficulty",difficulty,
                    "socialBefore",before,"questDelta",questDelta,"royal",royal,"shining",shining,"guard",guard);
        }
    }

    private Rule rule(long game,long player,boolean charge) {
        var p=store.player(game,player);
        long cellId=n(p,"current_cell_id");
        var cell=store.config(game,ResourceKind.CELL,cellId);
        if (!tag(cell,BUSINESS) && !tag(cell,"ROYAL_CITY")) throw unavailable("当前位置不是调查点");
        var team=partners.team(game,player);
        boolean royal=tag(cell,"ROYAL_CITY") && team.bondMember("BON_BON");
        var point=store.configs(game,ResourceKind.INVESTIGATION,true).stream()
                .filter(r->admit(ResourceKind.INVESTIGATION,r) && (royal || tag(cell,s(r,"required_cell_tag"))))
                .findFirst().orElseThrow(()->unavailable("当前位置没有已准入的调查规则"));
        var runtime=store.one("SELECT investigation_available FROM game_cell_runtime WHERE game_id=? AND cell_id=?",game,cellId);
        if (!royal && n(runtime,"investigation_available")!=1) throw unavailable("此格已完成调查");
        boolean shining=team.bondMember("SHINING_ARMOR");
        boolean guard=team.paired("FLASH_SENTRY","SHINING_ARMOR");
        int delta=quests.investigationDelta(game,player,cellId)+journeys.investigationDelta(game,player,cellId);
        int difficulty=Math.toIntExact(n(point,"difficulty"))+delta-(royal?1:0)-(shining?2:0);
        int before=Math.toIntExact(n(p,"current_social_points"));
        // 确认时已支付过费用，不可重跑满社交门槛或按后续重掷余额重定价。
        int cost=guard?2:charge?EngineSocialCosts.fullCheckCost(store,game,player):0;
        if (charge && (cost<=0 || cost>before)) throw unavailable("社交点不足");
        return new Rule(n(point,"id"),cellId,difficulty,cost,before,delta,royal,shining,guard);
    }

    @Override public String reason(long game,long player,String action) {
        if (!ACTION.equals(action)) return "未知调查行动";
        try {rule(game,player,true);return null;}
        catch (BusinessException invalid) {return invalid.getMessage();}
    }

    @Override public Map<String,Object> view(long game,long player) {
        try {
            Rule rule=rule(game,player,true);
            return Map.of("actionType",ACTION,"pointId",rule.point(),"cellId",rule.cell(),"socialCost",rule.cost(),
                    "baseDifficulty",rule.difficulty(),"attributeTypes",ATTRIBUTES,"diceProtocol",EngineServerDice.PROTOCOL);
        } catch (BusinessException invalid) {
            return Map.of("actionType",ACTION,"unavailableReason",invalid.getMessage());
        }
    }

    @Override public Map<String,Object> execute(long game,long player,String action,Map<String,Object> payload) {
        if (!ACTION.equals(action) || !Set.of("attributeType","diceProtocol").containsAll(payload.keySet())
                || !(payload.get("attributeType") instanceof String attribute) || !ATTRIBUTES.contains(attribute)
                || !EngineServerDice.PROTOCOL.equals(payload.getOrDefault("diceProtocol",EngineServerDice.PROTOCOL)))
            throw new BusinessException(ErrorCode.PARAM_INVALID,"只能选择调查属性，骰点和结果由服务端裁决");
        Rule rule=rule(game,player,true);
        facts.resource(game,player,"SOCIAL",-rule.cost(),"INVESTIGATION_COST",rule.details());
        var check=checks.prepare(game,player,BUSINESS,rule.point(),null,null,ACTION,BUSINESS,attribute,
                rule.difficulty(),rule.cost(),rule.details());
        // ReviewModule 在公共层不重复 begin，省略协议也必须使用服务端出点。
        dice.begin(check);
        return Map.of("checkId",check.getId(),"pendingCheck",new PendingCheckVO(check),"state","CHECK_PENDING");
    }

    public boolean valid(PendingGameCheck check) {
        if (!ACTION.equals(check.getActionType()) || !BUSINESS.equals(check.getTriggerType())
                || !BUSINESS.equals(check.getBusinessType()) || !"V2_INVESTIGATION".equals(check.getSourceType())
                || !ATTRIBUTES.contains(check.getAttributeType()) || !EngineServerDice.enabled(check)) return false;
        var snapshot=object(check.getPreparationJson());
        Rule rule;
        try {rule=rule(check.getGameId(),check.getPlayerId(),false);}
        catch (BusinessException invalid) {return false;}
        long cost=rule.guard()?2:n(snapshot,"socialBefore");
        return cost>0 && cost<=n(snapshot,"socialBefore") && check.getSocialCost()==cost
                && rule.point()==check.getBusinessSourceId() && rule.point()==n(snapshot,"pointId")
                && rule.cell()==n(snapshot,"cellId") && rule.questDelta()==n(snapshot,"questDelta")
                && Objects.equals(rule.royal(),snapshot.get("royal")) && Objects.equals(rule.guard(),snapshot.get("guard"))
                && Objects.equals(rule.shining(),snapshot.get("shining"))
                && rule.difficulty()==n(snapshot,"investigationDifficulty")
                && rule.difficulty()==n(snapshot,"baseDifficulty")
                && check.getDifficulty()==rule.difficulty()-n(snapshot,"difficultyReduction")
                    +n(snapshot,"cloudDifficultyModifier")+n(snapshot,"reviewDifficultyModifier");
    }

    public void finish(PendingGameCheck check,CheckLogVO result) {
        if (!"COMPLETED".equals(check.getStatus()) || !BUSINESS.equals(check.getBusinessType())
                || !EngineServerDice.enabled(check) || !Objects.equals(check.getSuccess(),result.getSuccess())
                || !Objects.equals(check.getFinalValue(),result.getFinalValue()))
            throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
        long game=check.getGameId(), player=check.getPlayerId(), point=check.getBusinessSourceId();
        var data=new LinkedHashMap<>(object(check.getPreparationJson()));
        data.remove("serverDice");
        data.put("checkId",check.getId());
        data.put("attributeType",result.getAttributeType());
        data.put("effectiveDice",result.getDice());
        data.put("difficulty",result.getDifficulty());
        data.put("finalValue",result.getFinalValue());
        data.put("success",result.getSuccess());
        // 第三次成功也不抽：在发布进度事实之前冻结本次069状态。
        boolean skipTreasure=treasureQuests.preventInvestigationTreasure(game,player);
        facts.event(game,player,result.getSuccess()?"INVESTIGATION_SUCCESS":"INVESTIGATION_FAILED",
                "INVESTIGATION_POINT",point,"CHECK",check.getId(),result.getSuccess()?"SUCCESS":"FAILURE",
                "FINAL_VALUE",result.getFinalValue(),data);
        if (!result.getSuccess()) return;
        if (skipTreasure || cards.draw(game,player,BUSINESS,check.getId(),3)>0) {
            // 皇城已关闭时，糖糖只为本人绕过限制，不给其他玩家重新开格。
            int updated=store.jdbc().update("UPDATE game_cell_runtime SET investigation_available=0 "+
                    "WHERE game_id=? AND cell_id=? AND investigation_available=1",game,check.getQuestPointCellId());
            if (updated!=1 && !Boolean.TRUE.equals(data.get("royal"))) throw new BusinessException(ErrorCode.CHECK_STATE_CONFLICT);
        }
    }

    @Override public void start(long game,long player) {partners.start(game,player);}
    @Override public void fact(long game,long player,String event,Map<String,Object> metadata) {
        partners.fact(game,player,event,metadata);
    }

    public PendingHandling resolve(PendingRequest request) {
        if (!"OPTIONAL".equals(request.kind())) throw new BusinessException(ErrorCode.GAME_REWARD_NOT_HEAD);
        switch (request.source()) {
            case BUSINESS,"CADANCE_TREASURE" -> cards.resolve(request);
            case "THORAX_REPLACE" -> partners.replace(request);
            case "ROCKHOOF_SWAP" -> partners.swap(request);
            default -> throw new BusinessException(ErrorCode.GAME_REWARD_NOT_HEAD);
        }
        return new PendingHandling(null,new PendingResult(request.abandon()?"ABANDONED":"CLAIMED",true,null,null),
                List.of(()->{
                    operations.reward(request.game(),request.player(),request.id(),request.kind(),
                            request.abandon()?null:request.card(),request.abandon(),null);
                    facts.event(request.game(),request.player(),request.abandon()?"REWARD_ABANDONED":"REWARD_CLAIMED",
                            "REWARD",request.id(),request.kind(),request.abandon()?null:n(request.card(),"cardId"),
                            "SUCCESS","REWARD_STATUS",null,Map.of("source",request.source()));
                }));
    }

    static BusinessException unavailable(String text) {return new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,text);}
}
