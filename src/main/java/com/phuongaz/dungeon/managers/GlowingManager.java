package com.phuongaz.dungeon.managers;

import com.phuongaz.dungeon.DungeonPlugin;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;


public final class GlowingManager {
    
    private final DungeonPlugin plugin;
    private final Logger logger;
    
    private static final String TEAM_MOBS = "dungeon_mobs";
    private static final String TEAM_PLAYERS = "dungeon_players";
    
    private final Map<String, Set<UUID>> glowingEntities = new ConcurrentHashMap<>();
    
    public GlowingManager(DungeonPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
        setupScoreboardTeams();
    }

    private void setupScoreboardTeams() {
        Scoreboard mainScoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        
        Team mobTeam = mainScoreboard.getTeam(TEAM_MOBS);
        if (mobTeam == null) {
            mobTeam = mainScoreboard.registerNewTeam(TEAM_MOBS);
        }
        mobTeam.setColor(ChatColor.RED);
        mobTeam.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.NEVER);
        
        Team playerTeam = mainScoreboard.getTeam(TEAM_PLAYERS);
        if (playerTeam == null) {
            playerTeam = mainScoreboard.registerNewTeam(TEAM_PLAYERS);
        }
        playerTeam.setColor(ChatColor.AQUA);
        playerTeam.setOption(Team.Option.COLLISION_RULE, Team.OptionStatus.NEVER);
        
