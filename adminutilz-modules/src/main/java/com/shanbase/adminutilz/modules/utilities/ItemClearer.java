package com.shanbase.adminutilz.modules.utilities;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDropItemEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.scheduler.BukkitRunnable;

public class ItemClearer implements Listener {
    private final Set<String> excludedWorlds = ConcurrentHashMap.newKeySet();
    private final Map<String, Long> chunkLastClear = new ConcurrentHashMap<>();
    private long intervalTicks = 200L;
    private int radius = 8;
    private BukkitRunnable task;

    public ItemClearer(YamlConfiguration cfg) {
        List<String> worlds = cfg.getStringList("item-clearer.excluded-worlds");
        excludedWorlds.addAll(worlds);
        intervalTicks = cfg.getLong("item-clearer.interval-ticks", 200L);
        radius = cfg.getInt("item-clearer.radius", 8);
    }

    public void start(org.bukkit.plugin.Plugin plugin) {
        task = new BukkitRunnable() {
            @Override
            public void run() {
                clearNearby();
            }
        };
        task.runTaskTimer(plugin, intervalTicks, intervalTicks);
    }

    public void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    private void clearNearby() {
        long now = System.currentTimeMillis();
        for (org.bukkit.World world : org.bukkit.Bukkit.getWorlds()) {
            if (excludedWorlds.contains(world.getName())) {
                continue;
            }
            for (Entity entity : world.getEntities()) {
                if (!(entity instanceof Item item)) {
                    continue;
                }
                String chunkKey = world.getName() + ":" + (item.getLocation().getBlockX() >> 4) + ":"
                        + (item.getLocation().getBlockZ() >> 4);
                Long last = chunkLastClear.get(chunkKey);
                if (last != null && now - last < intervalTicks * 50L) {
                    continue;
                }
                chunkLastClear.put(chunkKey, now);
                item.remove();
            }
        }
    }

    public boolean isExcluded(String world) {
        return excludedWorlds.contains(world);
    }

    public int radius() {
        return radius;
    }
}
