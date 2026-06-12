package com.phuongaz.dungeon.managers;

import com.phuongaz.dungeon.DungeonPlugin;
import com.phuongaz.dungeon.models.Dungeon;
import com.phuongaz.dungeon.models.Floor;
import com.phuongaz.dungeon.models.Reward;
import com.phuongaz.dungeon.models.MobSpawn;
import com.phuongaz.dungeon.utils.LocationUtil;
import io.th0rgal.oraxen.api.OraxenItems;
import io.th0rgal.oraxen.items.ItemBuilder;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Loads and exposes dungeons from config.yml.
 */
public final class ConfigManager {

    private final DungeonPlugin plugin;
    private final Map<String, Dungeon> dungeonsByName = new LinkedHashMap<>();
    private final File dungeonsDir;

    public ConfigManager(DungeonPlugin plugin) {
        this.plugin = plugin;
        this.dungeonsDir = new File(plugin.getDataFolder(), "dungeons");
    }

    public void load() {
        plugin.reloadConfig();
        dungeonsByName.clear();

        if (!dungeonsDir.exists() && !dungeonsDir.mkdirs()) {
            plugin.getLogger().warning("Could not create dungeons directory: " + dungeonsDir.getAbsolutePath());
        }

        java.util.Set<String> loaded = new java.util.HashSet<>();
        File[] files = dungeonsDir.listFiles((dir, name) -> name.toLowerCase().endsWith(".yml") || name.toLowerCase().endsWith(".yaml"));
        if (files == null || files.length == 0) {
            try {
                plugin.saveResource("dungeons/example.yml", false);
            } catch (Throwable ignored) {}
            files = dungeonsDir.listFiles((dir, name) -> name.toLowerCase().endsWith(".yml") || name.toLowerCase().endsWith(".yaml"));
        }
        if (files != null) {
            for (File file : files) {
                String base = file.getName();
                int dot = base.lastIndexOf('.');
                String dungeonName = (dot > 0) ? base.substring(0, dot) : base;
                try {
                    YamlConfiguration yml = YamlConfiguration.loadConfiguration(file);
                    parseAndStoreDungeon(dungeonName, yml);
                    loaded.add(dungeonName.toLowerCase());
                } catch (Exception e) {
                    plugin.getLogger().warning("Failed to load dungeon file: " + file.getName() + " - " + e.getMessage());
                }
            }
        }

        FileConfiguration cfg = plugin.getConfig();
        ConfigurationSection dungeonsSection = cfg.getConfigurationSection("dungeons");
        if (dungeonsSection == null && (files == null || files.length == 0)) {
            plugin.getLogger().warning("No dungeons found. Create files under 'dungeons/' or define in config.yml under 'dungeons'.");
            return;
        }
        if (dungeonsSection != null) {
            for (String dungeonName : dungeonsSection.getKeys(false)) {
                if (loaded.contains(dungeonName.toLowerCase())) continue; // prefer file-based
                ConfigurationSection dungeonSection = dungeonsSection.getConfigurationSection(dungeonName);
                if (dungeonSection == null) continue;
                parseAndStoreDungeon(dungeonName, dungeonSection);
            }
        }
    }

    public Map<String, Dungeon> getDungeons() {
        return new HashMap<>(dungeonsByName);
    }

    public Optional<Dungeon> getDungeon(String name) {
        if (name == null) return Optional.empty();
        return Optional.ofNullable(dungeonsByName.get(name.toLowerCase()));
    }

    public void addDungeonSkeleton(String name) {
        File file = new File(dungeonsDir, name + ".yml");
        if (file.exists()) { load(); return; }
        YamlConfiguration yml = new YamlConfiguration();
        yml.set("display-name", name);
        yml.set("description", "");
        yml.set("time", "30m");
        yml.set("open", "always");
        yml.set("min-players", 1);
        yml.set("max-players", 4);
        yml.createSection("floors");
        try {
            yml.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to create dungeon file: " + file.getName());
        }
        load();
    }

