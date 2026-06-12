package com.phuongaz.dungeon.commands;

import com.phuongaz.dungeon.DungeonPlugin;
import com.phuongaz.dungeon.gui.DungeonsGUI;
import com.phuongaz.dungeon.managers.ConfigManager;
import com.phuongaz.dungeon.managers.DungeonManager;
import com.phuongaz.dungeon.managers.PartyManager;
import com.phuongaz.dungeon.managers.EditSessionManager;
import com.phuongaz.dungeon.managers.TemplateManager;
import com.phuongaz.dungeon.managers.VisualizationManager;
import com.phuongaz.dungeon.models.Dungeon;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;


public final class DungeonCommand implements CommandExecutor, TabCompleter {

    private final DungeonPlugin plugin;
    private final DungeonManager dungeonManager;
    private final ConfigManager configManager;
    private final PartyManager partyManager;
    private final EditSessionManager editSessions = new EditSessionManager();
    private final TemplateManager templateManager;
    private final VisualizationManager visualizationManager;

    public DungeonCommand(DungeonPlugin plugin, DungeonManager dungeonManager, ConfigManager configManager, PartyManager partyManager) {
        this.plugin = plugin;
        this.dungeonManager = dungeonManager;
        this.configManager = configManager;
        this.partyManager = partyManager;
        this.templateManager = new TemplateManager(plugin);
        this.visualizationManager = new VisualizationManager(plugin, configManager);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("dungeon.command")) {
            sender.sendMessage(ChatColor.RED + "You don't have permission.");
            return true;
        }

        if (args.length == 0) {
            DungeonManager dungeonManager = plugin.getDungeonManager();
            ConfigManager configManager = plugin.getConfigManager();
            DungeonsGUI gui = new DungeonsGUI(dungeonManager, configManager);
            if (sender instanceof Player) {
                gui.open((Player) sender);
            } else {
                sender.sendMessage(ChatColor.YELLOW + "Use /" + label + " <subcommand>");
            }
            return true;
//            sender.sendMessage(ChatColor.YELLOW + "/" + label + " create <name>");
//            sender.sendMessage(ChatColor.YELLOW + "/" + label + " start <name> [floor] - start with your party");
//            sender.sendMessage(ChatColor.YELLOW + "/" + label + " rejoin - quay lại dungeon đang mở (nếu có)");
//            sender.sendMessage(ChatColor.YELLOW + "/" + label + " end - kết thúc dungeon hiện tại của bạn (nếu có)");
//            sender.sendMessage(ChatColor.YELLOW + "/" + label + " next - lên tầng tiếp theo (sau khi đã hạ gục boss)");
//            sender.sendMessage(ChatColor.YELLOW + "/" + label + " edit <name> floor <n> save <template-world>|setup|setspawn|addmob <id>|addboss <id> <together|sequential>");
//            sender.sendMessage(ChatColor.YELLOW + "/" + label + " list - liệt kê dungeons có sẵn");
//            sender.sendMessage(ChatColor.YELLOW + "/" + label + " reload - reload config");
//            return true;
        }
        String sub = args[0].toLowerCase();
        if (sub.equals("list")) {
            var names = new ArrayList<>(configManager.getDungeons().keySet());
            java.util.Collections.sort(names);
            sender.sendMessage(ChatColor.GREEN + "Dungeons: " + (names.isEmpty() ? "(none)" : String.join(", ", names)));
            return true;
        }

        if (sub.equals("create")) {
            if (args.length < 2) {
                sender.sendMessage(ChatColor.RED + "Usage: /" + label + " create <name>");
                return true;
            }
            String name = args[1];
            configManager.addDungeonSkeleton(name);
            sender.sendMessage(ChatColor.GREEN + "Đã tạo dungeon '" + name + "' tại thư mục dungeons/" + name + ".yml");
            return true;
        }

        if (sub.equals("reload")) {
            configManager.load();
            sender.sendMessage(ChatColor.GREEN + "Config reloaded.");
            return true;
        }

        if (sub.equals("rejoin")) {
            if (!(sender instanceof Player)) { sender.sendMessage(ChatColor.RED + "Only players can rejoin."); return true; }
            Player p = (Player) sender;
            boolean ok = dungeonManager.rejoinPlayer(p.getUniqueId());
            sender.sendMessage(ok ? ChatColor.GREEN + "Đã dịch chuyển về dungeon." : ChatColor.RED + "Bạn không có dungeon nào đang mở.");
            return true;
        }

