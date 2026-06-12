package com.phuongaz.dungeon;

import com.phuongaz.dungeon.commands.DungeonCommand;
import com.phuongaz.dungeon.listeners.MobDamageListener;
import com.phuongaz.dungeon.listeners.SpawnControlListener;
import com.phuongaz.dungeon.managers.ConfigManager;
import com.phuongaz.dungeon.managers.DamageTracker;
import com.phuongaz.dungeon.managers.DungeonManager;
import com.phuongaz.dungeon.managers.InstanceManager;
import com.phuongaz.dungeon.slimeworld.SlimeManager;
import com.phuongaz.dungeon.managers.PartyManager;
import com.phuongaz.dungeon.commands.PartyCommand;
import com.samjakob.spigui.SpiGUI;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public final class DungeonPlugin extends JavaPlugin {

    private static DungeonPlugin instance;

    private ConfigManager configManager;
    private InstanceManager instanceManager;
    private SlimeManager slimeManager;
    private DamageTracker damageTracker;
    private DungeonManager dungeonManager;
    private PartyManager partyManager;
    private com.phuongaz.dungeon.managers.ProximitySpawnerManager proximitySpawnerManager;
    private com.phuongaz.dungeon.managers.GlowingManager glowingManager;

    public static SpiGUI spiGUI;

    public static DungeonPlugin getInstance() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        spiGUI = new SpiGUI(this);
        saveDefaultConfig();

        this.configManager = new ConfigManager(this);
        this.configManager.load();

        this.slimeManager = new SlimeManager(this);
        this.instanceManager = new InstanceManager(this, slimeManager);
        this.damageTracker = new DamageTracker();
        this.partyManager = new PartyManager();
        this.proximitySpawnerManager = new com.phuongaz.dungeon.managers.ProximitySpawnerManager(this);
        this.glowingManager = new com.phuongaz.dungeon.managers.GlowingManager(this);
        this.dungeonManager = new DungeonManager(this, configManager, instanceManager, damageTracker, partyManager, proximitySpawnerManager, glowingManager);

        registerCommands();
        registerListeners();

        getLogger().info("""
                Dungeon plugin enabled!
                Use /dungeon for commands.
                Use /party for party management.
                Make sure to configure dungeons in config.yml.
        """);
    }

    @Override
    public void onDisable() {
        if (dungeonManager != null) {
            dungeonManager.shutdown();
        }
        if (glowingManager != null) {
            glowingManager.cleanup();
        }
        getLogger().info("Dungeon plugin disabled.");
    }

    private void registerCommands() {
        DungeonCommand dungeonCommand = new DungeonCommand(this, dungeonManager, configManager, partyManager);
        if (getCommand("dungeon") != null) {
            getCommand("dungeon").setExecutor(dungeonCommand);
            getCommand("dungeon").setTabCompleter(dungeonCommand);
        } else {
            getLogger().severe("Command 'dungeon' not defined in plugin.yml");
        }

        PartyCommand partyCommand = new PartyCommand(partyManager);
        if (getCommand("party") != null) {
            getCommand("party").setExecutor(partyCommand);
            getCommand("party").setTabCompleter(partyCommand);
        }
    }

    private void registerListeners() {
        Bukkit.getPluginManager().registerEvents(new MobDamageListener(dungeonManager, damageTracker), this);
        Bukkit.getPluginManager().registerEvents(new SpawnControlListener(dungeonManager), this);
        Bukkit.getPluginManager().registerEvents(new com.phuongaz.dungeon.listeners.PlayerJoinListener(dungeonManager, glowingManager), this);
        Bukkit.getPluginManager().registerEvents(
            new com.phuongaz.dungeon.listeners.SetupEditListener(
                new com.phuongaz.dungeon.managers.EditSessionManager(),
                configManager,
                new com.phuongaz.dungeon.managers.VisualizationManager(this, configManager)
            ),
            this
        );
        Bukkit.getScheduler().runTaskLater(this, () -> {
            Bukkit.getWorlds().forEach(w -> {
                if (!dungeonManager.isActiveInstanceWorld(w.getName())) return;
                w.getEntities().forEach(e -> {
                    if (e instanceof org.bukkit.entity.LivingEntity le && !com.phuongaz.dungeon.integrations.MythicMobsHook.isMythicMob(le)) {
                        e.remove();
                    }
                });
            });
        }, 20L);
    }

    public DungeonManager getDungeonManager() {
        return dungeonManager;
    }

    public ConfigManager getConfigManager() {
        return configManager;
    }

    public SlimeManager getSlimeManager() {
        return slimeManager;
    }

    public com.phuongaz.dungeon.managers.ProximitySpawnerManager getProximitySpawnerManager() {
        return proximitySpawnerManager;
    }

    public com.phuongaz.dungeon.managers.GlowingManager getGlowingManager() {
        return glowingManager;
    }
}

