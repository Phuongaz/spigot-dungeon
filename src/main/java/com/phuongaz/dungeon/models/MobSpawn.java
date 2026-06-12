package com.phuongaz.dungeon.models;

import org.bukkit.Location;

public final class MobSpawn {
    private final String mobId;
    private final Location location;
    private final double triggerDistance;

    public MobSpawn(String mobId, Location location) {
        this.mobId = mobId;
        this.location = location;
        this.triggerDistance = 15.0; 
    }

    public MobSpawn(String mobId, Location location, double triggerDistance) {
        this.mobId = mobId;
        this.location = location;
        this.triggerDistance = triggerDistance > 0 ? triggerDistance : 15.0;
    }

    public String getMobId() {
        return mobId;
    }

    public Location getLocation() {
        return location;
    }

    public double getTriggerDistance() {
        return triggerDistance;
    }
}

