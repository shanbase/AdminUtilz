package com.shanbase.adminutilz.modules.graves;

import com.shanbase.adminutilz.core.I18nImpl;
import com.shanbase.adminutilz.api.AdminContext;
import com.shanbase.adminutilz.api.integration.CombatTagQuery;
import com.shanbase.adminutilz.api.model.GraveRecord;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.CompassMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

public class GraveManager implements Listener {
    private final AdminContext ctx;
    private final NamespacedKey graveKey;
    private final NamespacedKey compassKey;
    private final Map<UUID, GraveSession> sessions = new ConcurrentHashMap<>();
    private final Map<String, UUID> graveBlocks = new ConcurrentHashMap<>();
    private final Map<UUID, List<UUID>> holograms = new ConcurrentHashMap<>();

    private static String blockKey(Location loc) {
        return loc.getWorld().getName() + ":" + loc.getBlockX() + ":" + loc.getBlockY() + ":" + loc.getBlockZ();
    }

    public record GraveSession(GraveRecord record, Location blockLocation, List<UUID> hologramIds) {
    }

    private String mode = "off";
    private boolean playerHead = true;
    private boolean hologramsEnabled = true;
    private long protectionSeconds = 300;
    private long despawnSeconds = 3600;
    private int xpKeptPercent = 100;
    private boolean itemLossEnabled;
    private boolean deathCompass = true;
    private boolean antiTheft = true;
    private boolean restoreEnabled = true;
    private BukkitTask hologramTask;
    private BukkitTask despawnTask;

    public GraveManager(AdminContext ctx) {
        this.ctx = ctx;
        this.graveKey = new NamespacedKey(ctx.plugin(), "grave_id");
        this.compassKey = new NamespacedKey(ctx.plugin(), "grave_compass");
    }

    public void loadConfig(org.bukkit.configuration.file.YamlConfiguration cfg) {
        mode = cfg.getString("mode", "off");
        playerHead = cfg.getBoolean("player-head", true);
        hologramsEnabled = cfg.getBoolean("holograms", true);
        protectionSeconds = cfg.getLong("protection-seconds", 300);
        despawnSeconds = cfg.getLong("despawn-seconds", 3600);
        xpKeptPercent = cfg.getInt("xp-kept-percent", 100);
        itemLossEnabled = cfg.getBoolean("item-loss.enabled", false);
        itemLossPercent = cfg.getInt("item-loss.percent", 0);
        deathCompass = cfg.getBoolean("death-compass.enabled", true);
        antiTheft = cfg.getBoolean("anti-theft", true);
        restoreEnabled = cfg.getBoolean("restore.enabled", true);
    }

    private int itemLossPercent;

    public long despawnSeconds() {
        return despawnSeconds;
    }

    public String mode() {
        return mode;
    }

    public boolean deathCompassEnabled() {
        return deathCompass;
    }

    public NamespacedKey graveKey() {
        return graveKey;
    }

    public NamespacedKey compassKey() {
        return compassKey;
    }

    public void startTasks() {
        hologramTask = Bukkit.getScheduler().runTaskTimer(ctx.plugin(), this::refreshHolograms, 40L, 40L);
        despawnTask = Bukkit.getScheduler().runTaskTimer(ctx.plugin(), this::checkDespawns, 100L, 100L);
    }

    public void stopTasks() {
        if (hologramTask != null) {
            hologramTask.cancel();
        }
        if (despawnTask != null) {
            despawnTask.cancel();
        }
        for (GraveSession session : sessions.values()) {
            removeHolograms(session);
        }
        sessions.clear();
    }