    public boolean setDisplayItem(String dungeonName, ItemStack item) {
        String icon = OraxenItems.getIdByItem(item);

        if (icon == null) return false;
        YamlConfiguration yml = loadDungeonFile(dungeonName);
        yml.set("dungeon-icon", icon);
        boolean ok = saveDungeonFile(dungeonName, yml);
        load();
        return ok;
    }

    public ItemStack getDisplayItem(String dungeonName) {
        YamlConfiguration yml = loadDungeonFile(dungeonName);  
        String path = "dungeon-icon";
        if (!yml.contains(path)) return new ItemStack(Material.BOOK);
        String icon = yml.getString(path, "book");
        ItemBuilder item = OraxenItems.getItemById(icon);
        if (item == null) return new ItemStack(Material.BOOK);
        return item.build();
    }

    public Map<String, ItemStack> getDungeonIcons() {
        Map<String, Dungeon> dungeons = getDungeons();
        Map<String, ItemStack> icons = new HashMap<>();
        for (String name : dungeons.keySet()) {
            icons.put(name, getDisplayItem(name));
        }

        return icons;
    }

    public boolean setFloorTemplate(String dungeonName, int floor, String templateId) {
        YamlConfiguration yml = loadDungeonFile(dungeonName);
        String path = "floors." + floor + ".template";
        yml.set(path, templateId);
        boolean ok = saveDungeonFile(dungeonName, yml);
        load();
        return ok;
    }

    public boolean setFloorSpawn(String dungeonName, int floor, Location spawn) {
        YamlConfiguration yml = loadDungeonFile(dungeonName);
        String path = "floors." + floor + ".spawn";
        String value = String.format(java.util.Locale.US, "%d,%d,%d", spawn.getBlockX(), spawn.getBlockY(), spawn.getBlockZ());
        yml.set(path, value);
        boolean ok = saveDungeonFile(dungeonName, yml);
        load();
        return ok;
    }

    public boolean addMobSpawn(String dungeonName, int floor, String mobId, Location loc) {
        YamlConfiguration yml = loadDungeonFile(dungeonName);
        String path = "floors." + floor + ".mob-spawns";
        java.util.List<java.util.Map<String, Object>> list = new java.util.ArrayList<>();
        if (yml.isList(path)) {
            for (Object o : yml.getList(path)) {
                if (o instanceof java.util.Map<?, ?> m) {
                    java.util.Map<String, Object> copy = new java.util.HashMap<>();
                    m.forEach((k, v) -> copy.put(String.valueOf(k), v));
                    list.add(copy);
                }
            }
        }
        java.util.Map<String, Object> entry = new java.util.HashMap<>();
        entry.put("id", mobId);
        entry.put("pos", String.format(java.util.Locale.US, "%d,%d,%d", loc.getBlockX(), loc.getBlockY(), loc.getBlockZ()));
        list.add(entry);
        yml.set(path, list);
        boolean ok = saveDungeonFile(dungeonName, yml);
        load();
        return ok;
    }

    public boolean setBoss(String dungeonName, int floor, String bossId, Location loc) {
        YamlConfiguration yml = loadDungeonFile(dungeonName);
        String base = "floors." + floor + ".";
        yml.set(base + "boss", bossId);
        yml.set(base + "boss-spawn", String.format(java.util.Locale.US, "%d,%d,%d", loc.getBlockX(), loc.getBlockY(), loc.getBlockZ()));
        boolean ok = saveDungeonFile(dungeonName, yml);
        load();
        return ok;
    }