        logger.info("[GlowingManager] Setup scoreboard teams for glowing effects");
    }

    public void applyMobGlow(String instanceId, LivingEntity entity) {
        if (entity == null || entity.isDead()) return;
        
        try {
            entity.addPotionEffect(new PotionEffect(
                PotionEffectType.GLOWING, 
                Integer.MAX_VALUE, 
                0, 
                true, 
                false, 
                false
            ));
            
            Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
            Team mobTeam = scoreboard.getTeam(TEAM_MOBS);
            if (mobTeam != null) {
                mobTeam.addEntry(entity.getUniqueId().toString());
            }
            
            glowingEntities.computeIfAbsent(instanceId, k -> ConcurrentHashMap.newKeySet())
                          .add(entity.getUniqueId());
            
            logger.info("[GlowingManager] Applied red glow to mob: " + entity.getType() + " UUID: " + entity.getUniqueId());
            
        } catch (Exception e) {
            logger.warning("[GlowingManager] Failed to apply mob glow: " + e.getMessage());
        }
    }


    public void applyPlayerGlow(String instanceId, Player player) {
        if (player == null || !player.isOnline()) return;
        
        try {
            player.addPotionEffect(new PotionEffect(
                PotionEffectType.GLOWING, 
                Integer.MAX_VALUE, 
                0, 
                true, 
                false, 
                false
            ));
            
            Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
            Team playerTeam = scoreboard.getTeam(TEAM_PLAYERS);
            if (playerTeam != null) {
                playerTeam.addEntry(player.getUniqueId().toString());
            }
            
            glowingEntities.computeIfAbsent(instanceId, k -> ConcurrentHashMap.newKeySet())
                          .add(player.getUniqueId());
            
            logger.info("[GlowingManager] Applied cyan glow to player: " + player.getName());
            
        } catch (Exception e) {
            logger.warning("[GlowingManager] Failed to apply player glow: " + e.getMessage());
        }
    }

    public void applyPartyGlow(String instanceId, List<Player> players) {
        if (players == null || players.isEmpty()) return;
        
        for (Player player : players) {
            if (player != null && player.isOnline()) {
                applyPlayerGlow(instanceId, player);
            }
        }
        
        logger.info("[GlowingManager] Applied glow to " + players.size() + " party members for instance " + instanceId);
    }

    public void removeGlow(String instanceId, LivingEntity entity) {
        if (entity == null) return;
        
        try {
            entity.removePotionEffect(PotionEffectType.GLOWING);
            
            Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
            String uuid = entity.getUniqueId().toString();
            
            Team mobTeam = scoreboard.getTeam(TEAM_MOBS);
            if (mobTeam != null && mobTeam.hasEntry(uuid)) {
                mobTeam.removeEntry(uuid);
            }
            
            Team playerTeam = scoreboard.getTeam(TEAM_PLAYERS);
            if (playerTeam != null && playerTeam.hasEntry(uuid)) {
                playerTeam.removeEntry(uuid);
            }
            
            Set<UUID> entities = glowingEntities.get(instanceId);
            if (entities != null) {
                entities.remove(entity.getUniqueId());
            }
            
            logger.info("[GlowingManager] Removed glow from entity: " + entity.getType() + " UUID: " + entity.getUniqueId());
            
        } catch (Exception e) {
            logger.warning("[GlowingManager] Failed to remove glow: " + e.getMessage());
        }
    }

    public void removeAllGlow(String instanceId) {
        Set<UUID> entities = glowingEntities.remove(instanceId);
        if (entities == null || entities.isEmpty()) return;
        
        Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
        Team mobTeam = scoreboard.getTeam(TEAM_MOBS);
        Team playerTeam = scoreboard.getTeam(TEAM_PLAYERS);
        
        for (UUID uuid : entities) {
            try {
                String uuidStr = uuid.toString();
                
                if (mobTeam != null && mobTeam.hasEntry(uuidStr)) {
                    mobTeam.removeEntry(uuidStr);
                }
                if (playerTeam != null && playerTeam.hasEntry(uuidStr)) {
                    playerTeam.removeEntry(uuidStr);
                }
                
                Entity entity = Bukkit.getEntity(uuid);
                if (entity instanceof LivingEntity living && !living.isDead()) {
                    living.removePotionEffect(PotionEffectType.GLOWING);
                }
                
            } catch (Exception e) {
                logger.warning("[GlowingManager] Failed to cleanup glow for entity " + uuid + ": " + e.getMessage());
            }
        }
        
        logger.info("[GlowingManager] Cleaned up glowing effects for " + entities.size() + " entities in instance " + instanceId);
    }

    public void refreshGlow(String instanceId) {
        Set<UUID> entities = glowingEntities.get(instanceId);
        if (entities == null || entities.isEmpty()) return;
        
        int refreshed = 0;
        for (UUID uuid : new HashSet<>(entities)) {
            try {
                Entity entity = Bukkit.getEntity(uuid);
                if (entity instanceof LivingEntity living && !living.isDead()) {
                    if (!living.hasPotionEffect(PotionEffectType.GLOWING)) {
                        if (entity instanceof Player player) {
                            applyPlayerGlow(instanceId, player);
                        } else {
                            applyMobGlow(instanceId, living);
                        }
                        refreshed++;
                    }
                } else {
                    entities.remove(uuid);
                }
            } catch (Exception e) {
                logger.warning("[GlowingManager] Failed to refresh glow for entity " + uuid + ": " + e.getMessage());
                entities.remove(uuid);
            }
        }
        
        if (refreshed > 0) {
            logger.info("[GlowingManager] Refreshed glow for " + refreshed + " entities in instance " + instanceId);
        }
    }


    public int getGlowingEntityCount(String instanceId) {
        Set<UUID> entities = glowingEntities.get(instanceId);
        return entities != null ? entities.size() : 0;
    }

    public void cleanup() {
        logger.info("[GlowingManager] Cleaning up all glowing effects...");
        
        for (String instanceId : new HashSet<>(glowingEntities.keySet())) {
            removeAllGlow(instanceId);
        }
        
        try {
            Scoreboard scoreboard = Bukkit.getScoreboardManager().getMainScoreboard();
            Team mobTeam = scoreboard.getTeam(TEAM_MOBS);
            if (mobTeam != null) {
                mobTeam.unregister();
            }
            Team playerTeam = scoreboard.getTeam(TEAM_PLAYERS);
            if (playerTeam != null) {
                playerTeam.unregister();
            }
        } catch (Exception e) {
            logger.warning("[GlowingManager] Failed to cleanup scoreboard teams: " + e.getMessage());
        }
        
        logger.info("[GlowingManager] Cleanup completed");
    }
}

