package com.phuongaz.dungeon.models;

import org.bukkit.World;

import java.time.Instant;
import java.util.*;
import java.util.UUID;


public final class ActiveInstance {
    private final String instanceId;
    private final String dungeonName;
    private final int floorNumber;
    private final String worldName;
    private final Set<UUID> partyMembers;
    private final Instant startedAt;
    private final int countdownTaskId;
    private int regularMobsRemaining;
    private boolean bossScheduledOrSpawned;
    private List<BossSpawn> bossSpawns = java.util.Collections.emptyList();
    private boolean spawnBossesTogether;
    private int nextBossIndex;
    private final java.util.Set<String> forcedChunkKeys = new java.util.HashSet<>();

    public ActiveInstance(
        String instanceId,
        String dungeonName,
        int floorNumber,
        String worldName,
        Set<UUID> partyMembers,
        Instant startedAt,
        int countdownTaskId,
        int regularMobsRemaining
    ) {
        this.instanceId = instanceId;
        this.dungeonName = dungeonName;
        this.floorNumber = floorNumber;
        this.worldName = worldName;
        this.partyMembers = new HashSet<>(partyMembers);
        this.startedAt = startedAt;
        this.countdownTaskId = countdownTaskId;
        this.regularMobsRemaining = regularMobsRemaining;
        this.bossScheduledOrSpawned = false;
        this.spawnBossesTogether = false;
        this.nextBossIndex = 0;
    }

    public String getInstanceId() {
        return instanceId;
    }

    public String getDungeonName() {
        return dungeonName;
    }

    public int getFloorNumber() {
        return floorNumber;
    }

    public String getWorldName() {
        return worldName;
    }

    public Set<UUID> getPartyMembers() {
        return Collections.unmodifiableSet(partyMembers);
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public int getCountdownTaskId() {
        return countdownTaskId;
    }

    public int getRegularMobsRemaining() {
        return regularMobsRemaining;
    }

    public void decrementRegularMobsRemaining() {
        if (regularMobsRemaining > 0) regularMobsRemaining--;
    }

    public void setRegularMobsRemaining(int count) {
        this.regularMobsRemaining = Math.max(0, count);
    }

    public boolean isBossScheduledOrSpawned() {
        return bossScheduledOrSpawned;
    }

    public void setBossScheduledOrSpawned(boolean bossScheduledOrSpawned) {
        this.bossScheduledOrSpawned = bossScheduledOrSpawned;
    }

    public void setBossPlan(List<BossSpawn> bossSpawns, boolean together) {
        this.bossSpawns = bossSpawns == null ? java.util.Collections.emptyList() : java.util.List.copyOf(bossSpawns);
        this.spawnBossesTogether = together;
        this.nextBossIndex = 0;
    }

    public List<BossSpawn> getBossSpawns() { return java.util.Collections.unmodifiableList(bossSpawns); }
    public boolean isSpawnBossesTogether() { return spawnBossesTogether; }
    public int getNextBossIndex() { return nextBossIndex; }
    public void incrementNextBossIndex() { this.nextBossIndex++; }

    public java.util.Set<String> getForcedChunkKeys() {
        return java.util.Collections.unmodifiableSet(forcedChunkKeys);
    }

    public void addForcedChunkKey(String key) {
        if (key != null && !key.isBlank()) this.forcedChunkKeys.add(key);
    }

    public void setForcedChunkKeys(java.util.Set<String> keys) {
        this.forcedChunkKeys.clear();
        if (keys != null) this.forcedChunkKeys.addAll(keys);
    }
}

