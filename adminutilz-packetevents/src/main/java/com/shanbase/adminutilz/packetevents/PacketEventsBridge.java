package com.shanbase.adminutilz.packetevents;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.player.User;
import com.github.retrooper.packetevents.protocol.player.UserProfile;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityHeadLook;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRelativeMove;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRelativeMoveAndRotation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRotation;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntitySoundEffect;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoRemove;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerPlayerInfoUpdate;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSoundEffect;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerUpdateHealth;
import com.shanbase.adminutilz.api.PacketBridge;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public class PacketEventsBridge implements PacketBridge {
    private final PacketBridge.HiddenTracker tracker = new PacketBridge.HiddenTracker();
    private final Map<UUID, Double> fakeHealth = new ConcurrentHashMap<>();
    private final Map<UUID, Set<String>> suppressedSounds = new ConcurrentHashMap<>();
    private final Map<Integer, UUID> entityIndex = new ConcurrentHashMap<>();
    private volatile PacketListenerAbstract listener;
    private volatile boolean active;

    public boolean register() {
        if (active) {
            return true;
        }
        try {
            if (PacketEvents.getAPI() == null || !PacketEvents.getAPI().isLoaded()) {
                return false;
            }
            rebuildEntityIndex();
            listener = new PacketListenerAbstract(PacketListenerPriority.HIGH) {
                @Override
                public void onPacketSend(PacketSendEvent event) {
                    handle(event);
                }
            };
            PacketEvents.getAPI().getEventManager().registerListener(listener);
            active = true;
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public void unregister() {
        active = false;
        if (listener != null) {
            try {
                PacketEvents.getAPI().getEventManager().unregisterListener(listener);
            } catch (Throwable ignored) {
            }
            listener = null;
        }
        entityIndex.clear();
        fakeHealth.clear();
        suppressedSounds.clear();
    }

    @Override
    public boolean isActive() {
        return active;
    }

    public void rebuildEntityIndex() {
        entityIndex.clear();
        for (Player player : Bukkit.getOnlinePlayers()) {
            entityIndex.put(player.getEntityId(), player.getUniqueId());
        }
    }

    public void indexEntity(int entityId, UUID uuid) {
        entityIndex.put(entityId, uuid);
    }

    public void unindexEntity(int entityId) {
        entityIndex.remove(entityId);
    }

    private void handle(PacketSendEvent event) {
        try {
            handle0(event);
        } catch (Throwable ignored) {
        }
    }

    private void handle0(PacketSendEvent event) {
        if (event.isCancelled()) {
            return;
        }
        User user = event.getUser();
        if (user == null) {
            return;
        }
        UUID viewer = user.getUUID();
        com.github.retrooper.packetevents.protocol.packettype.PacketTypeCommon type = event.getPacketType();
        if (type == null) {
            return;
        }
        if (type == com.github.retrooper.packetevents.protocol.packettype.PacketType.Play.Server.ENTITY_TELEPORT) {
            WrapperPlayServerEntityTeleport wrapper = new WrapperPlayServerEntityTeleport(event);
            if (hideEntityPacket(viewer, wrapper.getEntityId())) {
                event.setCancelled(true);
            }
        } else if (type == com.github.retrooper.packetevents.protocol.packettype.PacketType.Play.Server.ENTITY_RELATIVE_MOVE) {
            WrapperPlayServerEntityRelativeMove wrapper = new WrapperPlayServerEntityRelativeMove(event);
            if (hideEntityPacket(viewer, wrapper.getEntityId())) {
                event.setCancelled(true);
            }
        } else if (type == com.github.retrooper.packetevents.protocol.packettype.PacketType.Play.Server.ENTITY_RELATIVE_MOVE_AND_ROTATION) {
            WrapperPlayServerEntityRelativeMoveAndRotation wrapper =
                    new WrapperPlayServerEntityRelativeMoveAndRotation(event);
            if (hideEntityPacket(viewer, wrapper.getEntityId())) {
                event.setCancelled(true);
            }
        } else if (type == com.github.retrooper.packetevents.protocol.packettype.PacketType.Play.Server.ENTITY_ROTATION) {
            WrapperPlayServerEntityRotation wrapper = new WrapperPlayServerEntityRotation(event);
            if (hideEntityPacket(viewer, wrapper.getEntityId())) {
                event.setCancelled(true);
            }
        } else if (type == com.github.retrooper.packetevents.protocol.packettype.PacketType.Play.Server.ENTITY_HEAD_LOOK) {
            WrapperPlayServerEntityHeadLook wrapper = new WrapperPlayServerEntityHeadLook(event);
            if (hideEntityPacket(viewer, wrapper.getEntityId())) {
                event.setCancelled(true);
            }
        } else if (type == com.github.retrooper.packetevents.protocol.packettype.PacketType.Play.Server.UPDATE_HEALTH) {
            Double fake = fakeHealth.get(viewer);
            if (fake != null) {
                WrapperPlayServerUpdateHealth wrapper = new WrapperPlayServerUpdateHealth(event);
                wrapper.setHealth(fake.floatValue());
            }
        } else if (type == com.github.retrooper.packetevents.protocol.packettype.PacketType.Play.Server.SOUND_EFFECT
                || type == com.github.retrooper.packetevents.protocol.packettype.PacketType.Play.Server.NAMED_SOUND_EFFECT) {
            WrapperPlayServerSoundEffect wrapper = new WrapperPlayServerSoundEffect(event);
            if (isSoundSuppressed0(viewer, wrapper.getSound())) {
                event.setCancelled(true);
            }
        } else if (type == com.github.retrooper.packetevents.protocol.packettype.PacketType.Play.Server.ENTITY_SOUND_EFFECT) {
            WrapperPlayServerEntitySoundEffect wrapper = new WrapperPlayServerEntitySoundEffect(event);
            if (isSoundSuppressed0(viewer, wrapper.getSound())) {
                event.setCancelled(true);
            }
        }
    }

    private boolean hideEntityPacket(UUID viewer, int entityId) {
        UUID target = entityIndex.get(entityId);
        return target != null && tracker.isHidden(viewer, target);
    }

    private boolean isSoundSuppressed0(UUID viewer, com.github.retrooper.packetevents.protocol.sound.Sound sound) {
        if (sound == null) {
            return false;
        }
        Set<String> set = suppressedSounds.get(viewer);
        if (set == null || set.isEmpty()) {
            return false;
        }
        String key = sound.getSoundId() == null ? "" : sound.getSoundId().toString();
        for (String suppressed : set) {
            if (key.endsWith(suppressed) || suppressed.endsWith(key)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void hideFromTab(UUID playerUuid) {
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (viewer.getUniqueId().equals(playerUuid)) {
                continue;
            }
            sendTo(viewer, new WrapperPlayServerPlayerInfoRemove(List.of(playerUuid)));
        }
        tracker.hideTab(playerUuid);
    }

    @Override
    public void showInTab(UUID playerUuid) {
        tracker.showTab(playerUuid);
        Player target = Bukkit.getPlayer(playerUuid);
        if (target == null) {
            return;
        }
        com.github.retrooper.packetevents.protocol.player.UserProfile profile =
                new UserProfile(playerUuid, target.getName());
        com.github.retrooper.packetevents.protocol.player.GameMode gm = gameMode(target);
        WrapperPlayServerPlayerInfoUpdate.PlayerInfo info = new WrapperPlayServerPlayerInfoUpdate.PlayerInfo(
                profile, true, target.getPing(), gm, null, null);
        WrapperPlayServerPlayerInfoUpdate wrapper = new WrapperPlayServerPlayerInfoUpdate(
                WrapperPlayServerPlayerInfoUpdate.Action.ADD_PLAYER, info);
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (!viewer.getUniqueId().equals(playerUuid)) {
                sendTo(viewer, wrapper);
            }
        }
    }

    private com.github.retrooper.packetevents.protocol.player.GameMode gameMode(Player player) {
        try {
            return com.github.retrooper.packetevents.protocol.player.GameMode.valueOf(
                    player.getGameMode().name());
        } catch (Exception e) {
            return com.github.retrooper.packetevents.protocol.player.GameMode.SURVIVAL;
        }
    }

    private void sendTo(Player player, com.github.retrooper.packetevents.wrapper.PacketWrapper<?> wrapper) {
        try {
            User user = PacketEvents.getAPI().getPlayerManager().getUser(player);
            if (user != null) {
                user.sendPacket(wrapper);
            }
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void hidePosition(Player viewer, Player target) {
        if (viewer == null || target == null) {
            return;
        }
        tracker.hide(viewer.getUniqueId(), target.getUniqueId());
    }

    @Override
    public void showPosition(Player viewer, Player target) {
        if (viewer == null || target == null) {
            return;
        }
        tracker.show(viewer.getUniqueId(), target.getUniqueId());
    }

    @Override
    public void clearHiddenFor(Player viewer) {
        if (viewer != null) {
            tracker.clearFor(viewer.getUniqueId());
        }
    }

    @Override
    public void setFakeHealth(Player player, double health) {
        if (player == null) {
            return;
        }
        if (health < 0) {
            fakeHealth.remove(player.getUniqueId());
        } else {
            fakeHealth.put(player.getUniqueId(), health);
        }
    }

    @Override
    public void clearFakeHealth(Player player) {
        if (player != null) {
            fakeHealth.remove(player.getUniqueId());
        }
    }

    public void suppressSound(Player player, String soundKey) {
        if (player == null || soundKey == null) {
            return;
        }
        suppressedSounds.computeIfAbsent(player.getUniqueId(), k -> ConcurrentHashMap.newKeySet())
                .add(soundKey);
    }

    public void unsuppressSound(Player player, String soundKey) {
        if (player == null) {
            return;
        }
        Set<String> set = suppressedSounds.get(player.getUniqueId());
        if (set != null) {
            set.remove(soundKey);
            if (set.isEmpty()) {
                suppressedSounds.remove(player.getUniqueId());
            }
        }
    }

    @Override
    public boolean isSoundSuppressed(Player player, String soundKey) {
        if (player == null) {
            return false;
        }
        Set<String> set = suppressedSounds.get(player.getUniqueId());
        if (set == null) {
            return false;
        }
        for (String s : set) {
            if (s.endsWith(soundKey) || soundKey.endsWith(s)) {
                return true;
            }
        }
        return false;
    }
}
