package com.shanbase.adminutilz.api.integration;

import org.bukkit.Location;

public interface RegionProvider {
    boolean available();

    boolean isInSafeZone(Location location);
}