        if (sub.equals("end")) {
            if (!(sender instanceof Player)) { sender.sendMessage(ChatColor.RED + "Only players can end."); return true; }
            Player p = (Player) sender;
            boolean ok = dungeonManager.endInstanceForMember(p.getUniqueId());
            sender.sendMessage(ok ? ChatColor.GREEN + "Đã đóng dungeon của bạn." : ChatColor.RED + "Bạn không có dungeon nào đang mở.");
            return true;
        }

        if (sub.equals("next")) {
            if (!(sender instanceof Player)) { sender.sendMessage(ChatColor.RED + "Only players can go next."); return true; }
            Player p = (Player) sender;
            boolean ok = dungeonManager.requestNextFloor(p.getUniqueId());
            sender.sendMessage(ok ? ChatColor.GREEN + "Đang chuyển lên tầng tiếp theo..." : ChatColor.RED + "Không thể lên tầng tiếp theo lúc này.");
            return true;
        }

        if (sub.equals("start")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage(ChatColor.RED + "Only players can start dungeons.");
                return true;
            }
            if (args.length < 2) {
                sender.sendMessage(ChatColor.RED + "Usage: /" + label + " start <name> [floor]");
                return true;
            }
            String name = args[1];
            int floor = 1;
            if (args.length >= 3) {
                try { floor = Integer.parseInt(args[2]); } catch (NumberFormatException ignored) {}
            }
            Player player = (Player) sender;
            var dungeonOpt = configManager.getDungeon(name);
            if (dungeonOpt.isEmpty()) {
                sender.sendMessage(ChatColor.RED + "Dungeon not found.");
                return true;
            }
            Dungeon dungeon = dungeonOpt.get();
            String dn = dungeon.getDisplayName();

            var partyOpt = partyManager.getParty(player.getUniqueId());
            if (partyOpt.isEmpty()) {
                sender.sendMessage(ChatColor.RED + "Bạn cần tạo party trước khi vào dungeon. Dùng /party create");
                return true;
            }
            var party = partyOpt.get();
            if (!party.isLeader(player.getUniqueId())) {
                sender.sendMessage(ChatColor.RED + "Chỉ party leader mới được bắt đầu dungeon.");
                return true;
            }

            var onlineMembers = partyManager.onlineMembers(player.getUniqueId());
            int size = onlineMembers.size();
            if (size < dungeon.getMinPlayers() || size > dungeon.getMaxPlayers()) {
                sender.sendMessage(ChatColor.RED + "Số lượng party không hợp lệ: " + size + " (min: " + dungeon.getMinPlayers() + ", max: " + dungeon.getMaxPlayers() + ")");
                return true;
            }

            sender.sendMessage(ChatColor.YELLOW + "Đang tạo dungeon cho §b" + dn + ChatColor.YELLOW + ", vui lòng chờ...");
            if (dungeonManager.findInstanceByMember(player.getUniqueId()).isPresent()) {
                sender.sendMessage(ChatColor.RED + "Bạn đang trong một dungeon, dùng /" + label + " end hoặc /" + label + " rejoin.");
                return true;
            }

