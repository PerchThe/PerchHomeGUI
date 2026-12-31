package me.perch.homegui.events;

import me.perch.homegui.Homegui;
import me.perch.homegui.gui.ChangeIconGUI;
import me.perch.homegui.gui.HomeDialogManager;
import me.perch.homegui.gui.HomeGUI;
import me.perch.homegui.playerdata.Home;
import me.perch.homegui.util.HomeTextUtil;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

public class HomeEvents implements Listener {

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHomeCommand(org.bukkit.event.player.PlayerCommandPreprocessEvent event) {
        String msg = event.getMessage().trim();
        String lower = msg.toLowerCase();
        // Only count direct /ehome <name>; /home and /h are already counted in HomeCommand (prevents double-increment!)
        if (lower.startsWith("/ehome ")) {
            String[] parts = msg.split("\\s+");
            if (parts.length >= 2 && !parts[1].contains(":")) {
                Homegui.dataReader.incrementVisit(event.getPlayer().getUniqueId().toString(), parts[1]);
            }
        }
    }

    @EventHandler
    public void onGuiDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof HomeGUI
                || event.getInventory().getHolder() instanceof ChangeIconGUI) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onGuiClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof ChangeIconGUI) {
            ChangeIconGUI.activeGui.remove(event.getPlayer().getName());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        ChangeIconGUI.activeGui.remove(event.getPlayer().getName());
        ChangeIconGUI.homes.remove(event.getPlayer().getUniqueId().toString());
    }

    @EventHandler
    public void onGuiActivation(InventoryClickEvent event) {
        if (event.getInventory().getHolder() instanceof HomeGUI) {
            event.setCancelled(true);
            return;
        }

        if (event.getInventory().getHolder() instanceof ChangeIconGUI iconGui) {
            event.setCancelled(true);

            if (event.getClickedInventory() == null) return;
            if (event.getClickedInventory().getType() == InventoryType.PLAYER) return;

            Player player = (Player) event.getWhoClicked();
            if (event.getCurrentItem() == null) return;

            Material type = event.getCurrentItem().getType();
            if (type == Material.AIR) return;

            int slot = event.getSlot();
            String playerID = player.getUniqueId().toString();
            Home home = ChangeIconGUI.homes.get(playerID);
            if (home == null) {
                player.closeInventory();
                return;
            }
            String homeName = home.getName();

            if (slot == ChangeIconGUI.SLOT_PREV && type == Material.RED_STAINED_GLASS_PANE) {
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.2f, 1.15f);
                iconGui.prevPage(player);
                return;
            }

            if (slot == ChangeIconGUI.SLOT_NEXT && type == Material.LIME_STAINED_GLASS_PANE) {
                player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.2f, 1.15f);
                iconGui.nextPage(player);
                return;
            }

            if (slot == ChangeIconGUI.SLOT_BACK) {
                player.closeInventory();
                Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> HomeDialogManager.openManageHomeDialog(player, home, null));
                return;
            }

            if (slot == ChangeIconGUI.SLOT_CUSTOM_ICON) {
                player.closeInventory();
                Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> HomeDialogManager.openCustomIconDialog(player, home, null));
                return;
            }

            if (slot == ChangeIconGUI.SLOT_HELD_ITEM) {
                ItemStack held = player.getInventory().getItemInMainHand();
                if (held == null || held.getType().isAir() || !held.getType().isItem()) {
                    player.sendMessage(HomeTextUtil.color(HomeTextUtil.PREFIX + "&cHold an item in your main hand first!"));
                    return;
                }
                applyItemIcon(player, homeName, held);
                player.closeInventory();
                Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> new HomeGUI(player.getUniqueId()).open(player));
                return;
            }

            if (slot >= 45) return;

            if (event.getClick() == ClickType.LEFT) {
                applyIcon(player, homeName, type);
                player.closeInventory();
                Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> new HomeGUI(player.getUniqueId()).open(player));
            }
        }
    }

    private void applyItemIcon(Player player, String homeName, ItemStack held) {
        String itemName = HomeTextUtil.friendlyMaterial(held.getType());
        Homegui.dataReader.writeItem(player.getUniqueId().toString(), homeName, held);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.4f, 1.25f);
        player.sendMessage(HomeTextUtil.color(HomeTextUtil.PREFIX + "Saved icon for &#48ab76" + homeName + " &fto &#7db597" + itemName + "&f."));
    }

    private void applyIcon(Player player, String homeName, Material type) {
        String itemName = HomeTextUtil.friendlyMaterial(type);
        Homegui.dataReader.write(player.getUniqueId().toString(), homeName, type);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.4f, 1.25f);
        player.sendMessage(HomeTextUtil.color(HomeTextUtil.PREFIX + "Saved icon for &#48ab76" + homeName + " &fto &#7db597" + itemName + "&f."));
    }
}
