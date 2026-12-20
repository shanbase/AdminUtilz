package com.shanbase.adminutilz.paper.integrations;

import com.shanbase.adminutilz.api.integration.RegionProvider;
import com.sk89q.worldedit.bukkit.BukkitAdapter;
import com.sk89q.worldguard.WorldGuard;
import com.sk89q.worldguard.protection.ApplicableRegionSet;
import com.sk89q.worldguard.protection.flags.Flags;
import com.sk89q.worldguard.protection.flags.StateFlag;
import com.sk89q.worldguard.protection.regions.ProtectedRegion;
import org.bukkit.Location;

public class WorldGuardRegionProvider implements RegionProvider {
    private final StateFlag pvpFlag;

    public WorldGuardRegionProvider() {
        this.pvpFlag = Flags.PVP;
    }

    @Override
    public boolean available() {
        try {
            return WorldGuard.getInstance() != null;
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public boolean isInSafeZone(Location location) {
        if (!available() || location.getWorld() == null) {
            return false;
        }
        try {
            var container = WorldGuard.getInstance().getPlatform().getRegionContainer();
            var world = BukkitAdapter.adapt(location.getWorld());
            var manager = container.get(world);
            if (manager == null) {
                return false;
            }
            ApplicableRegionSet regions = manager.getApplicableRegions(
                    com.sk89q.worldedit.math.BlockVector3.at(
                            location.getBlockX(), location.getBlockY(), location.getBlockZ()));
            if (regions == null) {
                return false;
            }
            for (ProtectedRegion region : regions.getRegions()) {
                StateFlag.State state = region.getFlag(pvpFlag);
                if (state == StateFlag.State.DENY) {
                    return true;
                }
            }
            return false;
        } catch (Throwable t) {
            return false;
        }
    }
}