            dungeonManager.startInstanceAsync(name, floor, onlineMembers, result -> {
                if (result.isPresent()) {
                    sender.sendMessage(ChatColor.GREEN + "Bắt đầu dungeon §b" + result.get() + ".");
                } else {
                    sender.sendMessage(ChatColor.RED + "Could not start instance. Check name/floor.");
                }
            });
            return true;
        }

        if (sub.equals("seticon")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage(ChatColor.RED + "Only players can use edit.");
                return true;
            }
            String name = args[1];
            ItemStack item = ((Player) sender).getInventory().getItemInMainHand();
            if (item == null || item.getType() == Material.AIR) {
                sender.sendMessage(ChatColor.RED + "You must hold an item in your main hand to set as icon.");
                return true;
            }

            boolean ok = configManager.setDisplayItem(name, item);
            sender.sendMessage(ok ? ChatColor.GREEN + "Set icon for dungeon." : ChatColor.RED + "Dungeon not found: " + name);
        }

        if (sub.equals("edit")) {
            if (!(sender instanceof Player)) {
                sender.sendMessage(ChatColor.RED + "Only players can use edit.");
                return true;
            }
            if (args.length < 5) {
                sender.sendMessage(ChatColor.RED + "Usage: /" + label + " edit <name> floor <n> <save <template-world>|setup|done|setspawn|addmob <id>|addboss <id> <together|sequential>>");
                return true;
            }
            String dgnName = args[1];
            if (configManager.getDungeon(dgnName).isEmpty()) {
                sender.sendMessage(ChatColor.RED + "Dungeon not found: " + dgnName);
                return true;
            }
            if (!args[2].equalsIgnoreCase("floor")) {
                sender.sendMessage(ChatColor.RED + "Usage: /" + label + " edit <name> floor <n> <save <template-world>|setup|done|setspawn|addmob <id>|addboss <id> <together|sequential>>");
                return true;
            }
            int floor;
            try { floor = Integer.parseInt(args[3]); } catch (NumberFormatException e) { sender.sendMessage(ChatColor.RED + "Invalid floor."); return true; }
            String action = args[4].toLowerCase();
            Player player = (Player) sender;
            if (action.equals("save")) {
                if (args.length < 6) { sender.sendMessage(ChatColor.RED + "Thiếu tên world template: /" + label + " edit <name> floor <n> save <template-world>"); return true; }
                String templateWorld = args[5];
                String templateId = dgnName + "_floor" + floor;
                java.io.File folder = new java.io.File(org.bukkit.Bukkit.getWorldContainer(), templateWorld);
                var slimeManager = plugin.getSlimeManager();
                sender.sendMessage(ChatColor.YELLOW + "Đang import world thành template...");
                slimeManager.importVanillaAsTemplate(folder, templateId).thenAccept(opt -> {
                    boolean ok = opt.isPresent();
                    if (ok) {
                        configManager.setFloorTemplate(dgnName, floor, templateId);
                        sender.sendMessage(ChatColor.GREEN + "Imported template & updated config: " + templateId);
                    } else {
                        sender.sendMessage(ChatColor.RED + "Failed to import/convert world to template.");
                    }
                });
                return true;
            }
            if (action.equals("setspawn")) {
                configManager.setFloorSpawn(dgnName, floor, player.getLocation());
                sender.sendMessage(ChatColor.GREEN + "Đã đặt spawn cho floor " + floor);
                return true;
            }

            if (action.equals("setup")) {
                var dgnOpt = configManager.getDungeon(dgnName);
                if (dgnOpt.isEmpty()) { sender.sendMessage(ChatColor.RED + "Dungeon not found: " + dgnName); return true; }
                var fl = dgnOpt.get().getFloor(floor);
                if (fl == null || fl.getTemplateId() == null || fl.getTemplateId().isBlank()) {
                    sender.sendMessage(ChatColor.RED + "Floor chưa có template. Hãy dùng save trước.");
                    return true;
                }
                String templateId = fl.getTemplateId();
                // Support '/dungeon edit <name> floor <n> setup done' as a shorthand for saving current setup
                if (args.length >= 6 && args[5].equalsIgnoreCase("done")) {
                    String setupWorld = null;
                    var ctx = editSessions.getSetupContext(player.getUniqueId());
                    if (ctx != null && ctx.getWorldName() != null && !ctx.getWorldName().isBlank()) setupWorld = ctx.getWorldName();
                    if (setupWorld == null) setupWorld = String.format("setup_%s_%s", templateId, player.getName().toLowerCase());
                    final String setupWorldNameResolved = setupWorld;
                    final org.bukkit.World[] holder = new org.bukkit.World[1];
                    holder[0] = org.bukkit.Bukkit.getWorld(setupWorldNameResolved);
                    if (holder[0] == null) {
                        for (org.bukkit.World w : org.bukkit.Bukkit.getWorlds()) {
                            if (w.getName().startsWith("setup_" + templateId)) { holder[0] = w; break; }
                        }
                    }
                    if (holder[0] == null) { sender.sendMessage(ChatColor.RED + "Setup world chưa được load: " + setupWorldNameResolved); return true; }
                    sender.sendMessage(ChatColor.YELLOW + "Đang lưu template từ setup world (slime-save)...");
                    final String setupWorldFinal = holder[0].getName();
                    // Best-effort flush
                    org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> { try { holder[0].save(); } catch (Throwable ignored) {} });
                    plugin.getSlimeManager().saveSetupToTemplate(setupWorldFinal, templateId).thenAccept(ok -> {
                        if (ok) {
                            sender.sendMessage(ChatColor.GREEN + "Đã lưu template cho floor " + floor + " (" + templateId + "). Đang dịch chuyển bạn về spawn...");
                            org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> {
                                org.bukkit.World w = org.bukkit.Bukkit.getWorld(setupWorldFinal);
                                org.bukkit.Location spawn = org.bukkit.Bukkit.getWorlds().isEmpty() ? null : org.bukkit.Bukkit.getWorlds().get(0).getSpawnLocation();
                                if (w != null && spawn != null) {
                                    for (org.bukkit.entity.Player pl : new java.util.ArrayList<>(w.getPlayers())) {
                                        pl.teleport(spawn);
                                    }
                                }
                            });
                            plugin.getSlimeManager().deleteWorld(setupWorldFinal);
                            editSessions.clearSetupContext(player.getUniqueId());
                        } else {
                            sender.sendMessage(ChatColor.RED + "Lưu template thất bại. Kiểm tra console.");
                        }
                    });
                    return true;
                }
                // Normal setup flow: create or reuse the setup world
                final String desiredSetupWorld = String.format("setup_%s_%s", templateId, player.getName().toLowerCase());
                sender.sendMessage(ChatColor.YELLOW + "Đang load slime world setup...");
                plugin.getSlimeManager().cloneTemporary(templateId, desiredSetupWorld).thenAccept(optWorld -> {
                    if (optWorld.isPresent()) {
                        org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> {
                            player.teleport(optWorld.get().getSpawnLocation());
                            sender.sendMessage(ChatColor.GREEN + "Đã dịch chuyển đến world setup: " + optWorld.get().getName());
                            visualizationManager.showFloorMarkers(dgnName, floor, optWorld.get());
                            editSessions.setSetupContext(player.getUniqueId(), new com.phuongaz.dungeon.managers.SetupContext(dgnName, floor, optWorld.get().getName()));
                        });
                    } else {
                        org.bukkit.World existing = org.bukkit.Bukkit.getWorld(desiredSetupWorld);
                        if (existing != null) {
                            org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> {
                                player.teleport(existing.getSpawnLocation());
                                sender.sendMessage(ChatColor.YELLOW + "Đã vào world setup sẵn có: " + existing.getName());
                                visualizationManager.showFloorMarkers(dgnName, floor, existing);
                                editSessions.setSetupContext(player.getUniqueId(), new com.phuongaz.dungeon.managers.SetupContext(dgnName, floor, existing.getName()));
                            });
                        } else {
                            sender.sendMessage(ChatColor.RED + "Không thể load world setup từ template.");
                        }
                    }
                });
                return true;
            }
            if (action.equals("done")) {
                var dgnOpt = configManager.getDungeon(dgnName);
                if (dgnOpt.isEmpty()) { sender.sendMessage(ChatColor.RED + "Dungeon not found: " + dgnName); return true; }
                var fl = dgnOpt.get().getFloor(floor);
                if (fl == null || fl.getTemplateId() == null || fl.getTemplateId().isBlank()) {
                    sender.sendMessage(ChatColor.RED + "Floor chưa có template để lưu.");
                    return true;
                }
                String templateId = fl.getTemplateId();
                String setupWorld = null;
                var ctx = editSessions.getSetupContext(player.getUniqueId());
                if (ctx != null && ctx.getWorldName() != null && !ctx.getWorldName().isBlank()) setupWorld = ctx.getWorldName();
                if (setupWorld == null) setupWorld = String.format("setup_%s_%s", templateId, player.getName().toLowerCase());
                var world = org.bukkit.Bukkit.getWorld(setupWorld);
                if (world == null) {
                    for (org.bukkit.World w : org.bukkit.Bukkit.getWorlds()) {
                        if (w.getName().startsWith("setup_" + templateId)) { world = w; setupWorld = w.getName(); break; }
                    }
                }
                if (world == null) { sender.sendMessage(ChatColor.RED + "Setup world chưa được load: " + setupWorld); return true; }
                sender.sendMessage(ChatColor.YELLOW + "Đang lưu template từ setup world (slime-save)...");
                final String setupWorldFinal = setupWorld;
                // Force save all player inventories/containers by running a manual save before snapshot (best effort)
                org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> {
                    org.bukkit.World w = org.bukkit.Bukkit.getWorld(setupWorldFinal);
                    if (w != null) {
                        try { w.save(); } catch (Throwable ignored) {}
                    }
                });
                plugin.getSlimeManager().saveSetupToTemplate(setupWorldFinal, templateId).thenAccept(ok -> {
                    if (ok) {
                        sender.sendMessage(ChatColor.GREEN + "Đã lưu template cho floor " + floor + " (" + templateId + "). Đang dịch chuyển bạn về spawn...");
                        // Teleport anyone in setup world back to main spawn before deleting world
                        org.bukkit.Bukkit.getScheduler().runTask(plugin, () -> {
                            org.bukkit.World w = org.bukkit.Bukkit.getWorld(setupWorldFinal);
                            org.bukkit.Location spawn = org.bukkit.Bukkit.getWorlds().isEmpty() ? null : org.bukkit.Bukkit.getWorlds().get(0).getSpawnLocation();
                            if (w != null && spawn != null) {
                                for (org.bukkit.entity.Player pl : new java.util.ArrayList<>(w.getPlayers())) {
                                    pl.teleport(spawn);
                                }
                            }
                        });
                        plugin.getSlimeManager().deleteWorld(setupWorldFinal);
                        editSessions.clearSetupContext(player.getUniqueId());
                    } else {
                        sender.sendMessage(ChatColor.RED + "Lưu template thất bại. Kiểm tra console.");
                    }
                });
                return true;
            }
            if (action.equals("addmob")) {
                if (args.length < 6) { sender.sendMessage(ChatColor.RED + "Thiếu mob-id: /" + label + " edit <name> floor <n> addmob <id>"); return true; }
                String mobId = args[5];
                configManager.addMobSpawn(dgnName, floor, mobId, player.getLocation());
                sender.sendMessage(ChatColor.GREEN + "Đã thêm mob-spawn '" + mobId + "' tại vị trí hiện tại.");
                return true;
            }
            if (action.equals("addboss")) {
                if (args.length < 7) { sender.sendMessage(ChatColor.RED + "Thiếu tham số: /" + label + " edit <name> floor <n> addboss <id> <together|sequential>"); return true; }
                String bossId = args[5];
                String mode = args[6].toLowerCase();
                boolean together = mode.startsWith("t");
                configManager.addBoss(dgnName, floor, bossId, player.getLocation(), together);
                sender.sendMessage(ChatColor.GREEN + "Đã thêm boss '" + bossId + "' (mode=" + (together?"together":"sequential") + ") tại vị trí hiện tại.");
                return true;
            }
            sender.sendMessage(ChatColor.RED + "Unknown action. Use save|setspawn|addmob|setboss.");
            return true;
        }

        sender.sendMessage(ChatColor.RED + "Unknown subcommand.");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return Arrays.asList("create", "edit", "start", "rejoin", "end", "reload", "seticon");
        if (args.length == 2 && args[0].equalsIgnoreCase("start")) return new ArrayList<>(configManager.getDungeons().keySet());
        if (args.length == 3 && args[0].equalsIgnoreCase("start")) return Collections.singletonList("1");
        if (args.length == 2 && args[0].equalsIgnoreCase("edit")) return new ArrayList<>(configManager.getDungeons().keySet());
        if (args.length == 3 && args[0].equalsIgnoreCase("edit")) return Collections.singletonList("floor");
        if (args.length == 4 && args[0].equalsIgnoreCase("edit") && args[2].equalsIgnoreCase("floor")) return Collections.singletonList("1");
        if (args.length == 5 && args[0].equalsIgnoreCase("edit") && args[2].equalsIgnoreCase("floor")) return Arrays.asList("save", "setup", "done", "setspawn", "addmob", "setboss");
        if (args.length == 6 && args[0].equalsIgnoreCase("edit") && args[2].equalsIgnoreCase("floor") && args[4].equalsIgnoreCase("save")) return Collections.singletonList("<template-world>");
        if (args.length == 6 && args[0].equalsIgnoreCase("edit") && args[2].equalsIgnoreCase("floor") && (args[4].equalsIgnoreCase("addmob") || args[4].equalsIgnoreCase("setboss"))) {
            // Suggest MythicMobs IDs for convenience
            try {
                java.util.List<String> ids = com.phuongaz.dungeon.integrations.MythicMobsHook.listMobIds();
                if (!ids.isEmpty()) return ids;
            } catch (Throwable ignored) {}
            return Collections.singletonList("<id>");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("create")) {
            return Collections.singletonList("<name>");
        }
        return new ArrayList<>();
    }
}