    public boolean addBoss(String dungeonName, int floor, String bossId, Location loc, boolean together) {
        YamlConfiguration yml = loadDungeonFile(dungeonName);
        String base = "floors." + floor + ".";
        java.util.List<java.util.Map<String, Object>> list = new java.util.ArrayList<>();
        if (yml.isList(base + "bosses")) {
            for (Object o : yml.getList(base + "bosses")) {
                if (o instanceof java.util.Map<?, ?> m) {
                    java.util.Map<String, Object> copy = new java.util.HashMap<>();
                    m.forEach((k, v) -> copy.put(String.valueOf(k), v));
                    list.add(copy);
                }
            }
        } else {
            String legacy = yml.getString(base + "boss", "");
            String legacyPos = yml.getString(base + "boss-spawn", "");
            if (legacy != null && !legacy.isBlank()) {
                java.util.Map<String, Object> le = new java.util.HashMap<>();
                le.put("id", legacy);
                le.put("spawn", legacyPos);
                list.add(le);
                yml.set(base + "boss", null);
                yml.set(base + "boss-spawn", null);
            }
        }
        java.util.Map<String, Object> entry = new java.util.HashMap<>();
        entry.put("id", bossId);
        entry.put("spawn", String.format(java.util.Locale.US, "%d,%d,%d", loc.getBlockX(), loc.getBlockY(), loc.getBlockZ()));
        list.add(entry);
        yml.set(base + "bosses", list);
        yml.set(base + "boss-mode", together ? "together" : "sequential");
        boolean ok = saveDungeonFile(dungeonName, yml);
        load();
        return ok;
    }

    public boolean removeNearestPoint(String dungeonName, int floor, Location where, double radius) {
        YamlConfiguration cfg = loadDungeonFile(dungeonName);
        String base = "floors." + floor + ".";
        boolean changed = false;

        java.util.List<java.util.Map<String, Object>> newMobSpawns = new java.util.ArrayList<>();
        java.util.List<?> current = cfg.getList(base + "mob-spawns");
        if (current != null) {
            double best = radius;
            int bestIdx = -1;
            for (int i = 0; i < current.size(); i++) {
                Object o = current.get(i);
                if (o instanceof java.util.Map<?,?> m) {
                    Object posObj = m.get("pos");
                    String posStr = posObj == null ? "" : String.valueOf(posObj);
                    var opt = com.phuongaz.dungeon.utils.LocationUtil.parseToGlobalLocation(posStr);
                    if (opt.isPresent()) {
                        Location l = opt.get();
                        double dist = l.distance(where);
                        if (dist <= best) { best = dist; bestIdx = i; }
                    }
                }
            }
            for (int i = 0; i < current.size(); i++) if (i != bestIdx) newMobSpawns.add((java.util.Map<String, Object>) current.get(i));
            if (bestIdx >= 0) { cfg.set(base + "mob-spawns", newMobSpawns); changed = true; }
        }

        java.util.List<java.util.Map<String, Object>> newBosses = new java.util.ArrayList<>();
        java.util.List<?> bosses = cfg.getList(base + "bosses");
        if (bosses != null) {
            double best = radius;
            int bestIdx = -1;
            for (int i = 0; i < bosses.size(); i++) {
                Object o = bosses.get(i);
                if (o instanceof java.util.Map<?,?> m) {
                    Object posObj = m.get("spawn");
                    String posStr = posObj == null ? "" : String.valueOf(posObj);
                    var opt = com.phuongaz.dungeon.utils.LocationUtil.parseToGlobalLocation(posStr);
                    if (opt.isPresent()) {
                        Location l = opt.get();
                        double dist = l.distance(where);
                        if (dist <= best) { best = dist; bestIdx = i; }
                    }
                }
            }
            for (int i = 0; i < bosses.size(); i++) if (i != bestIdx) newBosses.add((java.util.Map<String, Object>) bosses.get(i));
            if (bestIdx >= 0) { cfg.set(base + "bosses", newBosses); changed = true; }
        }

        if (changed) { saveDungeonFile(dungeonName, cfg); load(); }
        return changed;
    }

    private static int safeParseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static Duration parseDuration(String durationStr) {
        String s = durationStr == null ? "30m" : durationStr.trim().toLowerCase();
        try {
            if (s.endsWith("ms")) {
                long ms = Long.parseLong(s.substring(0, s.length() - 2));
                return Duration.ofMillis(ms);
            }
            if (s.endsWith("s")) {
                long sec = Long.parseLong(s.substring(0, s.length() - 1));
                return Duration.ofSeconds(sec);
            }
            if (s.endsWith("m")) {
                long min = Long.parseLong(s.substring(0, s.length() - 1));
                return Duration.ofMinutes(min);
            }
            if (s.endsWith("h")) {
                long hr = Long.parseLong(s.substring(0, s.length() - 1));
                return Duration.ofHours(hr);
            }
            long minutes = Long.parseLong(s);
            return Duration.ofMinutes(minutes);
        } catch (Exception e) {
            return Duration.ofMinutes(30);
        }
    }

