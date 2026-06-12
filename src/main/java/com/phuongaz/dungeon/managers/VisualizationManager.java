package com.phuongaz.dungeon.managers;

import com.phuongaz.dungeon.models.Dungeon;
import com.phuongaz.dungeon.models.Floor;
import com.phuongaz.dungeon.models.MobSpawn;
import com.phuongaz.dungeon.models.BossSpawn;
import org.bukkit.*;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;

import java.util.List;
import java.util.Optional;

public final class VisualizationManager {
    private static final String MARKER_TAG = "dgn_marker";

    private final com.phuongaz.dungeon.DungeonPlugin plugin;
    private final ConfigManager configManager;

    public VisualizationManager(com.phuongaz.dungeon.DungeonPlugin plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
    }

    public void clearMarkers(World world) {
        if (world == null) return;
        for (ArmorStand as : world.getEntitiesByClass(ArmorStand.class)) {
            if (as.getScoreboardTags().contains(MARKER_TAG)) {
                as.remove();
            }
        }
    }

    public void showFloorMarkers(String dungeonName, int floorNumber, World world) {
        if (world == null) return;
        Optional<Dungeon> dgnOpt = configManager.getDungeon(dungeonName);
        if (dgnOpt.isEmpty()) return;
        Floor floor = dgnOpt.get().getFloor(floorNumber);
        if (floor == null) return;

        clearMarkers(world);

        // Mob spawns
        List<MobSpawn> mobSpawns = floor.getMobSpawns();
        for (MobSpawn ms : mobSpawns) {
            Location loc = cloneToWorld(ms.getLocation(), world);
            if (loc == null) continue;
            spawnMarker(world, loc, ChatColor.GREEN + "Mob " + ChatColor.GRAY + ms.getMobId());
            spawnBurst(world, loc, Particle.HEART);
        }

        // Boss spawns
        List<BossSpawn> bosses = floor.getBosses();
        for (BossSpawn bs : bosses) {
            Location loc = cloneToWorld(bs.getLocation(), world);
            if (loc == null) continue;
            spawnMarker(world, loc, ChatColor.RED + "Boss " + ChatColor.GRAY + bs.getMobId());
            spawnBurst(world, loc, Particle.FLAME);
        }

        // Floor spawn
        Location spawn = cloneToWorld(floor.getSpawnLocation(), world);
        if (spawn != null) {
            spawnMarker(world, spawn.clone().add(0, 0.2, 0), ChatColor.AQUA + "Floor Spawn");
            spawnBurst(world, spawn, Particle.END_ROD);
        }
    }

    private static void spawnBurst(World world, Location loc, Particle particle) {
        try {
            world.spawnParticle(particle, loc.clone().add(0, 0.5, 0), 20, 0.25, 0.25, 0.25, 0.01);
        } catch (Throwable ignored) {}
    }

    private static void configureMarker(ArmorStand stand, String text) {
        try {
            stand.setInvisible(true);
            stand.setMarker(true);
            stand.setSmall(true);
            stand.setGravity(false);
            stand.customName(net.kyori.adventure.text.Component.text(text));
            stand.setCustomNameVisible(true);
            stand.addScoreboardTag(MARKER_TAG);
        } catch (Throwable ignored) {}
    }

    private static ArmorStand spawnMarker(World world, Location loc, String text) {
        Location base = loc.clone();
        base.setY(base.getY() + 0.05);
        ArmorStand stand = (ArmorStand) world.spawnEntity(base, EntityType.ARMOR_STAND);
        configureMarker(stand, text);
        return stand;
    }

    private static Location cloneToWorld(Location source, World world) {
        if (source == null || world == null) return null;
        return new Location(world, source.getX(), source.getY(), source.getZ(), source.getYaw(), source.getPitch());
    }
}


