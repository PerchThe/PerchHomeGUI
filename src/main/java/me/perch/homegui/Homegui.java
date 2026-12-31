package me.perch.homegui;

import me.perch.homegui.commands.HomeCommand;
import me.perch.homegui.events.HomeEvents;
import me.perch.homegui.gui.HomeGuiListener;
import me.perch.homegui.playerdata.PlayerDataReader;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.stream.Stream;

public class Homegui extends JavaPlugin {

    public static Homegui PLUGIN;
    public static PlayerDataReader dataReader;

    private void migrateLegacyDataFolder(String legacyName) {
        File oldDir = new File(getDataFolder().getParentFile(), legacyName);
        File newDir = getDataFolder();
        if (!oldDir.isDirectory() || oldDir.equals(newDir)) return;
        if (!newDir.exists()) newDir.mkdirs();

        int copied = 0;
        try (Stream<Path> stream = Files.walk(oldDir.toPath())) {
            for (Path src : stream.toList()) {
                Path rel = oldDir.toPath().relativize(src);
                if (rel.toString().isEmpty()) continue;
                String name = src.getFileName().toString().toLowerCase(Locale.ROOT);
                if (name.endsWith(".tar.gz") || name.endsWith(".zip")) continue;
                Path dst = newDir.toPath().resolve(rel);
                if (Files.isDirectory(src)) {
                    if (!Files.exists(dst)) Files.createDirectories(dst);
                } else if (!Files.exists(dst)) {
                    if (dst.getParent() != null) Files.createDirectories(dst.getParent());
                    Files.copy(src, dst);
                    copied++;
                }
            }
        } catch (IOException e) {
            getLogger().warning("Failed migrating data from " + legacyName + ": " + e.getMessage());
        }
        if (copied > 0) {
            getLogger().info("Migrated " + copied + " file(s) from " + legacyName + " to " + getName() + ".");
        }
    }

    @Override
    public void onEnable() {
        PLUGIN = this;
        // Migrate from hardcoded legacy "HomeGUI" first (live userdata/stats) and "PerchHomeGUI" (config) without overwriting existing files
        migrateLegacyDataFolder("HomeGUI");
        migrateLegacyDataFolder("PerchHomeGUI");

        dataReader = new PlayerDataReader(getDataFolder());
        loadConfig();

        // Register events
        getServer().getPluginManager().registerEvents(new HomeEvents(), this);
        getServer().getPluginManager().registerEvents(new HomeGuiListener(), this);

        // Register command (aliases [homes, h] route through "home")
        HomeCommand homeExecutor = new HomeCommand();
        PluginCommand homeCmd = getCommand(HomeCommand.HOME);
        if (homeCmd != null) {
            homeCmd.setExecutor(homeExecutor);
            homeCmd.setTabCompleter(homeExecutor);
        }

        getLogger().info("[EvergreenHomeGUI] Enabled.");
    }

    @Override
    public void onDisable() {
        org.bukkit.event.HandlerList.unregisterAll(this);
        for (org.bukkit.entity.Player p : org.bukkit.Bukkit.getOnlinePlayers()) {
            try {
                org.bukkit.inventory.InventoryHolder h = p.getOpenInventory().getTopInventory().getHolder();
                if (h instanceof me.perch.homegui.gui.HomeGUI || h instanceof me.perch.homegui.gui.ChangeIconGUI) {
                    p.closeInventory();
                }
            } catch (Throwable ignored) {}
        }
        me.perch.homegui.gui.ChangeIconGUI.activeGui.clear();
        me.perch.homegui.gui.ChangeIconGUI.homes.clear();
        if (dataReader != null) {
            dataReader.flushAllSync();
        }
        getLogger().info("[EvergreenHomeGUI] Disabled.");
    }

    private void loadConfig() {
        saveDefaultConfig();
        getConfig().options().copyDefaults(true);
        getConfig().options().copyHeader(true);
        saveConfig();
    }
}
