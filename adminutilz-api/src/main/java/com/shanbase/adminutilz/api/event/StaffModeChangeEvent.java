package com.shanbase.adminutilz.api.event;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

public class StaffModeChangeEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final boolean entering;

    public StaffModeChangeEvent(Player player, boolean entering) {
        this.player = player;
        this.entering = entering;
    }

    public Player getPlayer() {
        return player;
    }

    public boolean isEntering() {
        return entering;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
