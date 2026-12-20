package com.shanbase.adminutilz.api.model;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;

public class StaffData {
    private boolean staffMode;
    private String exitWorld;
    private double exitX;
    private double exitY;
    private double exitZ;
    private float exitYaw;
    private float exitPitch;
    private String exitGameMode;
    private String lastLocationWorld;
    private double lastLocationX;
    private double lastLocationY;
    private double lastLocationZ;
    private float lastLocationYaw;
    private float lastLocationPitch;
    private long lastLocationTime;
    private String lastDeathWorld;
    private double lastDeathX;
    private double lastDeathY;
    private double lastDeathZ;
    private float lastDeathYaw;
    private float lastDeathPitch;
    private final Set<String> exemptCommands = new HashSet<>();

    public boolean isStaffMode() {
        return staffMode;
    }

    public void setStaffMode(boolean staffMode) {
        this.staffMode = staffMode;
    }

    public Location exitLocation(World world) {
        if (exitWorld == null || world == null || !exitWorld.equals(world.getName())) {
            return null;
        }
        return new Location(world, exitX, exitY, exitZ, exitYaw, exitPitch);
    }

    public void setExitLocation(Location location, GameMode gameMode) {
        if (location == null || location.getWorld() == null) {
            return;
        }
        this.exitWorld = location.getWorld().getName();
        this.exitX = location.getX();
        this.exitY = location.getY();
        this.exitZ = location.getZ();
        this.exitYaw = location.getYaw();
        this.exitPitch = location.getPitch();
        this.exitGameMode = gameMode == null ? null : gameMode.name();
    }

