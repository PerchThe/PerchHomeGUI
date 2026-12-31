package me.perch.homegui.playerdata;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import me.perch.homegui.Homegui;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class PlayerDataReader {

    private final File userdataDir;
    private final File statsDir;
    private final Map<String, File> playerFiles = new ConcurrentHashMap<>();
    private final Map<String, File> statsFiles = new ConcurrentHashMap<>();
    private final Map<String, YamlConfiguration> dataCache = new ConcurrentHashMap<>();
    private final Map<String, YamlConfiguration> statsCache = new ConcurrentHashMap<>();
    private final Set<String> dirtyData = ConcurrentHashMap.newKeySet();
    private final Set<String> dirtyStats = ConcurrentHashMap.newKeySet();

    public PlayerDataReader(File dataFolder) {
        this.userdataDir = new File(dataFolder, "userdata");
        this.statsDir = new File(dataFolder, "stats");
        this.userdataDir.mkdirs();
        this.statsDir.mkdirs();
    }

    public File getFile(String playerUUID) {
        return playerFiles.computeIfAbsent(playerUUID, k -> new File(userdataDir, k + ".yml"));
    }

    public File getStatsFile(String playerUUID) {
        return statsFiles.computeIfAbsent(playerUUID, k -> new File(statsDir, k + ".yml"));
    }

    private YamlConfiguration getDataConfig(String playerUUID) {
        return dataCache.computeIfAbsent(playerUUID, k -> {
            File f = getFile(k);
            return f.exists() ? YamlConfiguration.loadConfiguration(f) : new YamlConfiguration();
        });
    }

    private YamlConfiguration getStatsConfig(String playerUUID) {
        return statsCache.computeIfAbsent(playerUUID, k -> {
            File f = getStatsFile(k);
            return f.exists() ? YamlConfiguration.loadConfiguration(f) : new YamlConfiguration();
        });
    }

    private void saveDataAsync(String playerUUID) {
        dirtyData.add(playerUUID);
        YamlConfiguration cfg = dataCache.get(playerUUID);
        if (cfg == null) return;
        final String snapshot;
        synchronized (cfg) {
            snapshot = cfg.saveToString();
        }
        File target = getFile(playerUUID);
        Runnable writeTask = () -> {
            synchronized (target.getPath().intern()) {
                try {
                    if (target.getParentFile() != null) target.getParentFile().mkdirs();
                    java.nio.file.Files.writeString(target.toPath(), snapshot, java.nio.charset.StandardCharsets.UTF_8);
                    dirtyData.remove(playerUUID);
                } catch (IOException e) {
                    Bukkit.getLogger().severe("[EvergreenHomeGUI] Could not save userdata for " + playerUUID + ": " + e.getMessage());
                }
            }
        };
        if (Homegui.PLUGIN != null && Homegui.PLUGIN.isEnabled()) {
            Bukkit.getScheduler().runTaskAsynchronously(Homegui.PLUGIN, writeTask);
        } else {
            writeTask.run();
        }
    }

    private void saveStatsAsync(String playerUUID) {
        dirtyStats.add(playerUUID);
        YamlConfiguration cfg = statsCache.get(playerUUID);
        if (cfg == null) return;
        final String snapshot;
        synchronized (cfg) {
            snapshot = cfg.saveToString();
        }
        File target = getStatsFile(playerUUID);
        Runnable writeTask = () -> {
            synchronized (target.getPath().intern()) {
                try {
                    if (target.getParentFile() != null) target.getParentFile().mkdirs();
                    java.nio.file.Files.writeString(target.toPath(), snapshot, java.nio.charset.StandardCharsets.UTF_8);
                    dirtyStats.remove(playerUUID);
                } catch (IOException e) {
                    Bukkit.getLogger().severe("[EvergreenHomeGUI] Could not save stats for " + playerUUID + ": " + e.getMessage());
                }
            }
        };
        if (Homegui.PLUGIN != null && Homegui.PLUGIN.isEnabled()) {
            Bukkit.getScheduler().runTaskAsynchronously(Homegui.PLUGIN, writeTask);
        } else {
            writeTask.run();
        }
    }

    public void flushAllSync() {
        for (String uuid : new ArrayList<>(dirtyData)) {
            YamlConfiguration cfg = dataCache.get(uuid);
            if (cfg != null) {
                try {
                    synchronized (cfg) {
                        cfg.save(getFile(uuid));
                    }
                    dirtyData.remove(uuid);
                } catch (IOException e) {
                    Bukkit.getLogger().severe("[EvergreenHomeGUI] Failed flushing userdata for " + uuid + ": " + e.getMessage());
                }
            }
        }
        for (String uuid : new ArrayList<>(dirtyStats)) {
            YamlConfiguration cfg = statsCache.get(uuid);
            if (cfg != null) {
                try {
                    synchronized (cfg) {
                        cfg.save(getStatsFile(uuid));
                    }
                    dirtyStats.remove(uuid);
                } catch (IOException e) {
                    Bukkit.getLogger().severe("[EvergreenHomeGUI] Failed flushing stats for " + uuid + ": " + e.getMessage());
                }
            }
        }
    }

    public String getSortMode(String playerUUID) {
        YamlConfiguration cfg = getStatsConfig(playerUUID);
        synchronized (cfg) {
            return cfg.getString("sort-mode", "ALPHA");
        }
    }

    public void setSortMode(String playerUUID, String mode) {
        YamlConfiguration cfg = getStatsConfig(playerUUID);
        synchronized (cfg) {
            cfg.set("sort-mode", mode);
        }
        saveStatsAsync(playerUUID);
    }

    public int getVisitCount(String playerUUID, String homeName) {
        if (homeName == null) return 0;
        YamlConfiguration cfg = getStatsConfig(playerUUID);
        synchronized (cfg) {
            return cfg.getInt("visits." + homeName.toLowerCase(Locale.ROOT), 0);
        }
    }

    public void incrementVisit(String playerUUID, String homeName) {
        if (homeName == null || homeName.isEmpty()) return;
        YamlConfiguration cfg = getStatsConfig(playerUUID);
        synchronized (cfg) {
            String key = "visits." + homeName.toLowerCase(Locale.ROOT);
            cfg.set(key, cfg.getInt(key, 0) + 1);
        }
        saveStatsAsync(playerUUID);
    }

    public void create(String playerUUID) {
        getDataConfig(playerUUID);
    }

    public void write(String playerUUID, String key, Material icon) {
        YamlConfiguration config = getDataConfig(playerUUID);
        synchronized (config) {
            config.set(key, icon.name());
            config.set("custom_items." + key, null);
            config.set("custom_heads." + key, null);
        }
        saveDataAsync(playerUUID);
    }

    public void writeItem(String playerUUID, String key, ItemStack item) {
        if (item == null || item.getType().isAir()) return;
        YamlConfiguration config = getDataConfig(playerUUID);
        synchronized (config) {
            config.set(key, item.getType().name());
            config.set("custom_heads." + key, null);

            if (item.hasItemMeta()) {
                ItemStack clean = item.clone();
                clean.setAmount(1);
                ItemMeta meta = clean.getItemMeta();
                if (meta != null) {
                    // Save version-independent SkullMeta profile textures so PLAYER_HEAD icons never turn into Steve across MC upgrades
                    if (meta instanceof SkullMeta skullMeta) {
                        PlayerProfile profile = skullMeta.getPlayerProfile();
                        if (profile != null) {
                            if (profile.getId() != null) {
                                config.set("custom_heads." + key + ".uuid", profile.getId().toString());
                            }
                            if (profile.getName() != null) {
                                config.set("custom_heads." + key + ".name", profile.getName());
                            }
                            for (ProfileProperty prop : profile.getProperties()) {
                                if ("textures".equals(prop.getName()) && prop.getValue() != null && !prop.getValue().isEmpty()) {
                                    config.set("custom_heads." + key + ".texture", prop.getValue());
                                    if (prop.getSignature() != null) {
                                        config.set("custom_heads." + key + ".signature", prop.getSignature());
                                    }
                                    break;
                                }
                            }
                        }
                    }

                    meta.displayName(null);
                    meta.lore(null);
                    clean.setItemMeta(meta);
                }
                try {
                    String encoded = Base64.getEncoder().encodeToString(clean.serializeAsBytes());
                    config.set("custom_items." + key, encoded);
                } catch (Throwable t) {
                    Bukkit.getLogger().warning("[EvergreenHomeGUI] Failed serializing custom item icon '" + key + "' for " + playerUUID + ": " + t.getMessage());
                    config.set("custom_items." + key, null);
                }
            } else {
                config.set("custom_items." + key, null);
            }
        }
        saveDataAsync(playerUUID);
    }

    public ItemStack getItem(String playerUUID, String homeName) {
        YamlConfiguration config = getDataConfig(playerUUID);
        String encoded;
        String headTexture;
        String headSignature;
        String headUuid;
        String headName;
        String matName;

        synchronized (config) {
            encoded = config.getString("custom_items." + homeName);
            headTexture = config.getString("custom_heads." + homeName + ".texture");
            headSignature = config.getString("custom_heads." + homeName + ".signature");
            headUuid = config.getString("custom_heads." + homeName + ".uuid");
            headName = config.getString("custom_heads." + homeName + ".name");
            matName = config.getString(homeName);
        }

        if (encoded != null && !encoded.isEmpty()) {
            try {
                ItemStack restored = ItemStack.deserializeBytes(Base64.getDecoder().decode(encoded));
                if (restored != null && !restored.getType().isAir()) {
                    restored.setAmount(1);
                    if (restored.getType() == Material.PLAYER_HEAD && headTexture != null && !headTexture.isEmpty()) {
                        ensureHeadTexture(restored, headUuid, headName, headTexture, headSignature);
                    }
                    return restored;
                }
            } catch (Throwable t) {
                Bukkit.getLogger().warning("[EvergreenHomeGUI] Failed to deserialize custom icon '" + homeName
                        + "' for " + playerUUID + " (" + t.getClass().getSimpleName() + ": " + t.getMessage() + ")");
            }
        }

        // Version-independent fallback for PLAYER_HEAD icons even if serializeAsBytes failed on a newer MC version
        if (headTexture != null && !headTexture.isEmpty()) {
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            ensureHeadTexture(head, headUuid, headName, headTexture, headSignature);
            return head;
        }

        if (matName != null) {
            Material mat = Material.matchMaterial(matName);
            if (mat == null || mat == Material.AIR) {
                if (matName.equalsIgnoreCase("BED")) mat = Material.RED_BED;
                else if (matName.contains("PISTON")) mat = Material.PISTON;
                else mat = Material.GRASS_BLOCK;
            }
            return new ItemStack(mat);
        }

        return new ItemStack(Material.GRASS_BLOCK);
    }

    private void ensureHeadTexture(ItemStack head, String uuidStr, String name, String texture, String signature) {
        if (!(head.getItemMeta() instanceof SkullMeta skullMeta)) return;
        PlayerProfile existing = skullMeta.getPlayerProfile();
        if (existing != null && existing.hasTextures()) return;

        UUID profileUuid;
        try {
            profileUuid = (uuidStr != null && !uuidStr.isEmpty()) ? UUID.fromString(uuidStr) : UUID.randomUUID();
        } catch (IllegalArgumentException e) {
            profileUuid = UUID.randomUUID();
        }
        PlayerProfile profile = Bukkit.createProfile(profileUuid, name);
        profile.setProperty(new ProfileProperty("textures", texture, signature));
        skullMeta.setPlayerProfile(profile);
        head.setItemMeta(skullMeta);
    }

    public void removeIcon(String playerUUID, String homeName) {
        YamlConfiguration config = getDataConfig(playerUUID);
        synchronized (config) {
            config.set(homeName, null);
            config.set("custom_items." + homeName, null);
            config.set("custom_heads." + homeName, null);
        }
        saveDataAsync(playerUUID);
    }

    public void renameHome(String playerUUID, String oldName, String newName) {
        if (oldName == null || newName == null || oldName.equalsIgnoreCase(newName)) return;
        YamlConfiguration config = getDataConfig(playerUUID);
        synchronized (config) {
            if (config.contains(oldName)) {
                config.set(newName, config.get(oldName));
                config.set(oldName, null);
            }
            if (config.contains("custom_items." + oldName)) {
                config.set("custom_items." + newName, config.get("custom_items." + oldName));
                config.set("custom_items." + oldName, null);
            }
            if (config.contains("custom_heads." + oldName)) {
                config.set("custom_heads." + newName, config.get("custom_heads." + oldName));
                config.set("custom_heads." + oldName, null);
            }
        }
        saveDataAsync(playerUUID);

        YamlConfiguration stats = getStatsConfig(playerUUID);
        String oldKey = "visits." + oldName.toLowerCase(Locale.ROOT);
        String newKey = "visits." + newName.toLowerCase(Locale.ROOT);
        synchronized (stats) {
            int visits = stats.getInt(oldKey, 0);
            if (visits > 0) {
                stats.set(newKey, visits);
                stats.set(oldKey, null);
            }
        }
        saveStatsAsync(playerUUID);
    }
}