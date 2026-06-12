package com.phuongaz.dungeon.listeners;

import com.phuongaz.dungeon.DungeonPlugin;
import com.phuongaz.dungeon.managers.ConfigManager;
import com.phuongaz.dungeon.managers.EditSessionManager;
import com.phuongaz.dungeon.managers.VisualizationManager;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.block.Action;

/**
 * Allows in-world editing while in setup world.
 * - Right click armor stand marker: cycle type (Mob/Boss/Floor) or change label? kept simple: delete the marker.
 * - Left click on block while sneaking with empty hand: set floor spawn to cursor location.
 */
public final class SetupEditListener implements Listener {
    private final EditSessionManager editSessions;
    private final ConfigManager configManager;
    private final VisualizationManager visualizationManager;

    public SetupEditListener(EditSessionManager editSessions, ConfigManager configManager, VisualizationManager visualizationManager) {
        this.editSessions = editSessions;
        this.configManager = configManager;
        this.visualizationManager = visualizationManager;
    }

    @EventHandler
    public void onRightClickMarker(PlayerInteractAtEntityEvent event) {
        if (!(event.getRightClicked() instanceof ArmorStand stand)) return;
        Player player = event.getPlayer();
        var ctx = editSessions.getSetupContext(player.getUniqueId());
        if (ctx == null) return;
        if (!stand.getScoreboardTags().contains("dgn_marker")) return;
        event.setCancelled(true);

        String dgn = ctx.getDungeonName();
        int floor = ctx.getFloorNumber();
        Location where = stand.getLocation();
        boolean changed = configManager.removeNearestPoint(dgn, floor, where, 2.0);
        stand.remove();
        if (changed) {
            player.sendMessage(ChatColor.GREEN + "Đã xóa điểm gần bạn.");
            visualizationManager.showFloorMarkers(dgn, floor, where.getWorld());
        } else {
            player.sendMessage(ChatColor.RED + "Không tìm thấy điểm để xóa.");
        }
    }

    @EventHandler
    public void onLeftClickSetSpawn(PlayerInteractEvent event) {
        if (event.getAction() != Action.LEFT_CLICK_BLOCK) return;
        Player player = event.getPlayer();
        var ctx = editSessions.getSetupContext(player.getUniqueId());
        if (ctx == null) return;
        if (!player.isSneaking()) return;
        if (player.getInventory().getItemInMainHand() != null && player.getInventory().getItemInMainHand().getType().isItem()) return;

        Location loc = event.getClickedBlock() != null ? event.getClickedBlock().getLocation().add(0.5, 1, 0.5) : player.getLocation();
        boolean ok = configManager.setFloorSpawn(ctx.getDungeonName(), ctx.getFloorNumber(), loc);
        if (ok) {
            player.sendMessage(ChatColor.GREEN + "Đã cập nhật Floor Spawn.");
            visualizationManager.showFloorMarkers(ctx.getDungeonName(), ctx.getFloorNumber(), player.getWorld());
        }
    }
}


