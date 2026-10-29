package com.ariaplume.es.game.engine.action;

import com.ariaplume.es.common.enums.ErrorCode;
import com.ariaplume.es.common.exception.BusinessException;
import com.ariaplume.es.game.engine.*;
import com.ariaplume.es.game.engine.check.EngineChecks;
import com.ariaplume.es.game.engine.resource.*;
import com.ariaplume.es.game.engine.reward.EngineRewards;
import org.springframework.stereotype.Service;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

@Service
public class EnginePartnerActions {
    private final EngineStore store;private final EngineFacts facts;private final EngineDecks decks;private final EngineChecks checks;private final EngineRewards rewards;
    private final com.ariaplume.es.game.engine.check.EngineBusinessChecks businesses;
    public EnginePartnerActions(EngineStore store,EngineFacts facts,EngineDecks decks,EngineChecks checks,EngineRewards rewards,com.ariaplume.es.game.engine.check.EngineBusinessChecks businesses){this.store=store;this.facts=facts;this.decks=decks;this.checks=checks;this.rewards=rewards;this.businesses=businesses;}
    public void draw(long gameId,long playerId) {
        var p=store.player(gameId,playerId);var cell=store.config(gameId,ResourceKind.CELL,n(p,"current_cell_id"));
        if(!tag(cell,"PARTNER_SUMMON"))throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"当前位置不可招募伙伴");
        facts.resource(gameId,playerId,"SOCIAL",-2,"PARTNER_OFFER",Map.of());
        businesses.revealPartners(gameId,playerId,checks.automatic(gameId,playerId,"SOCIAL",0,"PARTNER_RECRUIT"));
    }
    public void skill(long gameId,long playerId) {
        var p=store.player(gameId,playerId);var character=store.admitted(gameId,ResourceKind.CHARACTER,n(p,"initial_character_id"));
        var clock=store.clock(gameId,playerId);if(n(clock,"skill_used")!=0)throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"本局技能已使用");
        String effect=s(character,"skill_effect_id");
        if("CHARACTER_YE_LING_EXTRA_TURN_PENDING".equals(effect)) {
            store.insert("INSERT INTO game_extra_turn_qualification(game_id,player_id,source_code,source_key,priority,status) VALUES(?,?,?,'YE_LING_ONCE',10,'QUEUED')",gameId,playerId,effect);
        } else if("CHARACTER_HONG_FANG_SET_DICE_6".equals(effect)) {
            store.insert("INSERT INTO game_runtime_effect(game_id,player_id,source_code,source_key,phase,priority,payload_json,starts_personal_turn,status) VALUES(?,?,'HONG_FANG_NEXT_CHECK','HONG_FANG_ONCE','PASSIVE',0,'{}',?,'ACTIVE')",gameId,playerId,n(clock,"personal_turn_no"));
        } else throw new BusinessException(ErrorCode.ACTION_NOT_AVAILABLE,"该角色没有可主动发动的本批技能");
        store.changed("UPDATE game_player_runtime SET skill_used=1 WHERE player_id=? AND skill_used=0",playerId);
        facts.event(gameId,playerId,"CHARACTER_SKILL_USED","PLAYER",playerId,"CHARACTER",n(p,"initial_character_id"),"SUCCESS",null,null,Map.of("effectCode",effect));
    }
}