    private void parseAndStoreDungeon(String dungeonName, ConfigurationSection dungeonSection) {
        String displayName = dungeonSection.getString("display-name", dungeonName);
        String description = dungeonSection.getString("description", "");
        Duration timeLimit = parseDuration(dungeonSection.getString("time", "30m"));
        String open = dungeonSection.getString("open", "always");
        int min = dungeonSection.getInt("min-players", 1);
        int max = dungeonSection.getInt("max-players", 4);

        Map<Integer, Floor> floors = new LinkedHashMap<>();
        ConfigurationSection floorsSection = dungeonSection.getConfigurationSection("floors");
        if (floorsSection != null) {
            for (String floorKey : floorsSection.getKeys(false)) {
                ConfigurationSection floorSection = floorsSection.getConfigurationSection(floorKey);
                if (floorSection == null) continue;
                int floorNum = safeParseInt(floorKey, 1);

                String floorDisplay = floorSection.getString("display-name", "Floor " + floorNum);
                String floorDesc = floorSection.getString("description", "");
                java.util.List<String> requireItems = java.util.Collections.emptyList();
                if (floorSection.isList("require-items")) {
                    requireItems = floorSection.getStringList("require-items");
                }
                String template = floorSection.getString("template", "");
                String spawnStr = floorSection.getString("spawn", "0,64,0");
                Location spawn = LocationUtil.parseToGlobalLocation(spawnStr).orElseGet(() -> new Location(null, 0, 64, 0));
                int mobs = floorSection.getInt("mobs", 0);
                String mobId = floorSection.getString("mob-id", null);
                String boss = floorSection.getString("boss", "");
                String bossSpawnStr = floorSection.getString("boss-spawn", null);
                Location bossSpawn = LocationUtil.parseToGlobalLocation(bossSpawnStr).orElse(null);

                java.util.List<MobSpawn> mobSpawns = new java.util.ArrayList<>();
                if (floorSection.isList("mob-spawns")) {
                    for (var o : floorSection.getList("mob-spawns")) {
                        if (o instanceof java.util.Map<?, ?> map) {
                            Object idObj = map.get("id");
                            Object posObj = map.get("pos");
                            if (idObj != null && posObj != null) {
                                String id = String.valueOf(idObj);
                                String pos = String.valueOf(posObj);
                                Location ml = LocationUtil.parseToGlobalLocation(pos).orElse(null);
                                if (ml != null) {
                                    // Check for trigger-distance config
                                    double triggerDistance = 15.0; // Default
                                    Object triggerObj = map.get("trigger-distance");
                                    if (triggerObj != null) {
                                        try {
                                            triggerDistance = Double.parseDouble(String.valueOf(triggerObj));
                                        } catch (NumberFormatException ignored) {}
                                    }
                                    mobSpawns.add(new MobSpawn(id, ml, triggerDistance));
                                }
                            }
                        }
                    }
                }

                int exp = floorSection.getInt("rewards.exp", 0);
                String dropStr = floorSection.getString("rewards.items.drop-location", "");
                Location dropLocation = LocationUtil.parseToGlobalLocation(dropStr).orElse(null);
                Reward reward = new Reward(exp, dropLocation, java.util.Collections.emptyList());

                java.util.List<com.phuongaz.dungeon.models.BossSpawn> bosses = new java.util.ArrayList<>();
                if (floorSection.isList("bosses")) {
                    for (Object o : floorSection.getList("bosses")) {
                        if (o instanceof java.util.Map<?,?> m) {
                            Object idObj = m.get("id");
                            String id = idObj == null ? "" : String.valueOf(idObj);
                            Object posObj = m.get("spawn");
                            String posStr = posObj == null ? "" : String.valueOf(posObj);
                            Location bLoc = LocationUtil.parseToGlobalLocation(posStr).orElse(null);
                            Integer countdownOverride = null;
                            if (m.containsKey("countdown")) {
                                try { countdownOverride = Integer.parseInt(String.valueOf(m.get("countdown"))); } catch (Exception ignored) {}
                            }
                            // per-boss dialogue group (optional nested map)
                            com.phuongaz.dungeon.models.BossDialogues perBossDialogs = null;
                            Object dlgObj = m.get("dialogue");
                            if (dlgObj instanceof java.util.Map<?,?> dlgMap) {
                                com.phuongaz.dungeon.models.DialogueGroup bBefore = readDialogueGroup(dlgMap, "before-spawn");
                                com.phuongaz.dungeon.models.DialogueGroup aSpawn = readDialogueGroup(dlgMap, "after-spawn");
                                com.phuongaz.dungeon.models.DialogueGroup bDeath = readDialogueGroup(dlgMap, "before-death");
                                com.phuongaz.dungeon.models.DialogueGroup aDeath = readDialogueGroup(dlgMap, "after-death");
                                perBossDialogs = new com.phuongaz.dungeon.models.BossDialogues(bBefore, aSpawn, bDeath, aDeath);
                            } else {
                                //fallback
                                com.phuongaz.dungeon.models.DialogueGroup bBefore = readDialogueGroup(m, "before-spawn");
                                com.phuongaz.dungeon.models.DialogueGroup aSpawn = readDialogueGroup(m, "after-spawn");
                                com.phuongaz.dungeon.models.DialogueGroup bDeath = readDialogueGroup(m, "before-death");
                                com.phuongaz.dungeon.models.DialogueGroup aDeath = readDialogueGroup(m, "after-death");
                                if (!bBefore.getLines().isEmpty() || !aSpawn.getLines().isEmpty() || 
                                    !bDeath.getLines().isEmpty() || !aDeath.getLines().isEmpty()) {
                                    perBossDialogs = new com.phuongaz.dungeon.models.BossDialogues(bBefore, aSpawn, bDeath, aDeath);
                                }
                            }
                            if (!id.isBlank()) bosses.add(new com.phuongaz.dungeon.models.BossSpawn(id, bLoc, countdownOverride, perBossDialogs));
                        }
                    }
                } else if (boss != null && !boss.isBlank()) {
                    bosses.add(new com.phuongaz.dungeon.models.BossSpawn(boss, bossSpawn));
                }
                boolean together = floorSection.getString("boss-mode", "sequential").equalsIgnoreCase("together");

                // Boss countdown and dialogues
                int bossCountdownSeconds = floorSection.getInt("boss-countdown", 5);
                com.phuongaz.dungeon.models.DialogueGroup beforeSpawnDlg = readDialogueGroup(floorSection, "boss-dialogue.before-spawn");
                com.phuongaz.dungeon.models.DialogueGroup afterSpawnDlg = readDialogueGroup(floorSection, "boss-dialogue.after-spawn");
                com.phuongaz.dungeon.models.DialogueGroup beforeDeathDlg = readDialogueGroup(floorSection, "boss-dialogue.before-death");
                com.phuongaz.dungeon.models.DialogueGroup afterDeathDlg = readDialogueGroup(floorSection, "boss-dialogue.after-death");
                com.phuongaz.dungeon.models.BossDialogues dialogues = new com.phuongaz.dungeon.models.BossDialogues(beforeSpawnDlg, afterSpawnDlg, beforeDeathDlg, afterDeathDlg);

                floors.put(floorNum, new Floor(
                    floorNum, floorDisplay, floorDesc, template, spawn, mobs, mobId, bosses, together, mobSpawns, reward, requireItems,
                    bossCountdownSeconds, dialogues
                ));
            }
        }

        Dungeon dungeon = new Dungeon(dungeonName, displayName, description, timeLimit, open, min, max, floors);
        dungeonsByName.put(dungeonName.toLowerCase(), dungeon);
    }

