package com.shanbase.adminutilz.api.event;

import org.bukkit.command.CommandSender;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

public class ModuleToggleEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final String moduleId;
    private final boolean enabled;
    private final CommandSender actor;

    public ModuleToggleEvent(String moduleId, boolean enabled, CommandSender actor) {
        this.moduleId = moduleId;
        this.enabled = enabled;
        this.actor = actor;
    }

    public String getModuleId() {
        return moduleId;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public CommandSender getActor() {
        return actor;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
