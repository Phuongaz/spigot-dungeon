package com.phuongaz.dungeon.slimeworld;

import com.infernalsuite.asp.api.AdvancedSlimePaperAPI;
import com.infernalsuite.asp.api.loaders.SlimeLoader;
import com.infernalsuite.asp.api.world.SlimeWorld;
import com.infernalsuite.asp.api.world.SlimeWorldInstance;
import com.infernalsuite.asp.api.world.properties.SlimePropertyMap;
import com.infernalsuite.asp.loaders.file.FileLoader;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;

public final class SlimeManager {

    private final Plugin plugin;
    private final AdvancedSlimePaperAPI asp = AdvancedSlimePaperAPI.instance();
    private final SlimeLoader loader;
    private final Map<String, SlimeWorldInstance> liveInstances = new ConcurrentHashMap<>();

    public SlimeManager(Plugin plugin) {
        this.plugin = plugin;
        File store = new File(plugin.getDataFolder(), "slime_worlds");
        this.loader = new FileLoader(store);
    }

    private <T> T runSyncAndWait(java.util.concurrent.Callable<T> callable) throws ExecutionException, InterruptedException {
        java.util.concurrent.CompletableFuture<T> future = new java.util.concurrent.CompletableFuture<>();
        Bukkit.getScheduler().runTask(plugin, () -> {
            try {
                future.complete(callable.call());
            } catch (Throwable t) {
                future.completeExceptionally(t);
            }
        });
        return future.get();
    }

    public CompletableFuture<Optional<String>> importVanillaAsTemplate(File worldDir, String templateName) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                SlimeWorld world = asp.readVanillaWorld(worldDir, templateName, loader);
                asp.saveWorld(world);
                return Optional.of(templateName);
            } catch (Throwable t) {
                return Optional.empty();
            }
        });
    }

    private Optional<SlimeWorld> readTemplateSync(String templateName) {
        try {
            SlimePropertyMap props = new SlimePropertyMap();
            props.setValue(com.infernalsuite.asp.api.world.properties.SlimeProperties.ALLOW_MONSTERS, true);
            SlimeWorld slime = asp.readWorld(loader, templateName, false, props);
            return Optional.of(slime);
        } catch (Throwable t) {
            return Optional.empty();
        }
    }

    public CompletableFuture<Optional<World>> cloneTemporary(String templateName, String newWorldName) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                SlimeWorld template = readTemplateSync(templateName).orElse(null);
                if (template == null) return Optional.empty();
                SlimeWorld clone = template.clone(newWorldName);
                SlimeWorldInstance live = runSyncAndWait(() -> asp.loadWorld(clone, false));
                liveInstances.put(newWorldName, live);
                return Optional.of(live.getBukkitWorld());
            } catch (Throwable t) {
                return Optional.empty();
            }
        });
    }

    public CompletableFuture<Boolean> deleteWorld(String worldName) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                runSyncAndWait(() -> {
                    World world = Bukkit.getWorld(worldName);
                    if (world != null) Bukkit.unloadWorld(world, false);
                    return null;
                });
                liveInstances.remove(worldName);
                File folder = new File(Bukkit.getWorldContainer(), worldName);
                deleteRecursively(folder);
                return true;
            } catch (Throwable t) {
                return false;
            }
        });
    }

    /**
     * Saves the currently loaded setup slime world into a template with the given template name.
     * Preferred over vanilla import because changes live in SlimeWorldInstance.
     */
    public CompletableFuture<Boolean> saveSetupToTemplate(String setupWorldName, String templateName) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                SlimeWorldInstance inst = liveInstances.get(setupWorldName);
                if (inst == null) {
                    World bw = Bukkit.getWorld(setupWorldName);
                    if (bw != null) {
                        try {
                            inst = com.infernalsuite.asp.api.SlimeNMSBridge.instance().getInstance(bw);
                        } catch (Throwable ignored) {}
                    }
                }
                if (inst == null) return false;
                final SlimeWorldInstance snapshotSource = inst;
                SlimeWorld clone = runSyncAndWait(() -> snapshotSource.getSerializableCopy().clone(templateName));
                try {
                    asp.saveWorld(clone);
                } catch (java.io.IOException ioe) {
                    return false;
                }
                return true;
            } catch (Throwable t) {
                return false;
            }
        });
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File f : children) deleteRecursively(f);
            }
        }
        try { file.delete(); } catch (Throwable ignored) {}
    }
}