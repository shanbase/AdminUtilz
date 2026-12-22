package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.modules.staffsuite.StaffSuiteModule;
import com.shanbase.adminutilz.modules.utilities.ChatMonitor;
import com.shanbase.adminutilz.modules.utilities.UtilitiesModule;
import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.Vector;

public final class PlayerActionsGui {
    private static final GuiTheme THEME = GuiTheme.ACTIONS;
    private static final int SIZE = GuiLayout.SUBMENU_SIZE;

    private PlayerActionsGui() {
    }

    private static UtilitiesModule utilities(GuiEngine gui) {
        return gui.plugin().module("utilities") instanceof UtilitiesModule m ? m : null;
    }

    private static StaffSuiteModule suite(GuiEngine gui) {
        return gui.plugin().module("staff-suite") instanceof StaffSuiteModule s ? s : null;
    }

    private static boolean suiteEnabled(GuiEngine gui) {
        return suite(gui) != null && gui.core().moduleEnabled("staff-suite");
    }

    private static boolean suiteHasFreeze(StaffSuiteModule suite) {
        return suite != null && suite.freeze() != null;
    }

    private static void notify(GuiEngine gui, Player viewer, String text) {
        viewer.sendMessage(Component.text(text, NamedTextColor.GREEN));
    }

    public static void open(GuiEngine gui, Player viewer, Player target) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> rightActions = new HashMap<>();

        gui.border(items, THEME, SIZE);

        items.put(GuiLayout.SUBMENU_HEADER, gui.head(target, target.getName(),
                "World: " + target.getWorld().getName(),
                "Gamemode: " + target.getGameMode().name(),
                "Health: " + (int) target.getHealth() + "/" + (int) target.getMaxHealth(),
                "Ping: " + target.getPing() + "ms"));

        // Movement & View section (always shows)
        items.put(19, gui.primaryItem(THEME, Material.ENDER_PEARL, "Movement & View",
                "Teleport, bring, spectate,",
                "view inventory, ender chest,",
                "lookup, death compass"));
        actions.put(19, p -> openMovement(gui, p, target));

        // Player State section (always shows core features)
        items.put(21, gui.primaryItem(THEME, Material.GOLDEN_APPLE, "Player State",
                "Heal, feed, flight, gamemode,",
                "clear inventory, message,",
                "cure effects"));
        actions.put(21, p -> openState(gui, p, target));

        // Moderation section (shows staff suite features if available, otherwise placeholder)
        if (suiteHasFreeze(suite)) {
            items.put(23, gui.warningItem(THEME, Material.BARRIER, "Moderation",
                    "Freeze, mute, kick,",
                    "give rulebook"));
            actions.put(23, p -> openModeration(gui, p, target));
        } else {
            items.put(23, gui.item(THEME, Material.STAINED_GLASS_PANE,
                    NamedTextColor.GRAY, "Moderation",
                    "§cStaff Suite features disabled§7"));
        }

        // Troll section (always shows some troll options)
        items.put(25, gui.warningItem(THEME, Material.TNT, "Troll",
                "Starve, blind, nausea, launch,",
                "random TP, lightning, web trap"));
        actions.put(25, p -> openTroll(gui, p, target));

        // Navigation bar
        gui.navBar(items, actions, THEME, SIZE,
                p -> PlayersGui.open(gui, p, 0),
                p -> open(gui, p, target));

