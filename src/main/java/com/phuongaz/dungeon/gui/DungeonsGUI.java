package com.phuongaz.dungeon.gui;

import com.phuongaz.dungeon.DungeonPlugin;
import com.phuongaz.dungeon.managers.ConfigManager;
import com.phuongaz.dungeon.managers.DungeonManager;
import com.phuongaz.dungeon.models.Dungeon;
import com.phuongaz.dungeon.models.Floor;
import com.phuongaz.dungeon.utils.Text;
import com.samjakob.spigui.buttons.SGButton;
import com.samjakob.spigui.item.ItemBuilder;
import com.samjakob.spigui.menu.SGMenu;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

public class DungeonsGUI {

    private DungeonManager dungeonManager;
    private ConfigManager configManager;

    public DungeonsGUI(DungeonManager dungeonManager, ConfigManager configManager) {
        this.dungeonManager = dungeonManager;
        this.configManager = configManager;
    }


    public void open(Player player) {
        int rows = 5; 
        SGMenu menu = DungeonPlugin.spiGUI.create("§6⚔ Danh sách Hầm Ngục §7(Page {currentPage}/{maxPage})", rows);

        ItemStack border = new ItemBuilder(Material.BLACK_STAINED_GLASS_PANE).name(" ").build();

        for (int i = 0; i < rows * 9; i++) {
            if (i < 9 || i >= (rows - 1) * 9 || i % 9 == 0 || i % 9 == 8) {
                menu.setButton(i, new SGButton(border));
            }
        }

        Map<String, Dungeon> dungeons = dungeonManager.getDungeons();
        Map<String, ItemStack> icons = configManager.getDungeonIcons();

        int[] slots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34
        };

        int index = 0;
        for (Map.Entry<String, Dungeon> entry : dungeons.entrySet()) {
            if (index >= slots.length) break;

            String id = entry.getKey();
            Dungeon dungeon = entry.getValue();
            ItemStack icon = icons.getOrDefault(id, new ItemStack(Material.BOOK));
            Map<Integer, Floor> floors = dungeon.getFloorsByNumber();
            List<String> lore = new ArrayList<>();
            lore.add("§8───────────────");
            lore.add("§7Số tầng: §e" + floors.size());
            lore.add("§7Mô tả:");
            for (String line : Text.wrapLore(dungeon.getDescription(), 30)) {
                lore.add("§a" + line);
            }
            lore.add("§7Lịch mở: §b" + (dungeon.getOpenSchedule().isEmpty() ? "§a24/7" : dungeon.getOpenSchedule()));
            lore.add("§7Thời gian: §c" + dungeon.getTimeLimit().toMinutes() + " phút");
            lore.add("§7Tầng cao nhất: §d" + floors.keySet().stream().max(Integer::compareTo).orElse(0));
            lore.add("§7Yêu cầu tổ đội: §e");
            lore.add(("     §f+§7 Tối thiểu: §a" + dungeon.getMinPlayers()));
            lore.add(("     §f+§7 Tối đa: §c" + (dungeon.getMaxPlayers() <= 0 ? "Không giới hạn" : dungeon.getMaxPlayers())));
            lore.add("§8───────────────");
            lore.add("§e» Nhấp để xem chi tiết «");


            SGButton button = new SGButton(new ItemBuilder(icon)
                    .name("§6" + dungeon.getDisplayName())
                    .lore(lore)
                    .build()
            ).withListener(event -> floorsGUI(dungeon, player));

            menu.setButton(slots[index], button);
            index++;
        }

        player.openInventory(menu.getInventory());
    }

    public void floorsGUI(Dungeon dungeon, Player player) {
        int rows = 5;
        SGMenu menu = DungeonPlugin.spiGUI.create(
                "§6⚔ Tầng: " + dungeon.getDisplayName() + " §7(Page {currentPage}/{maxPage})",
                rows
        );

        ItemStack border = new ItemBuilder(Material.BLACK_STAINED_GLASS_PANE).name(" ").build();

        for (int i = 0; i < rows * 9; i++) {
            if (i < 9 || i >= (rows - 1) * 9 || i % 9 == 0 || i % 9 == 8) {
                menu.setButton(i, new SGButton(border));
            }
        }

        Map<Integer, Floor> floors = dungeon.getFloorsByNumber();

        int[] slots = {
                10, 11, 12, 13, 14, 15, 16,
                19, 20, 21, 22, 23, 24, 25,
                28, 29, 30, 31, 32, 33, 34
        };

        int index = 0;
        for (Map.Entry<Integer, Floor> entry : floors.entrySet()) {
            if (index >= slots.length) break;
            Integer floorNumber = entry.getKey();
            Floor floor = entry.getValue();

            String desc = floor.getDescription().isEmpty() ? "Không có" : floor.getDescription();
            int mobs = floor.getMobs();

            ItemStack icon = new ItemBuilder(Material.MAP)
                    .name("§6Màn " + floorNumber)
                    .lore(
                            "§8───────────────",
                            "§7Số quái: §e" + mobs,
                            "§7Mô tả: §f" + (desc.equals("Không có") ? "§7Không có" : "§a" + desc),
                            "§8───────────────",
                            "§e» Nhấp để tham gia «"
                    )
                    .build();

            SGButton button = new SGButton(icon).withListener(event -> {
                player.performCommand("dungeon start " + dungeon.getName() + " " + floorNumber);
                player.closeInventory();
            });

            menu.setButton(slots[index], button);
            index++;
        }

        ItemStack backItem = new ItemBuilder(Material.BARRIER)
                .name("§c« Quay lại")
                .lore("§7Trở về danh sách hầm ngục")
                .build();

        menu.setButton(40, new SGButton(backItem).withListener(event -> open(player)));

        player.openInventory(menu.getInventory());
    }


}
