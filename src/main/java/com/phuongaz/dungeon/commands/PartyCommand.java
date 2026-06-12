package com.phuongaz.dungeon.commands;

import com.phuongaz.dungeon.managers.PartyManager;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class PartyCommand implements CommandExecutor, TabCompleter {

    private final PartyManager partyManager;

    public PartyCommand(PartyManager partyManager) {
        this.partyManager = partyManager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(ChatColor.RED + "Only players can use this.");
            return true;
        }
        Player player = (Player) sender;

        if (args.length == 0) {
            sender.sendMessage(ChatColor.YELLOW + "/" + label + " create | invite <player> | join <leader> | leave | disband");
            return true;
        }
        String sub = args[0].toLowerCase();
        switch (sub) {
            case "create" -> {
                if (partyManager.isInParty(player.getUniqueId())) {
                    sender.sendMessage(ChatColor.RED + "You are already in a party.");
                    return true;
                }
                partyManager.createParty(player.getUniqueId());
                sender.sendMessage(ChatColor.GREEN + "Party created.");
                return true;
            }
            case "invite" -> {
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.RED + "Usage: /" + label + " invite <player>");
                    return true;
                }
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) {
                    sender.sendMessage(ChatColor.RED + "Player not found.");
                    return true;
                }
                boolean ok = partyManager.invite(player.getUniqueId(), target.getUniqueId());
                if (ok) {
                    sender.sendMessage(ChatColor.GREEN + "Invited " + target.getName() + ".");
                    target.sendMessage(ChatColor.YELLOW + "You have been invited to a party by " + player.getName() + ". Use /party join " + player.getName());
                } else {
                    sender.sendMessage(ChatColor.RED + "Cannot invite player. Are you leader or target already in a party?");
                }
                return true;
            }
            case "join" -> {
                if (args.length < 2) {
                    sender.sendMessage(ChatColor.RED + "Usage: /" + label + " join <leader>");
                    return true;
                }
                Player leader = Bukkit.getPlayerExact(args[1]);
                if (leader == null) {
                    sender.sendMessage(ChatColor.RED + "Leader not found.");
                    return true;
                }
                boolean ok = partyManager.join(player.getUniqueId(), leader.getUniqueId());
                sender.sendMessage(ok ? ChatColor.GREEN + "Joined party." : ChatColor.RED + "No invite or party invalid.");
                return true;
            }
            case "leave" -> {
                boolean ok = partyManager.leave(player.getUniqueId());
                sender.sendMessage(ok ? ChatColor.GREEN + "Left party." : ChatColor.RED + "You are not in a party.");
                return true;
            }
            case "disband" -> {
                boolean ok = partyManager.disbandParty(player.getUniqueId());
                sender.sendMessage(ok ? ChatColor.GREEN + "Disbanded party." : ChatColor.RED + "You are not leader.");
                return true;
            }
            default -> {
                sender.sendMessage(ChatColor.RED + "Unknown subcommand.");
                return true;
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return Arrays.asList("create", "invite", "join", "leave", "disband");
        if (args.length == 2 && (args[0].equalsIgnoreCase("invite") || args[0].equalsIgnoreCase("join"))) {
            List<String> names = new ArrayList<>();
            for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
            return names;
        }
        return Collections.emptyList();
    }
}

