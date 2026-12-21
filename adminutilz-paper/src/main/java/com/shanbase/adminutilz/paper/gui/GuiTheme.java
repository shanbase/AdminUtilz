package com.shanbase.adminutilz.paper.gui;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;

/**
 * Visual themes for each GUI type.  Every menu picks a theme so the whole
 * plugin reads as one cohesive product instead of a collection of random
 * grey-glass inventories.
 */
public enum GuiTheme {
    /** Main hub - premium, gold & aqua. */
    MAIN(
            NamedTextColor.YELLOW, NamedTextColor.AQUA, NamedTextColor.GREEN,
            NamedTextColor.RED, NamedTextColor.GOLD, NamedTextColor.GRAY,
            Material.LIGHT_BLUE_STAINED_GLASS_PANE, Material.GOLD_BLOCK),

    /** Server management - technical, redstone & red. */
    SERVER(
            NamedTextColor.YELLOW, NamedTextColor.AQUA, NamedTextColor.GREEN,
            NamedTextColor.RED, NamedTextColor.GOLD, NamedTextColor.GRAY,
            Material.RED_STAINED_GLASS_PANE, Material.REDSTONE_BLOCK),

    /** Player list - aqua & blue, player-focused. */
    PLAYERS(
            NamedTextColor.AQUA, NamedTextColor.BLUE, NamedTextColor.GREEN,
            NamedTextColor.RED, NamedTextColor.GOLD, NamedTextColor.GRAY,
            Material.LIGHT_BLUE_STAINED_GLASS_PANE, Material.PLAYER_HEAD),

    /** Staff panel - dark & authoritative, void purple & black. */
    STAFF(
            NamedTextColor.DARK_PURPLE, NamedTextColor.AQUA, NamedTextColor.GREEN,
            NamedTextColor.RED, NamedTextColor.GOLD, NamedTextColor.DARK_GRAY,
            Material.BLACK_STAINED_GLASS_PANE, Material.OBSIDIAN),

    /** Graves - spooky, bone & obsidian. */
    GRAVES(
            NamedTextColor.YELLOW, NamedTextColor.GRAY, NamedTextColor.GREEN,
            NamedTextColor.RED, NamedTextColor.GOLD, NamedTextColor.DARK_GRAY,
            Material.BONE_BLOCK == null ? Material.BLACK_STAINED_GLASS_PANE : Material.BONE_BLOCK,
            Material.OBSIDIAN),

    /** Action submenus - orange & gold, energetic. */
    ACTIONS(
            NamedTextColor.GOLD, NamedTextColor.AQUA, NamedTextColor.GREEN,
            NamedTextColor.RED, NamedTextColor.DARK_RED, NamedTextColor.GRAY,
            Material.ORANGE_STAINED_GLASS_PANE, Material.TNT),

    /** Confirmation dialogs - red/green binary choice. */
    CONFIRM(
            NamedTextColor.YELLOW, NamedTextColor.GREEN, NamedTextColor.GREEN,
            NamedTextColor.RED, NamedTextColor.GOLD, NamedTextColor.GRAY,
            Material.LIGHT_BLUE_STAINED_GLASS_PANE, Material.BARRIER);

    public final NamedTextColor title;
    public final NamedTextColor primary;
    public final NamedTextColor success;
    public final NamedTextColor danger;
    public final NamedTextColor warning;
    public final NamedTextColor muted;
    public final Material borderMaterial;
    public final Material accentBlock;

    GuiTheme(NamedTextColor title, NamedTextColor primary, NamedTextColor success,
             NamedTextColor danger, NamedTextColor warning, NamedTextColor muted,
             Material borderMaterial, Material accentBlock) {
        this.title = title;
        this.primary = primary;
        this.success = success;
        this.danger = danger;
        this.warning = warning;
        this.muted = muted;
        this.borderMaterial = borderMaterial;
        this.accentBlock = accentBlock;
    }
}
