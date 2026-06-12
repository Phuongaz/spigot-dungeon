package com.phuongaz.dungeon.managers;

import com.phuongaz.dungeon.DungeonPlugin;
import com.phuongaz.dungeon.integrations.MythicMobsHook;
import com.phuongaz.dungeon.models.ProximitySpawner;
import org.bukkit.Bukkit;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

public final class ProximitySpawnerManager {
    
    private final DungeonPlugin plugin;
    private final Logger logger;
    
    private final Map<String, List<ProximitySpawner>> spawnersByInstance = new ConcurrentHashMap<>();
    
    private final Map<String, BukkitRunnable> proximityTasks = new ConcurrentHashMap<>();

    public ProximitySpawnerManager(DungeonPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
    }


    public void registerSpawners(String instanceId, List<ProximitySpawner> spawners) {
        spawnersByInstance.put(instanceId, new ArrayList<>(spawners));
        logger.info("[ProximitySpawner] Registered " + spawners.size() + " proximity spawners for instance " + instanceId);
    }

    public void startProximityChecking(String instanceId, List<UUID> playerUuids) {
        List<ProximitySpawner> spawners = spawnersByInstance.get(instanceId);
        if (spawners == null || spawners.isEmpty()) {
            logger.warning("[ProximitySpawner] No spawners found for instance " + instanceId);
            return;
        }

        stopProximityChecking(instanceId);

        BukkitRunnable task = new BukkitRunnable() {
            @Override
            public void run() {
                List<Player> onlinePlayers = new ArrayList<>();
                for (UUID uuid : playerUuids) {
                    Player player = Bukkit.getPlayer(uuid);
                    if (player != null && player.isOnline()) {
                        onlinePlayers.add(player);
                    }
                }

                if (onlinePlayers.isEmpty()) {
                    return; // No players online
                }

                int totalChecked = 0;
                int killedSpawners = 0;
                int aliveSpawners = 0;
                int pendingSpawners = 0;
                int triggeredSpawners = 0;
                
                for (ProximitySpawner spawner : spawners) {
                    totalChecked++;
                    
                    if (spawner.isMobKilled()) {
                        killedSpawners++;
                        continue;
                    }
                    
                    if (spawner.hasSpawned()) {
                        if (!spawner.isSpawnedMobAlive()) {
                            spawner.setMobKilled(true);
                            killedSpawners++;
                        } else {
                            aliveSpawners++;
                        }
                        continue;
                    }

                    boolean inRange = spawner.isPlayerInRange(onlinePlayers);
                    if (inRange) {
                        triggeredSpawners++;
                        spawnMobForSpawner(instanceId, spawner);
                    } else {
                        pendingSpawners++;
                        if ((System.currentTimeMillis() / 1000) % 10 == 0) {
                            for (org.bukkit.entity.Player player : onlinePlayers) {
                                if (player.getWorld() == spawner.getSpawnLocation().getWorld()) {
                                    double distance = player.getLocation().distance(spawner.getSpawnLocation());
                                    if (distance > spawner.getTriggerDistance()) {
                                        logger.info("[ProximitySpawner] Spawner " + spawner.getSpawnerId() + 
                                                  " pending - Player " + player.getName() + 
                                                  " distance: " + String.format("%.1f", distance) + 
                                                  " > trigger: " + spawner.getTriggerDistance());
                                    }
                                }
                            }
                        }
                    }
                }
                
                if (totalChecked > 0 && (System.currentTimeMillis() / 1000) % 10 == 0) {
                    logger.info("[ProximitySpawner] Status for " + instanceId + ": " +
                              killedSpawners + " killed, " +
                              aliveSpawners + " alive, " +
                              pendingSpawners + " pending, " +
                              triggeredSpawners + " triggered this check");
                    
                    if (pendingSpawners > 0) {
                        logger.info("[ProximitySpawner] Debugging pending spawners for " + instanceId + ":");
                        for (ProximitySpawner spawner : spawners) {
                            if (!spawner.isMobKilled() && !spawner.hasSpawned()) {
                                for (org.bukkit.entity.Player player : onlinePlayers) {
                                    if (player.getWorld() == spawner.getSpawnLocation().getWorld()) {
                                        double distance = player.getLocation().distance(spawner.getSpawnLocation());
                                        logger.info("[ProximitySpawner]   - " + spawner.getSpawnerId() + 
                                                  " at " + spawner.getSpawnLocation() + 
                                                  " player distance: " + String.format("%.1f", distance) + 
                                                  " trigger: " + spawner.getTriggerDistance() + 
                                                  " in range: " + (distance <= spawner.getTriggerDistance()));
                                    }
                                }
                            }
                        }
                    }
                }
            }
        };

        task.runTaskTimer(plugin, 20L, 10L); 
        proximityTasks.put(instanceId, task);
        logger.info("[ProximitySpawner] Started proximity checking for instance " + instanceId);
    }

