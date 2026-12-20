package com.shanbase.adminutilz.modules.combat;

import com.shanbase.adminutilz.core.I18nImpl;
import com.shanbase.adminutilz.api.AdminContext;
import com.shanbase.adminutilz.api.integration.AlertSink;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;

public class CombatLogManager implements Listener {
    private static final String PDC_KEY = "combat_logger";

    private final AdminContext ctx;
    private final CombatTagManager tags;
    private final Map<UUID, UUID> npcOwners = new ConcurrentHashMap<>();
    private final Map<UUID, Boolean> claimed = new ConcurrentHashMap<>();

    private boolean npcEnabled = true;
    private boolean storeItems = true;
    private long npcDespawnSeconds = 600;

    public CombatLogManager(AdminContext ctx, CombatTagManager tags) {
        this.ctx = ctx;
        this.tags = tags;
    }

    public void loadConfig(org.bukkit.configuration.file.YamlConfiguration cfg) {
        npcEnabled = cfg.getBoolean("combat-logger.npc.enabled", true);
        storeItems = cfg.getBoolean("combat-logger.store-items", true);
        npcDespawnSeconds = cfg.getLong("combat-logger.npc.despawn-seconds", 600);
    }

    public boolean npcEnabled() {
        return npcEnabled;
    }

    public void onCombatLogout(Player player) {
        UUID uuid = player.getUniqueId();
        LocationSnapshot loc = snapshot(player);
        if (storeItems) {
            List<ItemStack> items = new ArrayList<>();
            PlayerInventory inv = player.getInventory();
            for (ItemStack item : inv.getContents()) {
                if (item != null) {
                    items.add(item.clone());
                }
            }
            ctx.storage().saveCombatLog(uuid, items);
        }
        notifyStaff(player);
        AlertSink sink = ctx.integration(AlertSink.class);
        if (sink != null) {
            sink.alert("combat-log", player.getName() + " logged out during combat at "
                    + loc.world + " " + (int) loc.x + "," + (int) loc.y + "," + (int) loc.z);
        }
        ctx.storage().appendAudit(new com.shanbase.adminutilz.api.model.AuditEntry(
                System.currentTimeMillis(), uuid, player.getName(), "combat-log", player.getName(), null));
        if (npcEnabled && loc.world != null) {
            Bukkit.getScheduler().runTask(ctx.plugin(), () -> spawnNpc(player, loc));
        }
    }

    private record LocationSnapshot(String world, double x, double y, double z) {
    }

    private LocationSnapshot snapshot(Player player) {
        var loc = player.getLocation();
        return new LocationSnapshot(loc.getWorld() == null ? null : loc.getWorld().getName(),
                loc.getX(), loc.getY(), loc.getZ());
    }

    private void spawnNpc(Player player, LocationSnapshot loc) {
        var world = Bukkit.getWorld(loc.world);
        if (world == null) {
            return;
        }
        ArmorStand npc = world.spawn(new org.bukkit.Location(world, loc.x, loc.y, loc.z), ArmorStand.class, stand -> {
            stand.customName(Component.text("Combat Logger: " + player.getName()));
            stand.setCustomNameVisible(true);
            stand.setInvisible(false);
            stand.setSmall(false);
            stand.setArms(true);
            stand.setInvulnerable(true);
            stand.setSilent(true);
            stand.setPersistent(false);
            stand.setGravity(false);
            stand.getEquipment().setHelmet(new ItemStack(Material.PLAYER_HEAD));
            stand.getPersistentDataContainer().set(
                    new org.bukkit.NamespacedKey(ctx.plugin(), PDC_KEY),
                    PersistentDataType.STRING, player.getUniqueId().toString());
        });
        npcOwners.put(npc.getUniqueId(), player.getUniqueId());
        Bukkit.getScheduler().runTaskLater(ctx.plugin(), () -> {
            if (npc.isValid()) {
                npc.remove();
            }
            npcOwners.remove(npc.getUniqueId());
        }, npcDespawnSeconds * 20L);
    }

    private void notifyStaff(Player player) {
        Component message = ctx.i18n().msg("combat.combat-log",
                I18nImpl.placeholder("player", player.getName()));
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.hasPermission("adminutilz.notify")) {
                online.sendMessage(message);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onNpcInteract(PlayerInteractEntityEvent event) {
        EntityCheck: {
            if (!(event.getRightClicked() instanceof ArmorStand stand)) {
                break EntityCheck;
            }
            String owner = stand.getPersistentDataContainer().get(
                    new org.bukkit.NamespacedKey(ctx.plugin(), PDC_KEY), PersistentDataType.STRING);
            if (owner == null) {
                break EntityCheck;
            }
            Player staff = event.getPlayer();
            if (!staff.hasPermission("adminutilz.admin") && !staff.hasPermission("adminutilz.notify")) {
                event.setCancelled(true);
                return;
            }
            UUID ownerUuid;
            try {
                ownerUuid = UUID.fromString(owner);
            } catch (IllegalArgumentException e) {
                stand.remove();
                return;
            }
            event.setCancelled(true);
            claimItems(staff, stand, ownerUuid);
        }
    }

    private void claimItems(Player staff, ArmorStand npc, UUID ownerUuid) {
        String key = ownerUuid.toString();
        if (claimed.putIfAbsent(ownerUuid, true) != null) {
            staff.sendMessage(ctx.i18n().msg("combat.log-already-claimed"));
            return;
        }
        ctx.storage().combatLog(ownerUuid).thenAccept(items -> {
            Bukkit.getScheduler().runTask(ctx.plugin(), () -> {
                if (!staff.isOnline()) {
                    claimed.remove(ownerUuid);
                    return;
                }
                if (items == null || items.isEmpty()) {
                    staff.sendMessage(ctx.i18n().msg("combat.log-empty"));
                } else {
                    java.util.Map<Integer, ItemStack> leftover = staff.getInventory().addItem(
                            items.toArray(new ItemStack[0]));
                    for (ItemStack drop : leftover.values()) {
                        staff.getWorld().dropItemNaturally(staff.getLocation(), drop);
                    }
                    staff.sendMessage(ctx.i18n().msg("combat.log-recovered",
                            I18nImpl.placeholder("count", String.valueOf(items.size()))));
                }
                ctx.storage().saveCombatLog(ownerUuid, List.of());
                if (npc.isValid()) {
                    npc.remove();
                }
                npcOwners.remove(npc.getUniqueId());
                claimed.remove(ownerUuid);
                ctx.storage().appendAudit(new com.shanbase.adminutilz.api.model.AuditEntry(
                        System.currentTimeMillis(), staff.getUniqueId(), staff.getName(),
                        "combat-log-claim", ownerUuid.toString(), null));
            });
        });
    }
}
