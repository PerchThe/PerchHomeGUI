package me.perch.homegui.playerdata;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public class EssentialsReader {

    private List<Home> homes;

    public EssentialsReader(String playerID) {
        this.homes = loadFromEssentialsMemory(playerID);
        if (this.homes == null) {
            this.homes = loadFromDiskFallback(playerID);
        }
    }

    private List<Home> loadFromEssentialsMemory(String playerID) {
        try {
            Plugin ess = Bukkit.getServer().getPluginManager().getPlugin("Essentials");
            if (ess == null || !ess.isEnabled()) return null;

            UUID uuid = UUID.fromString(playerID);
            Object user = ess.getClass().getMethod("getUser", UUID.class).invoke(ess, uuid);
            if (user == null) return null;

            Object homesObj = user.getClass().getMethod("getHomes").invoke(user);
            if (!(homesObj instanceof Collection<?> homeNames)) return null;

            Method getHomeMethod = user.getClass().getMethod("getHome", String.class);
            List<Home> result = new ArrayList<>(homeNames.size());
            Material defaultMat = Material.GRASS_BLOCK;

            for (Object nameObj : homeNames) {
                if (nameObj == null) continue;
                String name = nameObj.toString();
                try {
                    Object locObj = getHomeMethod.invoke(user, name);
                    if (locObj instanceof Location loc) {
                        String worldName = (loc.getWorld() != null) ? loc.getWorld().getName() : "world";
                        int x = (int) Math.round(loc.getX());
                        int y = (int) Math.round(loc.getY());
                        int z = (int) Math.round(loc.getZ());
                        result.add(new Home(name, worldName, x, y, z, defaultMat));
                    }
                } catch (Throwable ignored) {}
            }
            return result;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private List<Home> loadFromDiskFallback(String playerID) {
        List<Home> result = new ArrayList<>();
        try {
            Plugin ess = Bukkit.getServer().getPluginManager().getPlugin("Essentials");
            if (ess == null) return result;
            File playerData = new File(ess.getDataFolder(), "userdata/" + playerID + ".yml");
            if (!playerData.exists()) return result;

            YamlConfiguration fileReader = new YamlConfiguration();
            fileReader.load(playerData);
            ConfigurationSection homesSec = fileReader.getConfigurationSection("homes");
            if (homesSec == null) return result;

            Material defaultMat = Material.GRASS_BLOCK;
            for (String name : homesSec.getKeys(false)) {
                ConfigurationSection h = homesSec.getConfigurationSection(name);
                if (h == null) continue;

                String world = h.getString("world", "world");
                int x = (int) Math.round(h.getDouble("x", 0.0));
                int y = (int) Math.round(h.getDouble("y", 64.0));
                int z = (int) Math.round(h.getDouble("z", 0.0));
                result.add(new Home(name, world, x, y, z, defaultMat));
            }
        } catch (Exception e) {
            Bukkit.getLogger().warning("[EvergreenHomeGUI] Could not load Essentials data for " + playerID);
        }
        return result;
    }

    public List<Home> getHomes() {
        return homes;
    }
}