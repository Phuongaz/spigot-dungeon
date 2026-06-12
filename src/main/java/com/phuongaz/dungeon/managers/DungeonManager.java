package com.phuongaz.dungeon.managers;

import com.phuongaz.dungeon.DungeonPlugin;
import com.phuongaz.dungeon.models.ActiveInstance;
import com.phuongaz.dungeon.models.Dungeon;
import com.phuongaz.dungeon.models.Floor;
import com.phuongaz.dungeon.models.Reward;
import com.phuongaz.dungeon.events.DungeonFloorStartEvent;
import com.phuongaz.dungeon.events.DungeonFloorEndEvent;
import com.phuongaz.dungeon.events.PlayerCompleteDungeonFloorEvent;
import com.phuongaz.dungeon.integrations.MythicMobsHook;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.entity.Firework;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.boss.BossBar;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.entity.Monster;
import org.bukkit.FireworkEffect;
import org.bukkit.Color;
import org.bukkit.Sound;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.LivingEntity;
import net.kyori.adventure.text.Component;
import java.util.concurrent.atomic.AtomicInteger;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

public final class DungeonManager {

    private final DungeonPlugin plugin;
    private final ConfigManager configManager;
    private final InstanceManager instanceManager;
    private final DamageTracker damageTracker;
    private final PartyManager partyManager;
    private final ProximitySpawnerManager proximitySpawnerManager;
    private final com.phuongaz.dungeon.managers.GlowingManager glowingManager;
    private final Logger logger;

    private final Map<String, Dungeon> dungeonsByName;
    private final Map<String, ActiveInstance> activeInstancesById = new ConcurrentHashMap<>();
    private final Set<String> activeWorlds = ConcurrentHashMap.newKeySet();
    private final Map<String, String> worldToInstanceId = new ConcurrentHashMap<>();
    private final Map<String, java.util.Set<UUID>> bossByWorld = new ConcurrentHashMap<>();
    private final Map<String, BossBar> bossBarByInstanceId = new ConcurrentHashMap<>();
    private final Map<String, Integer> bossHealthTaskByInstanceId = new ConcurrentHashMap<>();
    private final Map<String, Integer> bossLowHpWatchTaskByInstanceId = new ConcurrentHashMap<>();
    private final Map<String, BossBar> bossHealthBarByInstanceId = new ConcurrentHashMap<>();
    private final Map<String, Integer> completionWaitTaskByInstanceId = new ConcurrentHashMap<>();
    private final java.util.Map<java.util.UUID, com.phuongaz.dungeon.models.BossDialogues> dialoguesByBossId = new java.util.concurrent.ConcurrentHashMap<>();

    public DungeonManager(
        DungeonPlugin plugin,
        ConfigManager configManager,
        InstanceManager instanceManager,
        DamageTracker damageTracker,
        PartyManager partyManager,
        ProximitySpawnerManager proximitySpawnerManager,
        com.phuongaz.dungeon.managers.GlowingManager glowingManager
    ) {
        this.plugin = plugin;
        this.configManager = configManager;
        this.instanceManager = instanceManager;
        this.damageTracker = damageTracker;
        this.partyManager = partyManager;
        this.proximitySpawnerManager = proximitySpawnerManager;
        this.glowingManager = glowingManager;
        this.logger = plugin.getLogger();
        this.dungeonsByName = configManager.getDungeons();
    }

    public Optional<Dungeon> getDungeon(String name) {
        return configManager.getDungeon(name);
    }

    public Map<String, Dungeon> getDungeons() {
        return configManager.getDungeons();
    }

    public void reload() {
        configManager.load();
    }

    public Optional<ActiveInstance> findInstanceByMember(UUID playerId) {
        for (ActiveInstance inst : activeInstancesById.values()) {
            if (inst.getPartyMembers().contains(playerId)) return Optional.of(inst);
        }
        return Optional.empty();
    }

    public boolean rejoinPlayer(UUID playerId) {
        Optional<ActiveInstance> instOpt = findInstanceByMember(playerId);
        if (instOpt.isEmpty()) return false;
        ActiveInstance inst = instOpt.get();
        World world = Bukkit.getWorld(inst.getWorldName());
        if (world == null) return false;
        Player player = Bukkit.getPlayer(playerId);
        if (player == null) return false;
        Dungeon dungeon = configManager.getDungeon(inst.getDungeonName()).orElse(null);
        Location dest = world.getSpawnLocation();
        if (dungeon != null) {
            Floor floor = dungeon.getFloor(inst.getFloorNumber());
            if (floor != null) dest = safeCloneToWorld(floor.getSpawnLocation(), world).orElse(dest);
        }
        player.teleport(dest);
        return true;
    }

    public boolean endInstanceForMember(UUID playerId) {
        Optional<ActiveInstance> instOpt = findInstanceByMember(playerId);
        if (instOpt.isEmpty()) return false;
        endInstance(instOpt.get().getInstanceId(), false);
        return true;
    }

