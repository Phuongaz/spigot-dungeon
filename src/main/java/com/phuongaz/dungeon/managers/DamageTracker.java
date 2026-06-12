package com.phuongaz.dungeon.managers;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class DamageTracker {

    private final Map<String, Map<UUID, Double>> damageByWorld = new HashMap<>();

    public void recordDamage(String worldName, UUID playerUniqueId, double damage) {
        if (worldName == null || playerUniqueId == null || damage <= 0) return;
        Map<UUID, Double> worldMap = damageByWorld.computeIfAbsent(worldName, k -> new HashMap<>());
        worldMap.merge(playerUniqueId, damage, Double::sum);
    }

    public Map<UUID, Double> getDamageForWorld(String worldName) {
        Map<UUID, Double> worldMap = damageByWorld.get(worldName);
        if (worldMap == null) return Collections.emptyMap();
        return Collections.unmodifiableMap(worldMap);
    }

    public void clearWorld(String worldName) {
        damageByWorld.remove(worldName);
    }
}

