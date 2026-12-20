package com.shanbase.adminutilz.core;

import com.shanbase.adminutilz.api.AdminContext;
import com.shanbase.adminutilz.api.AdminModule;
import com.shanbase.adminutilz.api.I18n;
import com.shanbase.adminutilz.api.PacketBridge;
import com.shanbase.adminutilz.api.command.AdminCommand;
import com.shanbase.adminutilz.api.storage.StorageProvider;
import com.shanbase.adminutilz.api.util.AsyncExecutor;
import com.shanbase.adminutilz.core.storage.StorageFactory;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

public class AdminUtilzCore implements AdminContext {
    private final JavaPlugin plugin;
    private final Logger logger;
    private final ModuleRegistryImpl modules = new ModuleRegistryImpl();
    private final CommandRegistry commands = new CommandRegistry();
    private final Map<String, YamlConfiguration> moduleConfigs = new ConcurrentHashMap<>();
    private final Map<Class<?>, Object> integrations = new ConcurrentHashMap<>();

    private I18nImpl i18n;
    private AsyncExecutorImpl.BoundedAsyncExecutor async;
    private StorageProvider storage;
    private PacketBridge packets = PacketBridge.NOOP;
    private volatile boolean started;
    private volatile boolean shuttingDown;

    public AdminUtilzCore(JavaPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
    }

    public void registerModule(AdminModule module) {
        modules.register(module);
    }

    public void registerModules(List<AdminModule> moduleList) {
        moduleList.forEach(modules::register);
    }

    public CommandRegistry commands() {
        return commands;
    }

    public ModuleRegistryImpl moduleRegistry() {
        return modules;
    }

    public void setPacketBridge(PacketBridge bridge) {
        this.packets = bridge == null ? PacketBridge.NOOP : bridge;
    }

    public void registerIntegration(Class<?> type, Object instance) {
        integrations.put(type, instance);
    }

    @Override
    public JavaPlugin plugin() {
        return plugin;
    }

    @Override
    public Logger logger() {
        return logger;
    }

    @Override
    public FileConfiguration config() {
        return plugin.getConfig();
    }

    @Override
    public File dataFolder() {
        return plugin.getDataFolder();
    }

    @Override
    public I18n i18n() {
        return i18n;
    }

    public I18nImpl i18nImpl() {
        return i18n;
    }

    @Override
    public StorageProvider storage() {
        return storage;
    }

    @Override
    public AsyncExecutor async() {
        return async;
    }

    @Override
    public PacketBridge packets() {
        return packets;
    }

    @Override
    public void registerListener(Listener listener) {
        Bukkit.getPluginManager().registerEvents(listener, plugin);
    }

    @Override
    public void registerCommand(AdminCommand command) {
        commands.register(command);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T integration(Class<T> type) {
        return (T) integrations.get(type);
    }

    public void start() {
        if (started) {
            return;
        }
        started = true;
        i18n = new I18nImpl();
        File messagesFile = new File(plugin.getDataFolder(), "messages.yml");
        if (!messagesFile.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        i18n.load(messagesFile);
        async = AsyncExecutorImpl.create(config().getInt("async.threads", 4));
        storage = StorageFactory.create(config().getConfigurationSection("storage"),
                plugin.getDataFolder(), async, logger);
        storage.init().whenComplete((v, t) -> {
            if (t != null) {
                logger.log(Level.SEVERE, "Storage initialization failed", t);
                Bukkit.getScheduler().runTask(plugin, () -> enableConfiguredModules());
                return;
            }
            Bukkit.getScheduler().runTask(plugin, this::enableConfiguredModules);
        });
    }

    public void enableConfiguredModules() {
        if (shuttingDown) {
            return;
        }
        for (AdminModule module : modules.modules()) {
            if (moduleEnabled(module.id())) {
                enableModule(module.id());
            } else {
                logger.info("Module '" + module.id() + "' is disabled in config.");
            }
        }
    }

    public boolean enableModule(String id) {
        AdminModule module = modules.get(id);
        if (module == null || modules.isEnabled(id)) {
            return false;
        }
        try {
            module.onEnable(this);
            modules.setEnabled(id, true);
            return true;
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Failed to enable module '" + id + "'", e);
            return false;
        }
    }

    public boolean disableModule(String id) {
        AdminModule module = modules.get(id);
        if (module == null || !modules.isEnabled(id)) {
            return false;
        }
        try {
            module.onDisable();
        } catch (Exception e) {
            logger.log(Level.WARNING, "Error disabling module '" + id + "'", e);
        }
        modules.setEnabled(id, false);
        return true;
    }

    public void reload() {
        plugin.reloadConfig();
        i18n.reload(new File(plugin.getDataFolder(), "messages.yml"));
        for (AdminModule module : new ArrayList<>(modules.enabledModules())) {
            disableModule(module.id());
        }
        for (AdminModule module : modules.modules()) {
            moduleConfigs.remove(module.id());
        }
        enableConfiguredModules();
    }

    public void shutdown() {
        shuttingDown = true;
        for (AdminModule module : new ArrayList<>(modules.enabledModules())) {
            disableModule(module.id());
        }
        if (storage != null) {
            try {
                storage.close().get();
            } catch (Exception e) {
                logger.log(Level.WARNING, "Storage close failed", e);
            }
        }
        if (async != null) {
            async.shutdown();
            try {
                async.awaitTermination(5, java.util.concurrent.TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @Override
    public boolean moduleEnabled(String moduleId) {
        return config().getBoolean("modules." + moduleId + ".enabled", false);
    }

    public void setModuleEnabled(String moduleId, boolean enabled) {
        plugin.getConfig().set("modules." + moduleId + ".enabled", enabled);
        plugin.saveConfig();
        if (enabled) {
            enableModule(moduleId);
        } else {
            disableModule(moduleId);
        }
    }

    @Override
    public YamlConfiguration moduleConfig(String moduleId) {
        return moduleConfigs.computeIfAbsent(moduleId, id -> {
            File file = new File(plugin.getDataFolder(), "modules" + File.separator + id + ".yml");
            String resource = "modules/" + id + ".yml";
            if (!file.exists()) {
                file.getParentFile().mkdirs();
                try {
                    plugin.saveResource(resource, false);
                } catch (IllegalArgumentException e) {
                    try {
                        YamlConfiguration created = new YamlConfiguration();
                        created.save(file);
                    } catch (Exception ex) {
                        logger.log(Level.WARNING, "Could not create module config " + id, ex);
                    }
                    return YamlConfiguration.loadConfiguration(file);
                }
            }
            return YamlConfiguration.loadConfiguration(file);
        });
    }

    @Override
    public void saveModuleConfig(String moduleId) {
        YamlConfiguration cfg = moduleConfigs.get(moduleId);
        if (cfg == null) {
            return;
        }
        File file = new File(plugin.getDataFolder(), "modules" + File.separator + moduleId + ".yml");
        try {
            cfg.save(file);
        } catch (Exception e) {
            logger.log(Level.WARNING, "Could not save module config " + moduleId, e);
        }
    }
}
