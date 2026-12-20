package com.shanbase.adminutilz.paper;

import com.shanbase.adminutilz.api.AdminModule;
import com.shanbase.adminutilz.core.AdminUtilzCore;
import com.shanbase.adminutilz.modules.combat.CombatModule;
import com.shanbase.adminutilz.modules.graves.GravesModule;
import com.shanbase.adminutilz.modules.panic.PanicModule;
import com.shanbase.adminutilz.modules.security.SecurityModule;
import com.shanbase.adminutilz.modules.staffaccount.StaffAccountModule;
import com.shanbase.adminutilz.modules.staffsuite.StaffSuiteModule;
import com.shanbase.adminutilz.modules.utilities.UtilitiesModule;
import com.shanbase.adminutilz.paper.commands.AdminuCommands;
import com.shanbase.adminutilz.paper.gui.GuiEngine;
import com.shanbase.adminutilz.paper.integrations.LuckPermsRankProvider;
import com.shanbase.adminutilz.paper.integrations.PlaceholderApiHook;
import com.shanbase.adminutilz.paper.integrations.VaultEconomyProvider;
import com.shanbase.adminutilz.paper.integrations.WorldGuardRegionProvider;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

public class AdminUtilzPlugin extends JavaPlugin {
    private AdminUtilzCore core;
    private GuiEngine gui;
    private SpectateManager spectate;
    private UpdateChecker updateChecker;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveResource("messages.yml", false);
        for (String module : List.of("staff-account", "staff-suite", "security", "panic", "combat", "graves", "utilities")) {
            if (!new java.io.File(getDataFolder(), "modules/" + module + ".yml").exists()) {
                saveResource("modules/" + module + ".yml", false);
            }
        }
        core = new AdminUtilzCore(this);
        core.registerModules(List.of(
                new StaffAccountModule(),
                new StaffSuiteModule(),
                new SecurityModule(),
                new PanicModule(),
                new CombatModule(),
                new GravesModule(),
                new UtilitiesModule()));
        registerIntegrations();
        registerPacketBridge();
        core.start();
        gui = new GuiEngine(this, core);
        Bukkit.getPluginManager().registerEvents(gui, this);
        core.registerIntegration(com.shanbase.adminutilz.api.integration.GraveGui.class,
                (com.shanbase.adminutilz.api.integration.GraveGui) viewer ->
                        com.shanbase.adminutilz.paper.gui.GravesGui.open(gui, viewer, 0));
        spectate = new SpectateManager(this, core);
        AdminuCommands.register(this);
        updateChecker = new UpdateChecker(this);
        updateChecker.start();
        getLogger().info("AdminUtilz enabled.");
    }

    private void registerIntegrations() {
        var cfg = getConfig();
        if (cfg.getBoolean("integrations.luckperms.enabled", false)
                && Bukkit.getPluginManager().isPluginEnabled("LuckPerms")) {
            core.registerIntegration(com.shanbase.adminutilz.api.integration.RankProvider.class,
                    new LuckPermsRankProvider());
            getLogger().info("LuckPerms integration enabled.");
        } else if (cfg.getBoolean("integrations.luckperms.enabled", false)) {
            getLogger().warning("integrations.luckperms.enabled is true but LuckPerms is not installed.");
        }
        if (cfg.getBoolean("integrations.vault.enabled", false)) {
            var provider = new VaultEconomyProvider();
            if (provider.available()) {
                core.registerIntegration(com.shanbase.adminutilz.api.integration.EconomyProvider.class, provider);
                getLogger().info("Vault integration enabled.");
            } else {
                getLogger().warning("integrations.vault.enabled is true but no Vault economy provider was found.");
            }
        }
        if (cfg.getBoolean("integrations.worldguard.enabled", false)
                && Bukkit.getPluginManager().isPluginEnabled("WorldGuard")) {
            core.registerIntegration(com.shanbase.adminutilz.api.integration.RegionProvider.class,
                    new WorldGuardRegionProvider());
            getLogger().info("WorldGuard integration enabled.");
        } else if (cfg.getBoolean("integrations.worldguard.enabled", false)) {
            getLogger().warning("integrations.worldguard.enabled is true but WorldGuard is not installed.");
        }
        if (cfg.getBoolean("integrations.placeholderapi.enabled", false)
                && Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            new PlaceholderApiHook(this, core).register();
            getLogger().info("PlaceholderAPI integration enabled.");
        } else if (cfg.getBoolean("integrations.placeholderapi.enabled", false)) {
            getLogger().warning("integrations.placeholderapi.enabled is true but PlaceholderAPI is not installed.");
        }
    }

    private void registerPacketBridge() {
        if (!getConfig().getBoolean("integrations.packetevents.enabled", false)) {
            return;
        }
        if (!Bukkit.getPluginManager().isPluginEnabled("packetevents")) {
            getLogger().warning("integrations.packetevents.enabled is true but PacketEvents is not installed.");
            return;
        }
        try {
            var bridge = new com.shanbase.adminutilz.packetevents.PacketEventsBridge();
            if (bridge.register()) {
                core.setPacketBridge(bridge);
                getLogger().info("PacketEvents integration enabled.");
            } else {
                getLogger().warning("PacketEvents bridge failed to register.");
            }
        } catch (Throwable t) {
            getLogger().warning("PacketEvents bridge failed to initialize: " + t.getMessage());
        }
    }

    @Override
    public void onDisable() {
        if (updateChecker != null) {
            updateChecker.shutdown();
            updateChecker = null;
        }
        if (spectate != null) {
            spectate.shutdown();
            spectate = null;
        }
        if (core != null) {
            core.shutdown();
            core = null;
        }
    }

    public AdminUtilzCore core() {
        return core;
    }

    public GuiEngine gui() {
        return gui;
    }

    public SpectateManager spectate() {
        return spectate;
    }

    public AdminModule module(String id) {
        return core == null ? null : core.moduleRegistry().get(id);
    }

    public boolean dispatch(org.bukkit.command.CommandSender sender, String[] args) {
        return core.commands().dispatch(sender, args);
    }
}