    public void onDeath(PlayerDeathEvent event) {
        if ("off".equals(mode)) {
            return;
        }
        Player player = event.getEntity();
        if ("combat".equals(mode)) {
            CombatTagQuery tags = ctx.integration(CombatTagQuery.class);
            if (tags == null || !tags.isTagged(player.getUniqueId())) {
                return;
            }
        }
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && !item.getType().isAir()) {
                items.add(item.clone());
            }
        }
        int xp = (int) Math.round(event.getDroppedExp() * xpKeptPercent / 100.0);
        if (itemLossEnabled && itemLossPercent > 0) {
            items = applyItemLoss(items, itemLossPercent);
        }
        event.setKeepInventory(true);
        event.setKeepLevel(true);
        event.setDroppedExp(0);
        final List<ItemStack> graveItems = items;
        final Location deathLocation = event.getEntity().getLocation().clone();
        Bukkit.getScheduler().runTask(ctx.plugin(), () -> {
            player.getInventory().clear();
            spawnGrave(player, graveItems, xp, deathLocation);
        });
    }

    private List<ItemStack> applyItemLoss(List<ItemStack> items, int percent) {
        List<ItemStack> out = new ArrayList<>();
        java.util.Random random = new java.util.Random();
        for (ItemStack item : items) {
            int amount = item.getAmount();
            int lost = (int) Math.round(amount * percent / 100.0);
            int kept = amount - lost;
            if (kept <= 0) {
                continue;
            }
            ItemStack copy = item.clone();
            copy.setAmount(kept);
            out.add(copy);
        }
        return out;
    }

    private void spawnGrave(Player player, List<ItemStack> items, int xp, Location deathLoc) {
        World world = deathLoc.getWorld();
        if (world == null) {
            return;
        }
        Location graveLoc = findGraveSpot(deathLoc);
        Block block = graveLoc.getBlock();
        Material head = playerHead ? Material.PLAYER_HEAD : Material.CHEST;
        block.setType(head);
        GraveRecord record = new GraveRecord(UUID.randomUUID(), player.getUniqueId(),
                player.getName(), world.getName(), graveLoc.getX(), graveLoc.getY(), graveLoc.getZ(),
                graveLoc.getYaw(), graveLoc.getPitch(), items, xp, System.currentTimeMillis(),
                System.currentTimeMillis() + protectionSeconds * 1000L, false);
        ctx.storage().saveGrave(record).thenRun(() ->
                Bukkit.getScheduler().runTask(ctx.plugin(), () -> bindGrave(record, graveLoc)));
    }

    private Location findGraveSpot(Location loc) {
        Location candidate = loc.clone();
        candidate.setY(Math.floor(candidate.getY()));
        Block below = candidate.clone().subtract(0, 1, 0).getBlock();
        if (!below.getType().isSolid()) {
            candidate = candidate.clone().add(0, 1, 0);
        }
        if (!candidate.getBlock().getType().isAir() && candidate.getBlock().getType() != Material.WATER) {
            candidate = candidate.clone().add(0, 1, 0);
        }
        return candidate;
    }

    private void bindGrave(GraveRecord record, Location loc) {
        graveBlocks.put(blockKey(loc), record.id());
        List<UUID> hologramIds = hologramsEnabled ? spawnHolograms(record, loc) : List.of();
        sessions.put(record.id(), new GraveSession(record, loc, hologramIds));
    }

    private List<UUID> spawnHolograms(GraveRecord record, Location loc) {
        World world = Bukkit.getWorld(record.world());
        if (world == null) {
            return List.of();
        }
        Location holoLoc = loc.clone().add(0.5, 1.4, 0.5);
        List<Component> lines = hologramLines(record);
        List<UUID> ids = new ArrayList<>();
        double offset = 0;
        for (Component line : lines) {
            TextDisplay display = world.spawn(holoLoc.clone().add(0, offset, 0), TextDisplay.class, d -> {
                d.text(line);
                d.setBillboard(Display.Billboard.CENTER);
                d.setSeeThrough(true);
                d.setShadowed(true);
                d.setPersistent(false);
            });
            ids.add(display.getUniqueId());
            offset += 0.28;
        }
        return ids;
    }

    private List<Component> hologramLines(GraveRecord record) {
        long now = System.currentTimeMillis();
        long remaining = Math.max(0, (record.createdAt() + despawnSeconds * 1000L - now) / 1000L);
        List<Component> lines = new ArrayList<>();
        lines.add(ctx.i18n().msg("grave.hologram-owner",
                I18nImpl.placeholder("player", record.ownerName())));
        lines.add(ctx.i18n().msg("grave.hologram-items",
                I18nImpl.placeholder("count", String.valueOf(record.items().size()))));
        if (record.experience() > 0) {
            lines.add(ctx.i18n().msg("grave.hologram-xp",
                    I18nImpl.placeholder("xp", String.valueOf(record.experience()))));
        }
        lines.add(ctx.i18n().msg("grave.hologram-time",
                I18nImpl.placeholder("time", formatDuration(remaining))));
        return lines;
    }

    private String formatDuration(long seconds) {
        if (seconds >= 3600) {
            return (seconds / 3600) + "h " + (seconds % 3600) / 60 + "m";
        }
        if (seconds >= 60) {
            return (seconds / 60) + "m " + (seconds % 60) + "s";
        }
        return seconds + "s";
    }

    private void refreshHolograms() {
        for (Map.Entry<UUID, GraveSession> entry : sessions.entrySet()) {
            GraveSession session = entry.getValue();
            GraveRecord record = session.record();
            if (record.expired(System.currentTimeMillis(), despawnSeconds * 1000L)) {
                continue;
            }
            World world = Bukkit.getWorld(record.world());
            if (world == null) {
                continue;
            }
            List<Component> lines = hologramLines(record);
            Location base = session.blockLocation().clone().add(0.5, 1.4, 0.5);
            double offset = 0;
            int index = 0;
            for (UUID id : session.hologramIds()) {
                Entity entity = Bukkit.getEntity(id);
                if (entity instanceof TextDisplay display && index < lines.size()) {
                    display.teleport(base.clone().add(0, offset, 0));
                    display.text(lines.get(index));
                }
                offset += 0.28;
                index++;
            }
        }
    }

    private void checkDespawns() {
        long now = System.currentTimeMillis();
        List<UUID> expired = new ArrayList<>();
        for (Map.Entry<UUID, GraveSession> entry : sessions.entrySet()) {
            if (entry.getValue().record().expired(now, despawnSeconds * 1000L)) {
                expired.add(entry.getKey());
            }
        }
        for (UUID id : expired) {
            removeGrave(id, null);
        }
    }

    public void removeGrave(UUID graveId, Player notify) {
        GraveSession session = sessions.remove(graveId);
        ctx.storage().deleteGrave(graveId);
        if (session != null) {
            removeHolograms(session);
            graveBlocks.remove(blockKey(session.blockLocation()));
            Block block = session.blockLocation().getBlock();
            if (block.getType() == Material.PLAYER_HEAD || block.getType() == Material.CHEST) {
                block.setType(Material.AIR);
            }
        }
    }

    private void removeHolograms(GraveSession session) {
        for (UUID id : session.hologramIds()) {
            Entity entity = Bukkit.getEntity(id);
            if (entity != null) {
                entity.remove();
            }
        }
    }

    public GraveSession session(UUID graveId) {
        return sessions.get(graveId);
    }

    public List<GraveSession> sessions() {
        return new ArrayList<>(sessions.values());
    }

    public List<GraveRecord> playerGraves(UUID owner) {
        List<GraveRecord> out = new ArrayList<>();
        for (GraveSession session : sessions.values()) {
            if (session.record().ownerUuid().equals(owner)) {
                out.add(session.record());
            }
        }
        return out;
    }

    public boolean isGraveBlock(Block block) {
        return graveBlocks.containsKey(blockKey(block.getLocation()));
    }

    public UUID graveIdAt(Block block) {
        return graveBlocks.get(blockKey(block.getLocation()));
    }

    public void claim(Player player, GraveSession session) {
        GraveRecord record = session.record();
        long now = System.currentTimeMillis();
        boolean owner = record.ownerUuid().equals(player.getUniqueId());
        if (antiTheft && !owner && record.isProtected(now)) {
            player.sendMessage(ctx.i18n().msg("grave.protected",
                    I18nImpl.placeholder("player", record.ownerName())));
            return;
        }
        ctx.storage().claimGrave(record.id(), player.getUniqueId()).thenAccept(claimed -> {
            Bukkit.getScheduler().runTask(ctx.plugin(), () -> {
                if (!claimed) {
                    player.sendMessage(ctx.i18n().msg("grave.already-claimed"));
                    return;
                }
                GraveRecord updated = new GraveRecord(record.id(), record.ownerUuid(), record.ownerName(),
                        record.world(), record.x(), record.y(), record.z(), record.yaw(), record.pitch(),
                        record.items(), record.experience(), record.createdAt(), record.protectedUntil(), true);
                if (session != null) {
                    sessions.put(record.id(), new GraveSession(updated, session.blockLocation(),
                            session.hologramIds()));
                }
                giveItems(player, updated);
            });
        });
    }

    private void giveItems(Player player, GraveRecord record) {
        List<ItemStack> items = record.items();
        if (items != null && !items.isEmpty()) {
            ItemStack[] array = items.toArray(new ItemStack[0]);
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(array);
            Location dropLoc = player.getLocation();
            for (ItemStack drop : leftover.values()) {
                player.getWorld().dropItemNaturally(dropLoc, drop);
            }
        }
        if (record.experience() > 0) {
            player.giveExp(record.experience());
        }
        player.sendMessage(ctx.i18n().msg("grave.claimed",
                I18nImpl.placeholder("count", String.valueOf(items == null ? 0 : items.size()))));
        GraveSession session = sessions.get(record.id());
        if (session != null) {
            Bukkit.getScheduler().runTaskLater(ctx.plugin(), () -> removeGrave(record.id(), null), 20L);
        }
    }

    public void restore(Player player, GraveRecord record) {
        if (!restoreEnabled) {
            player.sendMessage(ctx.i18n().msg("grave.restore-disabled"));
            return;
        }
        ctx.storage().claimGrave(record.id(), player.getUniqueId()).thenAccept(claimed -> {
            Bukkit.getScheduler().runTask(ctx.plugin(), () -> {
                if (!claimed) {
                    player.sendMessage(ctx.i18n().msg("grave.already-claimed"));
                    return;
                }
                giveItems(player, record);
            });
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        Block block = event.getBlock();
        UUID graveId = graveIdAt(block);
        if (graveId == null) {
            return;
        }
        Player player = event.getPlayer();
        GraveSession session = sessions.get(graveId);
        if (session == null) {
            ctx.storage().grave(graveId).thenAccept(record -> {
                if (record == null) {
                    Bukkit.getScheduler().runTask(ctx.plugin(), () -> {
                        if (block.getType() == Material.PLAYER_HEAD || block.getType() == Material.CHEST) {
                            block.setType(Material.AIR);
                        }
                    });
                    return;
                }
                Bukkit.getScheduler().runTask(ctx.plugin(), () -> {
                    GraveSession synthetic = new GraveSession(record, block.getLocation(), List.of());
                    sessions.put(graveId, synthetic);
                    event.setCancelled(true);
                    handleGraveInteract(player, block, graveId);
                });
            });
            event.setCancelled(true);
            return;
        }
        event.setCancelled(true);
        handleGraveInteract(player, block, graveId);
    }

    private void handleGraveInteract(Player player, Block block, UUID graveId) {
        GraveSession session = sessions.get(graveId);
        if (session == null) {
            return;
        }
        GraveRecord record = session.record();
        long now = System.currentTimeMillis();
        boolean owner = record.ownerUuid().equals(player.getUniqueId());
        if (antiTheft && !owner && record.isProtected(now)) {
            player.sendMessage(ctx.i18n().msg("grave.protected",
                    I18nImpl.placeholder("player", record.ownerName())));
            return;
        }
        if (record.claimed()) {
            player.sendMessage(ctx.i18n().msg("grave.already-claimed"));
            return;
        }
        claim(player, session);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getClickedBlock() == null) {
            return;
        }
        UUID graveId = graveIdAt(event.getClickedBlock());
        if (graveId != null) {
            event.setCancelled(true);
            handleGraveInteract(event.getPlayer(), event.getClickedBlock(), graveId);
        }
    }

    @EventHandler
    public void onExplodeEntity(EntityExplodeEvent event) {
        event.blockList().removeIf(this::isGraveBlock);
    }

    @EventHandler
    public void onExplodeBlock(BlockExplodeEvent event) {
        event.blockList().removeIf(this::isGraveBlock);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFromTo(BlockFromToEvent event) {
        if (isGraveBlock(event.getToBlock()) || isGraveBlock(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        for (Block block : event.getBlocks()) {
            if (isGraveBlock(block)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        for (Block block : event.getBlocks()) {
            if (isGraveBlock(block)) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent event) {
        if (isGraveBlock(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        if (!deathCompass) {
            return;
        }
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        GraveSession latest = null;
        for (GraveSession session : sessions.values()) {
            if (session.record().ownerUuid().equals(uuid) && !session.record().claimed()) {
                if (latest == null || session.record().createdAt() > latest.record().createdAt()) {
                    latest = session;
                }
            }
        }
        if (latest == null) {
            return;
        }
        ItemStack compass = new ItemStack(Material.COMPASS);
        CompassMeta meta = (CompassMeta) compass.getItemMeta();
        meta.displayName(Component.text("Grave of " + player.getName()));
        meta.getPersistentDataContainer().set(compassKey, PersistentDataType.STRING,
                latest.record().id().toString());
        compass.setItemMeta(meta);
        player.getInventory().addItem(compass);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCompassUse(PlayerInteractEvent event) {
        ItemStack item = event.getItem();
        if (item == null || item.getType() != Material.COMPASS || !(item.getItemMeta() instanceof CompassMeta meta)) {
            return;
        }
        String id = meta.getPersistentDataContainer().get(compassKey, PersistentDataType.STRING);
        if (id == null) {
            return;
        }
        UUID graveId;
        try {
            graveId = UUID.fromString(id);
        } catch (IllegalArgumentException e) {
            return;
        }
        GraveSession session = sessions.get(graveId);
        if (session == null) {
            ctx.storage().grave(graveId).thenAccept(record -> {
                if (record != null) {
                    Bukkit.getScheduler().runTask(ctx.plugin(), () -> {
                        GraveSession synthetic = new GraveSession(record,
                                new Location(Bukkit.getWorld(record.world()), record.x(), record.y(),
                                        record.z()), List.of());
                        sessions.put(graveId, synthetic);
                        teleportToGrave(event.getPlayer(), synthetic);
                    });
                }
            });
            return;
        }
        teleportToGrave(event.getPlayer(), session);
    }

    private void teleportToGrave(Player player, GraveSession session) {
        GraveRecord record = session.record();
        World world = Bukkit.getWorld(record.world());
        if (world == null) {
            player.sendMessage(ctx.i18n().msg("grave.world-missing"));
            return;
        }
        player.teleport(new Location(world, record.x(), record.y() + 1, record.z(),
                record.yaw(), record.pitch()));
        player.sendMessage(ctx.i18n().msg("grave.teleported"));
    }

    public void loadSession(GraveRecord record) {
        World world = Bukkit.getWorld(record.world());
        if (world == null) {
            return;
        }
        Location loc = new Location(world, record.x(), record.y(), record.z());
        Block block = loc.getBlock();
        if (block.getType().isAir()) {
            block.setType(playerHead ? Material.PLAYER_HEAD : Material.CHEST);
        }
        graveBlocks.put(blockKey(loc), record.id());
        List<UUID> hologramIds = hologramsEnabled ? spawnHolograms(record, loc) : List.of();
        sessions.put(record.id(), new GraveSession(record, loc, hologramIds));
    }

    public void loadAll() {
        ctx.storage().allGraves().thenAccept(graves -> Bukkit.getScheduler().runTask(ctx.plugin(), () -> {
            for (GraveRecord grave : graves) {
                loadSession(grave);
            }
        }));
    }
}
