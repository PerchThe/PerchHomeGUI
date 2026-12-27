package me.perch.homegui.playerdata;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.File;
import java.io.IOException;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.inventory.meta.ItemMeta;

public class PlayerDataReader {

    private static final String dir = "plugins/HomeGUI/userdata/";
    private static final String statsDir = "plugins/HomeGUI/stats/";
    private static Map<String, File> playerFiles;
    private static Map<String, File> statsFiles;

    public PlayerDataReader() {
        File data = new File(dir);
        data.mkdirs();
        File stats = new File(statsDir);
        stats.mkdirs();
        playerFiles = new HashMap<>();
        statsFiles = new HashMap<>();
    }

    public File getFile(String playerUUID) {
        return playerFiles.computeIfAbsent(playerUUID, k -> new File(dir, k + ".yml"));
    }

    public File getStatsFile(String playerUUID) {
        return statsFiles.computeIfAbsent(playerUUID, k -> new File(statsDir, k + ".yml"));
    }

    public String getSortMode(String playerUUID) {
        File f = getStatsFile(playerUUID);
        if (!f.exists()) return "ALPHA";
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(f);
        return cfg.getString("sort-mode", "ALPHA");
    }

    public void setSortMode(String playerUUID, String mode) {
        try {
            File f = getStatsFile(playerUUID);
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(f);
            cfg.set("sort-mode", mode);
            cfg.save(f);
        } catch (IOException e) {
            Bukkit.getLogger().severe("Could not save sort mode for " + playerUUID);
        }
    }

    public int getVisitCount(String playerUUID, String homeName) {
        if (homeName == null) return 0;
        File f = getStatsFile(playerUUID);
        if (!f.exists()) return 0;
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(f);
        return cfg.getInt("visits." + homeName.toLowerCase(), 0);
    }

    public void incrementVisit(String playerUUID, String homeName) {
        if (homeName == null || homeName.isEmpty()) return;
        try {
            File f = getStatsFile(playerUUID);
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(f);
            String key = "visits." + homeName.toLowerCase();
            cfg.set(key, cfg.getInt(key, 0) + 1);
            cfg.save(f);
        } catch (IOException e) {
            Bukkit.getLogger().severe("Could not save visit count for " + playerUUID);
        }
    }

    public void create(String playerUUID) {
        try {
            File dataFile = getFile(playerUUID);
            if (!dataFile.exists()) {
                dataFile.createNewFile();
            }
        } catch (IOException e) {
            Bukkit.getLogger().severe("Could not create data file for " + playerUUID);
        }
    }

    public void write(String playerUUID, String key, Material icon) {
        try {
            File dataFile = getFile(playerUUID);
            YamlConfiguration config = YamlConfiguration.loadConfiguration(dataFile);
            config.set(key, icon.name());
            config.set("custom_items." + key, null);
            config.save(dataFile);
        } catch (IOException e) {
            Bukkit.getLogger().severe("Could not save data for " + playerUUID);
        }
    }

    public void writeItem(String playerUUID, String key, ItemStack item) {
        if (item == null || item.getType().isAir()) return;
        try {
            File dataFile = getFile(playerUUID);
            YamlConfiguration config = YamlConfiguration.loadConfiguration(dataFile);
            config.set(key, item.getType().name());

            if (item.hasItemMeta()) {
                ItemStack clean = item.clone();
                clean.setAmount(1);
                ItemMeta meta = clean.getItemMeta();
                if (meta != null) {
                    meta.displayName(null);
                    meta.lore(null);
                    clean.setItemMeta(meta);
                }
                String encoded = Base64.getEncoder().encodeToString(clean.serializeAsBytes());
                config.set("custom_items." + key, encoded);
            } else {
                config.set("custom_items." + key, null);
            }
            config.save(dataFile);
        } catch (IOException e) {
            Bukkit.getLogger().severe("Could not save item icon for " + playerUUID);
        }
    }

    public ItemStack getItem(String playerUUID, String homeName) {
        File dataFile = getFile(playerUUID);
        if (dataFile.exists()) {
            YamlConfiguration config = YamlConfiguration.loadConfiguration(dataFile);

            String encoded = config.getString("custom_items." + homeName);
            if (encoded != null && !encoded.isEmpty()) {
                try {
                    ItemStack restored = ItemStack.deserializeBytes(Base64.getDecoder().decode(encoded));
                    if (restored != null && !restored.getType().isAir()) {
                        restored.setAmount(1);
                        return restored;
                    }
                } catch (Throwable ignored) {}
            }

            String name = config.getString(homeName);
            if (name != null) {
                // matchMaterial is better than getMaterial as it handles some legacy names
                Material mat = Material.matchMaterial(name);

                // Manual fallback for old specific items if matchMaterial fails
                if (mat == null || mat == Material.AIR) {
                    if (name.equalsIgnoreCase("BED")) mat = Material.RED_BED;
                    else if (name.contains("PISTON")) mat = Material.PISTON;
                    else mat = Material.GRASS_BLOCK;
                }
                return new ItemStack(mat);
            }
        }
        return new ItemStack(Material.GRASS_BLOCK);
    }

    public void removeIcon(String playerUUID, String homeName) {
        try {
            File dataFile = getFile(playerUUID);
            if (dataFile.exists()) {
                YamlConfiguration config = YamlConfiguration.loadConfiguration(dataFile);
                config.set(homeName, null);
                config.set("custom_items." + homeName, null);
                config.save(dataFile);
            }
        } catch (IOException e) {
            Bukkit.getLogger().severe("Could not remove icon for " + playerUUID);
        }
    }
}