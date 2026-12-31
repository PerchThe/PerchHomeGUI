package me.perch.homegui.gui;

import me.perch.homegui.Homegui;
import me.perch.homegui.playerdata.EssentialsReader;
import me.perch.homegui.playerdata.Home;
import me.perch.homegui.util.HomeTextUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.*;

public class HomeGUI implements InventoryHolder {

    private static final int GUI_SIZE = 54;
    private static final int HOME_START_SLOT = 9;
    private static final int HOME_END_SLOT = 44;
    private static final int PAGE_SIZE = (HOME_END_SLOT - HOME_START_SLOT + 1);
    public static final int SLOT_PREV = 45;
    public static final int SLOT_CREATE = 47;
    public static final int SLOT_CLOSE = 49;
    public static final int SLOT_SORT = 51;
    public static final int SLOT_NEXT = 53;

    public static final NamespacedKey PDC_KEY_HOME_NAME = new NamespacedKey(Homegui.PLUGIN, "home_name");
    public static final NamespacedKey PDC_KEY_NAV = new NamespacedKey(Homegui.PLUGIN, "nav");

    public enum SortMode {
        ALPHA("A–Z"),
        MOST_VISITED("Most Visited"),
        WORLD("By World");

        public final String label;
        SortMode(String label) { this.label = label; }

        public SortMode next() {
            SortMode[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }

        public static SortMode fromName(String raw) {
            if (raw == null) return ALPHA;
            for (SortMode m : values()) {
                if (m.name().equalsIgnoreCase(raw)) return m;
            }
            return ALPHA;
        }
    }

    private final UUID playerUUID;
    private final List<Home> homes;
    private SortMode sortMode;
    private int page = 0;
    private Inventory inv;

    public HomeGUI(UUID playerUUID) {
        this.playerUUID = playerUUID;
        EssentialsReader reader = new EssentialsReader(playerUUID.toString());
        List<Home> hs = reader.getHomes();
        this.homes = (hs != null) ? new ArrayList<>(hs) : new ArrayList<>();
        Homegui.dataReader.create(playerUUID.toString());
        this.sortMode = SortMode.fromName(Homegui.dataReader.getSortMode(playerUUID.toString()));
        sortHomes();
        this.inv = buildPageInventory(0);
    }

    public void cycleSortMode(Player player) {
        this.sortMode = this.sortMode.next();
        Homegui.dataReader.setSortMode(playerUUID.toString(), this.sortMode.name());
        sortHomes();
        this.page = 0;
        Inventory fresh = buildPageInventory(0);
        this.inv = fresh;
        player.openInventory(fresh);
    }

    private void sortHomes() {
        String uuidStr = playerUUID.toString();
        switch (sortMode) {
            case ALPHA -> homes.sort(Comparator.comparing(h -> h.getName().toLowerCase(Locale.ROOT)));
            case MOST_VISITED -> homes.sort((a, b) -> {
                int va = Homegui.dataReader.getVisitCount(uuidStr, a.getName());
                int vb = Homegui.dataReader.getVisitCount(uuidStr, b.getName());
                int cmp = Integer.compare(vb, va);
                if (cmp != 0) return cmp;
                return a.getName().compareToIgnoreCase(b.getName());
            });
            case WORLD -> homes.sort((a, b) -> {
                String wa = HomeTextUtil.friendlyWorld(a.getWorld());
                String wb = HomeTextUtil.friendlyWorld(b.getWorld());
                int cmp = wa.compareToIgnoreCase(wb);
                if (cmp != 0) return cmp;
                return a.getName().compareToIgnoreCase(b.getName());
            });
        }
    }

    public void open(Player player) {
        player.openInventory(inv);
    }

    public void enforceLayout(Player player, Inventory targetTop) {
        Inventory fresh = buildPageInventory(this.page);
        targetTop.setContents(fresh.getContents());
        this.inv = targetTop;
    }