        gui.fillEmpty(items, THEME, SIZE, GuiLayout.NAV_BACK_36, GuiLayout.NAV_REFRESH_36, GuiLayout.NAV_CLOSE_36);
        gui.open(viewer, "Manage: " + target.getName(), SIZE, items, actions, rightActions);
    }

    private static void openMovement(GuiEngine gui, Player viewer, Player target) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();

        gui.border(items, THEME, SIZE);

        items.put(GuiLayout.SUBMENU_HEADER, gui.primaryItem(THEME, Material.ENDER_PEARL, "Movement & View",
                "Actions for " + target.getName()));

        // Teleport To
        items.put(19, gui.primaryItem(THEME, Material.CHORUS_FRUIT, "Teleport To",
                "Teleport yourself to " + target.getName()));
        actions.put(19, p -> p.teleport(target.getLocation()));

        // Bring
        items.put(20, gui.primaryItem(THEME, Material.LEAD, "Bring",
                "Pull " + target.getName() + " to you"));
        actions.put(20, p -> {
            target.teleport(p.getLocation());
            notify(gui, p, "Brought " + target.getName() + " to you.");
        });

        // Spectate
        items.put(21, gui.primaryItem(THEME, Material.SPYGLASS, "Spectate",
                "Spectate " + target.getName() + " in spectator mode"));
        actions.put(21, p -> gui.plugin().spectate().start(p, target));

        // View Inventory - always shows
        items.put(22, gui.primaryItem(THEME, Material.CHEST, "View Inventory",
                "Open their live inventory (changes apply)"));
        actions.put(22, p -> p.openInventory(target.getInventory()));

        // View Ender Chest - always shows
        items.put(23, gui.primaryItem(THEME, Material.ENDER_CHEST, "View Ender Chest",
                "Open their ender chest contents"));
        actions.put(23, p -> p.openInventory(target.getEnderChest()));

        // Lookup - always shows
        items.put(24, gui.primaryItem(THEME, Material.PLAYER_HEAD, "Lookup",
                "IP history, geo, and linked alts"));
        actions.put(24, p -> {
            p.closeInventory();
            if (gui.core().commands().get("lookup") != null) {
                gui.core().commands().dispatch(p, new String[]{"lookup", target.getName()});
            }
        });

        // Death Compass - always shows
        items.put(25, gui.primaryItem(THEME, Material.COMPASS, "Death Compass",
                "Point a compass at their grave (if any)"));
        actions.put(25, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"graves", "tp", target.getName()});
        });

        // Navigation bar
        gui.navBar(items, actions, THEME, SIZE,
                p -> open(gui, p, target),
                p -> openMovement(gui, p, target));

        gui.fillEmpty(items, THEME, SIZE, GuiLayout.NAV_BACK_36, GuiLayout.NAV_REFRESH_36, GuiLayout.NAV_CLOSE_36);
        gui.open(viewer, "Movement & View: " + target.getName(), SIZE, items, actions);
    }

    private static void openState(GuiEngine gui, Player viewer, Player target) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();

        gui.border(items, THEME, SIZE);

        items.put(GuiLayout.SUBMENU_HEADER, gui.primaryItem(THEME, Material.GOLDEN_APPLE, "Player State",
                "Actions for " + target.getName()));

        // Heal - always shows
        items.put(19, gui.successItem(THEME, Material.GOLDEN_APPLE, "Heal",
                "Full health, food, air, and put out fire"));
        actions.put(19, p -> {
            target.setHealth(target.getMaxHealth());
            target.setFoodLevel(20);
            target.setSaturation(20f);
            target.setFireTicks(0);
            target.setRemainingAir(target.getMaximumAir());
            target.setNoDamageTicks(0);
            notify(gui, p, "Healed " + target.getName() + ".");
        });

        // Feed - always shows
        items.put(20, gui.successItem(THEME, Material.COOKED_BEEF, "Feed",
                "Restore hunger to full"));
        actions.put(20, p -> {
            target.setFoodLevel(20);
            target.setSaturation(20f);
            notify(gui, p, "Fed " + target.getName() + ".");
        });

        // Flight toggle - always shows
        items.put(21, gui.primaryItem(THEME, Material.FEATHER,
                target.getAllowFlight() ? "Disable Flight" : "Enable Flight",
                target.getAllowFlight() ? "Turn off flight for them" : "Let them fly"));
        actions.put(21, p -> {
            boolean allow = !target.getAllowFlight();
            target.setAllowFlight(allow);
            target.setFlying(allow);
            notify(gui, p, (allow ? "Enabled" : "Disabled") + " flight for " + target.getName() + ".");
            openState(gui, p, target);
        });

        // Gamemode - always shows
        items.put(22, gui.primaryItem(THEME, Material.IRON_SWORD, "Gamemode",
                "Change " + target.getName() + "'s gamemode"));
        actions.put(22, p -> GamemodeGui.open(gui, p, target));

        // Clear Inventory - always shows (clears both inv and ender chest)
        items.put(23, gui.dangerItem(THEME, Material.HOPPER, "Clear Inventory",
                "Empties their inventory AND ender chest",
                "This cannot be undone"));
        actions.put(23, p -> gui.confirm(p, "Clear Inventory?",
                "This will permanently delete " + target.getName()
                        + "'s inventory and ender chest contents.",
                () -> {
                    target.getInventory().clear();
                    target.getEnderChest().clear();
                    target.updateInventory();
                    notify(gui, p, "Cleared inventory and ender chest of " + target.getName() + ".");
                },
                () -> openState(gui, p, target)));

        // Message - always shows
        items.put(24, gui.primaryItem(THEME, Material.WRITABLE_BOOK, "Message",
                "Type a message and send it to " + target.getName()));
        actions.put(24, p -> gui.openInput(p, "Message " + target.getName(), "your message",
                text -> target.sendMessage(Component.text("[Staff] ", NamedTextColor.DARK_GRAY)
                        .append(MiniMessage.miniMessage().deserialize(
                                com.shanbase.adminutilz.core.Markdown.toMiniMessage(text))))));

        // Cure Effects - always shows
        items.put(25, gui.successItem(THEME, Material.MILK_BUCKET, "Cure Effects",
                "Remove all potion effects"));
        actions.put(25, p -> {
            target.clearActivePotionEffects();
            notify(gui, p, "Cured " + target.getName() + ".");
        });

        // Navigation bar
        gui.navBar(items, actions, THEME, SIZE,
                p -> open(gui, p, target),
                p -> openState(gui, p, target));

        gui.fillEmpty(items, THEME, SIZE, GuiLayout.NAV_BACK_36, GuiLayout.NAV_REFRESH_36, GuiLayout.NAV_CLOSE_36);
        gui.open(viewer, "Player State: " + target.getName(), SIZE, items, actions);
    }

    private static void openModeration(GuiEngine gui, Player viewer, Player target) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();

        gui.border(items, THEME, SIZE);

        items.put(GuiLayout.SUBMENU_HEADER, gui.warningItem(THEME, Material.BARRIER, "Moderation",
                "Actions for " + target.getName()));

        UtilitiesModule util = utilities(gui);
        StaffSuiteModule suite = suiteEnabled(gui) ? suite(gui) : null;

        // Freeze/Unfreeze - shows if staff-suite freeze feature enabled
        if (suiteHasFreeze(suite)) {
            boolean frozen = suite.freeze().isFrozen(target.getUniqueId());
            items.put(20, gui.item(THEME, frozen ? Material.LAVA_BUCKET : Material.ICE,
                    frozen ? NamedTextColor.GREEN : NamedTextColor.RED,
                    (frozen ? "Unfreeze " : "Freeze ") + target.getName(),
                    frozen ? "Release them" : "Lock their movement, damage, and commands"));
            actions.put(20, p -> {
                if (frozen) {
                    suite.freeze().unfreeze(target);
                } else {
                    suite.freeze().freeze(target);
                }
                openModeration(gui, p, target);
            });
        } else {
            // Placeholder when freeze not available
            items.put(20, gui.item(THEME, Material.STAINED_GLASS_PANE,
                    NamedTextColor.GRAY, "Freeze " + target.getName(),
                    "§cFreeze feature disabled§7"));
        }

        // Chat Mute - shows if utilities chat monitor enabled
        ChatMonitor monitor = util != null ? util.chatMonitor() : null;
        if (monitor != null) {
            boolean muted = monitor.isMuted(target.getName());
            items.put(22, gui.item(THEME, muted ? Material.LIME_DYE : Material.GRAY_DYE,
                    muted ? NamedTextColor.GREEN : NamedTextColor.YELLOW,
                    "Chat Mute",
                    muted ? "Unmute " + target.getName() + "'s chat" : "Mute " + target.getName() + "'s chat for 10 minutes"));
            actions.put(22, p -> {
                if (muted) {
                    monitor.unmute(target.getName());
                    notify(gui, p, "Unmuted " + target.getName() + ".");
                } else {
                    monitor.mute(target.getName(), 10);
                    notify(gui, p, "Muted " + target.getName() + " for 10 minutes.");
                }
                openModeration(gui, p, target);
            });
        } else {
            items.put(22, gui.item(THEME, Material.STAINED_GLASS_PANE,
                    NamedTextColor.GRAY, "Chat Mute",
                    "§cChat monitor disabled§7"));
        }

        // Kick - always shows
        items.put(24, gui.dangerItem(THEME, Material.BARRIER, "Kick",
                "Kick " + target.getName() + " from the server",
                "They will see: Kicked by " + viewer.getName()));
        actions.put(24, p -> gui.confirm(p, "Kick Player?",
                "Kick " + target.getName() + " from the server?",
                () -> {
                    target.kick(Component.text("Kicked by " + p.getName() + " (AdminUtilz)", NamedTextColor.RED));
                    if (util != null) {
                        util.alert("kick", p.getName() + " kicked " + target.getName());
                    }
                    notify(gui, p, "Kicked " + target.getName() + ".");
                },
                () -> openModeration(gui, p, target)));

        // Give Rulebook - shows if utilities rulebook enabled
        if (util != null && util.ruleBook() != null) {
            items.put(26, gui.primaryItem(THEME, Material.ENCHANTED_BOOK, "Give Rulebook",
                    "Give " + target.getName() + " the server rule book"));
            actions.put(26, p -> util.ruleBook().giveBook(target));
        } else {
            items.put(26, gui.item(THEME, Material.STAINED_GLASS_PANE,
                    NamedTextColor.GRAY, "Give Rulebook",
                    "§cRule book unavailable§7"));
        }

        // Navigation bar
        gui.navBar(items, actions, THEME, SIZE,
                p -> open(gui, p, target),
                p -> openModeration(gui, p, target));

        gui.fillEmpty(items, THEME, SIZE, GuiLayout.NAV_BACK_36, GuiLayout.NAV_REFRESH_36, GuiLayout.NAV_CLOSE_36);
        gui.open(viewer, "Moderation: " + target.getName(), SIZE, items, actions);
    }

    private static void openTroll(GuiEngine gui, Player viewer, Player target) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();

        gui.border(items, THEME, SIZE);

        items.put(GuiLayout.SUBMENU_HEADER, gui.warningItem(THEME, Material.TNT, "Troll",
                "Actions for " + target.getName()));

        // Starve
        items.put(19, gui.warningItem(THEME, Material.BONE, "Starve",
                "Drain all hunger — they will take damage"));
        actions.put(19, p -> {
            target.setFoodLevel(0);
            target.setSaturation(0f);
            target.setExhaustion(4f);
            notify(gui, p, "Starved " + target.getName() + ".");
        });

        // Blind
        items.put(20, gui.warningItem(THEME, Material.INK_SAC, "Blind",
                "Apply blindness for 30 seconds"));
        actions.put(20, p -> {
            target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 600, 0, true, false));
            notify(gui, p, "Blinded " + target.getName() + ".");
        });

        // Nausea
        items.put(21, gui.warningItem(THEME, Material.SPIDER_EYE, "Nausea",
                "Apply confusion for 30 seconds"));
        actions.put(21, p -> {
            target.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 600, 0, true, false));
            notify(gui, p, "Nausified " + target.getName() + ".");
        });

        // Launch
        items.put(22, gui.warningItem(THEME, Material.FIREWORK_ROCKET, "Launch",
                "Yeet them into the air"));
        actions.put(22, p -> {
            target.setVelocity(new Vector(
                    java.util.concurrent.ThreadLocalRandom.current().nextDouble(-0.4, 0.4), 1.6,
                    java.util.concurrent.ThreadLocalRandom.current().nextDouble(-0.4, 0.4)));
            notify(gui, p, "Launched " + target.getName() + ".");
        });

        // Random Teleport
        items.put(23, gui.warningItem(THEME, Material.ENDER_PEARL, "Random Teleport",
                "Teleport them to a random spot nearby"));
        actions.put(23, p -> {
            var world = target.getWorld();
            int x = target.getLocation().getBlockX() + java.util.concurrent.ThreadLocalRandom.current().nextInt(-500, 501);
            int z = target.getLocation().getBlockZ() + java.util.concurrent.ThreadLocalRandom.current().nextInt(-500, 501);
            int y = world.getHighestBlockYAt(x, z) + 1;
            target.teleport(new org.bukkit.Location(world, x + 0.5, y, z + 0.5));
            notify(gui, p, "Randomly teleported " + target.getName() + ".");
        });

        // Lightning
        items.put(24, gui.warningItem(THEME, Material.LIGHTNING_ROD, "Lightning",
                "Strike lightning visually at their feet"));
        actions.put(24, p -> {
            target.getWorld().strikeLightningEffect(target.getLocation());
            notify(gui, p, "Struck lightning at " + target.getName() + ".");
        });

        // Web Trap
        items.put(25, gui.warningItem(THEME, Material.COBWEB, "Web Trap",
                "Place a cobweb at their feet"));
        actions.put(25, p -> {
            var loc = target.getLocation().getBlock().getLocation();
            loc.getBlock().setType(Material.COBWEB);
            notify(gui, p, "Web-trapped " + target.getName() + ".");
        });

        // Navigation bar
        gui.navBar(items, actions, THEME, SIZE,
                p -> open(gui, p, target),
                p -> openTroll(gui, p, target));

        gui.fillEmpty(items, THEME, SIZE, GuiLayout.NAV_BACK_36, GuiLayout.NAV_REFRESH_36, GuiLayout.NAV_CLOSE_36);
        gui.open(viewer, "Troll: " + target.getName(), SIZE, items, actions);
    }
}