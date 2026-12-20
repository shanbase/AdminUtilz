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

    public static void open(GuiEngine gui, Player viewer, Player target) {
        Map<Integer, ItemStack> items = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> actions = new HashMap<>();
        Map<Integer, java.util.function.Consumer<Player>> rightActions = new HashMap<>();

        items.put(4, gui.head(target, target.getName(),
                "World: " + target.getWorld().getName(),
                "Gamemode: " + target.getGameMode().name(),
                "Health: " + (int) target.getHealth() + "/" + (int) target.getMaxHealth(),
                "Ping: " + target.getPing() + "ms"));

        gui.putHeader(items, 9, "Management");
        items.put(10, gui.item(Material.ENDER_PEARL, NamedTextColor.AQUA, "Teleport To",
                "Teleport yourself to " + target.getName()));
        actions.put(10, p -> p.teleport(target.getLocation()));
        items.put(11, gui.item(Material.LEAD, NamedTextColor.AQUA, "Bring",
                "Pull " + target.getName() + " to you"));
        actions.put(11, p -> {
            target.teleport(p.getLocation());
            notify(gui, p, "Brought " + target.getName() + " to you.");
        });
        items.put(12, gui.item(Material.SPYGLASS, NamedTextColor.AQUA, "Spectate",
                "Spectate " + target.getName() + " in spectator mode"));
        actions.put(12, p -> gui.plugin().spectate().start(p, target));
        items.put(13, gui.item(Material.CHEST, NamedTextColor.AQUA, "View Inventory",
                "Open their live inventory (changes apply)"));
        actions.put(13, p -> p.openInventory(target.getInventory()));
        items.put(14, gui.item(Material.ENDER_CHEST, NamedTextColor.AQUA, "View Ender Chest",
                "Open their ender chest contents"));
        actions.put(14, p -> p.openInventory(target.getEnderChest()));
        items.put(15, gui.item(Material.PLAYER_HEAD, NamedTextColor.AQUA, "Lookup",
                "IP history, geo, and linked alts"));
        actions.put(15, p -> {
            p.closeInventory();
            if (gui.core().commands().get("lookup") != null) {
                gui.core().commands().dispatch(p, new String[]{"lookup", target.getName()});
            }
        });
        items.put(16, gui.item(Material.COMPASS, NamedTextColor.AQUA, "Death Compass",
                "Point a compass at their grave (if any)"));
        actions.put(16, p -> {
            p.closeInventory();
            gui.core().commands().dispatch(p, new String[]{"graves", "tp", target.getName()});
        });

        gui.putHeader(items, 18, "Player State");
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
            open(gui, p, target);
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

        gui.putHeader(items, 27, "Troll");
        items.put(28, gui.item(Material.BONE, NamedTextColor.GOLD, "Starve",
                "Drain all hunger — they will take damage"));
        actions.put(28, p -> {
            target.setFoodLevel(0);
            target.setSaturation(0f);
            target.setExhaustion(4f);
            notify(gui, p, "Starved " + target.getName() + ".");
        });
        items.put(29, gui.item(Material.INK_SAC, NamedTextColor.GOLD, "Blind",
                "Apply blindness for 30 seconds"));
        actions.put(29, p -> {
            target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 600, 0, true, false));
            notify(gui, p, "Blinded " + target.getName() + ".");
        });
        items.put(30, gui.item(Material.SPIDER_EYE, NamedTextColor.GOLD, "Nausea",
                "Apply confusion for 30 seconds"));
        actions.put(30, p -> {
            target.addPotionEffect(new PotionEffect(PotionEffectType.NAUSEA, 600, 0, true, false));
            notify(gui, p, "Nausified " + target.getName() + ".");
        });
        items.put(31, gui.item(Material.FIREWORK_ROCKET, NamedTextColor.GOLD, "Launch",
                "Yeet them into the air"));
        actions.put(31, p -> {
            target.setVelocity(new Vector(
                    ThreadLocalRandom.current().nextDouble(-0.4, 0.4), 1.6,
                    ThreadLocalRandom.current().nextDouble(-0.4, 0.4)));
            notify(gui, p, "Launched " + target.getName() + ".");
        });
        items.put(32, gui.item(Material.ENDER_PEARL, NamedTextColor.GOLD, "Random Teleport",
                "Teleport them to a random spot nearby"));
        actions.put(32, p -> {
            var world = target.getWorld();
            int x = target.getLocation().getBlockX() + ThreadLocalRandom.current().nextInt(-500, 501);
            int z = target.getLocation().getBlockZ() + ThreadLocalRandom.current().nextInt(-500, 501);
            int y = world.getHighestBlockYAt(x, z) + 1;
            target.teleport(new org.bukkit.Location(world, x + 0.5, y, z + 0.5));
            notify(gui, p, "Randomly teleported " + target.getName() + ".");
        });
        items.put(33, gui.item(Material.LIGHTNING_ROD, NamedTextColor.GOLD, "Lightning",
                "Strike lightning visually at their feet"));
        actions.put(33, p -> {
            target.getWorld().strikeLightningEffect(target.getLocation());
            notify(gui, p, "Struck lightning at " + target.getName() + ".");
        });
        items.put(34, gui.item(Material.COBWEB, NamedTextColor.GOLD, "Web Trap",
                "Place a cobweb at their feet"));
        actions.put(34, p -> {
            var loc = target.getLocation().getBlock().getLocation();
            loc.getBlock().setType(Material.COBWEB);
            notify(gui, p, "Web-trapped " + target.getName() + ".");
        });

        gui.putHeader(items, 36, "Moderation");
        if (suiteEnabled(gui) && suite(gui).freeze() != null) {
            boolean frozen = suite(gui).freeze().isFrozen(target.getUniqueId());
            items.put(37, gui.item(frozen ? Material.LAVA_BUCKET : Material.ICE,
                    frozen ? NamedTextColor.GREEN : NamedTextColor.RED,
                    (frozen ? "Unfreeze " : "Freeze ") + target.getName(),
                    frozen ? "Release them" : "Lock their movement, damage, and commands"));
            actions.put(37, p -> {
                if (frozen) {
                    suite(gui).freeze().unfreeze(target);
                } else {
                    suite(gui).freeze().freeze(target);
                }
                open(gui, p, target);
            });
        }
        UtilitiesModule util = utilities(gui);
        ChatMonitor monitor = util != null ? util.chatMonitor() : null;
        if (monitor != null) {
            boolean muted = monitor.isMuted(target.getName());
            items.put(38, gui.item(muted ? Material.LIME_DYE : Material.GRAY_DYE,
                    muted ? NamedTextColor.GREEN : NamedTextColor.YELLOW, "Chat Mute",
                    muted ? "Unmute " + target.getName() + "'s chat" : "Mute " + target.getName() + "'s chat for 10 minutes"));
            actions.put(38, p -> {
                if (muted) {
                    monitor.unmute(target.getName());
                    notify(gui, p, "Unmuted " + target.getName() + ".");
                } else {
                    monitor.mute(target.getName(), 10);
                    notify(gui, p, "Muted " + target.getName() + " for 10 minutes.");
                }
                open(gui, p, target);
            });
        }
        items.put(40, gui.item(Material.BARRIER, NamedTextColor.RED, "Kick",
                "Kick " + target.getName() + " from the server",
                "They will see: Kicked by " + viewer.getName()));
        actions.put(40, p -> {
            target.kick(Component.text("Kicked by " + p.getName() + " (AdminUtilz)", NamedTextColor.RED));
            if (util != null) {
                util.alert("kick", p.getName() + " kicked " + target.getName());
            }
            notify(gui, p, "Kicked " + target.getName() + ".");
        });
        if (util != null && util.ruleBook() != null) {
            items.put(42, gui.item(Material.KNOWLEDGE_BOOK, NamedTextColor.YELLOW, "Give Rulebook",
                "Give " + target.getName() + " the server rule book"));
            actions.put(42, p -> util.ruleBook().giveBook(target));
        }

        items.put(49, gui.item(Material.ARROW, NamedTextColor.YELLOW, "Back",
                "Return to player list"));
        actions.put(49, p -> PlayersGui.open(gui, p, 0));
        items.put(51, gui.item(Material.SUNFLOWER, NamedTextColor.AQUA, "Refresh",
                "Reload this menu"));
        actions.put(51, p -> open(gui, p, target));
        items.put(53, gui.item(Material.BARRIER, NamedTextColor.RED, "Close"));
        actions.put(53, Player::closeInventory);

        gui.border(items, 54, Material.GRAY_STAINED_GLASS_PANE);
        gui.fillEmpty(items, 54, 49, 50, 51, 52, 53);
        gui.open(viewer, "Manage: " + target.getName(), 54, items, actions, rightActions);
    }
}
