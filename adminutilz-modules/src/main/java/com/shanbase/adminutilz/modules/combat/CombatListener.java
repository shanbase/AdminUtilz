package com.shanbase.adminutilz.modules.combat;

import com.shanbase.adminutilz.api.integration.CombatTagQuery;
import com.shanbase.adminutilz.api.integration.RegionProvider;
import com.shanbase.adminutilz.api.integration.StaffModeQuery;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityResurrectEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.projectiles.ProjectileSource;

public class CombatListener implements Listener {
    private final CombatModule module;
    private final CombatTagManager tags;

    private long tagDurationMs = 15_000;
    private boolean tagOnDamage = true;
    private boolean blockEnderPearls = true;
    private boolean blockChorusFruit = true;
    private boolean blockCommands = true;
    private boolean blockFlight = true;
    private boolean blockElytra = true;
    private boolean blockInventory = true;
    private boolean blockWorldChange = true;
    private boolean blockTeleports = true;
    private boolean blockGoldenApples = true;
    private boolean blockTotems = true;
    private boolean sustainOnlyInCombat = true;
    private boolean healthObfuscation;
    private boolean gracePeriod;
    private long graceMillis = 600_000;
    private boolean safeZones;
    private boolean postCombatCooldown;
    private long cooldownMillis = 10_000;
    private List<String> commandWhitelist = List.of("msg", "r", "reply", "team", "ignore");
    private Set<Material> goldenAppleMaterials = Set.of(Material.GOLDEN_APPLE,
            Material.ENCHANTED_GOLDEN_APPLE);
    private final Map<UUID, Long> graceUntil = new ConcurrentHashMap<>();
    private final Set<UUID> loggerNpcs = ConcurrentHashMap.newKeySet();

    public CombatListener(CombatModule module, CombatTagManager tags) {
        this.module = module;
        this.tags = tags;
    }

    public void loadConfig(org.bukkit.configuration.file.YamlConfiguration cfg) {
        tagDurationMs = cfg.getLong("combat-tag.duration-seconds", 15) * 1000L;
        tagOnDamage = cfg.getBoolean("combat-tag.tag-on-damage", true);
        blockEnderPearls = cfg.getBoolean("combat-tag.block-enderpearls", true);
        blockChorusFruit = cfg.getBoolean("combat-tag.block-chorusfruit", true);
        blockCommands = cfg.getBoolean("combat-tag.block-commands", true);
        blockFlight = cfg.getBoolean("combat-tag.block-flight", true);
        blockElytra = cfg.getBoolean("combat-tag.block-elytra", true);
        blockInventory = cfg.getBoolean("combat-tag.block-inventory", true);
        blockWorldChange = cfg.getBoolean("combat-tag.block-worldchange", true);
        blockTeleports = cfg.getBoolean("combat-tag.block-teleports", true);
        blockGoldenApples = cfg.getBoolean("anti-sustain.golden-apples", true);
        blockTotems = cfg.getBoolean("anti-sustain.totems", true);
        sustainOnlyInCombat = cfg.getBoolean("anti-sustain.only-in-combat", true);
        healthObfuscation = cfg.getBoolean("anti-sustain.health-obfuscation", false);
        gracePeriod = cfg.getBoolean("grace-period.enabled", true);
        graceMillis = cfg.getLong("grace-period.duration-seconds", 600) * 1000L;
        safeZones = cfg.getBoolean("safe-zones.enabled", false);
        postCombatCooldown = cfg.getBoolean("post-combat-cooldown.enabled", false);
        cooldownMillis = cfg.getLong("post-combat-cooldown.seconds", 10) * 1000L;
        commandWhitelist = cfg.getStringList("combat-tag.command-whitelist");
        if (commandWhitelist.isEmpty()) {
            commandWhitelist = List.of("msg", "r", "reply", "team", "ignore");
        }
    }

    public long tagDurationMs() {
        return tagDurationMs;
    }

    public long cooldownMillis() {
        return cooldownMillis;
    }

    public boolean postCombatCooldown() {
        return postCombatCooldown;
    }

    public boolean healthObfuscation() {
        return healthObfuscation;
    }

    public void applyTag(Player player) {
        if (player == null) {
            return;
        }
        UUID uuid = player.getUniqueId();
        if (inGrace(uuid) || isStaff(uuid)) {
            return;
        }
        if (safeZones && inSafeZone(player)) {
            return;
        }
        boolean wasTagged = tags.isTagged(uuid);
        tags.tag(uuid, tagDurationMs);
        if (!wasTagged) {
            notifyTag(player);
        }
        if (healthObfuscation && module.context().packets().isActive()) {
            updateFakeHealth(player);
        }
    }

    private void notifyTag(Player player) {
        long seconds = Math.max(1, tagDurationMs / 1000);
        player.sendActionBar(module.context().i18n().msg("combat.tagged",
                com.shanbase.adminutilz.core.I18nImpl.placeholder("seconds", String.valueOf(seconds))));
    }

    public void updateFakeHealth(Player player) {
        double fake = Math.max(0.0, player.getHealth() - player.getAbsorptionAmount());
        module.context().packets().setFakeHealth(player, fake);
    }

    public void clearFakeHealth(Player player) {
        module.context().packets().clearFakeHealth(player);
    }

    private boolean inGrace(UUID uuid) {
        if (!gracePeriod) {
            return false;
        }
        Long until = graceUntil.get(uuid);
        if (until == null) {
            return false;
        }
        if (System.currentTimeMillis() > until) {
            graceUntil.remove(uuid);
            return false;
        }
        return true;
    }