    public void nextPage(Player player) {
        if (page < getMaxPage()) {
            page++;
            Inventory fresh = buildPageInventory(page);
            this.inv = fresh;
            player.openInventory(fresh);
        }
    }

    public void prevPage(Player player) {
        if (page > 0) {
            page--;
            Inventory fresh = buildPageInventory(page);
            this.inv = fresh;
            player.openInventory(fresh);
        }
    }

    public int getCurrentPage() { return page; }

    public int getMaxPage() {
        if (homes.isEmpty()) return 0;
        return (homes.size() - 1) / PAGE_SIZE;
    }

    public Optional<Home> getHomeByName(String name) {
        if (name == null) return Optional.empty();
        for (Home h : homes) {
            if (h.getName().equalsIgnoreCase(name)) return Optional.of(h);
        }
        return Optional.empty();
    }

    private Inventory buildPageInventory(int newPage) {
        int max = getMaxPage();
        if (newPage < 0) newPage = 0;
        if (newPage > max) newPage = max;
        this.page = newPage;

        String rawHeader = max > 0
                ? "&8• &#48ab76Homes &8(&f" + (page + 1) + "&8/&f" + (max + 1) + "&8) •"
                : "&8• &#48ab76Homes &8•";
        Component title = HomeTextUtil.centerGuiTitle(rawHeader);
        Inventory built = Bukkit.createInventory(this, GUI_SIZE, title);

        ItemStack whitePane = decorativePane(Material.WHITE_STAINED_GLASS_PANE);
        ItemStack greenPane = decorativePane(Material.GREEN_STAINED_GLASS_PANE);

        // Evergreen Guide-themed top & bottom borders
        for (int s = 0; s <= 8; s++) {
            built.setItem(s, (s == 0 || s == 3 || s == 5 || s == 8) ? whitePane : greenPane);
        }
        for (int s = 45; s <= 53; s++) {
            built.setItem(s, (s == 45 || s == 48 || s == 50 || s == 53) ? whitePane : greenPane);
        }

        if (homes.isEmpty()) {
            ItemStack empty = new ItemStack(Material.OAK_DOOR);
            ItemMeta em = empty.getItemMeta();
            if (em != null) {
                em.displayName(HomeTextUtil.itemText("&#48ab76No Homes Yet"));
                em.lore(List.of(
                        HomeTextUtil.itemText("&7You haven't set any homes yet."),
                        HomeTextUtil.itemText(""),
                        HomeTextUtil.itemText("&#7db597Click '+ Set Home Here' &fbelow to save one!")
                ));
                empty.setItemMeta(em);
            }
            built.setItem(22, empty);
        } else {
            int start = page * PAGE_SIZE;
            int end = Math.min(start + PAGE_SIZE, homes.size());
            int slot = HOME_START_SLOT;
            for (int i = start; i < end && slot <= HOME_END_SLOT; i++) {
                Home home = homes.get(i);
                ItemStack base = Homegui.dataReader.getItem(playerUUID.toString(), home.getName());
                built.setItem(slot++, createHomeItem(base, home));
            }
        }

        if (page > 0) {
            built.setItem(SLOT_PREV, navButton(Material.RED_STAINED_GLASS_PANE, "&8« &cPrevious Page",
                    List.of("&7Go to page &f" + page + "&7/&f" + (max + 1)), "prev", false));
        }
        if (page < max) {
            built.setItem(SLOT_NEXT, navButton(Material.LIME_STAINED_GLASS_PANE, "&#48ab76Next Page &8»",
                    List.of("&7Go to page &f" + (page + 2) + "&7/&f" + (max + 1)), "next", false));
        }

        built.setItem(SLOT_CREATE, navButton(Material.EMERALD, "&#48ab76+ Set Home Here",
                List.of(
                        "&7Save your current location as a new home.",
                        "",
                        "&#7db597Click here &fto set a home"
                ), "create", true));

        built.setItem(SLOT_CLOSE, navButton(Material.BARRIER, "&cClose",
                List.of("&#7db597Click here &fto close Homes"), "close", false));

        built.setItem(SLOT_SORT, buildSortButton());

        return built;
    }

