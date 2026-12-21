package com.shanbase.adminutilz.paper.gui;

import com.shanbase.adminutilz.modules.staffsuite.StaffSuiteModule;
import com.shanbase.adminutilz.modules.utilities.ChatMonitor;
import com.shanbase.adminutilz.modules.utilities.UtilitiesModule;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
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
    private static final int SIZE = 36;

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

    private static void notify(GuiEngine gui, Player viewer, String text) {
        viewer.sendMessage(Component.text(text, NamedTextColor.GREEN));
    }

    private static void bottomBar(Map<Integer, ItemStack> items,
            Map<Integer, java.util.function.Consumer<Player>> actions, GuiEngine gui,
            Player viewer, Player target) {
        items.put(27, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Back",
                "Return to player list"));
        actions.put(27, p -> PlayersGui.open(gui, p, 0));
        items.put(31, gui.item(Material.SUNFLOWER, NamedTextColor.AQUA, "Refresh",
                "Reload this menu"));
        actions.put(31, p -> open(gui, p, target));
        items.put(34, gui.item(Material.BARRIER, NamedTextColor.RED, "Close"));
        actions.put(34, Player::closeInventory);
    }

    private static void submenuBottomBar(Map<Integer, ItemStack> items,
            Map<Integer, java.util.function.Consumer<Player>> actions, GuiEngine gui,
            Player viewer, Player target) {
        items.put(27, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Back",
                "Return to " + target.getName() + "'s menu"));
        actions.put(27, p -> open(gui, p, target));
        items.put(31, gui.item(Material.SUNFLOWER, NamedTextColor.AQUA, "Refresh",
                "Reload this submenu"));
        actions.put(31, p -> {
            // Refresh will be handled by the specific submenu's open method
        });
        items.put(34, gui.item(Material.BARRIER, NamedTextColor.RED, "Close"));
        actions.put(34, Player::closeInventory);
    }

    public static void open(GuiEngine gui, Player viewer, Player target) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> rightActions = new HashMap<>();

        gui.border(items, SIZE, Material.GRAY_STAINED_GLASS_PANE);

        items.put(13, gui.head(target, target.getName(),
                "World: " + target.getWorld().getName(),
                "Gamemode: " + target.getGameMode().name(),
                "Health: " + (int) target.getHealth() + "/" + (int) target.getMaxHealth(),
                "Ping: " + target.getPing() + "ms"));

        items.put(19, gui.item(Material.ENDER_PEARL, NamedTextColor.AQUA, "Movement & View",
                "Teleport, bring, spectate,",
                "view inventory, ender chest,",
                "lookup, death compass"));
        actions.put(19, p -> openMovement(gui, p, target));

        items.put(21, gui.item(Material.GOLDEN_APPLE, NamedTextColor.GREEN, "Player State",
                "Heal, feed, flight, gamemode,",
                "clear inventory, message,",
                "cure effects"));
        actions.put(21, p -> openState(gui, p, target));

        items.put(23, gui.item(Material.BARRIER, NamedTextColor.RED, "Moderation",
                "Freeze, mute, kick,",
                "give rulebook"));
        actions.put(23, p -> openModeration(gui, p, target));

        items.put(25, gui.item(Material.TNT, NamedTextColor.GOLD, "Troll",
                "Starve, blind, nausea, launch,",
                "random TP, lightning, web trap"));
        actions.put(25, p -> openTroll(gui, p, target));

        bottomBar(items, actions, gui, viewer, target);

        gui.fillEmpty(items, SIZE, 27, 31, 34);
        gui.open(viewer, "Manage: " + target.getName(), SIZE, items, actions, rightActions);
    }

    private static void openMovement(GuiEngine gui, Player viewer, Player target) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();

        gui.border(items, SIZE, Material.GRAY_STAINED_GLASS_PANE);

        items.put(13, gui.item(Material.ENDER_PEARL, NamedTextColor.AQUA, "Movement & View",
                "Actions for " + target.getName()));

        items.put(19, gui.item(Material.ENDER_PEARL, NamedTextColor.AQUA, "Teleport To",
                "Teleport yourself to " + target.getName()));
        actions.put(19, p -> p.teleport(target.getLocation()));

        items.put(20, gui.item(Material.LEAD, NamedTextColor.AQUA, "Bring",
                "Pull " + target.getName() + " to you"));
        actions.put(20, p -> {
            target.teleport(p.getLocation());
            notify(gui, p, "Brought " + target.getName() + " to you.");
        });

        items.put(21, gui.item(Material.SPYGLASS, NamedTextColor.AQUA, "Spectate",
                "Spectate " + target.getName() + " in spectator mode"));
        actions.put(21, p -> gui.plugin().spectate().start(p, target));

        items.put(22, gui.item(Material.CHEST, NamedTextColor.AQUA, "View Inventory",
                "Open their live inventory (changes apply)"));
        actions.put(22, p -> p.openInventory(target.getInventory()));

        items.put(23, gui.item(Material.ENDER_CHEST, NamedTextColor.AQUA, "View Ender Chest",
                "Open their ender chest contents"));
        actions.put(23, p -> p.openInventory(target.getEnderChest()));

        items.put(24, gui.item(Material.PLAYER_HEAD, NamedTextColor.AQUA, "Lookup",
                "IP history, geo, and linked alts"));
        actions.put(24, p -> {
            p.closeInventory();
            if (gui.core().commands().get("lookup") != null) {
                gui.core().commands().dispatch(p, new String[]{"lookup", target.getName()});
            }
        });

        items.put(25, gui.item(Material.COMPASS, NamedTextColor.AQUA, "Death Compass",
                "Point a compass at their grave (if any)"));
        actions.put(25, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"graves", "tp", target.getName()});
        });

        submenuBottomBar(items, actions, gui, viewer, target);
        // Override refresh to reload this submenu
        items.put(31, gui.item(Material.SUNFLOWER, NamedTextColor.AQUA, "Refresh",
                "Reload this submenu"));
        actions.put(31, p -> openMovement(gui, p, target));

        gui.fillEmpty(items, SIZE, 27, 31, 34);
        gui.open(viewer, "Movement & View: " + target.getName(), SIZE, items, actions);
    }

    private static void openState(GuiEngine gui, Player viewer, Player target) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();

        gui.border(items, SIZE, Material.GRAY_STAINED_GLASS_PANE);

        items.put(13, gui.item(Material.GOLDEN_APPLE, NamedTextColor.GREEN, "Player State",
                "Actions for " + target.getName()));

        items.put(19, gui.item(Material.GOLDEN_APPLE, NamedTextColor.GREEN, "Heal",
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

        items.put(20, gui.item(Material.COOKED_BEEF, NamedTextColor.GREEN, "Feed",
                "Restore hunger to full"));
        actions.put(20, p -> {
            target.setFoodLevel(20);
            target.setSaturation(20f);
            notify(gui, p, "Fed " + target.getName() + ".");
        });

        items.put(21, gui.item(Material.FEATHER, NamedTextColor.AQUA,
                target.getAllowFlight() ? "Disable Flight" : "Enable Flight",
                target.getAllowFlight() ? "Turn off flight for them" : "Let them fly"));
        actions.put(21, p -> {
            boolean allow = !target.getAllowFlight();
            target.setAllowFlight(allow);
            target.setFlying(allow);
            notify(gui, p, (allow ? "Enabled" : "Disabled") + " flight for " + target.getName() + ".");
            openState(gui, p, target);
        });

        items.put(22, gui.item(Material.IRON_SWORD, NamedTextColor.YELLOW, "Gamemode",
                "Change " + target.getName() + "'s gamemode"));
        actions.put(22, p -> GamemodeGui.open(gui, p, target));

        items.put(23, gui.item(Material.HOPPER, NamedTextColor.YELLOW, "Clear Inventory",
                "Empties their inventory AND ender chest", "This cannot be undone"));
        actions.put(23, p -> {
            target.getInventory().clear();
            target.getEnderChest().clear();
            target.updateInventory();
            notify(gui, p, "Cleared inventory and ender chest of " + target.getName() + ".");
        });

        items.put(24, gui.item(Material.WRITABLE_BOOK, NamedTextColor.AQUA, "Message",
                "Type a message and send it to " + target.getName()));
        actions.put(24, p -> gui.openInput(p, "Message " + target.getName(), "your message",
                text -> target.sendMessage(Component.text("[Staff] ", NamedTextColor.DARK_GRAY)
                        .append(MiniMessage.miniMessage().deserialize(
                                com.shanbase.adminutilz.core.Markdown.toMiniMessage(
                                        text.replace("\\n", "\n")))))));

        items.put(25, gui.item(Material.MILK_BUCKET, NamedTextColor.GREEN, "Cure Effects",
                "Remove all potion effects"));
        actions.put(25, p -> {
            target.clearActivePotionEffects();
            notify(gui, p, "Cured " + target.getName() + ".");
        });

        submenuBottomBar(items, actions, gui, viewer, target);
        items.put(31, gui.item(Material.SUNFLOWER, NamedTextColor.AQUA, "Refresh",
                "Reload this submenu"));
        actions.put(31, p -> openState(gui, p, target));

        gui.fillEmpty(items, SIZE, 27, 31, 34);
        gui.open(viewer, "Player State: " + target.getName(), SIZE, items, actions);
    }

    private static void openModeration(GuiEngine gui, Player viewer, Player target) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();

        gui.border(items, SIZE, Material.GRAY_STAINED_GLASS_PANE);

        items.put(13, gui.item(Material.BARRIER, NamedTextColor.RED, "Moderation",
                "Actions for " + target.getName()));

        UtilitiesModule util = utilities(gui);
        StaffSuiteModule suite = suiteEnabled(gui) ? suite(gui) : null;

        if (suite != null && suite.freeze() != null) {
            boolean frozen = suite.freeze().isFrozen(target.getUniqueId());
            items.put(20, gui.item(frozen ? Material.LAVA_BUCKET : Material.ICE,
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
        }

        ChatMonitor monitor = util != null ? util.chatMonitor() : null;
        if (monitor != null) {
            boolean muted = monitor.isMuted(target.getName());
            items.put(22, gui.item(muted ? Material.LIME_DYE : Material.GRAY_DYE,
                    muted ? NamedTextColor.GREEN : NamedTextColor.YELLOW, "Chat Mute",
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
        }

        items.put(24, gui.item(Material.BARRIER, NamedTextColor.RED, "Kick",
                "Kick " + target.getName() + " from the server",
                "They will see: Kicked by " + viewer.getName()));
        actions.put(24, p -> {
            target.kick(Component.text("Kicked by " + p.getName() + " (AdminUtilz)", NamedTextColor.RED));
            if (util != null) {
                util.alert("kick", p.getName() + " kicked " + target.getName());
            }
            notify(gui, p, "Kicked " + target.getName() + ".");
        });

        if (util != null && util.ruleBook() != null) {
            items.put(26, gui.item(Material.KNOWLEDGE_BOOK, NamedTextColor.YELLOW, "Give Rulebook",
                "Give " + target.getName() + " the server rule book"));
            actions.put(26, p -> util.ruleBook().giveBook(target));
        }

        submenuBottomBar(items, actions, gui, viewer, target);
        items.put(31, gui.item(Material.SUNFLOWER, NamedTextColor.AQUA, "Refresh",
                "Reload this submenu"));
        actions.put(31, p -> openModeration(gui, p, target));

        gui.fillEmpty(items, SIZE, 27, 31, 34);
        gui.open(viewer, "Moderation: " + target.getName(), SIZE, items, actions);
    }

    private static void openTroll(GuiEngine gui, Player viewer, Player target) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();

        gui.border(items, SIZE, Material.GRAY_STAINED_GLASS_PANE);

        items.put(13, gui.item(Material.TNT, NamedTextColor.GOLD, "Troll",
                "Actions for " + target.getName()));

        items.put(19, gui.item(Material.BONE, NamedTextColor.GOLD, "Starve",
                "Drain all hunger — they will take damage"));
        actions.put(19, p -> {
            target.setFoodLevel(0);
            target.setSaturation(0f);
            target.setExhaustion(4f);
            notify(gui, p, "Starved " + target.getName() + ".");
        });

        items.put(20, gui.item(Material.INK_SAC, NamedTextColor.GOLD, "Blind",
                "Apply blindness for 30 seconds"));
        actions.put(20, p -> {
            target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 600, 0, true, false));
            notify(gui, p, "Blinded " + target.getName() + ".");
        });

        items.put(21, gui.item(Material.SPIDER_EYE, NamedTextColor.GOLD, "Nausea",
                "Apply confusion for 30 seconds"));
        actions.put(21, p -> {
            target.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 600, 0, true, false));
            notify(gui, p, "Nausified " + target.getName() + ".");
        });

        items.put(22, gui.item(Material.FIREWORK_ROCKET, NamedTextColor.GOLD, "Launch",
                "Yeet them into the air"));
        actions.put(22, p -> {
            target.setVelocity(new Vector(
                    ThreadLocalRandom.current().nextDouble(-0.4, 0.4), 1.6,
                    ThreadLocalRandom.current().nextDouble(-0.4, 0.4)));
            notify(gui, p, "Launched " + target.getName() + ".");
        });

        items.put(23, gui.item(Material.ENDER_PEARL, NamedTextColor.GOLD, "Random Teleport",
                "Teleport them to a random spot nearby"));
        actions.put(23, p -> {
            var world = target.getWorld();
            int x = target.getLocation().getBlockX() + ThreadLocalRandom.current().nextInt(-500, 501);
            int z = target.getLocation().getBlockZ() + ThreadLocalRandom.current().nextInt(-500, 501);
            int y = world.getHighestBlockYAt(x, z) + 1;
            target.teleport(new org.bukkit.Location(world, x + 0.5, y, z + 0.5));
            notify(gui, p, "Randomly teleported " + target.getName() + ".");
        });

        items.put(24, gui.item(Material.LIGHTNING_ROD, NamedTextColor.GOLD, "Lightning",
                "Strike lightning visually at their feet"));
        actions.put(24, p -> {
            target.getWorld().strikeLightningEffect(target.getLocation());
            notify(gui, p, "Struck lightning at " + target.getName() + ".");
        });

        items.put(25, gui.item(Material.COBWEB, NamedTextColor.GOLD, "Web Trap",
                "Place a cobweb at their feet"));
        actions.put(25, p -> {
            var loc = target.getLocation().getBlock().getLocation();
            loc.getBlock().setType(Material.COBWEB);
            notify(gui, p, "Web-trapped " + target.getName() + ".");
        });

        submenuBottomBar(items, actions, gui, viewer, target);
        items.put(31, gui.item(Material.SUNFLOWER, NamedTextColor.AQUA, "Refresh",
                "Reload this submenu"));
        actions.put(31, p -> openTroll(gui, p, target));

        gui.fillEmpty(items, SIZE, 27, 31, 34);
        gui.open(viewer, "Troll: " + target.getName(), SIZE, items, actions);
    }
}
