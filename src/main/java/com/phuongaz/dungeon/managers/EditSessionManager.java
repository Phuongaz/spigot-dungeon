package com.phuongaz.dungeon.managers;

import com.phuongaz.dungeon.models.Selection;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class EditSessionManager {
    private final Map<UUID, Selection> selections = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> wandMode = new ConcurrentHashMap<>();
    private final Map<UUID, SetupContext> setupContexts = new ConcurrentHashMap<>();

    public void enableWand(UUID playerId) { wandMode.put(playerId, true); }
    public void disableWand(UUID playerId) { wandMode.remove(playerId); }
    public boolean isWand(UUID playerId) { return wandMode.getOrDefault(playerId, false); }

    public Selection getOrCreateSelection(UUID playerId) {
        return selections.computeIfAbsent(playerId, k -> new Selection());
    }

    public Selection getSelection(UUID playerId) { return selections.get(playerId); }

    public void setSetupContext(UUID playerId, SetupContext ctx) { if (ctx == null) setupContexts.remove(playerId); else setupContexts.put(playerId, ctx); }
    public SetupContext getSetupContext(UUID playerId) { return setupContexts.get(playerId); }
    public void clearSetupContext(UUID playerId) { setupContexts.remove(playerId); }
}

