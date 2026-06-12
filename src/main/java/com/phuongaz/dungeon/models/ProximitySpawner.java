package com.phuongaz.dungeon.models;

import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;


public final class ProximitySpawner {
    private final String mobId;
    private final Location spawnLocation;
    private final double triggerDistance;
    private final String spawnerId;
    private boolean hasSpawned;
    private boolean mobKilled; // Track if mob was killed (don't respawn)
    private LivingEntity spawnedMob;

    public ProximitySpawner(String mobId, Location spawnLocation, double triggerDistance, String spawnerId) {
        this.mobId = mobId;
        this.spawnLocation = spawnLocation.clone();
        this.triggerDistance = triggerDistance;
        this.spawnerId = spawnerId;
        this.hasSpawned = false;
        this.mobKilled = false;
        this.spawnedMob = null;
    }

    public String getMobId() {
        return mobId;
    }

    public Location getSpawnLocation() {
        return spawnLocation.clone();
    }

    public double getTriggerDistance() {
        return triggerDistance;
    }

    public String getSpawnerId() {
        return spawnerId;
    }

    public boolean hasSpawned() {
        return hasSpawned;
    }

    public void setSpawned(boolean spawned) {
        this.hasSpawned = spawned;
    }

    public LivingEntity getSpawnedMob() {
        return spawnedMob;
    }

    public void setSpawnedMob(LivingEntity mob) {
        this.spawnedMob = mob;
        this.hasSpawned = mob != null;
    }

    public boolean isSpawnedMobAlive() {
        return spawnedMob != null && !spawnedMob.isDead();
    }

    public boolean isMobKilled() {
        return mobKilled;
    }

    public void setMobKilled(boolean killed) {
        this.mobKilled = killed;
        if (killed) {
            this.spawnedMob = null; // Clear reference when killed
        }
    }

    /**
     * Check if any player in the list is within trigger distance of this spawner.
     */
    public boolean isPlayerInRange(java.util.List<org.bukkit.entity.Player> players) {
        if (players == null || players.isEmpty()) return false;
        
        for (org.bukkit.entity.Player player : players) {
            if (player == null || !player.isOnline()) continue;
            if (player.getWorld() != spawnLocation.getWorld()) continue;
            
            double distance = player.getLocation().distance(spawnLocation);
            if (distance <= triggerDistance) {
                // Debug log when player triggers spawner
                if (System.currentTimeMillis() % 5000 < 500) { // Log every 5 seconds
                    System.out.println("[ProximitySpawner] Player " + player.getName() + 
                                     " in range of spawner " + spawnerId + 
                                     " (distance: " + String.format("%.1f", distance) + 
                                     "/" + triggerDistance + ")");
                }
                return true;
            }
        }
        return false;
    }
}
