package me.perch.homegui.gui;

import me.perch.homegui.Homegui;
import me.perch.homegui.playerdata.Home;
import org.bukkit.Bukkit;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Optional;

public class HomeGuiListener implements Listener {

    private static final int HOME_START_SLOT = 9;
    private static final int HOME_END_SLOT = 44;

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryOpen(InventoryOpenEvent e) {
        Inventory top = e.getView().getTopInventory();
        InventoryHolder holder = top.getHolder();
        if (!(holder instanceof HomeGUI homeGui)) return;
        if (!(e.getPlayer() instanceof Player player)) return;
        homeGui.enforceLayout(player, top);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onInventoryClick(InventoryClickEvent e) {
        Inventory top = e.getView().getTopInventory();
        if (!(top.getHolder() instanceof HomeGUI gui)) return;
        e.setCancelled(true);

        int raw = e.getRawSlot();
        if (raw < 0 || raw >= top.getSize()) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;

        ItemStack clicked = e.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;
        ItemMeta meta = clicked.getItemMeta();
        if (meta == null) return;

        String filterName = meta.getPersistentDataContainer().get(HomeGUI.PDC_KEY_WORLD_FILTER, PersistentDataType.STRING);
        if (filterName != null && !filterName.isEmpty()) {
            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.2f, 1.25f);
            gui.setWorldFilter(p, HomeGUI.WorldFilter.fromName(filterName));
            return;
        }

        String nav = meta.getPersistentDataContainer().get(HomeGUI.PDC_KEY_NAV, PersistentDataType.STRING);
        if ("prev".equalsIgnoreCase(nav)) {
            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.2f, 1.15f);
            gui.prevPage(p);
            return;
        }
        if ("next".equalsIgnoreCase(nav)) {
            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.2f, 1.15f);
            gui.nextPage(p);
            return;
        }
        if ("sort".equalsIgnoreCase(nav)) {
            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.2f, 1.3f);
            gui.cycleSortMode(p);
            return;
        }
        if ("create".equalsIgnoreCase(nav)) {
            p.closeInventory();
            Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> HomeDialogManager.openCreateHomeDialog(p, null));
            return;
        }
        if ("close".equalsIgnoreCase(nav)) {
            p.closeInventory();
            return;
        }

        if (raw < HOME_START_SLOT || raw > HOME_END_SLOT) return;

        String homeName = meta.getPersistentDataContainer().get(HomeGUI.PDC_KEY_HOME_NAME, PersistentDataType.STRING);
        if (homeName == null || homeName.isEmpty()) return;

        Optional<Home> oh = gui.getHomeByName(homeName);
        if (oh.isEmpty()) return;
        Home home = oh.get();

        if (e.isRightClick() && e.isShiftClick()) {
            p.closeInventory();
            Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> HomeDialogManager.openDeleteConfirmDialog(p, home));
            return;
        }

        if (e.isRightClick()) {
            p.closeInventory();
            Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> HomeDialogManager.openManageHomeDialog(p, home, null));
            return;
        }

        if (e.isLeftClick()) {
            Homegui.dataReader.incrementVisit(p.getUniqueId().toString(), homeName);
            p.closeInventory();
            Bukkit.dispatchCommand(p, "ehome " + homeName);
        }
    }
}
