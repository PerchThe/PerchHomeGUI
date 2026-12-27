package me.perch.homegui.commands;

import me.perch.homegui.Homegui;
import me.perch.homegui.gui.HomeGUI;
import me.perch.homegui.playerdata.EssentialsReader;
import me.perch.homegui.playerdata.Home;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class HomeCommand implements CommandExecutor, TabCompleter {

    public static final String HOME = "home";
    public static final String H = "h";

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (sender instanceof Player player) {
            if (cmd.getName().equalsIgnoreCase(HOME)) {
                if (args.length == 0) {
                    HomeGUI gui = new HomeGUI(player.getUniqueId());
                    player.openInventory(gui.getInventory());
                } else {
                    String target = String.join(" ", args);
                    if (!target.contains(":")) {
                        Homegui.dataReader.incrementVisit(player.getUniqueId().toString(), args[0]);
                    }
                    Bukkit.dispatchCommand(player, "ehome " + target);
                }
            } else if (cmd.getName().equalsIgnoreCase(H)) {
                if (args.length == 0) {
                    HomeGUI gui = new HomeGUI(player.getUniqueId());
                    player.openInventory(gui.getInventory());
                } else if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
                    if (player.hasPermission("home.rl") || player.isOp()) {
                        Homegui.PLUGIN.reloadConfig();
                        sender.sendMessage("§7[§eHomeGUI§7]§f: Config file reloaded");
                    } else {
                        sender.sendMessage(ChatColor.RED + "You do not have permission to use that!");
                    }
                } else {
                    Bukkit.dispatchCommand(player, "ehome " + String.join(" ", args));
                }
            }
        } else {
            sender.sendMessage(ChatColor.RED + "Only players can use this command!");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (!(sender instanceof Player player)) return Collections.emptyList();
        if (args.length != 1) return Collections.emptyList();

        String prefix = args[0].toLowerCase(Locale.ENGLISH);
        List<String> homes = getPlayerHomeNames(player);
        List<String> matches = new ArrayList<>();
        for (String home : homes) {
            if (home.toLowerCase(Locale.ENGLISH).startsWith(prefix)) {
                matches.add(home);
            }
        }
        matches.sort(String.CASE_INSENSITIVE_ORDER);
        return matches;
    }

    private List<String> getPlayerHomeNames(Player player) {
        // Fast in-memory lookup from EssentialsX User.getHomes()
        try {
            Plugin ess = Bukkit.getPluginManager().getPlugin("Essentials");
            if (ess != null && ess.isEnabled()) {
                Object user = ess.getClass().getMethod("getUser", Player.class).invoke(ess, player);
                if (user != null) {
                    Object res = user.getClass().getMethod("getHomes").invoke(user);
                    if (res instanceof Collection<?> col) {
                        List<String> out = new ArrayList<>(col.size());
                        for (Object o : col) {
                            if (o != null) out.add(o.toString());
                        }
                        return out;
                    }
                }
            }
        } catch (Throwable ignored) {}

        // Fallback: read from userdata YAML
        List<String> fallback = new ArrayList<>();
        EssentialsReader reader = new EssentialsReader(player.getUniqueId().toString());
        for (Home h : reader.getHomes()) {
            fallback.add(h.getName());
        }
        return fallback;
    }
}
