package me.perch.homegui.gui;

import me.perch.homegui.Homegui;
import me.perch.homegui.playerdata.Home;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.ChatColor;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class ChangeIconGUI implements InventoryHolder, Listener {

    public static final int SLOT_CUSTOM_ICON = 48;
    public static final int SLOT_HELD_ITEM = 50;

    public static List<String> activeGui = new ArrayList<>();
    public static Map<String, Home> homes = new HashMap<>();
    private Inventory inv;

    public ChangeIconGUI() {
        String rawTitle = Homegui.PLUGIN.getConfig().getString("gui-icon-header", "Select Icon");
        String title = ChatColor.translateAlternateColorCodes('&', rawTitle);
        inv = Bukkit.createInventory(this, 54, title);
        initItems();
    }

    private void initItems() {
        List<String> icons = Homegui.PLUGIN.getConfig().getStringList("icons");
        String loreMsg = Homegui.PLUGIN.getConfig().getString("icon-select-lore-message", "").replace('&', '§');

        int slot = 0;
        for (String iconName : icons) {
            if (slot >= 45) break;
            Material mat = Material.matchMaterial(iconName);
            if (mat != null && mat != Material.AIR) {
                ItemStack item = new ItemStack(mat);
                ItemMeta meta = item.getItemMeta();
                if (meta != null && !loreMsg.isEmpty()) {
                    meta.setLore(Collections.singletonList(loreMsg));
                    item.setItemMeta(meta);
                }
                inv.setItem(slot++, item);
            } else {
                Homegui.PLUGIN.getLogger().warning("Invalid Material in config: " + iconName);
            }
        }

        // Bottom bar filler
        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta fillerMeta = filler.getItemMeta();
        if (fillerMeta != null) {
            fillerMeta.setDisplayName(" ");
            filler.setItemMeta(fillerMeta);
        }
        for (int i = 45; i < 54; i++) {
            inv.setItem(i, filler);
        }

        // Custom Icon (Dialog) button
        ItemStack customBtn = new ItemStack(Material.NAME_TAG);
        ItemMeta customMeta = customBtn.getItemMeta();
        if (customMeta != null) {
            customMeta.setDisplayName("§x§4§8§a§b§7§6§lCustom Icon");
            customMeta.setLore(Arrays.asList(
                    "§7Click to type any Minecraft",
                    "§7item or block name as your icon!",
                    "§8Example: §fcherry_sapling§8, §flantern"
            ));
            customBtn.setItemMeta(customMeta);
        }
        inv.setItem(SLOT_CUSTOM_ICON, customBtn);

        // Use Held Item button
        ItemStack heldBtn = new ItemStack(Material.ITEM_FRAME);
        ItemMeta heldMeta = heldBtn.getItemMeta();
        if (heldMeta != null) {
            heldMeta.setDisplayName("§x§4§8§a§b§7§6§lUse Held Item");
            heldMeta.setLore(Arrays.asList(
                    "§7Click to set this home's icon",
                    "§7to the item in your main hand!"
            ));
            heldBtn.setItemMeta(heldMeta);
        }
        inv.setItem(SLOT_HELD_ITEM, heldBtn);
    }

    public void openInventory(Player player, Home home) {
        player.openInventory(inv);
        activeGui.add(player.getName());
        homes.put(player.getUniqueId().toString(), home);
    }

    @Override
    public Inventory getInventory() {
        return inv;
    }
}