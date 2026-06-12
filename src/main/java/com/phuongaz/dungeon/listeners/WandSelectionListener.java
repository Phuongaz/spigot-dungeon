package com.phuongaz.dungeon.listeners;

import com.phuongaz.dungeon.managers.EditSessionManager;
import com.phuongaz.dungeon.models.Selection;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class WandSelectionListener implements Listener {
    private final EditSessionManager editSessions;

    public WandSelectionListener(EditSessionManager editSessions) {
        this.editSessions = editSessions;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        Player player = event.getPlayer();
        if (!editSessions.isWand(player.getUniqueId())) return;
        ItemStack item = event.getItem();
        if (item == null || item.getType() != Material.WOODEN_AXE) return;
        if (event.getClickedBlock() == null) return;

        Selection sel = editSessions.getOrCreateSelection(player.getUniqueId());
        int x = event.getClickedBlock().getX();
        int z = event.getClickedBlock().getZ();
        switch (event.getAction()) {
            case LEFT_CLICK_BLOCK -> {
                sel.setFirst(x, z);
                player.sendMessage(ChatColor.GREEN + "Set pos1 at X=" + x + ", Z=" + z);
                event.setCancelled(true);
            }
            case RIGHT_CLICK_BLOCK -> {
                sel.setSecond(x, z);
                player.sendMessage(ChatColor.GREEN + "Set pos2 at X=" + x + ", Z=" + z);
                event.setCancelled(true);
            }
            default -> {}
        }
    }
}

