package com.ariaplume.es.game.engine.pending;
import java.util.*;
import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import static com.ariaplume.es.game.engine.EngineStore.*;
public final class PendingPolicy {
    public static boolean paperQuest(Map<String,Object> head){return head!=null && ("PAPER_PEN".equals(s(head,"source_type")) || "QUEST".equals(s(head,"kind")) && "THEFT_TRANSFER".equals(s(head,"source_type")));}
    private PendingPolicy(){}
    public static final Set<String> ORGANIZE_ACTIONS=Set.of("EQUIP_ITEM","UNEQUIP_ITEM","DISCARD_ITEM","ABANDON_QUEST","DISMISS_PARTNER");
    public record Block(String code,String text,ErrorCode error){public BusinessException exception(){return new BusinessException(error,text);}}
    private static Block blocked(String text){return new Block("PENDING_ACTION_BLOCKED",text,ErrorCode.GAME_PHASE_BLOCKED);}
    public static boolean canAbandon(String kind){return Set.of("ITEM","PARTNER","OPTIONAL","TELESCOPE","STAFF_START","TRAILER_START","STORYBOOK_TRIGGER","QUEST","THEFT_SELECTION","THEFT_PENALTY","TOKEN_CHOICE").contains(kind);}
    public static Block paperCapacity(Map<String,Object> head,boolean capacity,String action,boolean abandon){
        return head!=null && paperQuest(head) && !capacity && !("RESOLVE_TURN_START_EFFECT".equals(action) && abandon)
                ? new Block("QUEST_CAPACITY_FULL","纸笔任务栏满时只能放弃待领取任务",ErrorCode.GAME_REWARD_CAPACITY):null;
    }
    public static boolean passiveOrganization(Map<String,Object> head){return head!=null && "FORCED_ORGANIZE".equals(s(head,"kind")) && Set.of("MACHINE_PASSIVE_LOSS","PARTNER_CAPACITY_LOSS").contains(s(head,"source_type"));}

    // 查询与锁内提交共用；投骰仅协调互斥，不进入待办队列。
    public static Block action(Map<String,Object> state,Map<String,Object> head,long player,String action,
                               boolean waitingRoll,boolean pendingSkill,boolean outOfTurnAllowed,boolean questCapacity){
        boolean resolve=Set.of("RESOLVE_TURN_START_EFFECT","RECRUIT_PARTNER","RECRUIT_PARTNER_FROM_OFFER").contains(action);
        if(head!=null){
            String kind=s(head,"kind"),source=s(head,"source_type");
            boolean passive=passiveOrganization(head);
            if("TOKEN_CHOICE".equals(kind) && !"RESOLVE_TURN_START_EFFECT".equals(action))return blocked("请先处理信物独占选择");
            if("THEFT_PENALTY".equals(kind) && !"RESOLVE_TURN_START_EFFECT".equals(action))return blocked("请先选择是否免除偷窃处罚");
            if(n(head,"player_id")!=player)return blocked("等待其他玩家处理队首");
            if(Set.of("CHARACTER_START","FORCED_ORGANIZE").contains(kind) && ((!passive && n(state,"current_player_id")!=player) || s(state,"paused_reason")!=null))return blocked("强制待办当前不可处理");
            if("CHARACTER_START".equals(kind) && !"RESOLVE_TURN_START_EFFECT".equals(action)
                    || "FORCED_ORGANIZE".equals(kind) && !Set.of("RESOLVE_TURN_START_EFFECT","DISCARD_ITEM").contains(action))return blocked("请先完成强制角色待办");
            if(paperQuest(head) && !questCapacity && !"RESOLVE_TURN_START_EFFECT".equals(action))return new Block("QUEST_CAPACITY_FULL","纸笔任务栏满时只能放弃待领取任务",ErrorCode.GAME_REWARD_CAPACITY);
            if(!resolve && !pendingSkill && !ORGANIZE_ACTIONS.contains(action))return blocked("请先执行队首待办或合法整理");
            if(!resolve && n(state,"current_player_id")!=player && !passive)return blocked("非自己的回合不能整理道具");
            if(Set.of("RECRUIT_PARTNER","RECRUIT_PARTNER_FROM_OFFER").contains(action) && !"PARTNER".equals(kind))return new Block("NOT_PARTNER_REWARD","队首不是伙伴候选",ErrorCode.ACTION_NOT_AVAILABLE);
        }else if((n(state,"current_player_id")!=player && !outOfTurnAllowed) || (!"MIDDLE".equals(s(state,"phase")) && !(waitingRoll && pendingSkill && "START".equals(s(state,"phase")))) || s(state,"paused_reason")!=null)return blocked("服务端正在处理回合阶段或尚未轮到你");
        if(waitingRoll && !pendingSkill)return new Block("CHECK_ROLL_PENDING","先完成待掷骰判定",ErrorCode.CHECK_ROLL_PENDING);
        return null;
    }

    public static Block dismissal(Map<String,Object> state,Map<String,Object> head,long player,boolean running,boolean pending){
        if(!running)return new Block("GAME_NOT_RUNNING","对局已结束",ErrorCode.ACTION_NOT_AVAILABLE);
        if(n(state,"current_player_id")!=player)return new Block("NOT_CURRENT_PLAYER","只可在本人回合遣散伙伴",ErrorCode.GAME_PHASE_BLOCKED);
        if(s(state,"paused_reason")!=null)return new Block("GAME_PAUSED","对局暂停，等待重连",ErrorCode.GAME_PHASE_BLOCKED);
        if(head!=null && Set.of("CHARACTER_START","FORCED_ORGANIZE","THEFT_PENALTY","TOKEN_CHOICE").contains(s(head,"kind")))return new Block("CHARACTER_FORCED_PENDING","请先完成强制待办或独占选择",ErrorCode.GAME_PHASE_BLOCKED);
        if(head!=null && n(head,"player_id")!=player)return new Block("REWARD_OWNED_BY_OTHER","等待其他玩家处理队首",ErrorCode.GAME_PHASE_BLOCKED);
        if(head==null && !"MIDDLE".equals(s(state,"phase")))return new Block("PHASE_BLOCKED","服务端正在处理回合阶段",ErrorCode.GAME_PHASE_BLOCKED);
        if(pending)return new Block("CHECK_ROLL_PENDING","先完成待掷骰判定",ErrorCode.CHECK_ROLL_PENDING);
        return null;
    }
}
