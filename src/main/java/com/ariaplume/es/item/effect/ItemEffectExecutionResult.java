package com.ariaplume.es.item.effect;

import com.ariaplume.es.item.service.result.ItemCardChange;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ItemEffectExecutionResult {

    private int speedDelta;
    private int speedAfter;
    private Integer socialDelta;
    private Integer socialAfter;
    private Integer coinsAfter;
    private Integer prestigeAfter;
    private final List<String> messages = new ArrayList<>();
    private final List<ItemCardChange> itemChanges = new ArrayList<>();

    public List<ItemCardChange> getItemChanges() { return List.copyOf(itemChanges); }

    public void addItemChange(ItemCardChange change) { itemChanges.add(change); }

    public ItemEffectExecutionResult(int speedAfter, Integer socialAfter) {
        this.speedAfter = speedAfter;
        this.socialAfter = socialAfter;
    }

    public ItemEffectExecutionResult(int coinsAfter) {
        this.coinsAfter = coinsAfter;
    }

    public int getSpeedDelta() {
        return speedDelta;
    }

    public int getSpeedAfter() {
        return speedAfter;
    }

    public Integer getSocialDelta() {
        return socialDelta;
    }

    public Integer getSocialAfter() {
        return socialAfter;
    }

    public Integer getCoinsAfter() {
        return coinsAfter;
    }

    public void setCoinsAfter(Integer coinsAfter) {
        this.coinsAfter = coinsAfter;
    }

    public Integer getPrestigeAfter() {
        return prestigeAfter;
    }

    public void setPrestigeAfter(Integer prestigeAfter) {
        this.prestigeAfter = prestigeAfter;
    }

    public List<String> getMessages() {
        return Collections.unmodifiableList(messages);
    }

    public void addSpeedDelta(int delta, int after) {
        this.speedDelta += delta;
        this.speedAfter = after;
    }

    public void addSocialDelta(int delta, int after) {
        this.socialDelta = (this.socialDelta == null ? 0 : this.socialDelta) + delta;
        this.socialAfter = after;
    }

    public void addMessage(String message) {
        if (message != null && !message.isBlank()) {
            messages.add(message);
        }
    }
}
