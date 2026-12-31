package me.perch.homegui.gui;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.TextDialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import me.perch.homegui.Homegui;
import me.perch.homegui.playerdata.EssentialsReader;
import me.perch.homegui.playerdata.Home;
import me.perch.homegui.util.HomeTextUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Paper 26.3 Dialog flows for EvergreenHomeGUI:
 * - Create Home Here (+ optional held item icon)
 * - Manage Home (Teleport, Relocate, Rename, Use Held Icon, Browse Icons, Custom Icon, Reset Icon, Copy Coords, Delete)
 * - Rename Home (preserves exact coordinates via Essentials API + migrates icon & visits)
 * - Custom Icon Name input
 * - Delete Home confirmation
 */
public final class HomeDialogManager {

    private static final Pattern VALID_HOME_NAME = Pattern.compile("^[A-Za-z0-9_\\-]{1,32}$");

    private HomeDialogManager() {}

    // -------------------------------------------------------------------------
    // 1. Create Home Here Dialog
    // -------------------------------------------------------------------------

    public static void openCreateHomeDialog(Player player, String statusMessage) {
        Location loc = player.getLocation();
        String worldName = HomeTextUtil.friendlyWorld(loc.getWorld() != null ? loc.getWorld().getName() : "world");
        String coords = loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ();

        List<DialogBody> bodies = new ArrayList<>();
        bodies.add(DialogBody.item(makeGlowingIcon(Material.OAK_DOOR))
                .description(DialogBody.plainMessage(HomeTextUtil.color("&#48ab76Set Home Here"), 160))
                .showDecorations(false)
                .showTooltip(false)
                .width(20)
                .height(20)
                .build());

        bodies.add(DialogBody.plainMessage(
                HomeTextUtil.color("&fCurrent Location: &#7db597" + worldName + " &8• &f" + coords
                        + "\n&7Choose a short name (letters, numbers, _ or -)."),
                320
        ));

        if (statusMessage != null && !statusMessage.isBlank()) {
            bodies.add(DialogBody.plainMessage(HomeTextUtil.color(statusMessage), 320));
        }

        TextDialogInput nameInput = DialogInput.text("home_name", HomeTextUtil.color("&#48ab76Home Name"))
                .width(280)
                .maxLength(32)
                .initial("")
                .build();

        ClickCallback.Options opts = callbackOpts();
        List<ActionButton> buttons = new ArrayList<>();

        buttons.add(ActionButton.builder(HomeTextUtil.color("&#48ab76Create Home"))
                .tooltip(HomeTextUtil.color("&#48ab76Create Home\n&fSaves your current location under this name.\n\n&#7db597Click here &fto create."))
                .width(152)
                .action(DialogAction.customClick((res, aud) -> {
                    if (!(aud instanceof Player p)) return;
                    String raw = res.getText("home_name");
                    Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> handleCreateSubmit(p, raw, false));
                }, opts))
                .build());

