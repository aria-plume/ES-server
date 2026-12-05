package com.ariaplume.es.game.engine.resource;

// 标识符只能来自服务端枚举，不能使用客户端给出的表名或状态列。
public enum DeckKind {
    QUEST("game_quest_deck","quest_id","status",ResourceKind.QUEST,"PENDING"),
    ITEM("game_item_card","item_id","card_status",ResourceKind.ITEM,"PENDING"),
    TREASURE("game_investigation_card","investigation_card_id","card_status",ResourceKind.TREASURE,"DRAWN"),
    PARTNER("game_partner_card","partner_id","card_status",ResourceKind.PARTNER,"PENDING");
    public final String table,configColumn,statusColumn,drawnStatus;public final ResourceKind resource;
    DeckKind(String table,String configColumn,String statusColumn,ResourceKind resource,String drawnStatus){this.table=table;this.configColumn=configColumn;this.statusColumn=statusColumn;this.resource=resource;this.drawnStatus=drawnStatus;}
}
