package com.phuongaz.dungeon.listeners;

import com.phuongaz.dungeon.managers.DamageTracker;
import com.phuongaz.dungeon.managers.DungeonManager;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Monster;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Arrow;
import org.bukkit.projectiles.ProjectileSource;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class MobDamageListener implements Listener {

    private final DungeonManager dungeonManager;
    private final DamageTracker damageTracker;

    // entityUUID -> (playerUUID -> damage)
    private final Map<UUID, Map<UUID, Double>> perEntityDamage = new HashMap<>();

    public MobDamageListener(DungeonManager dungeonManager, DamageTracker damageTracker) {
        this.dungeonManager = dungeonManager;
        this.damageTracker = damageTracker;
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        Entity victim = event.getEntity();
        if (!(victim instanceof LivingEntity living) || !(victim instanceof Monster)) return;
        String worldName = victim.getWorld().getName();
        if (!dungeonManager.isActiveInstanceWorld(worldName)) return;

        Player damagerPlayer = resolvePlayerDamager(event.getDamager());
        if (damagerPlayer == null) return;

        double damage = event.getFinalDamage();
        perEntityDamage
            .computeIfAbsent(victim.getUniqueId(), k -> new HashMap<>())
            .merge(damagerPlayer.getUniqueId(), damage, Double::sum);
        damageTracker.recordDamage(worldName, damagerPlayer.getUniqueId(), damage);
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (!(entity instanceof Monster)) return;
        String worldName = entity.getWorld().getName();
        if (!dungeonManager.isActiveInstanceWorld(worldName)) return;

        perEntityDamage.remove(entity.getUniqueId());

        if (dungeonManager.isBoss(worldName, entity.getUniqueId())) {
            dungeonManager.onBossKilled(worldName, entity.getUniqueId());
            return;
        }

        boolean isMythic = com.phuongaz.dungeon.integrations.MythicMobsHook.isMythicMob(entity);
        boolean isDungeonMob = entity.getScoreboardTags().contains("dungeon_mob");
        boolean isSummoned = entity.getScoreboardTags().contains("dungeon_summoned");
        
        System.out.println("[Dungeon] Mob death - Type: " + entity.getType() + 
                          ", MythicMob: " + isMythic + 
                          ", DungeonMob: " + isDungeonMob + 
                          ", Summoned: " + isSummoned +
                          ", Tags: " + entity.getScoreboardTags());
        
        if (!isSummoned && (isMythic || isDungeonMob)) {
            System.out.println("[Dungeon] Decrementing regular mob count for world: " + worldName);
            
            var instIdOpt = dungeonManager.getInstanceIdByWorld(worldName);
            if (instIdOpt.isPresent()) {
                com.phuongaz.dungeon.DungeonPlugin.getInstance().getProximitySpawnerManager()
                    .onMobKilled(instIdOpt.get(), entity);
            }
            
            dungeonManager.onRegularMobKilled(worldName);
        } else {
            System.out.println("[Dungeon] Skipping mob count decrement - summoned or not dungeon mob");
        }
    }

    private static Player resolvePlayerDamager(Entity damager) {
        if (damager instanceof Player p) return p;
        if (damager instanceof Projectile projectile) {
            ProjectileSource source = projectile.getShooter();
            if (source instanceof Player p2) return p2;
        }
        return null;
    }
}