        buttons.add(ActionButton.builder(HomeTextUtil.color("&#7db597Create + Held Icon"))
                .tooltip(HomeTextUtil.color("&#48ab76Create with Held Icon\n&fSaves this home and uses the item in your main hand as its icon.\n\n&#7db597Click here &fto create."))
                .width(152)
                .action(DialogAction.customClick((res, aud) -> {
                    if (!(aud instanceof Player p)) return;
                    String raw = res.getText("home_name");
                    Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> handleCreateSubmit(p, raw, true));
                }, opts))
                .build());

        buttons.add(ActionButton.builder(HomeTextUtil.color("&8« &#7db597Back to Homes"))
                .tooltip(HomeTextUtil.color("&#7db597Click here &fto return to your Homes menu."))
                .width(152)
                .action(DialogAction.customClick((res, aud) -> {
                    if (aud instanceof Player p) {
                        Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> {
                            p.closeDialog();
                            new HomeGUI(p.getUniqueId()).open(p);
                        });
                    }
                }, opts))
                .build());

        Dialog dialog = Dialog.create(b -> b.empty()
                .base(DialogBase.builder(HomeTextUtil.color("&8• &#48ab76Set Home &8•"))
                        .canCloseWithEscape(true)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.NONE)
                        .body(bodies)
                        .inputs(List.of(nameInput))
                        .build())
                .type(DialogType.multiAction(buttons, closeButton(opts), 2)));

        playClick(player, 1.3f);
        player.showDialog(dialog);
    }

    private static void handleCreateSubmit(Player player, String rawName, boolean useHeldIcon) {
        if (rawName == null || rawName.isBlank()) {
            openCreateHomeDialog(player, "&cPlease enter a home name.");
            return;
        }
        String name = rawName.trim();
        if (!VALID_HOME_NAME.matcher(name).matches()) {
            openCreateHomeDialog(player, "&cUse 1–32 letters, numbers, _ or - (no spaces).");
            return;
        }
        ItemStack held = useHeldIcon ? player.getInventory().getItemInMainHand() : null;
        if (useHeldIcon && (held == null || held.getType().isAir() || !held.getType().isItem())) {
            openCreateHomeDialog(player, "&cHold an item in your main hand, or use Create Home.");
            return;
        }

        player.closeDialog();
        boolean existedBefore = findHome(player, name).isPresent();
        Bukkit.dispatchCommand(player, "esethome " + name);

        Bukkit.getScheduler().runTaskLater(Homegui.PLUGIN, () -> {
            if (!player.isOnline()) return;
            Optional<Home> created = findHome(player, name);
            if (created.isPresent()) {
                if (useHeldIcon && held != null && !held.getType().isAir()) {
                    Homegui.dataReader.writeItem(player.getUniqueId().toString(), created.get().getName(), held);
                }
                if (!existedBefore) {
                    player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.45f, 1.25f);
                }
                new HomeGUI(player.getUniqueId()).open(player);
            }
        }, 2L);
    }

    // -------------------------------------------------------------------------
    // 2. Manage Home Dialog (Right Click on a Home)
    // -------------------------------------------------------------------------

    public static void openManageHomeDialog(Player player, Home home, String statusMessage) {
        String uuidStr = player.getUniqueId().toString();
        String homeName = home.getName();
        String worldDisplay = HomeTextUtil.friendlyWorld(home.getWorld());
        String coords = home.getX() + ", " + home.getY() + ", " + home.getZ();
        int visits = Homegui.dataReader.getVisitCount(uuidStr, homeName);

        ItemStack icon = Homegui.dataReader.getItem(uuidStr, homeName);
        if (icon == null || icon.getType().isAir()) {
            icon = new ItemStack(Material.GRASS_BLOCK);
        }

        List<DialogBody> bodies = new ArrayList<>();
        String headerLine = "&#48ab76" + HomeTextUtil.safeCap(homeName);
        int headerW = Math.min(300, Math.max(120, HomeTextUtil.estimatePixelWidth(headerLine) + 18));
        bodies.add(DialogBody.item(icon)
                .description(DialogBody.plainMessage(HomeTextUtil.color(headerLine), headerW))
                .showDecorations(false)
                .showTooltip(false)
                .width(20)
                .height(20)
                .build());

        String infoLine = "&7World: &#7db597" + worldDisplay + "  &8•  &7Coords: &f" + coords
                + (visits > 0 ? "\n&7Total Visits: &#7db597" + visits : "");
        bodies.add(DialogBody.plainMessage(HomeTextUtil.color(infoLine), 320));

        if (statusMessage != null && !statusMessage.isBlank()) {
            bodies.add(DialogBody.plainMessage(HomeTextUtil.color(statusMessage), 320));
        }

        ClickCallback.Options opts = callbackOpts();
        List<ActionButton> buttons = new ArrayList<>();

        // 1. Teleport Now
        buttons.add(ActionButton.builder(HomeTextUtil.color("&#48ab76Teleport Now"))
                .tooltip(HomeTextUtil.color("&#48ab76Teleport\n&fWarp to &#7db597" + homeName + "&f.\n\n&#7db597Click here &fto teleport."))
                .width(152)
                .action(DialogAction.customClick((res, aud) -> {
                    if (aud instanceof Player p) {
                        Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> {
                            p.closeDialog();
                            Homegui.dataReader.incrementVisit(p.getUniqueId().toString(), homeName);
                            Bukkit.dispatchCommand(p, "ehome " + homeName);
                        });
                    }
                }, opts))
                .build());

        // 2. Relocate Here
        buttons.add(ActionButton.builder(HomeTextUtil.color("&#7db597Relocate Here"))
                .tooltip(HomeTextUtil.color("&#48ab76Relocate Home\n&fMoves &#7db597" + homeName + " &fto your current position.\n\n&#7db597Click here &fto relocate."))
                .width(152)
                .action(DialogAction.customClick((res, aud) -> {
                    if (aud instanceof Player p) {
                        Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> {
                            Bukkit.dispatchCommand(p, "esethome " + homeName);
                            Bukkit.getScheduler().runTaskLater(Homegui.PLUGIN, () -> {
                                if (!p.isOnline()) return;
                                Home updated = findHome(p, homeName).orElse(home);
                                p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.4f, 1.25f);
                                openManageHomeDialog(p, updated, "&#48ab76✔ Relocated to your current position!");
                            }, 2L);
                        });
                    }
                }, opts))
                .build());

        // 3. Rename Home
        buttons.add(ActionButton.builder(HomeTextUtil.color("&#7db597Rename Home"))
                .tooltip(HomeTextUtil.color("&#48ab76Rename Home\n&fKeeps your exact coordinates, icon, and visits.\n\n&#7db597Click here &fto rename."))
                .width(152)
                .action(DialogAction.customClick((res, aud) -> {
                    if (aud instanceof Player p) {
                        Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> openRenameHomeDialog(p, home, null));
                    }
                }, opts))
                .build());

        // 4. Use Held Item Icon
        buttons.add(ActionButton.builder(HomeTextUtil.color("&#7db597Use Held Icon"))
                .tooltip(HomeTextUtil.color("&#48ab76Use Held Item\n&fSets this home's icon to the item in your main hand.\n\n&#7db597Click here &fto apply."))
                .width(152)
                .action(DialogAction.customClick((res, aud) -> {
                    if (aud instanceof Player p) {
                        Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> {
                            ItemStack held = p.getInventory().getItemInMainHand();
                            if (held == null || held.getType().isAir() || !held.getType().isItem()) {
                                p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.4f, 1.0f);
                                openManageHomeDialog(p, home, "&cHold an item in your main hand first.");
                                return;
                            }
                            Homegui.dataReader.writeItem(p.getUniqueId().toString(), homeName, held);
                            p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.4f, 1.25f);
                            openManageHomeDialog(p, home, "&#48ab76✔ Icon set to " + HomeTextUtil.friendlyMaterial(held.getType()) + "!");
                        });
                    }
                }, opts))
                .build());

        // 5. Browse Icon Picker
        buttons.add(ActionButton.builder(HomeTextUtil.color("&#7db597Browse Icons"))
                .tooltip(HomeTextUtil.color("&#48ab76Icon Picker\n&fChoose from Evergreen's icon gallery.\n\n&#7db597Click here &fto browse."))
                .width(152)
                .action(DialogAction.customClick((res, aud) -> {
                    if (aud instanceof Player p) {
                        Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> {
                            p.closeDialog();
                            new ChangeIconGUI().openInventory(p, home);
                        });
                    }
                }, opts))
                .build());

        // 6. Custom Icon Name
        buttons.add(ActionButton.builder(HomeTextUtil.color("&#7db597Custom Icon Name"))
                .tooltip(HomeTextUtil.color("&#48ab76Custom Icon\n&fType any Minecraft block or item name.\n\n&#7db597Click here &fto type."))
                .width(152)
                .action(DialogAction.customClick((res, aud) -> {
                    if (aud instanceof Player p) {
                        Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> openCustomIconDialog(p, home, null));
                    }
                }, opts))
                .build());

        // 7. Reset Icon
        buttons.add(ActionButton.builder(HomeTextUtil.color("&7Reset Icon"))
                .tooltip(HomeTextUtil.color("&#48ab76Reset Icon\n&fRestores the default Grass Block icon.\n\n&#7db597Click here &fto reset."))
                .width(152)
                .action(DialogAction.customClick((res, aud) -> {
                    if (aud instanceof Player p) {
                        Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> {
                            Homegui.dataReader.removeIcon(p.getUniqueId().toString(), homeName);
                            playClick(p, 1.1f);
                            openManageHomeDialog(p, home, "&#48ab76✔ Icon reset to default.");
                        });
                    }
                }, opts))
                .build());

        // 8. Copy Coordinates
        buttons.add(ActionButton.builder(HomeTextUtil.color("&#7db597Copy Coords"))
                .tooltip(HomeTextUtil.color("&#48ab76Copy Coordinates\n&fSends clickable coordinates in chat.\n\n&#7db597Click here &fto copy."))
                .width(152)
                .action(DialogAction.customClick((res, aud) -> {
                    if (aud instanceof Player p) {
                        Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> {
                            p.closeDialog();
                            String copyText = home.getX() + " " + home.getY() + " " + home.getZ();
                            Component msg = HomeTextUtil.color(HomeTextUtil.PREFIX + "&#48ab76" + HomeTextUtil.safeCap(homeName)
                                            + " &7(" + worldDisplay + "): &f" + coords + " ")
                                    .append(HomeTextUtil.color("&#7db597[Copy]")
                                            .hoverEvent(HoverEvent.showText(HomeTextUtil.color("&#7db597Click here &fto copy &7" + copyText)))
                                            .clickEvent(ClickEvent.copyToClipboard(copyText)));
                            p.sendMessage(msg);
                        });
                    }
                }, opts))
                .build());

        // 9. Delete Home
        buttons.add(ActionButton.builder(HomeTextUtil.color("&cDelete Home"))
                .tooltip(HomeTextUtil.color("&cDelete Home\n&fOpens a confirmation prompt before deleting.\n\n&#7db597Click here &fto continue."))
                .width(152)
                .action(DialogAction.customClick((res, aud) -> {
                    if (aud instanceof Player p) {
                        Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> openDeleteConfirmDialog(p, home));
                    }
                }, opts))
                .build());

        // 10. Back to Homes
        buttons.add(ActionButton.builder(HomeTextUtil.color("&8« &#7db597Back to Homes"))
                .tooltip(HomeTextUtil.color("&#7db597Click here &fto return to your Homes menu."))
                .width(152)
                .action(DialogAction.customClick((res, aud) -> {
                    if (aud instanceof Player p) {
                        Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> {
                            p.closeDialog();
                            new HomeGUI(p.getUniqueId()).open(p);
                        });
                    }
                }, opts))
                .build());

        Dialog dialog = Dialog.create(b -> b.empty()
                .base(DialogBase.builder(HomeTextUtil.color("&8• &#48ab76Manage Home &8•"))
                        .canCloseWithEscape(true)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.NONE)
                        .body(bodies)
                        .build())
                .type(DialogType.multiAction(buttons, closeButton(opts), 2)));

        playClick(player, 1.3f);
        player.showDialog(dialog);
    }

    // -------------------------------------------------------------------------
    // 3. Rename Home Dialog (Preserves exact coordinates + icon + visits)
    // -------------------------------------------------------------------------

    public static void openRenameHomeDialog(Player player, Home home, String statusMessage) {
        List<DialogBody> bodies = new ArrayList<>();
        bodies.add(DialogBody.item(makeGlowingIcon(Material.NAME_TAG))
                .description(DialogBody.plainMessage(HomeTextUtil.color("&#48ab76Rename &f" + HomeTextUtil.safeCap(home.getName())), 220))
                .showDecorations(false)
                .showTooltip(false)
                .width(20)
                .height(20)
                .build());

        bodies.add(DialogBody.plainMessage(
                HomeTextUtil.color("&fEnter a new name below. Coordinates, icon, and visits are kept."),
                320
        ));
        if (statusMessage != null && !statusMessage.isBlank()) {
            bodies.add(DialogBody.plainMessage(HomeTextUtil.color(statusMessage), 320));
        }

        TextDialogInput input = DialogInput.text("new_name", HomeTextUtil.color("&#48ab76New Home Name"))
                .width(280)
                .maxLength(32)
                .initial(home.getName())
                .build();

        ClickCallback.Options opts = callbackOpts();
        List<ActionButton> buttons = List.of(
                ActionButton.builder(HomeTextUtil.color("&#48ab76Save Name"))
                        .tooltip(HomeTextUtil.color("&#7db597Click here &fto rename this home."))
                        .width(152)
                        .action(DialogAction.customClick((res, aud) -> {
                            if (!(aud instanceof Player p)) return;
                            String next = res.getText("new_name");
                            Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> handleRenameSubmit(p, home, next));
                        }, opts))
                        .build(),
                ActionButton.builder(HomeTextUtil.color("&8« &#7db597Back"))
                        .tooltip(HomeTextUtil.color("&#7db597Click here &fto return to Manage Home."))
                        .width(152)
                        .action(DialogAction.customClick((res, aud) -> {
                            if (aud instanceof Player p) {
                                Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> openManageHomeDialog(p, home, null));
                            }
                        }, opts))
                        .build()
        );

        Dialog dialog = Dialog.create(b -> b.empty()
                .base(DialogBase.builder(HomeTextUtil.color("&8• &#48ab76Rename Home &8•"))
                        .canCloseWithEscape(true)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.NONE)
                        .body(bodies)
                        .inputs(List.of(input))
                        .build())
                .type(DialogType.multiAction(buttons, closeButton(opts), 2)));

        playClick(player, 1.3f);
        player.showDialog(dialog);
    }

    private static void handleRenameSubmit(Player player, Home home, String rawNewName) {
        if (rawNewName == null || rawNewName.isBlank()) {
            openRenameHomeDialog(player, home, "&cPlease enter a home name.");
            return;
        }
        String newName = rawNewName.trim();
        if (!VALID_HOME_NAME.matcher(newName).matches()) {
            openRenameHomeDialog(player, home, "&cUse 1–32 letters, numbers, _ or - (no spaces).");
            return;
        }
        if (newName.equalsIgnoreCase(home.getName())) {
            openManageHomeDialog(player, home, "&7Name unchanged.");
            return;
        }
        if (findHome(player, newName).isPresent()) {
            openRenameHomeDialog(player, home, "&cYou already have a home named " + newName + ".");
            return;
        }

        if (!renameHomeInEssentials(player, home.getName(), newName)) {
            openRenameHomeDialog(player, home, "&cCould not rename home in Essentials.");
            return;
        }

        Homegui.dataReader.renameHome(player.getUniqueId().toString(), home.getName(), newName);
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.45f, 1.25f);
        Home renamed = findHome(player, newName)
                .orElse(new Home(newName, home.getWorld(), home.getX(), home.getY(), home.getZ(), home.getIcon()));
        openManageHomeDialog(player, renamed, "&#48ab76✔ Renamed to " + newName + "!");
    }

    private static boolean renameHomeInEssentials(Player player, String oldName, String newName) {
        try {
            Plugin ess = Bukkit.getPluginManager().getPlugin("Essentials");
            if (ess == null || !ess.isEnabled()) return false;
            Object user = ess.getClass().getMethod("getUser", Player.class).invoke(ess, player);
            if (user == null) return false;
            Method getHome = user.getClass().getMethod("getHome", String.class);
            Object locObj = getHome.invoke(user, oldName);
            if (!(locObj instanceof Location savedLoc)) return false;

            Method setHome = user.getClass().getMethod("setHome", String.class, Location.class);
            Method delHome = user.getClass().getMethod("delHome", String.class);
            setHome.invoke(user, newName, savedLoc);
            delHome.invoke(user, oldName);
            return true;
        } catch (Throwable t) {
            Homegui.PLUGIN.getLogger().warning("[EvergreenHomeGUI] Rename via Essentials failed: " + t.getMessage());
            return false;
        }
    }

    // -------------------------------------------------------------------------
    // 4. Custom Icon Name Dialog
    // -------------------------------------------------------------------------

    public static void openCustomIconDialog(Player player, Home home, String statusMessage) {
        List<DialogBody> bodies = new ArrayList<>();
        bodies.add(DialogBody.item(makeGlowingIcon(Material.ITEM_FRAME))
                .description(DialogBody.plainMessage(HomeTextUtil.color("&#48ab76Custom Icon &8• &f" + HomeTextUtil.safeCap(home.getName())), 250))
                .showDecorations(false)
                .showTooltip(false)
                .width(20)
                .height(20)
                .build());

        bodies.add(DialogBody.plainMessage(
                HomeTextUtil.color("&fType any Minecraft block or item name.\n&7Example: &#7db597cherry_sapling&7, &#7db597lantern&7, &#7db597moss_block"),
                320
        ));
        if (statusMessage != null && !statusMessage.isBlank()) {
            bodies.add(DialogBody.plainMessage(HomeTextUtil.color(statusMessage), 320));
        }

        TextDialogInput input = DialogInput.text("icon_name", HomeTextUtil.color("&#48ab76Item or Block Name"))
                .width(280)
                .maxLength(48)
                .initial("")
                .build();

        ClickCallback.Options opts = callbackOpts();
        List<ActionButton> buttons = List.of(
                ActionButton.builder(HomeTextUtil.color("&#48ab76Set Icon"))
                        .tooltip(HomeTextUtil.color("&#7db597Click here &fto apply this icon."))
                        .width(152)
                        .action(DialogAction.customClick((res, aud) -> {
                            if (!(aud instanceof Player p)) return;
                            String raw = res.getText("icon_name");
                            Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> {
                                if (raw == null || raw.isBlank()) {
                                    openCustomIconDialog(p, home, "&cPlease enter a valid item name.");
                                    return;
                                }
                                String normalized = raw.trim().toUpperCase(Locale.ROOT).replace(' ', '_');
                                if (normalized.startsWith("MINECRAFT:")) {
                                    normalized = normalized.substring("MINECRAFT:".length());
                                }
                                Material mat = Material.matchMaterial(normalized);
                                if (mat == null || mat.isAir() || !mat.isItem()) {
                                    p.playSound(p.getLocation(), Sound.ENTITY_VILLAGER_NO, 0.4f, 1.0f);
                                    openCustomIconDialog(p, home, "&cUnknown item: &f" + raw.trim());
                                    return;
                                }
                                Homegui.dataReader.write(p.getUniqueId().toString(), home.getName(), mat);
                                p.playSound(p.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 0.4f, 1.25f);
                                openManageHomeDialog(p, home, "&#48ab76✔ Icon set to " + HomeTextUtil.friendlyMaterial(mat) + "!");
                            });
                        }, opts))
                        .build(),
                ActionButton.builder(HomeTextUtil.color("&8« &#7db597Back"))
                        .tooltip(HomeTextUtil.color("&#7db597Click here &fto return to Manage Home."))
                        .width(152)
                        .action(DialogAction.customClick((res, aud) -> {
                            if (aud instanceof Player p) {
                                Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> openManageHomeDialog(p, home, null));
                            }
                        }, opts))
                        .build()
        );

        Dialog dialog = Dialog.create(b -> b.empty()
                .base(DialogBase.builder(HomeTextUtil.color("&8• &#48ab76Custom Home Icon &8•"))
                        .canCloseWithEscape(true)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.NONE)
                        .body(bodies)
                        .inputs(List.of(input))
                        .build())
                .type(DialogType.multiAction(buttons, closeButton(opts), 2)));

        playClick(player, 1.3f);
        player.showDialog(dialog);
    }

    // -------------------------------------------------------------------------
    // 5. Delete Home Confirmation Dialog
    // -------------------------------------------------------------------------

    public static void openDeleteConfirmDialog(Player player, Home home) {
        String worldDisplay = HomeTextUtil.friendlyWorld(home.getWorld());
        String coords = home.getX() + ", " + home.getY() + ", " + home.getZ();

        List<DialogBody> bodies = new ArrayList<>();
        bodies.add(DialogBody.item(new ItemStack(Material.BARRIER))
                .description(DialogBody.plainMessage(HomeTextUtil.color("&cDelete Home &f" + HomeTextUtil.safeCap(home.getName()) + "?"), 240))
                .showDecorations(false)
                .showTooltip(false)
                .width(20)
                .height(20)
                .build());

        bodies.add(DialogBody.plainMessage(
                HomeTextUtil.color("&fAre you sure you want to permanently delete &#48ab76" + HomeTextUtil.safeCap(home.getName())
                        + "&f?\n&7Location: &#7db597" + worldDisplay + " &8• &f" + coords),
                320
        ));

        ClickCallback.Options opts = callbackOpts();
        List<ActionButton> buttons = List.of(
                ActionButton.builder(HomeTextUtil.color("&cConfirm Delete"))
                        .tooltip(HomeTextUtil.color("&cPermanently deletes this home.\n\n&#7db597Click here &fto confirm."))
                        .width(152)
                        .action(DialogAction.customClick((res, aud) -> {
                            if (aud instanceof Player p) {
                                Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> {
                                    p.closeDialog();
                                    Bukkit.dispatchCommand(p, "edelhome " + home.getName());
                                    Homegui.dataReader.removeIcon(p.getUniqueId().toString(), home.getName());
                                    p.playSound(p.getLocation(), Sound.BLOCK_ANVIL_BREAK, 0.15f, 1.1f);
                                    Bukkit.getScheduler().runTaskLater(Homegui.PLUGIN, () -> {
                                        if (p.isOnline()) new HomeGUI(p.getUniqueId()).open(p);
                                    }, 2L);
                                });
                            }
                        }, opts))
                        .build(),
                ActionButton.builder(HomeTextUtil.color("&8« &#7db597Cancel"))
                        .tooltip(HomeTextUtil.color("&#7db597Click here &fto keep this home."))
                        .width(152)
                        .action(DialogAction.customClick((res, aud) -> {
                            if (aud instanceof Player p) {
                                Bukkit.getScheduler().runTask(Homegui.PLUGIN, () -> {
                                    p.closeDialog();
                                    new HomeGUI(p.getUniqueId()).open(p);
                                });
                            }
                        }, opts))
                        .build()
        );

        Dialog dialog = Dialog.create(b -> b.empty()
                .base(DialogBase.builder(HomeTextUtil.color("&8• &cDelete Home &8•"))
                        .canCloseWithEscape(true)
                        .pause(false)
                        .afterAction(DialogBase.DialogAfterAction.NONE)
                        .body(bodies)
                        .build())
                .type(DialogType.multiAction(buttons, closeButton(opts), 2)));

        playClick(player, 1.0f);
        player.showDialog(dialog);
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private static Optional<Home> findHome(Player player, String name) {
        EssentialsReader reader = new EssentialsReader(player.getUniqueId().toString());
        for (Home h : reader.getHomes()) {
            if (h.getName().equalsIgnoreCase(name)) return Optional.of(h);
        }
        return Optional.empty();
    }

    private static ClickCallback.Options callbackOpts() {
        return ClickCallback.Options.builder()
                .uses(ClickCallback.UNLIMITED_USES)
                .lifetime(Duration.ofMinutes(30))
                .build();
    }

    private static ActionButton closeButton(ClickCallback.Options opts) {
        return ActionButton.builder(HomeTextUtil.color("&cClose"))
                .tooltip(HomeTextUtil.color("&#7db597Click here &fto close."))
                .width(120)
                .action(DialogAction.customClick((res, aud) -> {
                    if (aud instanceof Player p) {
                        Bukkit.getScheduler().runTask(Homegui.PLUGIN, p::closeDialog);
                    } else {
                        aud.closeDialog();
                    }
                }, opts))
                .build();
    }

    private static ItemStack makeGlowingIcon(Material mat) {
        ItemStack stack = new ItemStack(mat);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setEnchantmentGlintOverride(true);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private static void playClick(Player player, float pitch) {
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.2f, pitch);
    }
}
