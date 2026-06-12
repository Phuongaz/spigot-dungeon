package com.phuongaz.dungeon.models;

import java.util.Collections;
import java.util.List;


public final class DialogueGroup {
    private final List<String> lines;
    private final long intervalTicks;

    public DialogueGroup(List<String> lines, long intervalTicks) {
        this.lines = lines == null ? Collections.emptyList() : List.copyOf(lines);
        this.intervalTicks = Math.max(1L, intervalTicks);
    }

    public static DialogueGroup empty() {
        return new DialogueGroup(Collections.emptyList(), 20L);
    }

    public List<String> getLines() {
        return Collections.unmodifiableList(lines);
    }

    public long getIntervalTicks() {
        return intervalTicks;
    }
}









