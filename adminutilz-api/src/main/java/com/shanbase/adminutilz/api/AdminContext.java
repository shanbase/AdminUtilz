package com.shanbase.adminutilz.api;

import com.shanbase.adminutilz.api.command.AdminCommand;
import com.shanbase.adminutilz.api.storage.StorageProvider;
import com.shanbase.adminutilz.api.util.AsyncExecutor;
import java.io.File;
import java.util.logging.Logger;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

public interface AdminContext {
    JavaPlugin plugin();

    Logger logger();

    FileConfiguration config();

    File dataFolder();

    I18n i18n();

    StorageProvider storage();

    AsyncExecutor async();

    PacketBridge packets();

    void registerListener(Listener listener);

    void registerCommand(AdminCommand command);

    void saveModuleConfig(String moduleId);

    YamlConfiguration moduleConfig(String moduleId);

    boolean moduleEnabled(String moduleId);

    <T> T integration(Class<T> type);

    void registerIntegration(Class<?> type, Object instance);
}