    public Optional<String> startInstance(String dungeonName, int floorNumber, List<Player> players) {
        Dungeon dungeon = configManager.getDungeon(dungeonName).orElse(null);
        if (dungeon == null) return Optional.empty();

        Floor floor = dungeon.getFloor(floorNumber);
        if (floor == null) return Optional.empty();

        String instanceId = UUID.randomUUID().toString().substring(0, 8);
        String worldName = String.format("dgn_%s_f%d_%s", dungeon.getName().toLowerCase(), floorNumber, instanceId);

        Optional<World> created = instanceManager.createInstanceWorld(floor.getTemplateId(), worldName);
        if (created.isEmpty()) return Optional.empty();
        World world = created.get();
        activeWorlds.add(world.getName());
        worldToInstanceId.put(world.getName(), instanceId);

        try {
            world.setDifficulty(org.bukkit.Difficulty.NORMAL);
            world.setGameRule(org.bukkit.GameRule.DO_MOB_SPAWNING, false);
            world.setGameRule(org.bukkit.GameRule.DO_DAYLIGHT_CYCLE, false);
            world.setTime(18000L);
        } catch (Throwable ignored) {}

        Location spawn = safeCloneToWorld(floor.getSpawnLocation(), world).orElse(world.getSpawnLocation());
        for (Player player : players) {
            if (player != null && player.isOnline()) {
                player.teleport(spawn);
            }
        }

        Bukkit.getPluginManager().callEvent(new DungeonFloorStartEvent(instanceId, dungeon.getName(), floorNumber, world, players));

        int spawned = spawnFloorMobs(dungeon, floor, world);
        logger.info("[Dungeon] Spawned initial mythic mobs: " + spawned + " in world=" + world.getName());

        long totalSeconds = Math.max(1L, dungeon.getTimeLimit().toSeconds());
        long delayTicks = totalSeconds * 20L;
        BukkitScheduler scheduler = Bukkit.getScheduler();
        int endTaskId = scheduler.runTaskLater(plugin, () -> endInstance(instanceId, false), delayTicks).getTaskId();

        int initialMobs = (int) world.getLivingEntities().stream().filter(e -> e instanceof Monster && MythicMobsHook.isMythicMob(e)).count();
        String initialTitle = String.format("Tầng: %d | Quái còn lại: %d | Thời gian: %02d:%02d", floorNumber, initialMobs, totalSeconds / 60, totalSeconds % 60);
        BossBar hud = Bukkit.createBossBar(initialTitle, BarColor.BLUE, BarStyle.SEGMENTED_20);
        hud.setProgress(1.0);
        for (Player p : players) { if (p != null && p.isOnline()) hud.addPlayer(p); }
        hud.setVisible(true);
        bossBarByInstanceId.put(instanceId, hud);

        new BukkitRunnable() {
            long remaining = totalSeconds;
            @Override public void run() {
                ActiveInstance inst = activeInstancesById.get(instanceId);
                if (inst == null) { cancel(); return; }
                if (remaining <= 0) { cancel(); return; }
                BossBar bar = bossBarByInstanceId.get(instanceId);
                if (bar != null) {
                    for (UUID uuid : inst.getPartyMembers()) {
                        Player p = Bukkit.getPlayer(uuid);
                        if (p != null && p.isOnline()) bar.addPlayer(p);
                    }
                    int mobsNow = world.getEntitiesByClass(Monster.class).size();
                    String title = String.format("Tầng: %d | Quái còn lại: %d | Thời gian: %02d:%02d", floorNumber, mobsNow, remaining / 60, remaining % 60);
                    bar.setTitle(title);
                    double progress = Math.max(0.0, Math.min(1.0, remaining / (double) totalSeconds));
                    bar.setProgress(progress);
                }
                remaining--;
            }
        }.runTaskTimer(plugin, 20L, 20L);

        Set<UUID> party = new HashSet<>();
        for (Player p : players) party.add(p.getUniqueId());
        ActiveInstance instance = new ActiveInstance(instanceId, dungeon.getName(), floorNumber, world.getName(), party, Instant.now(), endTaskId, spawned);
        activeInstancesById.put(instanceId, instance);
        forceKeepBossChunksLoaded(instance, world);
        logger.info("Started dungeon instance: " + instanceId + " world=" + world.getName());
        if (spawned <= 0) {
            maybeScheduleBossIfNoMobs(instance, dungeon, floor, world);
        }
        return Optional.of(instanceId);
    }

