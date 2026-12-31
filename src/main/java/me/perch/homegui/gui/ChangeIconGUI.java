package me.perch.homegui.gui;

import me.perch.homegui.Homegui;
import me.perch.homegui.playerdata.Home;
import me.perch.homegui.util.HomeTextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class ChangeIconGUI implements InventoryHolder {

    public static final int SLOT_PREV = 45;
    public static final int SLOT_CUSTOM_ICON = 47;
    public static final int SLOT_BACK = 49;
    public static final int SLOT_HELD_ITEM = 51;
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

        String rawTitle = max > 0
                ? "&8• &#48ab76Select Icon &8(&f" + (this.page + 1) + "&8/&f" + (max + 1) + "&8) •"
                : "&8• &#48ab76Select Icon &8•";
        Component title = HomeTextUtil.centerGuiTitle(rawTitle);

        Inventory pageInv = Bukkit.createInventory(this, 54, title);

        int start = this.page * ICONS_PER_PAGE;
        int end = Math.min(start + ICONS_PER_PAGE, validIcons.size());
        int slot = 0;
        for (int i = start; i < end; i++) {
            Material mat = validIcons.get(i);
            ItemStack item = new ItemStack(mat);
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.displayName(HomeTextUtil.itemText("&#48ab76" + HomeTextUtil.friendlyMaterial(mat)));
                meta.lore(List.of(HomeTextUtil.itemText("&#7db597Left Click &fto select icon")));
                meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
                item.setItemMeta(meta);
            }
            pageInv.setItem(slot++, item);
        }

        // Evergreen Guide-themed bottom bar
        ItemStack whitePane = pane(Material.WHITE_STAINED_GLASS_PANE);
        ItemStack greenPane = pane(Material.GREEN_STAINED_GLASS_PANE);
        for (int i = 45; i < 54; i++) {
            pageInv.setItem(i, (i == 45 || i == 48 || i == 50 || i == 53) ? whitePane : greenPane);
        }

        if (this.page > 0) {
            ItemStack prevBtn = new ItemStack(Material.RED_STAINED_GLASS_PANE);
            ItemMeta prevMeta = prevBtn.getItemMeta();
            if (prevMeta != null) {
                prevMeta.displayName(HomeTextUtil.itemText("&8« &cPrevious Page"));
                prevBtn.setItemMeta(prevMeta);
            }
            pageInv.setItem(SLOT_PREV, prevBtn);
        }
        if (this.page < max) {
            ItemStack nextBtn = new ItemStack(Material.LIME_STAINED_GLASS_PANE);
            ItemMeta nextMeta = nextBtn.getItemMeta();
            if (nextMeta != null) {
                nextMeta.displayName(HomeTextUtil.itemText("&#48ab76Next Page &8»"));
                nextBtn.setItemMeta(nextMeta);
            }
            pageInv.setItem(SLOT_NEXT, nextBtn);
        }

        ItemStack customBtn = new ItemStack(Material.NAME_TAG);
        ItemMeta customMeta = customBtn.getItemMeta();
        if (customMeta != null) {
            customMeta.displayName(HomeTextUtil.itemText("&#48ab76Custom Icon"));
            customMeta.lore(List.of(
                    HomeTextUtil.itemText("&7Type any Minecraft item or block name."),
                    HomeTextUtil.itemText("&7Example: &#7db597cherry_sapling&7, &#7db597lantern"),
                    HomeTextUtil.itemText(""),
                    HomeTextUtil.itemText("&#7db597Click here &fto enter name")
            ));
            customBtn.setItemMeta(customMeta);
        }
        pageInv.setItem(SLOT_CUSTOM_ICON, customBtn);

        ItemStack backBtn = new ItemStack(Material.ARROW);
        ItemMeta backMeta = backBtn.getItemMeta();
        if (backMeta != null) {
            backMeta.displayName(HomeTextUtil.itemText("&8« &#7db597Back"));
            backMeta.lore(List.of(HomeTextUtil.itemText("&#7db597Click here &fto return to Manage Home")));
            backBtn.setItemMeta(backMeta);
        }
        pageInv.setItem(SLOT_BACK, backBtn);

        ItemStack heldBtn = new ItemStack(Material.ITEM_FRAME);
        ItemMeta heldMeta = heldBtn.getItemMeta();
        if (heldMeta != null) {
            heldMeta.displayName(HomeTextUtil.itemText("&#48ab76Use Held Item"));
            heldMeta.lore(List.of(
                    HomeTextUtil.itemText("&7Uses the item in your main hand"),
                    HomeTextUtil.itemText("&7as this home's icon."),
                    HomeTextUtil.itemText(""),
                    HomeTextUtil.itemText("&#7db597Click here &fto apply")
            ));
            heldBtn.setItemMeta(heldMeta);
        }
        pageInv.setItem(SLOT_HELD_ITEM, heldBtn);

        return pageInv;
    }

    private ItemStack pane(Material mat) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.displayName(HomeTextUtil.itemText(" "));
            stack.setItemMeta(meta);
        }
        return stack;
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
