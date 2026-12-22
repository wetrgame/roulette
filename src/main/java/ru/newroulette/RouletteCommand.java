package ru.newroulette;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class RouletteCommand implements CommandExecutor, TabCompleter {

    private final NewRoulettePlugin plugin;
    private final RouletteManager manager;

    public RouletteCommand(NewRoulettePlugin plugin, RouletteManager manager) {
        this.plugin = plugin;
        this.manager = manager;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("newroulette.admin")) {
            sender.sendMessage(color(plugin.getConfig().getString("messages.no-permission")));
            return true;
        }

        if (args.length < 2) {
            sender.sendMessage(color(plugin.getConfig().getString("messages.usage")));
            return true;
        }

        String type = args[0].toLowerCase();
        String action = args[1].toLowerCase();

        // /roulette really start <время> <кол-во>
        if (type.equals("really")) {
            if (action.equals("stop")) {
                if (!manager.isReallyRunning()) {
                    sender.sendMessage(color(plugin.getConfig().getString("messages.really-not-running")));
                    return true;
                }
                manager.stopReally();
                return true;
            }
            if (action.equals("start")) {
                if (args.length < 4) {
                    sender.sendMessage(color(plugin.getConfig().getString("messages.usage")));
                    return true;
                }
                if (manager.isReallyRunning()) {
                    sender.sendMessage(color(plugin.getConfig().getString("messages.really-already-running")));
                    return true;
                }
                int duration, amount;
                try {
                    duration = Integer.parseInt(args[2]);
                    amount = Integer.parseInt(args[3]);
                } catch (NumberFormatException e) {
                    sender.sendMessage(color(plugin.getConfig().getString("messages.usage")));
                    return true;
                }
                if (duration <= 0 || amount <= 0) {
                    sender.sendMessage(color(plugin.getConfig().getString("messages.usage")));
                    return true;
                }
                manager.startReally(duration, amount);
                return true;
            }
        }

        // /roulette donate start <донат>
        if (type.equals("donate")) {
            if (action.equals("start")) {
                if (args.length < 3) {
                    sender.sendMessage(color(plugin.getConfig().getString("messages.usage")));
                    return true;
                }
                manager.startDonate(args[2].toLowerCase());
                return true;
            }
        }

        sender.sendMessage(color(plugin.getConfig().getString("messages.usage")));
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) return Arrays.asList("really", "donate");
        if (args.length == 2) return Arrays.asList("start", "stop");
        if (args.length == 3 && args[0].equalsIgnoreCase("donate")) {
            return plugin.getConfig().getStringList("donate-groups");
        }
        return new ArrayList<>();
    }

    private String color(String s) {
        return ChatColor.translateAlternateColorCodes('&', s);
    }
}
