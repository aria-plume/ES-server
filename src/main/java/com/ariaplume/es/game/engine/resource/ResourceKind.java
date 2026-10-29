package com.ariaplume.es.game.engine.resource;

// 表名只来自服务端枚举，不能接受客户端提供的标识符。
public enum ResourceKind {
    CELL("map_cell"), EDGE("map_edge"), CHARACTER("character_config"),
    PARTNER("partner_config"), PARTNER_ATTRIBUTE("partner_attribute", PARTNER, "partner_id"),
    PARTNER_SKILL("partner_skill", PARTNER, "partner_id"),
    PARTNER_RECRUIT("partner_recruit_condition", PARTNER, "partner_id"),
    ITEM("item_config"), QUEST("quest_config"),
    QUEST_OBJECTIVE("quest_event_objective_config", QUEST, "quest_id"),
    INVESTIGATION("investigation_config"), TREASURE("investigation_card_config"),
    BOSS("boss_config"), WORK("work_config"), QUEST_POINT("quest_point_config");

    public final String template;
    public final String table;
    public final ResourceKind parent;
    public final String parentKey;

    ResourceKind(String template) { this(template, null, null); }
    ResourceKind(String template, ResourceKind parent, String parentKey) {
        this.template = template; this.table = "game_copy_" + name().toLowerCase(java.util.Locale.ROOT);
        this.parent = parent; this.parentKey = parentKey;
    }
}
