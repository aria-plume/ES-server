package com.ariaplume.es.game.engine.quest;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.history.entity.GameEventLog;
import com.ariaplume.es.quest.vo.QuestStayStateVO;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

// 014的资格只响应权威回合边界和真实位移，计数与奖励仍由EngineQuests统一处理。
@Service
public class EngineStayProgress {
    public enum Change { IGNORE, OBSERVED, RESET, COUNT }
    private final EngineStore store;
    public EngineStayProgress(EngineStore store){this.store=store;}
    public void accepted(long game,long player,long instance,long target){
        long turn=n(store.clock(game,player),"personal_turn_no");
        var entry=store.one("SELECT * FROM game_phase_execution WHERE game_id=? AND player_id=? AND personal_turn_no=? AND phase='BEFORE_START' AND effect_code='TURN_ENTRY' AND status='DONE'",game,player,turn);
        var data=new LinkedHashMap<String,Object>();data.put("version",1);data.put("targetCellId",target);data.put("observedPersonalTurn",turn);data.put("entryExecutionId",n(entry,"id"));data.put("entryCellId",n(readProof(entry.get("result_json")),"cellId"));data.put("eligible",false);
        data.put("lastPositionExecutionId",n(store.one("SELECT COALESCE(MAX(id),0) m FROM game_phase_execution WHERE game_id=? AND player_id=? AND phase='EVENT' AND effect_code LIKE 'POSITION:%'",game,player),"m"));
        data.put("lastEndExecutionId",0);data.put("lastEndedTurn",0);data.put("lastProcessedEventId",n(store.one("SELECT accepted_event_id FROM game_quest_runtime WHERE player_quest_id=?",instance),"accepted_event_id"));
        store.changed("UPDATE game_quest_runtime SET stay_state_json=? WHERE game_id=? AND player_quest_id=? AND stay_state_json IS NULL",json(data),game,instance);
    }
    public Map<String,Object> state(long game,Map<String,Object> instance,Map<String,Object> goal){
        var runtime=store.one("SELECT * FROM game_quest_runtime WHERE game_id=? AND player_quest_id=?",game,n(instance,"id"));
        Map<String,Object> data;
        try{if(runtime.get("stay_state_json")==null)throw broken();var parsed=object(runtime.get("stay_state_json"));if(parsed==null)throw broken();data=new LinkedHashMap<>(parsed);}
        catch(tools.jackson.core.JacksonException | IllegalArgumentException invalid){throw broken();}
        for(String key:List.of("version","targetCellId","observedPersonalTurn","entryExecutionId","entryCellId","lastPositionExecutionId","lastEndExecutionId","lastEndedTurn","lastProcessedEventId"))integer(data,key);
        if(n(data,"version")!=1 || n(data,"targetCellId")!=n(goal,"target_cell_id") || n(data,"entryExecutionId")<=0 || n(data,"entryCellId")<=0 || !(data.get("eligible") instanceof Boolean)
                || n(data,"observedPersonalTurn")<n(runtime,"accepted_personal_turn") || n(data,"observedPersonalTurn")>n(store.clock(game,n(instance,"player_id")),"personal_turn_no") || n(data,"lastEndedTurn")>n(data,"observedPersonalTurn"))throw broken();
        var entry=store.optional("SELECT result_json FROM game_phase_execution WHERE id=? AND game_id=? AND player_id=? AND personal_turn_no=? AND phase='BEFORE_START' AND effect_code='TURN_ENTRY' AND status='DONE'",n(data,"entryExecutionId"),game,n(instance,"player_id"),n(data,"observedPersonalTurn"));
        if(entry==null || n(readProof(entry.get("result_json")),"cellId")!=n(data,"entryCellId") || n(data,"lastProcessedEventId")<n(runtime,"accepted_event_id") || n(runtime,"last_counted_turn")>n(data,"lastEndedTurn"))throw broken();
        if((n(data,"lastEndedTurn")==0)!=(n(data,"lastEndExecutionId")==0))throw broken();
        if(n(data,"lastEndExecutionId")>0 && store.optional("SELECT id FROM game_phase_execution WHERE id=? AND game_id=? AND player_id=? AND personal_turn_no=? AND phase='END' AND effect_code='TURN_COMPLETION' AND status='DONE'",n(data,"lastEndExecutionId"),game,n(instance,"player_id"),n(data,"lastEndedTurn"))==null)throw broken();
        if(n(data,"lastPositionExecutionId")>0 && store.optional("SELECT id FROM game_phase_execution WHERE id=? AND game_id=? AND player_id=? AND phase='EVENT' AND effect_code LIKE 'POSITION:%' AND status='DONE'",n(data,"lastPositionExecutionId"),game,n(instance,"player_id"))==null)throw broken();
        return data;
    }
    public Change consume(GameEventLog event,Map<String,Object> instance,Map<String,Object> goal){
        if(!Set.of("TURN_ENTERED","TURN_COMPLETED","ARRIVE_CELL").contains(event.getEventType()) || !"SUCCESS".equals(event.getResultType()))return Change.IGNORE;
        long game=event.getGameId(),player=event.getPlayerId(),id=n(instance,"id");var data=state(game,instance,goal);var meta=object(event.getMetadata());
        if(event.getId()==null || event.getId()<=n(data,"lastProcessedEventId"))return Change.IGNORE;
        long turn=n(meta,"personalTurnNo");if(turn!=n(store.clock(game,player),"personal_turn_no"))return Change.IGNORE;
        var runtime=store.one("SELECT * FROM game_quest_runtime WHERE game_id=? AND player_quest_id=?",game,id);
        if(event.getId()<=n(runtime,"accepted_event_id"))return Change.IGNORE;
        Change change;
        if("ARRIVE_CELL".equals(event.getEventType())) {
            long proofId=n(meta,"positionExecutionId");if(proofId<=n(data,"lastPositionExecutionId"))return Change.IGNORE;
            var proof=proof(event,proofId,"EVENT",null,turn);if(proof==null)return Change.IGNORE;
            long from=n(meta,"fromCellId"),to=n(meta,"targetCellId");
            if(from<=0 || to<=0 || from==to || from!=n(proof,"fromCellId") || to!=n(proof,"targetCellId") || !Objects.equals(s(meta,"source"),s(proof,"source")) || !Objects.equals(event.getObjectId(),to))return Change.IGNORE;
            data.put("lastPositionExecutionId",proofId);boolean departed=from==n(data,"targetCellId");
            if(departed)data.put("eligible",false);
            change=departed?Change.RESET:Change.OBSERVED;
        }else {
            String code="TURN_ENTERED".equals(event.getEventType())?"TURN_ENTRY":"TURN_COMPLETION",phase=code.equals("TURN_ENTRY")?"BEFORE_START":"END";
            long proofId=n(meta,"phaseExecutionId");var proof=proof(event,proofId,phase,code,turn);if(proof==null || !Objects.equals(event.getObjectId(),proofId) || !"TURN_LIFECYCLE".equals(s(meta,"source")) || n(meta,"cellId")!=n(proof,"cellId"))return Change.IGNORE;
            var engine=store.state(game);var session=store.one("SELECT * FROM game_session WHERE id=?",game);
            if(n(engine,"current_player_id")!=player || !phase.equals(s(engine,"phase")) || n(proof,"turnSeq")!=n(session,"current_turn_seq"))return Change.IGNORE;
            if(code.equals("TURN_ENTRY")) {
                if(turn<=n(data,"observedPersonalTurn"))return Change.IGNORE;
                data.put("observedPersonalTurn",turn);data.put("entryExecutionId",proofId);data.put("entryCellId",n(proof,"cellId"));data.put("eligible",turn>n(runtime,"accepted_personal_turn") && n(proof,"cellId")==n(data,"targetCellId"));change=Change.OBSERVED;
            }else {
                if(turn!=n(data,"observedPersonalTurn") || turn<=n(data,"lastEndedTurn") || proofId<=n(data,"lastEndExecutionId") || n(engine,"phase_cursor")!=4)return Change.IGNORE;
                if(!store.rows("SELECT id FROM game_pending_reward WHERE game_id=? AND status='PENDING'",game).isEmpty())throw broken();
                boolean qualifies=Boolean.TRUE.equals(data.get("eligible")) && turn>n(runtime,"accepted_personal_turn") && n(data,"entryCellId")==n(data,"targetCellId") && n(proof,"cellId")==n(data,"targetCellId") && n(store.player(game,player),"current_cell_id")==n(data,"targetCellId");
                data.put("lastEndedTurn",turn);data.put("lastEndExecutionId",proofId);change=qualifies?Change.COUNT:Change.OBSERVED;
                if(qualifies){if(n(runtime,"last_counted_turn")>=turn)return Change.IGNORE;store.changed("UPDATE game_quest_runtime SET last_counted_turn=? WHERE game_id=? AND player_quest_id=? AND (last_counted_turn IS NULL OR last_counted_turn<?)",turn,game,id,turn);}
            }
        }
        long objective=n(goal,"_copyId");
        if(store.jdbc().update("INSERT IGNORE INTO quest_event_consumption(event_id,player_quest_id,objective_id) VALUES(?,?,?)",event.getId(),id,objective)!=1)throw broken();
        data.put("lastProcessedEventId",event.getId());store.changed("UPDATE game_quest_runtime SET stay_state_json=? WHERE game_id=? AND player_quest_id=?",json(data),game,id);return change;
    }
    private Map<String,Object> proof(GameEventLog e,long id,String phase,String code,long turn){
        if(id<=0)return null;var row=store.optional("SELECT * FROM game_phase_execution WHERE id=? AND game_id=? AND player_id=? AND personal_turn_no=? AND phase=? AND status='DONE'",id,e.getGameId(),e.getPlayerId(),turn,phase);
        if(row==null || (code!=null?!code.equals(s(row,"effect_code")):!s(row,"effect_code").startsWith("POSITION:")))return null;
        var proof=readProof(row.get("result_json"));return Objects.equals(e.getOperationId(),s(proof,"operationId")) && e.getTurnSeq()!=null && e.getTurnSeq()==n(proof,"turnSeq")?proof:null;
    }
    public QuestStayStateVO view(long game,long player,Map<String,Object> instance,Map<String,Object> goal){
        var data=state(game,instance,goal);var runtime=store.one("SELECT * FROM game_quest_runtime WHERE player_quest_id=? AND game_id=?",n(instance,"id"),game);var engine=store.state(game);long turn=n(store.clock(game,player),"personal_turn_no");String reason;
        if(!"IN_PROGRESS".equals(s(instance,"status")))reason="QUEST_FINALIZED";
        else if(n(engine,"current_player_id")!=player)reason="NOT_OWN_TURN";
        else if(turn<=n(runtime,"accepted_personal_turn"))reason="ACCEPTING_TURN";
        else if(n(data,"lastEndedTurn")>=turn)reason="TURN_ALREADY_CHECKED";
        else if(n(data,"observedPersonalTurn")!=turn)throw broken();
        else if(n(data,"entryCellId")!=n(data,"targetCellId"))reason="NOT_AT_TARGET_AT_ENTRY";
        else if(!Boolean.TRUE.equals(data.get("eligible")))reason="LEFT_DURING_TURN";
        else if(n(store.player(game,player),"current_cell_id")!=n(data,"targetCellId"))reason="CURRENTLY_AWAY";
        else reason=null;
        return new QuestStayStateVO(n(data,"targetCellId"),n(runtime,"accepted_personal_turn"),turn,n(data,"observedPersonalTurn"),n(data,"entryCellId"),reason==null,reason,n(runtime,"last_counted_turn")==0?null:n(runtime,"last_counted_turn"),n(data,"lastEndedTurn"));
    }
    private long integer(Map<String,Object> data,String key){if(!(data.get(key) instanceof Number number))throw broken();try{long value=new BigDecimal(number.toString()).longValueExact();if(value<0)throw broken();return value;}catch(NumberFormatException | ArithmeticException bad){throw broken();}}
    private Map<String,Object> readProof(Object value){
        if(value==null)throw broken();
        try{var proof=object(value);if(proof==null || !(proof.get("operationId") instanceof String op) || op.isBlank() || integer(proof,"turnSeq")==0)throw broken();return proof;}
        catch(tools.jackson.core.JacksonException | IllegalArgumentException invalid){throw broken();}
    }
    private BusinessException broken(){return new BusinessException(ErrorCode.GAME_SNAPSHOT_MISSING,"014停留资格或回合依据缺失/损坏，禁止猜测补算");}
}
