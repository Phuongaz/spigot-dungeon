package com.phuongaz.dungeon.models;

import org.bukkit.Location;
import java.util.Collections;
import java.util.List;

public final class Floor {
    private final int number;
    private final String displayName;
    private final String description;
    private final String templateId;
    private final Location spawnLocation;
    private final int mobs;
    private final String mobId;
    private final List<BossSpawn> bosses;
    private final boolean bossesSpawnTogether;
    private final List<MobSpawn> mobSpawns;
    private final Reward reward;
    private final List<String> requiredItems;
    private final int bossCountdownSeconds;
    private final BossDialogues bossDialogues;

    public Floor(int number, String templateId, Location spawnLocation, int mobs, String mobId, String bossId, Location bossSpawn, List<MobSpawn> mobSpawns, Reward reward) {
        this.number = number;
        this.displayName = "Floor " + number;
        this.description = "";
        this.templateId = templateId;
        this.spawnLocation = spawnLocation;
        this.mobs = mobs;
        this.mobId = mobId;
        if (bossId != null && !bossId.isBlank()) {
            this.bosses = java.util.List.of(new BossSpawn(bossId, bossSpawn));
        } else {
            this.bosses = java.util.Collections.emptyList();
        }
        this.bossesSpawnTogether = false;
        this.mobSpawns = mobSpawns == null ? java.util.Collections.emptyList() : java.util.List.copyOf(mobSpawns);
        this.reward = reward;
        this.requiredItems = java.util.Collections.emptyList();
        this.bossCountdownSeconds = 5;
        this.bossDialogues = new BossDialogues(null, null, null, null);
    }

    public Floor(int number, String templateId, Location spawnLocation, int mobs, String mobId, List<BossSpawn> bosses, boolean bossesSpawnTogether, List<MobSpawn> mobSpawns, Reward reward) {
        this.number = number;
        this.displayName = "Floor " + number;
        this.description = "";
        this.templateId = templateId;
        this.spawnLocation = spawnLocation;
        this.mobs = mobs;
        this.mobId = mobId;
        this.bosses = bosses == null ? java.util.Collections.emptyList() : java.util.List.copyOf(bosses);
        this.bossesSpawnTogether = bossesSpawnTogether;
        this.mobSpawns = mobSpawns == null ? java.util.Collections.emptyList() : java.util.List.copyOf(mobSpawns);
        this.reward = reward;
        this.requiredItems = java.util.Collections.emptyList();
        this.bossCountdownSeconds = 5;
        this.bossDialogues = new BossDialogues(null, null, null, null);
    }

    public Floor(int number, String displayName, String description, String templateId, Location spawnLocation, int mobs, String mobId, List<BossSpawn> bosses, boolean bossesSpawnTogether, List<MobSpawn> mobSpawns, Reward reward, List<String> requiredItems) {
        this.number = number;
        this.displayName = (displayName == null || displayName.isBlank()) ? ("Floor " + number) : displayName;
        this.description = description == null ? "" : description;
        this.templateId = templateId;
        this.spawnLocation = spawnLocation;
        this.mobs = mobs;
        this.mobId = mobId;
        this.bosses = bosses == null ? java.util.Collections.emptyList() : java.util.List.copyOf(bosses);
        this.bossesSpawnTogether = bossesSpawnTogether;
        this.mobSpawns = mobSpawns == null ? java.util.Collections.emptyList() : java.util.List.copyOf(mobSpawns);
        this.reward = reward;
        this.requiredItems = requiredItems == null ? java.util.Collections.emptyList() : java.util.List.copyOf(requiredItems);
        this.bossCountdownSeconds = 5;
        this.bossDialogues = new BossDialogues(null, null, null, null);
    }

    public Floor(int number, String displayName, String description, String templateId, Location spawnLocation, int mobs, String mobId, List<BossSpawn> bosses, boolean bossesSpawnTogether, List<MobSpawn> mobSpawns, Reward reward, List<String> requiredItems, int bossCountdownSeconds, BossDialogues bossDialogues) {
        this.number = number;
        this.displayName = (displayName == null || displayName.isBlank()) ? ("Floor " + number) : displayName;
        this.description = description == null ? "" : description;
        this.templateId = templateId;
        this.spawnLocation = spawnLocation;
        this.mobs = mobs;
        this.mobId = mobId;
        this.bosses = bosses == null ? java.util.Collections.emptyList() : java.util.List.copyOf(bosses);
        this.bossesSpawnTogether = bossesSpawnTogether;
        this.mobSpawns = mobSpawns == null ? java.util.Collections.emptyList() : java.util.List.copyOf(mobSpawns);
        this.reward = reward;
        this.requiredItems = requiredItems == null ? java.util.Collections.emptyList() : java.util.List.copyOf(requiredItems);
        this.bossCountdownSeconds = bossCountdownSeconds <= 0 ? 5 : bossCountdownSeconds;
        this.bossDialogues = bossDialogues == null ? new BossDialogues(null, null, null, null) : bossDialogues;
    }

    public int getNumber() {
        return number;
    }

    public String getTemplateId() {
        return templateId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    public Location getSpawnLocation() {
        return spawnLocation;
    }

    public int getMobs() {
        return mobs;
    }

    public String getMobId() {
        return mobId;
    }

    public String getBossId() {
        return bosses.isEmpty() ? null : bosses.get(0).getMobId();
    }

    public Location getBossSpawn() {
        return bosses.isEmpty() ? null : bosses.get(0).getLocation();
    }

    public List<BossSpawn> getBosses() {
        return java.util.Collections.unmodifiableList(bosses);
    }

    public boolean isBossesSpawnTogether() {
        return bossesSpawnTogether;
    }

    public List<MobSpawn> getMobSpawns() {
        return Collections.unmodifiableList(mobSpawns);
    }

    public Reward getReward() {
        return reward;
    }

    public List<String> getRequiredItems() {
        return java.util.Collections.unmodifiableList(requiredItems);
    }

    public int getBossCountdownSeconds() { return bossCountdownSeconds; }
    public BossDialogues getBossDialogues() { return bossDialogues; }
}

