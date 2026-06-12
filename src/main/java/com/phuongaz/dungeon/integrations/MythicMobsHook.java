package com.phuongaz.dungeon.integrations;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;

import java.lang.reflect.Method;
import java.util.Optional;

public final class MythicMobsHook {

    private MythicMobsHook() {}
    private static final boolean DEBUG = true;

    public static boolean isPresent() {
        return Bukkit.getPluginManager().getPlugin("MythicMobs") != null;
    }

    public static Optional<LivingEntity> spawnMob(String mobId, Location location, String customName) {
        if (!isPresent() || mobId == null || mobId.isBlank() || location == null) return Optional.empty();
        try {
            if (DEBUG) org.bukkit.Bukkit.getLogger().info("[Dungeon][MM] spawn attempt id=" + mobId + " at " + location + " world=" + (location.getWorld()!=null?location.getWorld().getName():"null"));
            Class<?> mythicBukkit = Class.forName("io.lumine.mythic.bukkit.MythicBukkit");
            Method inst = mythicBukkit.getMethod("inst");
            Object api = inst.invoke(null);
            Method getMobManager = mythicBukkit.getMethod("getMobManager");
            Object mobManager = getMobManager.invoke(api);
            //DKMM JAVA LON
            try {
                Method getAPIHelper = mythicBukkit.getMethod("getAPIHelper");
                Object helper = getAPIHelper.invoke(api);
                try {
                    Method spawnWithLevel = helper.getClass().getMethod("spawnMythicMob", String.class, Location.class, double.class);
                    Object active = spawnWithLevel.invoke(helper, mobId, location, 1.0D);
                    LivingEntity ent = extractLivingEntity(active).orElse(null);
                    if (ent != null) { if (DEBUG) org.bukkit.Bukkit.getLogger().info("[Dungeon][MM] helper spawn ok uuid=" + ent.getUniqueId()); return Optional.of(ent); }
                } catch (NoSuchMethodException ignore) {
                    Method spawnNoLevel = helper.getClass().getMethod("spawnMythicMob", String.class, Location.class);
                    Object active = spawnNoLevel.invoke(helper, mobId, location);
                    LivingEntity ent = extractLivingEntity(active).orElse(null);
                    if (ent != null) { if (DEBUG) org.bukkit.Bukkit.getLogger().info("[Dungeon][MM] helper spawn (no level) ok uuid=" + ent.getUniqueId()); return Optional.of(ent); }
                }
            } catch (Throwable t) {
                if (DEBUG) org.bukkit.Bukkit.getLogger().info("[Dungeon][MM] helper path not available: " + t.getClass().getSimpleName());
            }
            //DKMM JAVA LON
            try {
                Method spawn1 = mobManager.getClass().getMethod("spawnMob", String.class, Location.class);
                Object active = spawn1.invoke(mobManager, mobId, location);
                LivingEntity ent = extractLivingEntity(active).orElse(null);
                if (ent != null) { if (DEBUG) org.bukkit.Bukkit.getLogger().info("[Dungeon][MM] manager spawn ok uuid=" + ent.getUniqueId()); return Optional.of(ent); }
            } catch (NoSuchMethodException ignore) {
                try {
                    Method spawn2 = mobManager.getClass().getMethod("spawnMob", String.class, Location.class, int.class);
                    Object active = spawn2.invoke(mobManager, mobId, location, 1);
                    LivingEntity ent = extractLivingEntity(active).orElse(null);
                    if (ent != null) { if (DEBUG) org.bukkit.Bukkit.getLogger().info("[Dungeon][MM] manager spawn(int) ok uuid=" + ent.getUniqueId()); return Optional.of(ent); }
                } catch (NoSuchMethodException ignore2) {}
            }
            //DKMM JAVA LON
            try {
                Method getMythicMob = mobManager.getClass().getMethod("getMythicMob", String.class);
                Object optMob = getMythicMob.invoke(mobManager, mobId);
                if (optMob == null) return Optional.empty();
                Method orElse = optMob.getClass().getMethod("orElse", Object.class);
                Object mythicMob = orElse.invoke(optMob, new Object[] { null });
                if (mythicMob == null) { if (DEBUG) org.bukkit.Bukkit.getLogger().warning("[Dungeon][MM] mob not found: " + mobId); return Optional.empty(); }
                String[] adapterClasses = new String[]{
                    "io.lumine.mythic.bukkit.adapters.BukkitAdapter",
                    "io.lumine.mythic.api.adapters.bukkit.BukkitAdapter"
                };
                Object abstractLocation = null;
                for (String ac : adapterClasses) {
                    try {
                        Class<?> adapter = Class.forName(ac);
                        Method adapt = adapter.getMethod("adapt", Location.class);
                        abstractLocation = adapt.invoke(null, location);
                        break;
                    } catch (Throwable ignored) {}
                }
                if (abstractLocation == null) { if (DEBUG) org.bukkit.Bukkit.getLogger().warning("[Dungeon][MM] no BukkitAdapter class available"); return Optional.empty(); }
                Class<?> abstractLocIface = Class.forName("io.lumine.mythic.api.adapters.AbstractLocation");
                Method spawnMethod = mythicMob.getClass().getMethod("spawn", abstractLocIface, int.class);
                Object active = spawnMethod.invoke(mythicMob, abstractLocation, 1);
                LivingEntity ent = extractLivingEntity(active).orElse(null);
                if (ent != null) { if (DEBUG) org.bukkit.Bukkit.getLogger().info("[Dungeon][MM] reflect spawn ok uuid=" + ent.getUniqueId()); return Optional.of(ent); }
            } catch (Throwable t) {
                if (DEBUG) org.bukkit.Bukkit.getLogger().warning("[Dungeon][MM] reflect path failed: " + t.getClass().getSimpleName());
            }

            return Optional.empty();
        } catch (Throwable t) {
            if (DEBUG) org.bukkit.Bukkit.getLogger().warning("[Dungeon][MM] spawn exception for id=" + mobId + ": " + t.getClass().getSimpleName() + " " + t.getMessage());
            return Optional.empty();
        }
    }

