package com.ariaplume.es.game.engine.pending;

import com.ariaplume.es.game.engine.EngineStore;
import com.ariaplume.es.game.engine.resource.ResourceKind;
import org.springframework.stereotype.Component;
import java.util.*;
import static com.ariaplume.es.game.engine.EngineStore.*;

/** 只投影已翻开的候选；选择键可能是序号或持有实例，不能普遍用作实卡号。 */
@Component
public final class PendingOptionDisplay {
    private final EngineStore store;
    public PendingOptionDisplay(EngineStore store){this.store=store;}

    public void decorate(long game,long player,Map<String,Object> head,Map<String,Object> option){
        String kind=s(head,"kind"),source=s(head,"source_type");
        option.put("optionType","CHOICE");
        long key=n(option,"cardId");
        switch(kind){
            case "ITEM","TELESCOPE" -> card(game,option,ResourceKind.ITEM,n(option,"itemId"),key);
            case "PARTNER","TOKEN_CHOICE" -> card(game,option,ResourceKind.PARTNER,n(option,"partnerId"),key);
            case "QUEST" -> card(game,option,ResourceKind.QUEST,n(option,"questId"),key);
            case "THEFT_SELECTION","THEFT_PENALTY","FORCED_ORGANIZE" -> {
                if(option.containsKey("gameItemCardId"))card(game,option,ResourceKind.ITEM,n(option,"itemId"),n(option,"gameItemCardId"));
                else if(option.containsKey("gamePartnerCardId"))card(game,option,ResourceKind.PARTNER,n(option,"partnerId"),n(option,"gamePartnerCardId"));
                else if(option.containsKey("gameQuestCardId"))card(game,option,ResourceKind.QUEST,n(option,"questId"),n(option,"gameQuestCardId"));
                else if(option.containsKey("playerPartnerId")){
                    var row=store.optional("SELECT partner_id,partner_card_id FROM player_partner WHERE game_id=? AND player_id=? AND id=? AND status IN('ACTIVE','PENDING_ACTIVE')",game,player,n(option,"playerPartnerId"));
                    if(row!=null)card(game,option,ResourceKind.PARTNER,n(row,"partner_id"),n(row,"partner_card_id"));
                }else if(option.containsKey("playerItemId")){
                    var row=store.optional("SELECT item_id,item_card_id FROM player_item WHERE game_id=? AND player_id=? AND id=? AND location IN('HAND','EQUIPPED')",game,player,n(option,"playerItemId"));
                    if(row!=null)card(game,option,ResourceKind.ITEM,n(row,"item_id"),n(row,"item_card_id"));
                }
            }
            case "OPTIONAL" -> {
                switch(source){
                    case "PARTNER_QUEST_CHOICE" -> {
                        switch(s(option,"candidateSource")){
                            case "PARTNER" -> card(game,option,ResourceKind.PARTNER,n(option,"partnerId"),key);
                            case "TREASURE_QUEST" -> card(game,option,ResourceKind.QUEST,n(option,"questId"),key);
                            case "PRESTIGE" -> resource(option,"PRESTIGE",n(option,"prestige"));
                        }
                    }
                    case "THORAX_REPLACE" -> card(game,option,ResourceKind.PARTNER,n(option,"partnerId"),key);
                    case "ROCKHOOF_SWAP" -> {
                        option.put("optionType","EXCHANGE");
                        option.put("payCard",face(game,ResourceKind.ITEM,n(option,"payItemId"),n(option,"payCardId")));
                        option.put("receiveCard",face(game,ResourceKind.ITEM,n(option,"discardItemId"),n(option,"discardCardId")));
                    }
                    case "INVESTIGATION","CADANCE_TREASURE" -> card(game,option,ResourceKind.TREASURE,n(option,"investigationCardId"),key);
                    case "TREASURE_CONTINUE" -> {if("REWARD".equals(s(option,"mode")))resource(option,s(option,"resource"),n(option,"amount"));}
                    case "REVIEW_BOSS_DEFEAT" -> {if("PRESTIGE".equals(s(option,"choice")))resource(option,"PRESTIGE",4);}
                    case "REVIEW_BOSS_CHOICE" -> {
                        if("CHAOS_PRESTIGE".equals(s(option,"choice")))resource(option,"PRESTIGE",n(option,"amount"));
                        if("CHAOS_COINS".equals(s(option,"choice")))resource(option,"COINS",n(option,"amount"));
                    }
                }
            }
        }
    }
    private void resource(Map<String,Object> out,String type,long amount){
        out.put("optionType","RESOURCE");out.put("resourceType",type);out.put("amount",amount);
    }
    private void card(long game,Map<String,Object> out,ResourceKind kind,long id,long physical){
        if(id<=0 || physical<=0)return;
        out.put("optionType","CARD");out.put("card",face(game,kind,id,physical));
    }
    private Map<String,Object> face(long game,ResourceKind kind,long id,long physical){
        var c=store.admitted(game,kind,id);
        String prefix=kind==ResourceKind.TREASURE?"card":kind.name().toLowerCase(Locale.ROOT);
        String code=Objects.toString(c.get(prefix+"_code"),Long.toString(id));
        var card=new LinkedHashMap<String,Object>();
        card.put("kind",kind.name());card.put("configId",id);card.put("code",code);card.put("gameCardId",physical);
        card.put("name",c.get(prefix+"_name"));card.put("faceKey",kind.name()+":"+code);
        if(kind==ResourceKind.TREASURE){
            var target=ResourceKind.valueOf(s(c,"target_type"));
            var config=store.admitted(game,target,n(c,"target_id"));
            card.put("targetKind",target.name());card.put("targetId",n(c,"target_id"));
            card.put("description",description(target,config));
        }else card.put("description",description(kind,c));
        return card;
    }
    private String description(ResourceKind kind,Map<String,Object> c){
        if(kind==ResourceKind.BOSS)return s(c,"main_quest_description");
        if(kind==ResourceKind.QUEST)return s(com.ariaplume.es.game.engine.review.expansion.QuestPackRules.presentation(c),"description");
        // 伙伴副本说明已包含技能及羁绊，不重复拼接分栏文本。
        return s(c,"description");
    }
}