    public GameMode exitGameMode() {
        if (exitGameMode == null) {
            return null;
        }
        try {
            return GameMode.valueOf(exitGameMode);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public void setExitGameMode(GameMode gameMode) {
        this.exitGameMode = gameMode == null ? null : gameMode.name();
    }

    public Location lastLocation(World world) {
        if (lastLocationWorld == null || world == null || !lastLocationWorld.equals(world.getName())) {
            return null;
        }
        return new Location(world, lastLocationX, lastLocationY, lastLocationZ,
                lastLocationYaw, lastLocationPitch);
    }

    public void setLastLocation(Location location) {
        if (location == null || location.getWorld() == null) {
            return;
        }
        this.lastLocationWorld = location.getWorld().getName();
        this.lastLocationX = location.getX();
        this.lastLocationY = location.getY();
        this.lastLocationZ = location.getZ();
        this.lastLocationYaw = location.getYaw();
        this.lastLocationPitch = location.getPitch();
        this.lastLocationTime = System.currentTimeMillis();
    }

    public long lastLocationTime() {
        return lastLocationTime;
    }

    public Location lastDeathLocation(World world) {
        if (lastDeathWorld == null || world == null || !lastDeathWorld.equals(world.getName())) {
            return null;
        }
        return new Location(world, lastDeathX, lastDeathY, lastDeathZ, lastDeathYaw, lastDeathPitch);
    }

    public void setLastDeathLocation(Location location) {
        if (location == null || location.getWorld() == null) {
            return;
        }
        this.lastDeathWorld = location.getWorld().getName();
        this.lastDeathX = location.getX();
        this.lastDeathY = location.getY();
        this.lastDeathZ = location.getZ();
        this.lastDeathYaw = location.getYaw();
        this.lastDeathPitch = location.getPitch();
    }

    public Set<String> exemptCommands() {
        return exemptCommands;
    }

    public String exitWorldName() {
        return exitWorld;
    }

    public String lastLocationWorldName() {
        return lastLocationWorld;
    }

    public String lastDeathWorldName() {
        return lastDeathWorld;
    }

    public Location exitLocationResolved() {
        return exitLocation(org.bukkit.Bukkit.getWorld(exitWorld));
    }

    public Location lastLocationResolved() {
        return lastLocation(org.bukkit.Bukkit.getWorld(lastLocationWorld));
    }

    public Location lastDeathLocationResolved() {
        return lastDeathLocation(org.bukkit.Bukkit.getWorld(lastDeathWorld));
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("staff-mode", staffMode);
        map.put("exit", locationMap(exitWorld, exitX, exitY, exitZ, exitYaw, exitPitch));
        map.put("exit-gamemode", exitGameMode);
        map.put("last-location", locationMap(lastLocationWorld, lastLocationX, lastLocationY,
                lastLocationZ, lastLocationYaw, lastLocationPitch));
        map.put("last-location-time", lastLocationTime);
        map.put("last-death", locationMap(lastDeathWorld, lastDeathX, lastDeathY,
                lastDeathZ, lastDeathYaw, lastDeathPitch));
        map.put("exempt-commands", new ArrayList<>(exemptCommands));
        return map;
    }

    public static StaffData fromMap(Map<?, ?> map) {
        StaffData data = new StaffData();
        if (map == null) {
            return data;
        }
        data.staffMode = bool(map.get("staff-mode"));
        applyLocation(map.get("exit"), loc -> {
            data.exitWorld = str(loc.get("world"));
            data.exitX = dbl(loc.get("x"));
            data.exitY = dbl(loc.get("y"));
            data.exitZ = dbl(loc.get("z"));
            data.exitYaw = (float) dbl(loc.get("yaw"));
            data.exitPitch = (float) dbl(loc.get("pitch"));
        });
        data.exitGameMode = str(map.get("exit-gamemode"));
        applyLocation(map.get("last-location"), loc -> {
            data.lastLocationWorld = str(loc.get("world"));
            data.lastLocationX = dbl(loc.get("x"));
            data.lastLocationY = dbl(loc.get("y"));
            data.lastLocationZ = dbl(loc.get("z"));
            data.lastLocationYaw = (float) dbl(loc.get("yaw"));
            data.lastLocationPitch = (float) dbl(loc.get("pitch"));
        });
        data.lastLocationTime = (long) dbl(map.get("last-location-time"));
        applyLocation(map.get("last-death"), loc -> {
            data.lastDeathWorld = str(loc.get("world"));
            data.lastDeathX = dbl(loc.get("x"));
            data.lastDeathY = dbl(loc.get("y"));
            data.lastDeathZ = dbl(loc.get("z"));
            data.lastDeathYaw = (float) dbl(loc.get("yaw"));
            data.lastDeathPitch = (float) dbl(loc.get("pitch"));
        });
        Object exempt = map.get("exempt-commands");
        if (exempt instanceof List<?> list) {
            for (Object o : list) {
                data.exemptCommands.add(String.valueOf(o).toLowerCase());
            }
        }
        return data;
    }

    private interface LocationConsumer {
        void accept(Map<String, Object> loc);
    }

    private static void applyLocation(Object raw, LocationConsumer consumer) {
        if (raw instanceof Map<?, ?> map) {
            Map<String, Object> typed = new LinkedHashMap<>();
            map.forEach((k, v) -> typed.put(String.valueOf(k), v));
            consumer.accept(typed);
        }
    }

    private static Map<String, Object> locationMap(String world, double x, double y, double z,
                                                   float yaw, float pitch) {
        Map<String, Object> map = new LinkedHashMap<>();
        if (world != null) {
            map.put("world", world);
            map.put("x", x);
            map.put("y", y);
            map.put("z", z);
            map.put("yaw", (double) yaw);
            map.put("pitch", (double) pitch);
        }
        return map;
    }

    private static boolean bool(Object value) {
        if (value instanceof Boolean b) {
            return b;
        }
        return value != null && Boolean.parseBoolean(String.valueOf(value));
    }

    private static double dbl(Object value) {
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        if (value == null) {
            return 0.0;
        }
        try {
            return Double.parseDouble(String.valueOf(value));
        } catch (NumberFormatException e) {
            return 0.0;
        }
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