    public void startInstanceAsync(String dungeonName, int floorNumber, List<Player> players, java.util.function.Consumer<Optional<String>> completion) {
        Dungeon dungeon = configManager.getDungeon(dungeonName).orElse(null);
        if (dungeon == null) { completion.accept(Optional.empty()); return; }

        Floor floor = dungeon.getFloor(floorNumber);
        if (floor == null) { completion.accept(Optional.empty()); return; }

        String instanceId = UUID.randomUUID().toString().substring(0, 8);
        String worldName = String.format("dgn_%s_f%d_%s", dungeon.getName().toLowerCase(), floorNumber, instanceId);

        instanceManager.createInstanceWorldAsync(floor.getTemplateId(), worldName).thenAccept(optWorld -> {
            if (optWorld.isEmpty()) { completion.accept(Optional.empty()); return; }
            World world = optWorld.get();
            Bukkit.getScheduler().runTask(plugin, () -> {
                activeWorlds.add(world.getName());
                worldToInstanceId.put(world.getName(), instanceId);

                try {
                    world.setDifficulty(org.bukkit.Difficulty.NORMAL);
                    world.setGameRule(org.bukkit.GameRule.DO_MOB_SPAWNING, false);
                    world.setGameRule(org.bukkit.GameRule.DO_DAYLIGHT_CYCLE, false);
                    world.setTime(18000L);
                } catch (Throwable ignored) {}

                Location spawn = safeCloneToWorld(floor.getSpawnLocation(), world).orElse(world.getSpawnLocation());
                for (Player player : players) {
                    if (player != null && player.isOnline()) {
                        player.teleport(spawn);
                        try {
                            player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1.0F, 1.0F);
                            player.addPotionEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.BLINDNESS, 60, 0, true, false, false));
                            player.sendTitle("§6" + dungeon.getName(), "§eMàn " + floorNumber, 10, 40, 10);
                        } catch (Throwable ignored) {}
                    }
                }

                for (var e : world.getLivingEntities()) {
                    if (e instanceof org.bukkit.entity.Player) continue;
                    if (!MythicMobsHook.isMythicMob(e)) {
                        logger.info("[Dungeon] Pre-spawn cleanup: Removing " + e.getType() + " at " + e.getLocation());
                        e.remove();
                    }
                }

                Bukkit.getPluginManager().callEvent(new DungeonFloorStartEvent(instanceId, dungeon.getName(), floorNumber, world, players));

                Bukkit.getScheduler().runTaskLater(plugin, () -> {
                    ActiveInstance inst = activeInstancesById.get(instanceId);
                    if (inst != null) {
                        setupProximitySpawning(inst, dungeon, floor, world, players);
                        glowingManager.applyPartyGlow(instanceId, players);
                    }
                }, 10L);

                long totalSeconds = Math.max(1L, dungeon.getTimeLimit().toSeconds());
                long delayTicks = totalSeconds * 20L;
                BukkitScheduler scheduler = Bukkit.getScheduler();
                int endTaskId = scheduler.runTaskLater(plugin, () -> endInstance(instanceId, false), delayTicks).getTaskId();

                int initialMobs = (int) world.getLivingEntities().stream().filter(e -> e instanceof org.bukkit.entity.Monster && MythicMobsHook.isMythicMob(e)).count();
                String initialTitle = String.format(
                        "§6§l✦ Màn: §e%d §7◆ §cQuái: §a%d §7◆ §b⏳ %02d:%02d",
                        floorNumber, initialMobs, totalSeconds / 60, totalSeconds % 60
                );

                BossBar hud = Bukkit.createBossBar(initialTitle, BarColor.BLUE, BarStyle.SEGMENTED_20);
                hud.setProgress(1.0);
                for (Player p : players) { if (p != null && p.isOnline()) hud.addPlayer(p); }
                hud.setVisible(true);
                bossBarByInstanceId.put(instanceId, hud);

                new org.bukkit.scheduler.BukkitRunnable() {
                    long remaining = totalSeconds;
                    @Override public void run() {
                        ActiveInstance inst = activeInstancesById.get(instanceId);
                        if (inst == null) { cancel(); return; }
                        if (remaining <= 0) { cancel(); return; }
                        BossBar bar = bossBarByInstanceId.get(instanceId);
                        if (bar != null) {
                            for (UUID uuid : inst.getPartyMembers()) {
                                Player p = Bukkit.getPlayer(uuid);
                                if (p != null && p.isOnline()) bar.addPlayer(p);
                            }
                            int mobsNow = (int) world.getLivingEntities().stream().filter(e -> e instanceof org.bukkit.entity.Monster && MythicMobsHook.isMythicMob(e)).count();
                            String title = String.format("§6§l✦ Màn: §e%d §7◆ §cQuái: §a%d §7◆ §b⏳ %02d:%02d", floorNumber, mobsNow, remaining / 60, remaining % 60);
                            bar.setTitle(title);
                            double progress = Math.max(0.0, Math.min(1.0, remaining / (double) totalSeconds));
                            bar.setProgress(progress);
                        }
                        remaining--;
                    }
                }.runTaskTimer(plugin, 20L, 20L);

                Set<UUID> party = new HashSet<>();
                for (Player p : players) party.add(p.getUniqueId());
                ActiveInstance instance = new ActiveInstance(instanceId, dungeon.getName(), floorNumber, world.getName(), party, Instant.now(), endTaskId, 0);
                activeInstancesById.put(instanceId, instance);
                forceKeepBossChunksLoaded(instance, world);
                logger.info("Started dungeon instance: " + instanceId + " world=" + world.getName());
                completion.accept(Optional.of(instanceId));
            });
        });
    }

    public void endInstance(String instanceId, boolean success) {
        ActiveInstance instance = activeInstancesById.remove(instanceId);
        if (instance == null) return;

        Bukkit.getScheduler().cancelTask(instance.getCountdownTaskId());
        String worldName = instance.getWorldName();
        activeWorlds.remove(worldName);
        worldToInstanceId.remove(worldName);
        bossByWorld.remove(worldName);
        BossBar bar = bossBarByInstanceId.remove(instanceId);
        if (bar != null) { bar.removeAll(); bar.setVisible(false); }

        Map<UUID, Double> damageMap = damageTracker.getDamageForWorld(worldName);
        double totalDamage = damageMap.values().stream().mapToDouble(Double::doubleValue).sum();

        if (success) {
            Dungeon dungeon = configManager.getDungeon(instance.getDungeonName()).orElse(null);
            if (dungeon != null) {
                Floor floor = dungeon.getFloor(instance.getFloorNumber());
                if (floor != null) {
                    Reward reward = floor.getReward();
                    distributeRewards(instance, reward, damageMap, totalDamage);
                    broadcastSuccessAndCelebrate(instance, damageMap);
                    for (UUID uuid : instance.getPartyMembers()) {
                        Player player = Bukkit.getPlayer(uuid);
                        if (player != null) {
                            Bukkit.getPluginManager().callEvent(new PlayerCompleteDungeonFloorEvent(
                                player,
                                instance.getInstanceId(),
                                instance.getDungeonName(),
                                instance.getFloorNumber(),
                                true,
                                damageMap
                            ));
                            sendToHub(player);
                        }
                    }
                }
            }
        } else {
            for (UUID uuid : instance.getPartyMembers()) {
                Player player = Bukkit.getPlayer(uuid);
                if (player != null) {
                    logPlayerDamage(player.getName(), damageMap.getOrDefault(uuid, 0D));
                    sendToHub(player);
                    Bukkit.getPluginManager().callEvent(new PlayerCompleteDungeonFloorEvent(
                        player,
                        instance.getInstanceId(),
                        instance.getDungeonName(),
                        instance.getFloorNumber(),
                        false,
                        damageMap
                    ));
                }
            }
        }

        // Cleanup
        damageTracker.clearWorld(worldName);
        proximitySpawnerManager.cleanupInstance(instanceId);
        glowingManager.removeAllGlow(instanceId);
        boolean deleted = instanceManager.deleteInstanceWorld(worldName);
        if (!deleted) {
            // logger.warning("World delete reported failure for: " + worldName);
        }
        Bukkit.getPluginManager().callEvent(new DungeonFloorEndEvent(
            instance.getInstanceId(),
            instance.getDungeonName(),
            instance.getFloorNumber(),
            Bukkit.getWorld(worldName),
            success,
            damageMap
        ));
       // logger.info("Ended dungeon instance: " + instanceId + " (success=" + success + ")");
    }

    public boolean isActiveInstanceWorld(String worldName) {
        return activeWorlds.contains(worldName);
    }

    public Optional<String> getInstanceIdByWorld(String worldName) {
        return Optional.ofNullable(worldToInstanceId.get(worldName));
    }

    public Optional<ActiveInstance> getActiveInstanceById(String instanceId) {
        return Optional.ofNullable(activeInstancesById.get(instanceId));
    }

    public void registerBoss(String worldName, UUID bossUuid) {
        if (worldName == null || bossUuid == null) return;
        bossByWorld.computeIfAbsent(worldName, k -> new java.util.HashSet<>()).add(bossUuid);
    }

    public boolean isBoss(String worldName, UUID entityUuid) {
        java.util.Set<UUID> set = bossByWorld.get(worldName);
        return set != null && set.contains(entityUuid);
    }

    public void onBossKilled(String worldName, UUID bossUuid) {
        Optional<String> instIdOpt = getInstanceIdByWorld(worldName);
        if (instIdOpt.isEmpty()) return;
        String instId = instIdOpt.get();
        ActiveInstance inst = activeInstancesById.get(instId);
        if (inst == null) return;
        java.util.Set<UUID> set = bossByWorld.get(worldName);
        if (set != null) set.remove(bossUuid);

        Dungeon dungeon = configManager.getDungeon(inst.getDungeonName()).orElse(null);
        Floor floor = dungeon != null ? dungeon.getFloor(inst.getFloorNumber()) : null;
        com.phuongaz.dungeon.models.BossDialogues mapped = dialoguesByBossId.remove(bossUuid);
        if (mapped != null) {
            scheduleDialogueGroup(inst, mapped.getAfterDeath());
        } else if (floor != null) {
            scheduleDialogueGroup(inst, floor.getBossDialogues().getAfterDeath());
        }

        if (!inst.isSpawnBossesTogether()) {
            java.util.List<com.phuongaz.dungeon.models.BossSpawn> plan = inst.getBossSpawns();
            if (plan != null && inst.getNextBossIndex() < plan.size()) {
                if (floor != null) startBossCountdown(inst, floor);
                return;
            }
        }

        java.util.Set<UUID> remaining = bossByWorld.get(worldName);
        boolean anyAlive = remaining != null && !remaining.isEmpty();
        if (!anyAlive) {
            onBossDefeated(worldName, null);
        }
    }

    public void onBossDefeated(String worldName, org.bukkit.entity.Entity bossEntity) {
        Optional<String> instIdOpt = getInstanceIdByWorld(worldName);
        if (instIdOpt.isEmpty()) return;
        String instanceId = instIdOpt.get();
        ActiveInstance instance = activeInstancesById.get(instanceId);
        if (instance == null) return;

        BossBar hpBar = bossHealthBarByInstanceId.remove(instanceId);
        if (hpBar != null) { hpBar.removeAll(); hpBar.setVisible(false); }
        Integer hpTask = bossHealthTaskByInstanceId.remove(instanceId);
        if (hpTask != null) Bukkit.getScheduler().cancelTask(hpTask);
        Integer lowTask = bossLowHpWatchTaskByInstanceId.remove(instanceId);
        if (lowTask != null) Bukkit.getScheduler().cancelTask(lowTask);

        Map<UUID, Double> damageMap = damageTracker.getDamageForWorld(worldName);
        double totalDamage = damageMap.values().stream().mapToDouble(Double::doubleValue).sum();
        Dungeon dungeon = configManager.getDungeon(instance.getDungeonName()).orElse(null);
        Floor floor = dungeon != null ? dungeon.getFloor(instance.getFloorNumber()) : null;
        if (floor != null) {
            distributeRewards(instance, floor.getReward(), damageMap, totalDamage);
            broadcastSuccessAndCelebrate(instance, damageMap);
        }

        long windowTicks = 5L * 60L * 20L;
        World world = Bukkit.getWorld(worldName);
        if (world != null) {
            final AtomicInteger shots = new AtomicInteger(0);
            final AtomicInteger taskIdRef = new AtomicInteger(-1);
            int fireworkTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
                if (shots.getAndIncrement() >= 5) {
                    Bukkit.getScheduler().cancelTask(taskIdRef.get());
                    return;
                }
                for (UUID uuid : instance.getPartyMembers()) {
                    Player p = Bukkit.getPlayer(uuid);
                    if (p == null || !p.isOnline()) continue;
                    try {
                        Firework fw = p.getWorld().spawn(p.getLocation(), Firework.class);
                        FireworkMeta meta = fw.getFireworkMeta();
                        meta.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE).withColor(Color.AQUA, Color.LIME, Color.FUCHSIA).withFlicker().withTrail().build());
                        meta.setPower(1);
                        fw.setFireworkMeta(meta);
                    } catch (Throwable ignored) {}
                }
            }, 0L, 40L).getTaskId();
            taskIdRef.set(fireworkTask);

            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                Bukkit.getScheduler().cancelTask(fireworkTask);
                if (activeInstancesById.containsKey(instanceId)) {
                    for (UUID uuid : instance.getPartyMembers()) {
                        Player p = Bukkit.getPlayer(uuid);
                        if (p != null && p.isOnline()) sendToHub(p);
                    }
                    endInstance(instanceId, true);
                }
            }, windowTicks);
        }

        boolean isLastFloor = dungeon != null && instance.getFloorNumber() >= dungeon.getFloorsByNumber().size();
        for (UUID uuid : instance.getPartyMembers()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null || !p.isOnline()) continue;
            if (isLastFloor) {
                p.sendMessage("§eBạn đã hoàn thành dungeon! §7Sử dụng lệnh §b/dungeon end §7để thoát.");
            } else {
                p.sendMessage("§aBạn có muốn lên tầng tiếp theo không? §7Gõ §b/dungeon next §7để lên tầng tiếp theo hoặc §b/dungeon end §7để thoát.");
            }
        }
    }

    public void onRegularMobKilled(String worldName) {
        Optional<String> instIdOpt = getInstanceIdByWorld(worldName);
        if (instIdOpt.isEmpty()) {
            System.out.println("[Dungeon] onRegularMobKilled: No instance found for world " + worldName);
            return;
        }
        String instId = instIdOpt.get();
        ActiveInstance inst = activeInstancesById.get(instId);
        if (inst == null) {
            System.out.println("[Dungeon] onRegularMobKilled: No active instance found for ID " + instId);
            return;
        }
        
        boolean allMobsDefeated = proximitySpawnerManager.areAllMobsDefeated(instId);
        int aliveMobCount = proximitySpawnerManager.getAliveMobCount(instId);
        int spawnedMobCount = proximitySpawnerManager.getSpawnedMobCount(instId);
        int killedMobCount = proximitySpawnerManager.getKilledMobCount(instId);
        int totalSpawners = proximitySpawnerManager.getTotalSpawnerCount(instId);
        
        System.out.println("[Dungeon] Proximity mob killed in world " + worldName + 
                          ": " + aliveMobCount + " alive, " + spawnedMobCount + " spawned, " + killedMobCount + " killed, " + totalSpawners + " total, allDefeated: " + allMobsDefeated);
        
        // Remaining mobs = total - killed ;
        int remainingMobs = totalSpawners - killedMobCount;
        inst.setRegularMobsRemaining(remainingMobs);
        System.out.println("[Dungeon] Updated mob counter: " + remainingMobs + " remaining (total: " + totalSpawners + ", killed: " + killedMobCount + ")");
        
        if (inst.isBossScheduledOrSpawned()) {
            World world = Bukkit.getWorld(worldName);
            if (world != null) keepBossChunksLoadedFromTracking(inst, world);
        }
        
        if (allMobsDefeated && !inst.isBossScheduledOrSpawned()) {
            System.out.println("[Dungeon] All proximity mobs defeated, checking for boss spawn...");
            Dungeon dungeon = configManager.getDungeon(inst.getDungeonName()).orElse(null);
            if (dungeon == null) return;
            Floor floor = dungeon.getFloor(inst.getFloorNumber());
            if (floor == null) return;
            if ((floor.getBosses() == null || floor.getBosses().isEmpty()) && (floor.getBossId() == null || floor.getBossId().isBlank())) {
                System.out.println("[Dungeon] No boss configured, scheduling completion grace period");
                scheduleCompletionGrace(inst, worldName, 60L);
            } else {
                System.out.println("[Dungeon] Boss configured, starting boss countdown");
                inst.setBossPlan(floor.getBosses(), floor.isBossesSpawnTogether());
                startBossCountdown(inst, floor);
            }
        }
    }

    private void scheduleCompletionGrace(ActiveInstance instance, String worldName, long ticks) {
        Integer prev = completionWaitTaskByInstanceId.remove(instance.getInstanceId());
        if (prev != null) Bukkit.getScheduler().cancelTask(prev);
        int tid = Bukkit.getScheduler().runTaskLater(plugin, () -> {
            World world = Bukkit.getWorld(worldName);
            if (world == null) return;
            long remaining = world.getLivingEntities().stream()
                .filter(e -> e instanceof org.bukkit.entity.Monster)
                .count();
            if (remaining <= 0) {
                instance.setBossScheduledOrSpawned(true);
                onBossDefeated(worldName, null);
            }
        }, ticks).getTaskId();
        completionWaitTaskByInstanceId.put(instance.getInstanceId(), tid);
    }

    private void keepEntityChunkLoaded(ActiveInstance instance, Location loc) {
        if (loc == null || loc.getWorld() == null) return;
        int cx = loc.getBlockX() >> 4;
        int cz = loc.getBlockZ() >> 4;
        String key = cx + "," + cz;
        instance.addForcedChunkKey(key);
        loc.getWorld().setChunkForceLoaded(cx, cz, true);
    }

    private void forceKeepBossChunksLoaded(ActiveInstance instance, World world) {
        // Keep spawn chunk at least
        Location base = world.getSpawnLocation();
        keepEntityChunkLoaded(instance, base);
    }

    private void keepBossChunksLoadedFromTracking(ActiveInstance instance, World world) {
        for (String key : instance.getForcedChunkKeys()) {
            String[] parts = key.split(",");
            if (parts.length != 2) continue;
            try {
                int cx = Integer.parseInt(parts[0]);
                int cz = Integer.parseInt(parts[1]);
                world.setChunkForceLoaded(cx, cz, true);
            } catch (NumberFormatException ignored) {}
        }
    }

    public void shutdown() {
        new ArrayList<>(activeInstancesById.keySet()).forEach(id -> endInstance(id, false));
    }

    /**
     * Setup proximity-based mob spawning for a floor.
     */
    private void setupProximitySpawning(ActiveInstance instance, Dungeon dungeon, Floor floor, World world, List<Player> players) {
        String instanceId = instance.getInstanceId();
        
        // Create proximity spawners from mob-spawns config
        List<com.phuongaz.dungeon.models.ProximitySpawner> proximitySpawners = new ArrayList<>();
        double defaultTriggerDistance = 15.0; // Default trigger distance in blocks
        
        if (!floor.getMobSpawns().isEmpty()) {
            int spawnerIndex = 0;
            for (var mobSpawn : floor.getMobSpawns()) {
                Location spawnLoc = safeCloneToWorld(mobSpawn.getLocation(), world).orElse(world.getSpawnLocation());
                String spawnerId = instanceId + "_spawner_" + spawnerIndex++;
                double triggerDistance = mobSpawn.getTriggerDistance(); // Use config value
                
                com.phuongaz.dungeon.models.ProximitySpawner spawner = new com.phuongaz.dungeon.models.ProximitySpawner(
                    mobSpawn.getMobId(),
                    spawnLoc,
                    triggerDistance,
                    spawnerId
                );
                proximitySpawners.add(spawner);
            }
        } else if (floor.getMobId() != null && !floor.getMobId().isBlank()) {
            // Fallback: create spawners around spawn location for legacy mob config
            Location baseSpawn = safeCloneToWorld(floor.getSpawnLocation(), world).orElse(world.getSpawnLocation());
            int count = Math.max(0, floor.getMobs());
            
            for (int i = 0; i < count; i++) {
                Location spawnLoc = baseSpawn.clone().add((i % 5) * 3, 0, (i / 5) * 3);
                String spawnerId = instanceId + "_legacy_spawner_" + i;
                
                com.phuongaz.dungeon.models.ProximitySpawner spawner = new com.phuongaz.dungeon.models.ProximitySpawner(
                    floor.getMobId(),
                    spawnLoc,
                    defaultTriggerDistance,
                    spawnerId
                );
                proximitySpawners.add(spawner);
            }
        }
        
        if (!proximitySpawners.isEmpty()) {
            proximitySpawnerManager.registerSpawners(instanceId, proximitySpawners);
            
            List<UUID> playerUuids = new ArrayList<>();
            for (Player p : players) {
                playerUuids.add(p.getUniqueId());
            }
            proximitySpawnerManager.startProximityChecking(instanceId, playerUuids);
            
            instance.setRegularMobsRemaining(proximitySpawners.size());
            
            logger.info("[Dungeon] Setup " + proximitySpawners.size() + " proximity spawners for instance " + instanceId);
            
            for (int i = 0; i < proximitySpawners.size(); i++) {
                var spawner = proximitySpawners.get(i);
                logger.info("[Dungeon] Spawner " + i + ": " + spawner.getMobId() + 
                          " at " + spawner.getSpawnLocation() + 
                          " trigger: " + spawner.getTriggerDistance());
            }
        } else {
            logger.info("[Dungeon] No mobs configured, checking for boss spawn immediately");
            maybeScheduleBossIfNoMobs(instance, dungeon, floor, world);
        }
    }

    public boolean requestNextFloor(UUID playerId) {
        Optional<ActiveInstance> instOpt = findInstanceByMember(playerId);
        if (instOpt.isEmpty()) return false;
        ActiveInstance inst = instOpt.get();
        if (partyManager != null) {
            var partyOpt = partyManager.getParty(playerId);
            if (partyOpt.isEmpty() || !partyOpt.get().isLeader(playerId)) {
                org.bukkit.entity.Player p = org.bukkit.Bukkit.getPlayer(playerId);
                if (p != null) p.sendMessage("§cChỉ party leader mới được dùng /dungeon next.");
                return false;
            }
        }
        Dungeon dungeon = configManager.getDungeon(inst.getDungeonName()).orElse(null);
        if (dungeon == null) return false;
        int current = inst.getFloorNumber();
        boolean isLast = current >= dungeon.getFloorsByNumber().size();
        if (isLast) return false;

        org.bukkit.World world = org.bukkit.Bukkit.getWorld(inst.getWorldName());
        if (world != null) {
            long monsters = world.getLivingEntities().stream().filter(e -> e instanceof org.bukkit.entity.Monster).count();
            java.util.Set<java.util.UUID> trackedBosses = bossByWorld.getOrDefault(world.getName(), java.util.Collections.emptySet());
            boolean cleared = inst.getRegularMobsRemaining() <= 0 && trackedBosses.isEmpty() && monsters <= 0;
            if (!cleared) {
                org.bukkit.entity.Player requester = org.bukkit.Bukkit.getPlayer(playerId);
                if (requester != null) requester.sendMessage("§cBạn chưa thể lên tầng tiếp theo. Hãy tiêu diệt toàn bộ quái/boss còn lại!");
                return false;
            }
        }

        Floor currentFloor = dungeon.getFloor(current);
        if (currentFloor != null) {
            java.util.List<String> req = currentFloor.getRequiredItems();
            if (req != null && !req.isEmpty()) {
                org.bukkit.entity.Player requester = org.bukkit.Bukkit.getPlayer(playerId);
                if (requester == null || !requester.isOnline()) return false;
                java.util.Map<String, Integer> lacking = new java.util.LinkedHashMap<>();
                for (String name : req) {
                    if (name == null || name.isBlank()) continue;
                    int have = countItemsByDisplayName(requester, name);
                    if (have <= 0) lacking.put(name, 1);
                }
                if (!lacking.isEmpty()) {
                    requester.sendMessage("§cBạn thiếu vật phẩm để lên tầng tiếp theo: §e" + String.join(", ", lacking.keySet()));
                    return false;
                }
                for (String name : req) {
                    consumeOneByDisplayName(requester, name);
                }
                requester.sendMessage("§aĐã sử dụng vật phẩm yêu cầu. Đang chuyển tầng...");
            }
        }

        List<Player> players = new ArrayList<>();
        for (UUID uuid : inst.getPartyMembers()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null && p.isOnline()) players.add(p);
        }
        endInstance(inst.getInstanceId(), true);
        int nextFloor = current + 1;
        startInstanceAsync(inst.getDungeonName(), nextFloor, players, ignored -> {});
        return true;
    }

    private int countItemsByDisplayName(org.bukkit.entity.Player player, String displayName) {
        int count = 0;
        try {
            org.bukkit.inventory.PlayerInventory inv = player.getInventory();
            for (org.bukkit.inventory.ItemStack is : inv.getContents()) {
                if (is == null) continue;
                if (!is.hasItemMeta()) continue;
                org.bukkit.inventory.meta.ItemMeta meta = is.getItemMeta();
                String dn = null;
                try { if (meta != null && meta.displayName() != null) {
                    dn = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(meta.displayName());
                } } catch (Throwable ignored) {}
                if (dn == null || dn.isBlank()) {
                    String plain = meta != null ? meta.getDisplayName() : null;
                    if (plain != null && plain.equalsIgnoreCase(displayName)) count += is.getAmount();
                } else {
                    if (dn.equalsIgnoreCase(displayName)) count += is.getAmount();
                }
            }
        } catch (Throwable ignored) {}
        return count;
    }

    private void consumeOneByDisplayName(org.bukkit.entity.Player player, String displayName) {
        try {
            org.bukkit.inventory.PlayerInventory inv = player.getInventory();
            for (int i = 0; i < inv.getSize(); i++) {
                org.bukkit.inventory.ItemStack is = inv.getItem(i);
                if (is == null) continue;
                if (!is.hasItemMeta()) continue;
                org.bukkit.inventory.meta.ItemMeta meta = is.getItemMeta();
                String dn = null;
                try { if (meta != null && meta.displayName() != null) {
                    dn = net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer.legacySection().serialize(meta.displayName());
                } } catch (Throwable ignored) {}
                boolean match;
                if (dn == null || dn.isBlank()) {
                    String plain = meta != null ? meta.getDisplayName() : null;
                    match = plain != null && plain.equalsIgnoreCase(displayName);
                } else {
                    match = dn.equalsIgnoreCase(displayName);
                }
                if (match) {
                    int amt = is.getAmount();
                    if (amt <= 1) inv.setItem(i, null);
                    else is.setAmount(amt - 1);
                    return;
                }
            }
        } catch (Throwable ignored) {}
    }

    private void distributeRewards(ActiveInstance instance, Reward reward, Map<UUID, Double> damageMap, double totalDamage) {
        for (UUID uuid : instance.getPartyMembers()) {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null) continue;
            double playerDamage = damageMap.getOrDefault(uuid, 0D);
            double share = (totalDamage <= 0) ? 0 : playerDamage / totalDamage;
            int expShare = (int) Math.round(reward.getExp() * share);
            if (expShare > 0) {
                player.giveExp(expShare);
            }
        }
        if (reward.getDropLocation() != null && reward.getItems() != null) {
            for (var item : reward.getItems()) {
                reward.getDropLocation().getWorld().dropItemNaturally(reward.getDropLocation(), item);
            }
        }
    }

    private void sendToHub(Player player) {
        String hubCommand = plugin.getConfig().getString("hub-command", "hub");
        player.performCommand(hubCommand);
    }

    private void logPlayerDamage(String playerName, double damage) {
        logger.info("Player '" + playerName + "' dealt total damage: " + String.format(Locale.US, "%.2f", damage));
    }

    private static Optional<Location> safeCloneToWorld(Location source, World world) {
        if (source == null || world == null) return Optional.empty();
        return Optional.of(new Location(world, source.getX(), source.getY(), source.getZ(), source.getYaw(), source.getPitch()));
    }

    private int spawnFloorMobs(Dungeon dungeon, Floor floor, World world) {
        if (!MythicMobsHook.isPresent()) {
            logger.warning("[Dungeon] MythicMobs not present, cannot spawn mobs!");
            return 0;
        }
        String mobId = floor.getMobId();
        String base = (mobId != null ? mobId : "Unknown") + "_" + dungeon.getName() + "_Floor" + floor.getNumber();
        Location spawn = safeCloneToWorld(floor.getSpawnLocation(), world).orElse(world.getSpawnLocation());
        int totalSpawned = 0;
        int attemptedSpawns = 0;
        
        java.util.Set<String> chunksToLoad = new java.util.HashSet<>();
        
        if (!floor.getMobSpawns().isEmpty()) {
            for (var ms : floor.getMobSpawns()) {
                Location target = safeCloneToWorld(ms.getLocation(), world).orElse(spawn);
                int cx = target.getBlockX() >> 4;
                int cz = target.getBlockZ() >> 4;
                String chunkKey = cx + "," + cz;
                if (!chunksToLoad.contains(chunkKey)) {
                    world.loadChunk(cx, cz);
                    world.setChunkForceLoaded(cx, cz, true);
                    chunksToLoad.add(chunkKey);
                    logger.info("[Dungeon] Force-loaded chunk " + cx + "," + cz + " for mob spawn");
                }
            }
            
            int idx = 1;
            for (var ms : floor.getMobSpawns()) {
                Location target = safeCloneToWorld(ms.getLocation(), world).orElse(spawn);
                attemptedSpawns++;
                logger.info("[Dungeon] Attempting to spawn mob: " + ms.getMobId() + " at " + target);
                var spawnedOpt = MythicMobsHook.spawnMob(ms.getMobId(), target, base + "_Mob" + (idx++));
                if (spawnedOpt.isPresent()) {
                    var ent = spawnedOpt.get();
                    ent.addScoreboardTag("dungeon_mob");
                    totalSpawned++;
                    logger.info("[Dungeon] Successfully spawned mob: " + ms.getMobId() + " with UUID: " + ent.getUniqueId());
                } else {
                    logger.warning("[Dungeon] Failed to spawn mob: " + ms.getMobId() + " at " + target);
                }
            }
        } else if (mobId != null && !mobId.isBlank()) {
            int count = Math.max(0, floor.getMobs());
            for (int i = 0; i < count; i++) {
                Location loc = spawn.clone().add((i % 5) * 2, 0, (i / 5) * 2);
                attemptedSpawns++;
                var spawnedOpt = MythicMobsHook.spawnMob(mobId, loc, base + "_Mob" + (i + 1));
                if (spawnedOpt.isPresent()) {
                    var ent = spawnedOpt.get();
                    ent.addScoreboardTag("dungeon_mob");
                    totalSpawned++;
                } else {
                    logger.warning("[Dungeon] Failed to spawn mob: " + mobId + " at " + loc);
                }
            }
        }
        logger.info("[Dungeon] Spawn summary: " + totalSpawned + "/" + attemptedSpawns + " mobs spawned successfully");
        return totalSpawned;
    }

    private void maybeScheduleBossIfNoMobs(ActiveInstance instance, Dungeon dungeon, Floor floor, World world) {
        if (instance == null || floor == null || world == null) return;
        if (instance.getRegularMobsRemaining() > 0) return;
        if (instance.isBossScheduledOrSpawned()) return;
        if (floor.getBossId() == null || floor.getBossId().isBlank()) {
            instance.setBossScheduledOrSpawned(true);
            onBossDefeated(world.getName(), null);
            return;
        }
        startBossCountdown(instance, floor);
    }

    private void startBossCountdown(ActiveInstance instance, Floor floor) {
        instance.setBossScheduledOrSpawned(true);
        int countdownSeconds = Math.max(1, floor.getBossCountdownSeconds());
        java.util.List<com.phuongaz.dungeon.models.BossSpawn> planForCountdown = instance.getBossSpawns();
        if (planForCountdown != null && !planForCountdown.isEmpty() && !instance.isSpawnBossesTogether()) {
            int idx = Math.max(0, instance.getNextBossIndex());
            if (idx < planForCountdown.size()) {
                com.phuongaz.dungeon.models.BossSpawn next = planForCountdown.get(idx);
                if (next.getCountdownSecondsOverride() != null && next.getCountdownSecondsOverride() > 0) {
                    countdownSeconds = next.getCountdownSecondsOverride();
                }
            }
        }
        for (UUID uuid : instance.getPartyMembers()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null && p.isOnline()) p.sendMessage("§eBoss sẽ xuất hiện sau §c" + countdownSeconds + "§es!");
        }

        com.phuongaz.dungeon.models.DialogueGroup beforeSpawn = floor.getBossDialogues().getBeforeSpawn();
        if (planForCountdown != null && !planForCountdown.isEmpty() && !instance.isSpawnBossesTogether()) {
            int idx = Math.max(0, instance.getNextBossIndex());
            if (idx < planForCountdown.size()) {
                com.phuongaz.dungeon.models.BossSpawn next = planForCountdown.get(idx);
                if (next.getDialogues() != null && next.getDialogues().getBeforeSpawn() != null && !next.getDialogues().getBeforeSpawn().getLines().isEmpty()) {
                    beforeSpawn = next.getDialogues().getBeforeSpawn();
                }
            }
        }
        scheduleDialogueGroup(instance, beforeSpawn);

        final int startSeconds = countdownSeconds;
        new BukkitRunnable() {
            int seconds = startSeconds;
            @Override public void run() {
                World world = Bukkit.getWorld(instance.getWorldName());
                if (world == null) { cancel(); return; }
                for (UUID uuid : instance.getPartyMembers()) {
                    Player p = Bukkit.getPlayer(uuid);
                    if (p == null || !p.isOnline()) continue;
                    try {
                        p.sendActionBar(Component.text("§eBoss xuất hiện sau §c" + seconds + "§es"));
                        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_PLING, 1.0f, 1.6f);
                    } catch (Throwable ignored) {}
                }
                seconds--;
                if (seconds < 0) {
                    Location baseSpawn = safeCloneToWorld(floor.getSpawnLocation(), world).orElse(world.getSpawnLocation());
                    Location bossLoc = floor.getBossSpawn() != null ? safeCloneToWorld(floor.getBossSpawn(), world).orElse(baseSpawn.clone().add(5, 0, 5)) : baseSpawn.clone().add(5, 0, 5);
                    java.util.List<com.phuongaz.dungeon.models.BossSpawn> plan = instance.getBossSpawns();
                    boolean together = instance.isSpawnBossesTogether();
                    if (plan == null || plan.isEmpty()) {
                        MythicMobsHook.spawnMob(floor.getBossId(), bossLoc, null).ifPresent(boss -> {
                            boss.addScoreboardTag("dungeon_mob");
                            registerBoss(world.getName(), boss.getUniqueId());
                            setupBossHealthBar(instance, boss);
                            keepEntityChunkLoaded(instance, boss.getLocation());
                            tagBossSummoningMinions(boss);
                            glowingManager.applyMobGlow(instance.getInstanceId(), boss);
                            com.phuongaz.dungeon.models.BossDialogues dl = floor.getBossDialogues();
                            dialoguesByBossId.put(boss.getUniqueId(), dl);
                            scheduleDialogueGroup(instance, dl.getAfterSpawn());
                            watchBossForLowHealth(instance, boss, dl.getBeforeDeath());
                        });
                    } else if (together) {
                        for (com.phuongaz.dungeon.models.BossSpawn bs : plan) {
                            Location loc = bs.getLocation() != null ? safeCloneToWorld(bs.getLocation(), world).orElse(bossLoc) : bossLoc;
                            MythicMobsHook.spawnMob(bs.getMobId(), loc, null).ifPresent(boss -> {
                                boss.addScoreboardTag("dungeon_mob");
                                registerBoss(world.getName(), boss.getUniqueId());
                                keepEntityChunkLoaded(instance, boss.getLocation());
                                tagBossSummoningMinions(boss);
                                glowingManager.applyMobGlow(instance.getInstanceId(), boss);
                                com.phuongaz.dungeon.models.BossDialogues dl = bs.getDialogues() != null ? bs.getDialogues() : floor.getBossDialogues();
                                dialoguesByBossId.put(boss.getUniqueId(), dl);
                                scheduleDialogueGroup(instance, dl.getAfterSpawn());
                                watchBossForLowHealth(instance, boss, dl.getBeforeDeath());
                            });
                        }
                    } else {
                        int idx = Math.max(0, instance.getNextBossIndex());
                        if (idx < plan.size()) {
                            com.phuongaz.dungeon.models.BossSpawn bs = plan.get(idx);
                            Location loc = bs.getLocation() != null ? safeCloneToWorld(bs.getLocation(), world).orElse(bossLoc) : bossLoc;
                            MythicMobsHook.spawnMob(bs.getMobId(), loc, null).ifPresent(boss -> {
                                boss.addScoreboardTag("dungeon_mob");
                                registerBoss(world.getName(), boss.getUniqueId());
                                instance.incrementNextBossIndex();
                                setupBossHealthBar(instance, boss);
                                keepEntityChunkLoaded(instance, boss.getLocation());
                                tagBossSummoningMinions(boss);

                                glowingManager.applyMobGlow(instance.getInstanceId(), boss);
                                com.phuongaz.dungeon.models.BossDialogues dl = bs.getDialogues() != null ? bs.getDialogues() : floor.getBossDialogues();
                                dialoguesByBossId.put(boss.getUniqueId(), dl);
                                scheduleDialogueGroup(instance, dl.getAfterSpawn());
                                watchBossForLowHealth(instance, boss, dl.getBeforeDeath());
                            });
                        }
                    }
                    for (UUID uuid : instance.getPartyMembers()) {
                        Player p = Bukkit.getPlayer(uuid);
                        if (p != null && p.isOnline()) {
                            p.sendActionBar(Component.text("§cBOSS §7đã xuất hiện!"));
                            p.playSound(p.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1.0f, 1.0f);
                        }
                    }
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    private void scheduleDialogueGroup(ActiveInstance instance, com.phuongaz.dungeon.models.DialogueGroup group) {
        if (group == null) return;
        java.util.List<String> lines = group.getLines();
        if (lines == null || lines.isEmpty()) return;
        long interval = Math.max(1L, group.getIntervalTicks());
        final int[] index = {0};
        final java.util.concurrent.atomic.AtomicInteger taskIdRef = new java.util.concurrent.atomic.AtomicInteger(-1);
        int taskId = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (index[0] >= lines.size()) {
                Bukkit.getScheduler().cancelTask(taskIdRef.get());
                return;
            }
            String msg = lines.get(index[0]++);
            for (java.util.UUID uuid : instance.getPartyMembers()) {
                org.bukkit.entity.Player p = org.bukkit.Bukkit.getPlayer(uuid);
                if (p != null && p.isOnline()) p.sendMessage("§6[BOSS] §f" + msg);
            }
        }, 0L, interval).getTaskId();
        taskIdRef.set(taskId);
    }

    private void watchBossForLowHealth(ActiveInstance instance, org.bukkit.entity.LivingEntity boss, com.phuongaz.dungeon.models.DialogueGroup lowHpGroup) {
        if (lowHpGroup == null || lowHpGroup.getLines().isEmpty()) return;
        final boolean[] triggered = {false};
        final java.util.concurrent.atomic.AtomicInteger taskIdRef = new java.util.concurrent.atomic.AtomicInteger(-1);
        int taskId = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (boss == null || boss.isDead()) { Bukkit.getScheduler().cancelTask(taskIdRef.get()); return; }
            double current = boss.getHealth();
            if (!triggered[0] && current <= 20.0) {
                triggered[0] = true;
                scheduleDialogueGroup(instance, lowHpGroup);
            }
        }, 0L, 10L).getTaskId();
        taskIdRef.set(taskId);
        bossLowHpWatchTaskByInstanceId.put(instance.getInstanceId(), taskId);
    }

    private void setupBossHealthBar(ActiveInstance instance, LivingEntity boss) {
        String instanceId = instance.getInstanceId();
        String display = boss.getCustomName() != null && !boss.getCustomName().isBlank() ? boss.getCustomName() : "§cBoss";
        BossBar bar = Bukkit.createBossBar(display, BarColor.RED, BarStyle.SEGMENTED_20);
        bar.setVisible(true);
        for (UUID uuid : instance.getPartyMembers()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p != null && p.isOnline()) bar.addPlayer(p);
        }
        bossHealthBarByInstanceId.put(instanceId, bar);

        int taskId = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            if (boss == null || boss.isDead()) {
                bar.removeAll();
                bar.setVisible(false);
                bossHealthBarByInstanceId.remove(instanceId);
                Integer tid = bossHealthTaskByInstanceId.remove(instanceId);
                if (tid != null) Bukkit.getScheduler().cancelTask(tid);
                return;
            }
            double max = 1.0;
            try {
                max = boss.getMaxHealth();
            } catch (Throwable ignored) {}
            double current = boss.getHealth();
            double progress = (max <= 0) ? 1.0 : Math.max(0.0, Math.min(1.0, current / max));
            bar.setProgress(progress);
            String base = boss.getCustomName() != null && !boss.getCustomName().isBlank() ? boss.getCustomName() : "§cBoss";
            bar.setTitle(String.format(base + " §7(§c%.0f§7/§c%.0f§7)", current, max));
            for (UUID uuid : instance.getPartyMembers()) {
                Player p = Bukkit.getPlayer(uuid);
                if (p != null && p.isOnline()) bar.addPlayer(p);
            }
        }, 0L, 5L).getTaskId();
        bossHealthTaskByInstanceId.put(instanceId, taskId);
    }


    private void tagBossSummoningMinions(LivingEntity boss) {
        World world = boss.getWorld();
        final UUID bossId = boss.getUniqueId();
        final int[] runs = {0};
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            runs[0]++;
            if (runs[0] > 20) return; // ~20 seconds
            if (boss.isDead() || boss.getWorld() != world) return;
            for (LivingEntity le : world.getLivingEntities()) {
                if (le.getUniqueId().equals(bossId)) continue;
                if (!(le instanceof org.bukkit.entity.Monster)) continue;
                if (le.getScoreboardTags().contains("dungeon_mob")) continue; // our configured mobs/boss already tagged
                // If close to boss and freshly spawned, tag as summoned
                if (le.getLocation().distanceSquared(boss.getLocation()) <= (16 * 16)) {
                    le.addScoreboardTag("dungeon_summoned");
                }
            }
        }, 20L, 20L);
    }

    private void broadcastSuccessAndCelebrate(ActiveInstance instance, Map<UUID, Double> damageMap) {
        String partyName = "Party";
        List<String> memberNames = new ArrayList<>();
        UUID leaderId = null;
        for (UUID uuid : instance.getPartyMembers()) {
            Player p = Bukkit.getPlayer(uuid);
            String name = p != null ? p.getName() : (Bukkit.getOfflinePlayer(uuid).getName());
            if (name != null) memberNames.add(name);
            if (leaderId == null) leaderId = uuid;
        }
        if (leaderId != null && partyManager != null) {
            var partyOpt = partyManager.getParty(leaderId);
            if (partyOpt.isPresent()) {
                var party = partyOpt.get();
                var leader = Bukkit.getOfflinePlayer(party.getLeaderId());
                partyName = leader != null && leader.getName() != null ? ("Party " + leader.getName()) : "Party";
            }
        }

        List<Map.Entry<UUID, Double>> ranking = new ArrayList<>(damageMap.entrySet());
        ranking.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        List<String> statLines = new ArrayList<>();
        for (Map.Entry<UUID, Double> e : ranking) {
            String name = Optional.ofNullable(Bukkit.getOfflinePlayer(e.getKey()).getName()).orElse("?");
            statLines.add(name + ": " + String.format(Locale.US, "%.0f", e.getValue()));
        }

        String msg = String.format("§a%s §fgồm những thành viên §e[%s] §fđã vượt qua §b%s §ftầng §d%d§f!", partyName, String.join(", ", memberNames), instance.getDungeonName(), instance.getFloorNumber());
        Bukkit.broadcastMessage(msg);
        if (!statLines.isEmpty()) Bukkit.broadcastMessage("§7Thống kê sát thương: §6" + String.join("§7, §6", statLines));

        for (UUID uuid : instance.getPartyMembers()) {
            Player p = Bukkit.getPlayer(uuid);
            if (p == null) continue;
            try {
                p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 1.0f);
                Firework fw = p.getWorld().spawn(p.getLocation(), Firework.class);
                FireworkMeta meta = fw.getFireworkMeta();
                meta.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE).withColor(Color.AQUA, Color.LIME, Color.FUCHSIA).withFlicker().withTrail().build());
                meta.setPower(1);
                fw.setFireworkMeta(meta);
            } catch (Throwable ignored) {}
        }
    }
}

