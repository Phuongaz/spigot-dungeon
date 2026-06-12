package com.phuongaz.dungeon.listeners;

import com.phuongaz.dungeon.DungeonPlugin;
import com.phuongaz.dungeon.managers.DungeonManager;
import com.phuongaz.dungeon.models.ActiveInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

import java.util.Optional;

/**
 * Handles player join events to reapply glowing effects if they're in an active dungeon.
 */
public final class PlayerJoinListener implements Listener {

    private final DungeonManager dungeonManager;
    private final com.phuongaz.dungeon.managers.GlowingManager glowingManager;

    public PlayerJoinListener(DungeonManager dungeonManager, com.phuongaz.dungeon.managers.GlowingManager glowingManager) {
        this.dungeonManager = dungeonManager;
        this.glowingManager = glowingManager;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        
        // Check if player is in an active dungeon instance
        Optional<ActiveInstance> instanceOpt = dungeonManager.findInstanceByMember(player.getUniqueId());
        if (instanceOpt.isPresent()) {
            ActiveInstance instance = instanceOpt.get();
            String instanceId = instance.getInstanceId();
            
            // Reapply glowing effect after a short delay to ensure player is fully loaded
            org.bukkit.Bukkit.getScheduler().runTaskLater(DungeonPlugin.getInstance(), () -> {
                if (player.isOnline()) {
                    glowingManager.applyPlayerGlow(instanceId, player);
                    DungeonPlugin.getInstance().getLogger().info("[GlowingManager] Reapplied glow to rejoining player: " + player.getName());
                }
            }, 20L); // 1 second delay
        }
    }
}

