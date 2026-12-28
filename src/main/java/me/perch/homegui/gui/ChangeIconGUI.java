package me.perch.homegui.gui;

import me.perch.homegui.Homegui;
import me.perch.homegui.playerdata.Home;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class ChangeIconGUI implements InventoryHolder {

    public static final int SLOT_PREV = 45;
    public static final int SLOT_CUSTOM_ICON = 48;
    public static final int SLOT_HELD_ITEM = 50;
    public static final int SLOT_NEXT = 53;
    private static final int ICONS_PER_PAGE = 45;

    public static List<String> activeGui = new ArrayList<>();
    public static Map<String, Home> homes = new HashMap<>();

    private final List<Material> validIcons;
    private int page = 0;
    private Inventory inv;

    public ChangeIconGUI() {
        this.validIcons = loadValidIcons();
        this.inv = buildPageInventory(0);
    }

    private List<Material> loadValidIcons() {
        List<String> icons = Homegui.PLUGIN.getConfig().getStringList("icons");
        List<Material> result = new ArrayList<>(icons.size());
        for (String iconName : icons) {
            Material mat = Material.matchMaterial(iconName);
            if (mat != null && mat != Material.AIR && mat.isItem()) {
                result.add(mat);
            } else {
                Homegui.PLUGIN.getLogger().warning("Invalid Material in config: " + iconName);
            }
        }
        return result;
    }

    public int getMaxPage() {
        if (validIcons.isEmpty()) return 0;
        return (validIcons.size() - 1) / ICONS_PER_PAGE;
    }

    public void nextPage(Player player) {
        if (page < getMaxPage()) {
            page++;
            this.inv = buildPageInventory(page);
            player.openInventory(this.inv);
        }
    }

    public void prevPage(Player player) {
        if (page > 0) {
            page--;
            this.inv = buildPageInventory(page);
            player.openInventory(this.inv);
        }
    }

    private Inventory buildPageInventory(int targetPage) {
        int max = getMaxPage();
        this.page = Math.max(0, Math.min(targetPage, max));

        String rawTitle = Homegui.PLUGIN.getConfig().getString("gui-icon-header", "Select Icon");
        String title = ChatColor.translateAlternateColorCodes('&', rawTitle);
        if (max > 0) {
            title = title + " §7(" + (this.page + 1) + "/" + (max + 1) + ")";
        }

        Inventory pageInv = Bukkit.createInventory(this, 54, title);
        String loreMsg = Homegui.PLUGIN.getConfig().getString("icon-select-lore-message", "").replace('&', '§');

        int start = this.page * ICONS_PER_PAGE;
        int end = Math.min(start + ICONS_PER_PAGE, validIcons.size());
        int slot = 0;
        for (int i = start; i < end; i++) {
            ItemStack item = new ItemStack(validIcons.get(i));
            ItemMeta meta = item.getItemMeta();
            if (meta != null && !loreMsg.isEmpty()) {
                meta.setLore(Collections.singletonList(loreMsg));
                item.setItemMeta(meta);
            }
            pageInv.setItem(slot++, item);
        }

        // Bottom bar filler
        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta fillerMeta = filler.getItemMeta();
        if (fillerMeta != null) {
            fillerMeta.setDisplayName(" ");
            filler.setItemMeta(fillerMeta);
        }
        for (int i = 45; i < 54; i++) {
            pageInv.setItem(i, filler);
        }

        // Pagination buttons when >45 icons are configured (preserves all 54 default icons!)
        if (this.page > 0) {
            ItemStack prevBtn = new ItemStack(Material.RED_STAINED_GLASS_PANE);
            ItemMeta prevMeta = prevBtn.getItemMeta();
            if (prevMeta != null) {
                prevMeta.setDisplayName("§c« Previous page");
                prevBtn.setItemMeta(prevMeta);
            }
            pageInv.setItem(SLOT_PREV, prevBtn);
        }
        if (this.page < max) {
            ItemStack nextBtn = new ItemStack(Material.LIME_STAINED_GLASS_PANE);
            ItemMeta nextMeta = nextBtn.getItemMeta();
            if (nextMeta != null) {
                nextMeta.setDisplayName("§aNext page »");
                nextBtn.setItemMeta(nextMeta);
            }
            pageInv.setItem(SLOT_NEXT, nextBtn);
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
        pageInv.setItem(SLOT_CUSTOM_ICON, customBtn);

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
        pageInv.setItem(SLOT_HELD_ITEM, heldBtn);

        return pageInv;
    }

    public void openInventory(Player player, Home home) {
        homes.put(player.getUniqueId().toString(), home);
        if (!activeGui.contains(player.getName())) {
            activeGui.add(player.getName());
        }
        player.openInventory(inv);
    }

    @Override
    public Inventory getInventory() {
        return inv;
    }
}