    private static Optional<LivingEntity> extractLivingEntity(Object activeMob) {
        if (activeMob == null) return Optional.empty();
        try {
            Method getEntity = activeMob.getClass().getMethod("getEntity");
            Object abstractEntity = getEntity.invoke(activeMob);
            Method getBukkit = abstractEntity.getClass().getMethod("getBukkitEntity");
            Object bukkitEntity = getBukkit.invoke(abstractEntity);
            if (bukkitEntity instanceof LivingEntity le) return Optional.of(le);
        } catch (Throwable ignored) {
        }
        if (activeMob instanceof LivingEntity le) return Optional.of(le);
        if (activeMob instanceof Entity e && e instanceof LivingEntity le2) return Optional.of(le2);
        return Optional.empty();
    }

    public static boolean isMythicMob(Entity entity) {
        if (!isPresent() || entity == null) return false;
        try {
            Class<?> mythicBukkit = Class.forName("io.lumine.mythic.bukkit.MythicBukkit");
            Method inst = mythicBukkit.getMethod("inst");
            Object api = inst.invoke(null);
            Method getMobManager = mythicBukkit.getMethod("getMobManager");
            Object mobManager = getMobManager.invoke(api);
            Method isMythic = mobManager.getClass().getMethod("isMythicMob", Entity.class);
            Object res = isMythic.invoke(mobManager, entity);
            return res instanceof Boolean b && b;
        } catch (Throwable t) {
            if (DEBUG) org.bukkit.Bukkit.getLogger().warning("[Dungeon][MM] isMythicMob exception: " + t.getClass().getSimpleName());
            return false;
        }
    }

//    public static String getMobNameById(String mobId) {
//        String name = null;
//        try {
//            Class<?> mythicBukkit = Class.forName("io.lumine.mythic.bukkit.MythicBukkit");
//
//        } catch (Throwable t) {
//
//        }
//
//        return name != null ? name : mobId;
//    }

    /** Returns a list of all MythicMobs mob IDs, if MythicMobs is present. */
    public static java.util.List<String> listMobIds() {
        java.util.List<String> ids = new java.util.ArrayList<>();
        if (!isPresent()) return ids;
        try {
            Class<?> mythicBukkit = Class.forName("io.lumine.mythic.bukkit.MythicBukkit");
            Method inst = mythicBukkit.getMethod("inst");
            Object api = inst.invoke(null);
            Method getMobManager = mythicBukkit.getMethod("getMobManager");
            Object mobManager = getMobManager.invoke(api);

            // Try getMobNames(): Set<String>
            try {
                Method getMobNames = mobManager.getClass().getMethod("getMobNames");
                Object namesObj = getMobNames.invoke(mobManager);
                if (namesObj instanceof java.util.Collection<?> col) {
                    for (Object o : col) ids.add(String.valueOf(o));
                    java.util.Collections.sort(ids, String.CASE_INSENSITIVE_ORDER);
                    return ids;
                }
            } catch (NoSuchMethodException ignore) {}

            // Fallback: getMobTypes(): Collection<MythicMob> and read name/internalName
            try {
                Method getMobTypes = mobManager.getClass().getMethod("getMobTypes");
                Object typesObj = getMobTypes.invoke(mobManager);
                if (typesObj instanceof java.util.Collection<?> col) {
                    for (Object type : col) {
                        String id = null;
                        try {
                            Method getInternalName = type.getClass().getMethod("getInternalName");
                            Object v = getInternalName.invoke(type);
                            if (v != null) id = String.valueOf(v);
                        } catch (Throwable ignored) {
                            try {
                                Method getName = type.getClass().getMethod("getName");
                                Object v = getName.invoke(type);
                                if (v != null) id = String.valueOf(v);
                            } catch (Throwable ignored2) {}
                        }
                        if (id != null && !id.isBlank()) ids.add(id);
                    }
                    java.util.Collections.sort(ids, String.CASE_INSENSITIVE_ORDER);
                }
            } catch (Throwable ignored) {}
        } catch (Throwable t) {
            if (DEBUG) org.bukkit.Bukkit.getLogger().warning("[Dungeon][MM] listMobIds exception: " + t.getClass().getSimpleName());
        }
        return ids;
    }
}

