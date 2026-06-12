package com.phuongaz.dungeon.managers;

import com.phuongaz.dungeon.DungeonPlugin;
import com.phuongaz.dungeon.models.Selection;
import org.bukkit.Bukkit;
import org.bukkit.World;


public final class TemplateManager {
    private final DungeonPlugin plugin;

    public TemplateManager(DungeonPlugin plugin) {
        this.plugin = plugin;
    }


    public boolean saveSelectionAsTemplate(String templateId, Selection selection, World world) {
        if (templateId == null || templateId.isBlank() || selection == null || !selection.isComplete() || world == null) {
            return false;
        }
        plugin.getLogger().info("[Template] (stub) '" + templateId + "' selection in world '" + world.getName() + "' bounds (" +
            selection.getMinX() + "," + selection.getMinZ() + " -> " + selection.getMaxX() + "," + selection.getMaxZ() + ")");
        return true;
    }

    /**
     * Uses AdvancedSlimePaper's command bridge to clone an existing stored world (template-world)
     * into a new stored world named templateId. Falls back to false if ASP is not present.
     * This mirrors: /swm import <template-world> <data-source> <templateId>
     */
    public boolean cloneWorldAsTemplate(String templateWorldName, String templateId) {
        if (templateWorldName == null || templateWorldName.isBlank() || templateId == null || templateId.isBlank()) return false;
        try {
            // Check if ASP API class is present as a quick availability probe
            Class.forName("com.infernalsuite.asp.api.AdvancedSlimePaperAPI");
        } catch (ClassNotFoundException e) {
            plugin.getLogger().warning("AdvancedSlimePaper not found; cannot clone world.");
            return false;
        }

        String command = "swm import " + templateWorldName + " file " + templateId;
        boolean ok = Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
        if (!ok) {
            plugin.getLogger().warning("Failed to dispatch command: " + command);
            return false;
        }
        command = "swm import " + templateWorldName + " file " + templateId;
        ok = Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
        if (!ok) {
            plugin.getLogger().warning("Failed to dispatch command: " + command);
            return false;
        }
        plugin.getLogger().info("Requested clone via ASP: " + command);
        return true;
    }
}