    private static com.phuongaz.dungeon.models.DialogueGroup readDialogueGroup(ConfigurationSection floorSection, String basePath) {
        java.util.List<String> lines = java.util.Collections.emptyList();
        long intervalTicks = 20L;
        if (floorSection.isConfigurationSection(basePath)) {
            ConfigurationSection sec = floorSection.getConfigurationSection(basePath);
            if (sec != null) {
                if (sec.isList("lines")) {
                    lines = sec.getStringList("lines");
                }
                if (sec.contains("interval")) {
                    String raw = String.valueOf(sec.get("interval"));
                    intervalTicks = parseIntervalToTicks(raw);
                }
            }
        }
        return new com.phuongaz.dungeon.models.DialogueGroup(lines, intervalTicks);
    }

    @SuppressWarnings("unchecked")
    private static com.phuongaz.dungeon.models.DialogueGroup readDialogueGroup(java.util.Map<?,?> baseMap, String key) {
        Object sectionObj = baseMap.get(key);
        if (!(sectionObj instanceof java.util.Map<?,?> m)) return com.phuongaz.dungeon.models.DialogueGroup.empty();
        java.util.List<String> lines = java.util.Collections.emptyList();
        long intervalTicks = 20L;
        Object linesObj = m.get("lines");
        if (linesObj instanceof java.util.List<?> rawList) {
            java.util.List<String> tmp = new java.util.ArrayList<>();
            for (Object o : rawList) if (o != null) tmp.add(String.valueOf(o));
            lines = tmp;
        }
        Object intervalObj = m.get("interval");
        if (intervalObj != null) intervalTicks = parseIntervalToTicks(String.valueOf(intervalObj));
        return new com.phuongaz.dungeon.models.DialogueGroup(lines, intervalTicks);
    }

