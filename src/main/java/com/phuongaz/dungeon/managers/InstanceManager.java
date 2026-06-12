package com.phuongaz.dungeon.managers;

import com.phuongaz.dungeon.DungeonPlugin;
import com.phuongaz.dungeon.slimeworld.SlimeManager;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;

import java.io.File;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.logging.Logger;
import java.util.concurrent.CompletableFuture;

public final class InstanceManager {

    private final DungeonPlugin plugin;
    private final Logger logger;
    private final SlimeManager slimeManager;

    public InstanceManager(DungeonPlugin plugin, SlimeManager slimeManager) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        this.slimeManager = slimeManager;
    }

    public Optional<World> createInstanceWorld(String templateId, String worldName) {
        try {
            var future = slimeManager.cloneTemporary(templateId, worldName);
            var result = future.get();
            if (result.isPresent()) return result;
        } catch (Throwable ignored) {}

        // Fallback .......
        WorldCreator creator = new WorldCreator(worldName);
        creator.type(WorldType.NORMAL);
        World world = Bukkit.createWorld(creator);
        if (world == null) {
            logger.severe("Failed to create instance world: " + worldName);
            return Optional.empty();
        }
        logger.info("Created placeholder instance world (no template): " + worldName);
        return Optional.of(world);
    }

    public CompletableFuture<Optional<World>> createInstanceWorldAsync(String templateId, String worldName) {
        return slimeManager.cloneTemporary(templateId, worldName)
            .thenApply(opt -> {
                if (opt.isPresent()) return opt;
                // Fallback 2
                try {
                    World w = Bukkit.getScheduler().callSyncMethod(plugin, () -> {
                        WorldCreator creator = new WorldCreator(worldName);
                        creator.type(WorldType.NORMAL);
                        return Bukkit.createWorld(creator);
                    }).get();
                    return Optional.ofNullable(w);
                } catch (Exception e) {
                    logger.warning("Fallback world creation failed: " + e.getMessage());
                    return Optional.empty();
                }
            });
    }

    public boolean deleteInstanceWorld(String worldName) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            World world = Bukkit.getWorld(worldName);
            if (world != null) {
                if (!Bukkit.unloadWorld(world, false)) {
                    logger.warning("Could not unload world: " + worldName);
                }
            }
        });

        Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, () -> {
            File worldFolder = new File(Bukkit.getWorldContainer(), worldName);
            try {
                deleteRecursively(worldFolder.toPath());
                logger.info("Deleted instance world folder: " + worldFolder.getAbsolutePath());
            } catch (Exception e) {
                logger.severe("Failed to delete world folder: " + worldFolder.getAbsolutePath() + " - " + e.getMessage());
            }
        }, 40L);
        return true;
    }

    private static void deleteRecursively(Path path) throws Exception {
        if (!Files.exists(path)) return;
        Files.walk(path)
            .sorted((a, b) -> b.getNameCount() - a.getNameCount())
            .forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (Exception ignored) {
                }
            });
    }
}