    public void ensureGrace(Player player) {
        if (!gracePeriod) {
            return;
        }
        UUID uuid = player.getUniqueId();
        graceUntil.computeIfAbsent(uuid, k -> System.currentTimeMillis() + graceMillis);
    }

    private boolean isStaff(UUID uuid) {
        StaffModeQuery query = module.context().integration(StaffModeQuery.class);
        return query != null && query.isStaffMode(uuid);
    }

    private boolean inSafeZone(Player player) {
        RegionProvider regions = module.context().integration(RegionProvider.class);
        return regions != null && regions.available() && regions.isInSafeZone(player.getLocation());
    }

    private Player resolveAttacker(EntityDamageByEntityEvent event) {
        Entity damager = event.getDamager();
        if (damager instanceof Player player) {
            return player;
        }
        if (damager instanceof Projectile projectile) {
            ProjectileSource source = projectile.getShooter();
            if (source instanceof Player player) {
                return player;
            }
        }
        return null;
    }

    private boolean exempt(Player player, String node) {
        return player.hasPermission("adminutilz.combatlog.bypass")
                || player.hasPermission("adminutilz.combat." + node);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        ensureGrace(event.getPlayer());
        tags.clear(event.getPlayer().getUniqueId());
        graceUntil.putIfAbsent(event.getPlayer().getUniqueId(),
                System.currentTimeMillis() + graceMillis);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCombatDamage(EntityDamageByEntityEvent event) {
        if (!tagOnDamage) {
            return;
        }
        if (!(event.getEntity() instanceof Player victim)) {
            return;
        }
        Player attacker = resolveAttacker(event);
        if (attacker != null && !exempt(attacker, "commands")) {
            applyTag(attacker);
        }
        applyTag(victim);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onProjectileLaunch(ProjectileLaunchEvent event) {
        if (event.getEntity().getShooter() instanceof Player player && tags.isTagged(player.getUniqueId())) {
            Material type = player.getInventory().getItemInMainHand().getType();
            if ((type == Material.ENDER_PEARL && blockEnderPearls)
                    || (type == Material.CHORUS_FRUIT && blockChorusFruit)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        Material type = event.getItem().getType();
        Player player = event.getPlayer();
        boolean inCombat = tags.isTagged(player.getUniqueId());
        if (sustainOnlyInCombat && !inCombat) {
            return;
        }
        if (blockChorusFruit && type == Material.CHORUS_FRUIT && inCombat) {
            event.setCancelled(true);
            return;
        }
        if (blockGoldenApples && goldenAppleMaterials.contains(type)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onResurrect(EntityResurrectEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        boolean inCombat = tags.isTagged(player.getUniqueId());
        if (blockTotems && (!sustainOnlyInCombat || inCombat)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        Player player = event.getPlayer();
        if (!tags.isTagged(player.getUniqueId()) && !tags.inCooldown(player.getUniqueId())) {
            return;
        }
        String message = event.getMessage();
        if (!message.startsWith("/")) {
            return;
        }
        String command = message.substring(1).split(" ")[0].toLowerCase();
        if (commandWhitelist.contains(command) || exempt(player, "commands")) {
            return;
        }
        if (blockCommands || tags.inCooldown(player.getUniqueId())) {
            event.setCancelled(true);
            player.sendMessage(module.context().i18n().msg("combat.command-blocked"));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        if (!tags.isTagged(player.getUniqueId())) {
            return;
        }
        if (exempt(player, "teleports")) {
            return;
        }
        PlayerTeleportEvent.TeleportCause cause = event.getCause();
        if (blockWorldChange && (cause == PlayerTeleportEvent.TeleportCause.END_PORTAL
                || cause == PlayerTeleportEvent.TeleportCause.NETHER_PORTAL
                || cause == PlayerTeleportEvent.TeleportCause.END_GATEWAY)) {
            event.setCancelled(true);
            return;
        }
        if (blockTeleports) {
            event.setCancelled(true);
            player.sendMessage(module.context().i18n().msg("combat.teleport-blocked"));
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onToggleFlight(PlayerToggleFlightEvent event) {
        Player player = event.getPlayer();
        if (blockFlight && event.isFlying() && tags.isTagged(player.getUniqueId())
                && !exempt(player, "flight")) {
            event.setCancelled(true);
            player.setAllowFlight(false);
            player.setFlying(false);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onToggleGlide(EntityToggleGlideEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        if (blockElytra && event.isGliding() && tags.isTagged(player.getUniqueId())
                && !exempt(player, "elytra")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        if (blockInventory && tags.isTagged(player.getUniqueId()) && !exempt(player, "inventory")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent event) {
        if (tags.isTagged(event.getPlayer().getUniqueId()) && !exempt(event.getPlayer(), "inventory")) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        if (tags.isTagged(uuid)) {
            module.onCombatLogout(player);
        }
        tags.clear(uuid);
        graceUntil.remove(uuid);
        clearFakeHealth(player);
    }

    public void tick() {
        long now = System.currentTimeMillis();
        for (UUID uuid : new ArrayList<>(tags.taggedPlayers())) {
            Player player = Bukkit.getPlayer(uuid);
            if (player == null) {
                tags.untag(uuid);
                continue;
            }
            if (healthObfuscation) {
                updateFakeHealth(player);
            }
        }
    }

    public CombatTagManager tags() {
        return tags;
    }

    public boolean isTagged(UUID uuid) {
        return tags.isTagged(uuid);
    }
}
