package com.phuongaz.dungeon.models;

import org.bukkit.Location;

public final class BossSpawn {
    private final String mobId;
    private final Location location; 
    private final Integer countdownSecondsOverride; 
    private final BossDialogues dialogues;

    public BossSpawn(String mobId, Location location) {
        this.mobId = mobId;
        this.location = location;
        this.countdownSecondsOverride = null;
        this.dialogues = null;
    }

    public BossSpawn(String mobId, Location location, Integer countdownSecondsOverride, BossDialogues dialogues) {
        this.mobId = mobId;
        this.location = location;
        this.countdownSecondsOverride = countdownSecondsOverride;
        this.dialogues = dialogues;
    }

    public String getMobId() { return mobId; }
    public Location getLocation() { return location; }
    public Integer getCountdownSecondsOverride() { return countdownSecondsOverride; }
    public BossDialogues getDialogues() { return dialogues; }
}






