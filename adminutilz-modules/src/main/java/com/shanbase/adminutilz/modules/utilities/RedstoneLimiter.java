package com.shanbase.adminutilz.modules.utilities;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockRedstoneEvent;

public class RedstoneLimiter implements Listener {
    private final Map<String, Long> lastTrigger = new ConcurrentHashMap<>();
    private long cooldownMillis = 100L;
    private boolean cancelExcess = true;

    public RedstoneLimiter(YamlConfiguration cfg) {
        cooldownMillis = cfg.getLong("redstone-limiter.cooldown-ms", 100L);
        cancelExcess = cfg.getBoolean("redstone-limiter.cancel-excess", true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onRedstone(BlockRedstoneEvent event) {
        String key = event.getBlock().getWorld().getName() + ":" + event.getBlock().getX() + ":"
                + event.getBlock().getY() + ":" + event.getBlock().getZ();
        long now = System.currentTimeMillis();
        Long last = lastTrigger.get(key);
        if (last != null && now - last < cooldownMillis) {
            if (cancelExcess) {
                event.setNewCurrent(event.getOldCurrent());
            }
            return;
        }
        lastTrigger.put(key, now);
        if (lastTrigger.size() > 10000) {
            lastTrigger.entrySet().removeIf(e -> now - e.getValue() > 60000);
        }
    }
}