    public void stopProximityChecking(String instanceId) {
        BukkitRunnable task = proximityTasks.remove(instanceId);
        if (task != null) {
            task.cancel();
            logger.info("[ProximitySpawner] Stopped proximity checking for instance " + instanceId);
        }
    }


    public void cleanupInstance(String instanceId) {
        stopProximityChecking(instanceId);
        List<ProximitySpawner> spawners = spawnersByInstance.remove(instanceId);
        if (spawners != null) {
            logger.info("[ProximitySpawner] Cleaned up " + spawners.size() + " spawners for instance " + instanceId);
        }
    }

    public int getAliveMobCount(String instanceId) {
        List<ProximitySpawner> spawners = spawnersByInstance.get(instanceId);
        if (spawners == null) return 0;

        int count = 0;
        for (ProximitySpawner spawner : spawners) {
            if (spawner.isSpawnedMobAlive()) {
                count++;
            }
        }
        return count;
    }

    public int getSpawnedMobCount(String instanceId) {
        List<ProximitySpawner> spawners = spawnersByInstance.get(instanceId);
        if (spawners == null) return 0;

        int count = 0;
        for (ProximitySpawner spawner : spawners) {
            if (spawner.hasSpawned()) {
                count++;
            }
        }
        return count;
    }

    public int getTotalSpawnerCount(String instanceId) {
        List<ProximitySpawner> spawners = spawnersByInstance.get(instanceId);
        return spawners != null ? spawners.size() : 0;
    }

    public int getKilledMobCount(String instanceId) {
        List<ProximitySpawner> spawners = spawnersByInstance.get(instanceId);
        if (spawners == null) return 0;

        int count = 0;
        for (ProximitySpawner spawner : spawners) {
            if (spawner.isMobKilled()) {
                count++;
            }
        }
        return count;
    }

    public boolean areAllMobsDefeated(String instanceId) {
        List<ProximitySpawner> spawners = spawnersByInstance.get(instanceId);
        if (spawners == null || spawners.isEmpty()) return true;

        for (ProximitySpawner spawner : spawners) {
            if (spawner.isSpawnedMobAlive()) {
                return false;
            }
            if (!spawner.hasSpawned() && !spawner.isMobKilled()) {
                return false;
            }
        }
        return true;
    }

    private void spawnMobForSpawner(String instanceId, ProximitySpawner spawner) {
        if (!MythicMobsHook.isPresent()) {
            logger.warning("[ProximitySpawner] MythicMobs not present, cannot spawn mob!");
            return;
        }

        String mobId = spawner.getMobId();
        var spawnLocation = spawner.getSpawnLocation();
        String customName = "ProximityMob_" + spawner.getSpawnerId();

        logger.info("[ProximitySpawner] Spawning proximity mob: " + mobId + " at " + spawnLocation);

        var spawnedOpt = MythicMobsHook.spawnMob(mobId, spawnLocation, customName);
        if (spawnedOpt.isPresent()) {
            LivingEntity mob = spawnedOpt.get();
            mob.addScoreboardTag("dungeon_mob");
            mob.addScoreboardTag("proximity_spawned");
            spawner.setSpawnedMob(mob);
            
            DungeonPlugin.getInstance().getGlowingManager().applyMobGlow(instanceId, mob);
            
            logger.info("[ProximitySpawner] Successfully spawned proximity mob: " + mobId + " with UUID: " + mob.getUniqueId());
        } else {
            logger.warning("[ProximitySpawner] Failed to spawn proximity mob: " + mobId + " at " + spawnLocation);
        }
    }

   
    public void onMobKilled(String instanceId, LivingEntity mob) {
        List<ProximitySpawner> spawners = spawnersByInstance.get(instanceId);
        if (spawners == null) return;

        for (ProximitySpawner spawner : spawners) {
            if (spawner.getSpawnedMob() == mob) {
                spawner.setMobKilled(true); // Mark as killed, don't respawn
                logger.info("[ProximitySpawner] Proximity mob killed: " + mob.getType() + " for spawner " + spawner.getSpawnerId());
                break;
            }
        }
    }

}
