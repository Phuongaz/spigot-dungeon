package com.phuongaz.dungeon.listeners;

import com.phuongaz.dungeon.DungeonPlugin;
import com.phuongaz.dungeon.managers.DungeonManager;
import com.phuongaz.dungeon.integrations.MythicMobsHook;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.entity.CreatureSpawnEvent;

public final class SpawnControlListener implements Listener {

    private final DungeonManager dungeonManager;

    public SpawnControlListener(DungeonManager dungeonManager) {
        this.dungeonManager = dungeonManager;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        World world = event.getLocation().getWorld();
        if (world == null) return;
        if (!dungeonManager.isActiveInstanceWorld(world.getName())) return;
        LivingEntity entity = event.getEntity();
        org.bukkit.Bukkit.getScheduler().runTaskLater(
            DungeonPlugin.getInstance(),
            () -> {
                if (!dungeonManager.isActiveInstanceWorld(world.getName())) return;
                if (entity instanceof org.bukkit.entity.Player) return;
                
                if (MythicMobsHook.isMythicMob(entity)) {
                    DungeonPlugin.getInstance().getLogger().info("[SpawnControl] Keeping MythicMob: " + entity.getType() + " UUID: " + entity.getUniqueId());
                    return;
                }
                
                if (entity.getScoreboardTags().contains("dungeon_mob") || 
                    entity.getScoreboardTags().contains("dungeon_summoned")) {
                    DungeonPlugin.getInstance().getLogger().info("[SpawnControl] Keeping tagged mob: " + entity.getType() + " Tags: " + entity.getScoreboardTags());
                    return;
                }
                
                DungeonPlugin.getInstance().getLogger().info("[SpawnControl] Removing non-dungeon entity: " + entity.getType() + " at " + entity.getLocation() + " Tags: " + entity.getScoreboardTags());
                entity.remove();
            },
            15L  
        );
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChunkLoad(ChunkLoadEvent event) {
        Chunk chunk = event.getChunk();
        World world = chunk.getWorld();
        String worldName = world.getName();
        if (!dungeonManager.isActiveInstanceWorld(worldName)) return;
        org.bukkit.Bukkit.getScheduler().runTaskLater(
            DungeonPlugin.getInstance(),
            () -> {
                if (!dungeonManager.isActiveInstanceWorld(worldName)) return;
                if (!world.isChunkLoaded(chunk.getX(), chunk.getZ())) return;
                Chunk liveChunk = world.getChunkAt(chunk.getX(), chunk.getZ());
                for (Entity entity : liveChunk.getEntities()) {
                    if (entity instanceof org.bukkit.entity.Player) continue;
                    if (entity instanceof LivingEntity living) {
                        boolean isMythic = MythicMobsHook.isMythicMob(living);
                        boolean hasDungeonTag = living.getScoreboardTags().contains("dungeon_mob");
                        
                        if (isMythic || hasDungeonTag) {
                            DungeonPlugin.getInstance().getLogger().info("[SpawnControl] ChunkLoad - Keeping entity: " + living.getType() + " MythicMob: " + isMythic + " HasTag: " + hasDungeonTag);
                            continue;
                        }
                        
                        DungeonPlugin.getInstance().getLogger().info("[SpawnControl] ChunkLoad - Removing entity: " + living.getType() + " Tags: " + living.getScoreboardTags());
                        entity.remove();
                    }
                }
            },
            10L
        );
    }
}


