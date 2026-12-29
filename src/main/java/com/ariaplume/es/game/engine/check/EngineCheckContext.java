package com.ariaplume.es.game.engine.check;

import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import com.ariaplume.es.rule.check.entity.PendingGameCheck;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EngineCheckContext {
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.check.CoordinatedChecks coordinated;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.trials.TrialQuests trials;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.review.investigation.InvestigationReviewService investigation;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.theft.EngineTheft theft;
    private final EngineStore store;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.partner.PartnerRecruitment recruitment;
    @org.springframework.beans.factory.annotation.Autowired @org.springframework.context.annotation.Lazy private com.ariaplume.es.game.engine.skill.PartnerSkillHandler partnerSkills;
    private final com.ariaplume.es.game.engine.quest.EngineQuests quests;
    @org.springframework.beans.factory.annotation.Autowired
    private com.ariaplume.es.game.engine.map.EngineForestMoves forest;
    public EngineCheckContext(EngineStore store,com.ariaplume.es.game.engine.quest.EngineQuests quests){this.store=store;this.quests=quests;}
    public String damage(PendingGameCheck c) {
        try{String problem=EngineServerDice.damage(c);if(problem!=null)return problem;}
        catch(RuntimeException invalid){return "BUSINESS_SNAPSHOT_INVALID";}
        boolean forestDirection="FOREST_MOVE".equals(c.getBusinessType());boolean trialDirection="TRIAL_ATTRIBUTE".equals(c.getBusinessType());boolean direction=forestDirection || trialDirection;
        if(c.getExpiresAt()==null)return "PREPARATION_SNAPSHOT_MISSING";
        if(direction){
            if(!"DIRECTION".equals(c.getAttributeType()) || c.getAttributeValue()!=null || c.getModifier()!=null || c.getDifficulty()!=null || (forestDirection?(!"MOVE_ONE_STEP".equals(c.getActionType()) || !"FOREST_MOVE".equals(c.getTriggerType())):(!"QUEST_041_ROLL_ATTRIBUTE".equals(c.getActionType()) || !"TRIAL_ATTRIBUTE".equals(c.getTriggerType()))))return "DIRECTION_SNAPSHOT_INVALID";
            if(c.getDiceOverride()!=null && (c.getDiceOverride()<1 || c.getDiceOverride()>6))return "DIRECTION_SNAPSHOT_INVALID";
        }else if(c.getAttributeType()==null || !Set.of("STRENGTH","SPEED","SOCIAL","CHARM","MAGIC","MIND").contains(c.getAttributeType()) || c.getAttributeValue()==null || c.getModifier()==null || c.getDifficulty()==null)return "PREPARATION_SNAPSHOT_MISSING";
        {
            EngineAdmission.activeDice(store.state(c.getGameId()));
            if(c.getPersonalTurnNo()==null || c.getBusinessType()==null || c.getBusinessSourceId()==null || c.getPreparationJson()==null || c.getAuthorizationRound()==null || c.getAuthorizationRound()<0 || c.getAuthorizationRound()>2)return "BUSINESS_SNAPSHOT_MISSING";
            Map<String,Object> source;
            try{source=object(c.getPreparationJson());}catch(tools.jackson.core.JacksonException | IllegalArgumentException invalid){return "BUSINESS_SNAPSHOT_INVALID";}
            for(String field:List.of("sourceId","cellId","socialCost"))if(!(source.get(field) instanceof Number))return "BUSINESS_SNAPSHOT_INVALID";
            if(c.getSocialCost()==null || c.getSocialCost()<0 || c.getQuestPointCellId()==null || !(source.get("operationId") instanceof String operation) || operation.isBlank())return "BUSINESS_SNAPSHOT_INVALID";
            int round=c.getAuthorizationRound();
            if(c.getFreeRerollUsed()==null || c.getPaidRerollUsed()==null || (round>=1)!=c.getFreeRerollUsed() || (round==2)!=c.getPaidRerollUsed())return "REROLL_STATE_INVALID";
            if(!Set.of("QUEST","WORK","PARTNER_RECRUIT","FOREST_MOVE","STORYBOOK","THEFT","PARTNER_METHOD","PARTNER_SKILL","INVESTIGATION","TRIAL_ATTRIBUTE","QUEST_DUEL").contains(c.getBusinessType()) || !Objects.equals(c.getSourceType(),"V2_"+c.getBusinessType()))return "BUSINESS_SNAPSHOT_INVALID";
            if(forestDirection && (c.getSocialCost()!=0 || !forest.validSnapshot(c,source)))return "DIRECTION_SNAPSHOT_INVALID";
            if("QUEST".equals(c.getBusinessType()) && (c.getQuestId()==null || c.getPlayerQuestId()==null))return "BUSINESS_SNAPSHOT_MISSING";
            if("QUEST".equals(c.getBusinessType()) && c.getQuestId()!=null && com.ariaplume.es.game.engine.resource.EngineAttributeQuestRules.supports(store.config(c.getGameId(),ResourceKind.QUEST,c.getQuestId()))) {
                if(!(source.get("objectiveId") instanceof Number id) || id.longValue()<=0 || !Objects.equals(s(source,"objectiveKey"),"OFFICIAL_QUEST_049:ATTRIBUTE:"+c.getAttributeType()) || !Objects.equals(s(source,"objectiveAttribute"),c.getAttributeType()))return "OBJECTIVE_SNAPSHOT_INVALID";
            }
            if(!"QUEST".equals(c.getBusinessType()) && (c.getQuestId()!=null || c.getPlayerQuestId()!=null))return "BUSINESS_SNAPSHOT_INVALID";
            if("WORK".equals(c.getBusinessType()) && !(source.get("rule") instanceof Map<?,?>))return "BUSINESS_SNAPSHOT_INVALID";
            if("PARTNER_RECRUIT".equals(c.getBusinessType()) && (!Objects.equals(source.get("bands"),List.of(4,6,8)) || !Objects.equals(source.get("counts"),List.of(1,2,3,4))))return "BUSINESS_SNAPSHOT_INVALID";
            if(!Objects.equals(s(source,"businessType"),c.getBusinessType()) || n(source,"sourceId")!=c.getBusinessSourceId() || n(source,"cellId")!=c.getQuestPointCellId() || n(source,"socialCost")!=c.getSocialCost() || s(source,"operationId")==null)return "BUSINESS_SNAPSHOT_INVALID";
        }
        return null;
    }
    // 调用方先持有对局锁；这里的上下文均使用当前读，不把正常到期当成失效。
    public boolean valid(PendingGameCheck c,long version) {
        if(!"WAITING_ROLL".equals(c.getStatus()) || !Objects.equals(c.getStateVersion(),version) || damage(c)!=null)return false;
        if(com.ariaplume.es.game.engine.theft.EngineTheft.owns(c))return theft.valid(c,version);
        long game=c.getGameId();var state=store.one("SELECT * FROM game_engine_state WHERE game_id=? FOR UPDATE",game);
        var session=store.one("SELECT * FROM game_session WHERE id=? FOR UPDATE",game);
        var p=store.optional("SELECT * FROM game_player WHERE game_id=? AND id=? FOR UPDATE",game,c.getPlayerId());
        if(coordinated.owns(c))return p!=null && "RUNNING".equals(s(session,"status")) && coordinated.allowsPhase(c,s(state,"phase")) && s(state,"paused_reason")==null && Objects.equals(c.getTurnSeq(),n(session,"current_turn_seq")) && Objects.equals(c.getQuestPointCellId(),n(p,"current_cell_id")) && Objects.equals(c.getUserId(),n(p,"user_id")) && coordinated.valid(c);
        if(p==null || !"RUNNING".equals(s(session,"status")) || !"MIDDLE".equals(s(state,"phase")) || n(state,"current_player_id")!=c.getPlayerId()
                || !Objects.equals(c.getTurnSeq(),n(session,"current_turn_seq")) || !Objects.equals(c.getQuestPointCellId(),n(p,"current_cell_id")) || !Objects.equals(c.getUserId(),n(p,"user_id")) || !Objects.equals(c.getUserId(),n(session,"current_turn_user_id")))return false;
        EngineAdmission.activeDice(state);
        if(!Objects.equals(c.getPersonalTurnNo(),n(store.one("SELECT * FROM game_player_runtime WHERE game_id=? AND player_id=? FOR UPDATE",game,c.getPlayerId()),"personal_turn_no")))return false;
        if("TRIAL_ATTRIBUTE".equals(c.getBusinessType()) || "V2_QUEST".equals(c.getSourceType()) && com.ariaplume.es.game.engine.review.trials.TrialQuests.supports(s(store.admitted(game,ResourceKind.QUEST,c.getQuestId()),"quest_code")))return trials.valid(c);
        if("FOREST_MOVE".equals(c.getBusinessType()))return forest.contextValid(c);
        if("PARTNER_METHOD".equals(c.getBusinessType()))return "RECRUIT_PARTNER_FROM_OFFER".equals(c.getActionType()) && recruitment.contextValid(c);
        if("PARTNER_SKILL".equals(c.getBusinessType()))return "USE_PARTNER_SKILL".equals(c.getActionType()) && partnerSkills.activeCheckValid(c);
        if("INVESTIGATION".equals(c.getBusinessType()))return investigation.valid(c);
        if("V2_QUEST".equals(c.getSourceType())) {
            {
                if(!"QUEST".equals(c.getBusinessType()) || !Objects.equals(c.getBusinessSourceId(),c.getPlayerQuestId()))return false;
                var config=store.admitted(game,ResourceKind.QUEST,c.getQuestId());
                if(!quests.pendingTargetValid(c))return false;
                if(!Objects.equals(c.getActionType(),"QUEST_"+s(config,"trigger_type")) || !Objects.equals(c.getTriggerType(),s(config,"trigger_type"))
                        || n(config,"difficulty_level")-n(object(c.getPreparationJson()),"difficultyReduction")+n(object(c.getPreparationJson()),"cloudDifficultyModifier")+n(object(c.getPreparationJson()),"reviewDifficultyModifier")!=c.getDifficulty() || !Objects.equals(s(object(c.getPreparationJson()),"questCode"),s(config,"quest_code"))
                        || !Arrays.asList(Objects.toString(config.get("check_attribute_types"),"").split(",")).contains(c.getAttributeType()))return false;
            }
            return !store.rows("SELECT id FROM player_quest WHERE id=? AND game_id=? AND player_id=? AND quest_id=? AND status='IN_PROGRESS' FOR UPDATE",c.getPlayerQuestId(),game,c.getPlayerId(),c.getQuestId()).isEmpty();
        }
        if(c.getQuestId()!=null || c.getPlayerQuestId()!=null)return false;
        var cell=store.config(game,ResourceKind.CELL,n(p,"current_cell_id"));var snapshot=object(c.getPreparationJson());
        if("V2_WORK".equals(c.getSourceType()) && "WORK".equals(c.getBusinessType()) && "WORK".equals(c.getActionType())) {
            var row=store.optional("SELECT config_json FROM game_copy_work WHERE game_id=? AND source_id=? AND admitted=1",game,c.getBusinessSourceId());
            if(row==null || snapshot.get("rule")==null)return false;
            var rule=object(row.get("config_json"));
            return object(snapshot.get("rule")).equals(rule) && (n(rule,"cell_id")==n(p,"current_cell_id") || tag(cell,s(rule,"required_cell_tag")))
                    && n(rule,"difficulty")-n(snapshot,"difficultyReduction")+n(snapshot,"cloudDifficultyModifier")+n(snapshot,"reviewDifficultyModifier")==c.getDifficulty() && n(rule,"social_cost")==c.getSocialCost() && ("ANY".equals(s(rule,"attribute_type")) || Objects.equals(s(rule,"attribute_type"),c.getAttributeType()));
        }
        if("V2_STORYBOOK".equals(c.getSourceType())){
            var opportunity=store.optional("SELECT payload_json FROM game_runtime_effect WHERE game_id=? AND player_id=? AND id=? AND source_code='STORYBOOK_OPPORTUNITY' AND status='ACTIVE'",game,c.getPlayerId(),c.getBusinessSourceId());
            return opportunity!=null && n(object(opportunity.get("payload_json")),"checkId")==c.getId() && "RESOLVE_TURN_START_EFFECT".equals(c.getActionType()) && "MAGIC".equals(c.getAttributeType()) && c.getSocialCost()==0 && c.getDifficulty()==7-n(snapshot,"difficultyReduction")+n(snapshot,"cloudDifficultyModifier")+n(snapshot,"reviewDifficultyModifier");
        }
        return "V2_PARTNER_RECRUIT".equals(c.getSourceType()) && "PARTNER_RECRUIT".equals(c.getBusinessType()) && "DRAW_PARTNER_OFFER".equals(c.getActionType())
                && c.getBusinessSourceId()==n(p,"current_cell_id") && tag(cell,"PARTNER_SUMMON") && "SOCIAL".equals(c.getAttributeType()) && c.getDifficulty()==0 && c.getSocialCost()==2;
    }
}