    private ItemStack buildSortButton() {
        ItemStack it = new ItemStack(Material.COMPARATOR);
        ItemMeta im = it.getItemMeta();
        if (im != null) {
            im.displayName(HomeTextUtil.itemText("&#48ab76Sort: &f" + sortMode.label));
            List<Component> lore = new ArrayList<>();
            lore.add(HomeTextUtil.itemText("&7Switch home sorting order:"));
            for (SortMode m : SortMode.values()) {
                if (m == sortMode) {
                    lore.add(HomeTextUtil.itemText("&#48ab76» &f" + m.label));
                } else {
                    lore.add(HomeTextUtil.itemText("&8  " + m.label));
                }
            }
            lore.add(HomeTextUtil.itemText(""));
            lore.add(HomeTextUtil.itemText("&#7db597Click here &fto cycle sort"));
            im.lore(lore);
            im.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
            im.getPersistentDataContainer().remove(PDC_KEY_HOME_NAME);
            im.getPersistentDataContainer().set(PDC_KEY_NAV, PersistentDataType.STRING, "sort");
            it.setItemMeta(im);
        }
        return it;
    }

    private ItemStack createHomeItem(ItemStack baseItem, Home home) {
        ItemStack item = (baseItem == null || baseItem.getType().isAir())
                ? new ItemStack(Material.GRASS_BLOCK)
                : baseItem.clone();

        String worldDisplay = HomeTextUtil.friendlyWorld(home.getWorld());
        String coords = home.getX() + ", " + home.getY() + ", " + home.getZ();
        int visits = Homegui.dataReader.getVisitCount(playerUUID.toString(), home.getName());

        List<Component> lore = new ArrayList<>();
        lore.add(HomeTextUtil.itemText("&7World: &#7db597" + worldDisplay));
        lore.add(HomeTextUtil.itemText("&7Location: &f" + coords));
        if (visits > 0) {
            lore.add(HomeTextUtil.itemText("&7Visits: &#7db597" + visits));
        }
        lore.add(HomeTextUtil.itemText(""));
        lore.add(HomeTextUtil.itemText("&#7db597Left Click &fto teleport"));
        lore.add(HomeTextUtil.itemText("&#7db597Right Click &fto manage home"));
        lore.add(HomeTextUtil.itemText("&#7db597Shift Right &fto delete home"));

        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.displayName(HomeTextUtil.itemText("&#48ab76" + HomeTextUtil.safeCap(home.getName())));
            meta.lore(lore);
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
            meta.getPersistentDataContainer().set(PDC_KEY_HOME_NAME, PersistentDataType.STRING, home.getName());
            meta.getPersistentDataContainer().remove(PDC_KEY_NAV);
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack decorativePane(Material mat) {
        ItemStack pane = new ItemStack(mat);
        ItemMeta im = pane.getItemMeta();
        if (im != null) {
            im.displayName(HomeTextUtil.itemText(" "));
            im.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
            pane.setItemMeta(im);
        }
        return pane;
    }

    private ItemStack navButton(Material mat, String title, List<String> loreLines, String navKey, boolean glint) {
        ItemStack it = new ItemStack(mat);
        ItemMeta im = it.getItemMeta();
        if (im != null) {
            im.displayName(HomeTextUtil.itemText(title));
            if (loreLines != null && !loreLines.isEmpty()) {
                List<Component> lore = new ArrayList<>(loreLines.size());
                for (String line : loreLines) lore.add(HomeTextUtil.itemText(line));
                im.lore(lore);
            }
            if (glint) {
                im.setEnchantmentGlintOverride(true);
            }
            im.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
            im.getPersistentDataContainer().remove(PDC_KEY_HOME_NAME);
            im.getPersistentDataContainer().set(PDC_KEY_NAV, PersistentDataType.STRING, navKey);
            it.setItemMeta(im);
        }
        return it;
    }

    @Override
    public Inventory getInventory() {
        return inv;
    }
}