    private static long parseIntervalToTicks(String s) {
        if (s == null || s.isBlank()) return 20L;
        String v = s.trim().toLowerCase();
        try {
            if (v.endsWith("ms")) {
                long ms = Long.parseLong(v.substring(0, v.length() - 2));
                return Math.max(1L, ms / 50L);
            }
            if (v.endsWith("s")) {
                long sec = Long.parseLong(v.substring(0, v.length() - 1));
                return Math.max(1L, sec * 20L);
            }
            if (v.endsWith("t")) {
                long t = Long.parseLong(v.substring(0, v.length() - 1));
                return Math.max(1L, t);
            }
            long ticks = Long.parseLong(v);
            return Math.max(1L, ticks);
        } catch (Exception e) {
            return 20L;
        }
    }

    private YamlConfiguration loadDungeonFile(String dungeonName) {
        File file = new File(dungeonsDir, dungeonName + ".yml");
        if (!file.getParentFile().exists()) file.getParentFile().mkdirs();
        if (!file.exists()) {
            YamlConfiguration seeded = new YamlConfiguration();
            FileConfiguration cfg = plugin.getConfig();
            ConfigurationSection sec = cfg.getConfigurationSection("dungeons." + dungeonName);
            if (sec != null) {
                deepCopySectionToYaml(seeded, sec, "");
            }
            return seeded;
        }
        return YamlConfiguration.loadConfiguration(file);
    }

    private boolean saveDungeonFile(String dungeonName, YamlConfiguration yml) {
        File file = new File(dungeonsDir, dungeonName + ".yml");
        try {
            yml.save(file);
            return true;
        } catch (IOException e) {
            plugin.getLogger().warning("Failed to save dungeon file '" + dungeonName + ".yml': " + e.getMessage());
            return false;
        }
    }

    private static void deepCopySectionToYaml(YamlConfiguration target, ConfigurationSection source, String pathPrefix) {
        for (String key : source.getKeys(false)) {
            String fullPath = pathPrefix.isEmpty() ? key : pathPrefix + "." + key;
            Object val = source.get(key);
            if (val instanceof ConfigurationSection) {
                target.createSection(fullPath);
                deepCopySectionToYaml(target, (ConfigurationSection) val, fullPath);
            } else {
                target.set(fullPath, val);
            }
        }
    }
}

