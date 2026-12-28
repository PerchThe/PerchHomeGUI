package me.perch.homegui.events;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import me.perch.homegui.Homegui;
import me.perch.homegui.gui.ChangeIconGUI;
import me.perch.homegui.playerdata.Home;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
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

import java.util.List;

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
        if (event.getInventory().getHolder() instanceof me.perch.homegui.gui.HomeGUI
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
        if (event.getInventory().getHolder() instanceof me.perch.homegui.gui.HomeGUI) {
            event.setCancelled(true);
            return;
        }

        if (event.getInventory().getHolder() instanceof ChangeIconGUI iconGui) {
            // Cancel unconditionally FIRST so hotbar swaps (1-9, F) or clicking empty slots when <45 icons NEVER destroy items!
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
                iconGui.prevPage(player);
                return;
            }

            if (slot == ChangeIconGUI.SLOT_NEXT && type == Material.LIME_STAINED_GLASS_PANE) {
                iconGui.nextPage(player);
                return;
            }

            if (slot == ChangeIconGUI.SLOT_CUSTOM_ICON) {
                player.closeInventory();
                openCustomIconDialog(player, homeName);
                return;
            }

            if (slot == ChangeIconGUI.SLOT_HELD_ITEM) {
                ItemStack held = player.getInventory().getItemInMainHand();
                if (held == null || held.getType().isAir() || !held.getType().isItem()) {
                    player.sendMessage("§cYou must be holding an item in your main hand!");
                    return;
                }
                applyItemIcon(player, homeName, held);
                player.closeInventory();
                return;
            }

            if (slot >= 45) return; // bottom bar filler

            if (event.getClick() == ClickType.LEFT) {
                applyIcon(player, homeName, type);
                player.closeInventory();
            }
        }
    }

    private void applyItemIcon(Player player, String homeName, ItemStack held) {
        String itemName = getFriendlyName(held.getType());
        Homegui.dataReader.writeItem(player.getUniqueId().toString(), homeName, held);
        String msg = Homegui.PLUGIN.getConfig().getString("icon-select-message", "")
                .replace("&", "§")
                .replace("{home}", homeName)
                .replace("{icon}", itemName);
        player.sendMessage(msg);
    }

    private void applyIcon(Player player, String homeName, Material type) {
        String itemName = getFriendlyName(type);
        Homegui.dataReader.write(player.getUniqueId().toString(), homeName, type);
        String msg = Homegui.PLUGIN.getConfig().getString("icon-select-message", "")
                .replace("&", "§")
                .replace("{home}", homeName)
                .replace("{icon}", itemName);
        player.sendMessage(msg);
    }

    private void openCustomIconDialog(Player player, String homeName) {
        Dialog dialog = Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(Component.text("Custom Home Icon", TextColor.color(0x48ab76)))
                        .canCloseWithEscape(true)
                        .inputs(List.of(
                                DialogInput.text("icon_name", Component.text("Item / Block Name (e.g. cherry_sapling)"))
                                        .build()
                        ))
                        .build()
                )
                .type(DialogType.confirmation(
                        ActionButton.builder(Component.text("Set Icon", NamedTextColor.GREEN))
                                .action(DialogAction.customClick(
                                        (view, audience) -> {
                                            if (!(audience instanceof Player p)) return;
                                            String raw = view.getText("icon_name");
                                            Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> {
                                                if (raw == null || raw.isBlank()) {
                                                    p.sendMessage("§cPlease enter a valid Minecraft item name.");
                                                    return;
                                                }
                                                String normalized = raw.trim().toUpperCase().replace(' ', '_');
                                                if (normalized.startsWith("MINECRAFT:")) {
                                                    normalized = normalized.substring("MINECRAFT:".length());
                                                }
                                                Material mat = Material.matchMaterial(normalized);
                                                if (mat == null || mat.isAir() || !mat.isItem()) {
                                                    p.sendMessage("§cUnknown or unobtainable item: §f" + raw.trim());
                                                    return;
                                                }
                                                applyIcon(p, homeName, mat);
                                            });
                                        },
                                        ClickCallback.Options.builder().uses(1).build()
                                ))
                                .build(),
                        ActionButton.builder(Component.text("Cancel", NamedTextColor.RED))
                                .action(DialogAction.customClick(
                                        (view, audience) -> {},
                                        ClickCallback.Options.builder().uses(1).build()
                                ))
                                .build()
                ))
        );
        player.showDialog(dialog);
    }

    private String format(String s) {
        if (!s.contains("_")) return capitalize(s);
        String[] words = s.split("_");
        StringBuilder sb = new StringBuilder();
        for (String word : words) {
            sb.append(capitalize(word)).append(" ");
        }
        return sb.toString().trim();
    }

    private String capitalize(String text) {
        if (text == null || text.isEmpty()) return "";
        return text.substring(0, 1).toUpperCase() + text.substring(1).toLowerCase();
    }

    public String getFriendlyName(Material m) {
        return format(m.name());
    }
}