package com.vismp.secretplayer;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolManager;
import com.comphenix.protocol.events.PacketContainer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.logging.Level;

/**
 * ProtocolLib transport for viewer-only player-shaped phantom entities.
 *
 * <p>Requires a matching player-info profile to be installed before the spawn
 * packet. This class is intentionally opt-in until verified against a live
 * Paper 1.21.4 client: packet construction compiling is not proof that every
 * client renders the entity or its skin correctly.</p>
 */
public final class ProtocolLibPhantomPlayerTransport implements PhantomClientEntitySessionService.Transport {
    private final SecretPlayerPlugin plugin;
    private final ProtocolManager protocol;
    private final PhantomTabService tabService;
    private final Function<UUID, String> profileNameLookup;
    private final Map<ViewerEntity, UUID> phantomByEntity = new HashMap<>();

    public ProtocolLibPhantomPlayerTransport(
            SecretPlayerPlugin plugin,
            ProtocolManager protocol,
            PhantomTabService tabService,
            Function<UUID, String> profileNameLookup
    ) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.protocol = Objects.requireNonNull(protocol, "protocol");
        this.tabService = Objects.requireNonNull(tabService, "tabService");
        this.profileNameLookup = Objects.requireNonNull(profileNameLookup, "profileNameLookup");
    }

    @Override
    public synchronized void spawn(PhantomClientEntityStateRegistry.Spawn spawn) {
        Player viewer = requireViewer(spawn.viewerId());
        if (!viewer.getWorld().getKey().toString().equals(spawn.pose().worldKey())) {
            throw new IllegalStateException("Cannot spawn a phantom in a world the viewer is not currently in");
        }
        String profileName = profileNameLookup.apply(spawn.phantomId());
        if (profileName == null || profileName.isBlank()) {
            throw new IllegalStateException("No registered phantom profile for " + spawn.phantomId());
        }

        // The profile must be known to the client before the named-player spawn.
        tabService.show(viewer, profileName);
        PacketContainer packet = protocol.createPacket(PacketType.Play.Server.NAMED_ENTITY_SPAWN);
        packet.getIntegers().write(0, spawn.entityId());
        packet.getUUIDs().write(0, spawn.phantomId());
        packet.getDoubles().write(0, spawn.pose().x());
        packet.getDoubles().write(1, spawn.pose().y());
        packet.getDoubles().write(2, spawn.pose().z());
        packet.getBytes().write(0, PhantomClientEntityPose.angleToProtocolByte(spawn.pose().yaw()));
        packet.getBytes().write(1, PhantomClientEntityPose.angleToProtocolByte(spawn.pose().pitch()));
        protocol.sendServerPacket(viewer, packet);
        phantomByEntity.put(new ViewerEntity(viewer.getUniqueId(), spawn.entityId()), spawn.phantomId());
    }

    @Override
    public synchronized void update(UUID viewerId, PhantomClientEntityStateRegistry.EntityUpdate entityUpdate) {
        Player viewer = requireViewer(viewerId);
        PhantomClientEntityUpdate update = entityUpdate.update();
        if (!update.hasChanges()) return;

        if (update.teleport()) {
            if (!viewer.getWorld().getKey().toString().equals(update.pose().worldKey())) {
                destroy(viewerId, entityUpdate.entityId());
                return;
            }
            PacketContainer packet = protocol.createPacket(PacketType.Play.Server.ENTITY_TELEPORT);
            packet.getIntegers().write(0, entityUpdate.entityId());
            packet.getDoubles().write(0, update.pose().x());
            packet.getDoubles().write(1, update.pose().y());
            packet.getDoubles().write(2, update.pose().z());
            packet.getBytes().write(0, update.yaw());
            packet.getBytes().write(1, update.pitch());
            packet.getBooleans().write(0, true);
            protocol.sendServerPacket(viewer, packet);
        } else if (update.relativeMove().isPresent()) {
            var delta = update.relativeMove().orElseThrow();
            PacketContainer packet = protocol.createPacket(PacketType.Play.Server.REL_ENTITY_MOVE_LOOK);
            packet.getIntegers().write(0, entityUpdate.entityId());
            packet.getShorts().write(0, delta.deltaX());
            packet.getShorts().write(1, delta.deltaY());
            packet.getShorts().write(2, delta.deltaZ());
            packet.getBytes().write(0, update.yaw());
            packet.getBytes().write(1, update.pitch());
            packet.getBooleans().write(0, true);
            protocol.sendServerPacket(viewer, packet);
        } else if (update.bodyRotationChanged()) {
            PacketContainer packet = protocol.createPacket(PacketType.Play.Server.ENTITY_LOOK);
            packet.getIntegers().write(0, entityUpdate.entityId());
            packet.getBytes().write(0, update.yaw());
            packet.getBytes().write(1, update.pitch());
            packet.getBooleans().write(0, true);
            protocol.sendServerPacket(viewer, packet);
        }

        if (update.headRotationChanged()) {
            PacketContainer head = protocol.createPacket(PacketType.Play.Server.ENTITY_HEAD_ROTATION);
            head.getIntegers().write(0, entityUpdate.entityId());
            head.getBytes().write(0, update.headYaw());
            protocol.sendServerPacket(viewer, head);
        }
    }

    @Override
    public synchronized void destroy(UUID viewerId, int entityId) {
        Player viewer = Bukkit.getPlayer(viewerId);
        if (viewer == null || !viewer.isOnline()) {
            phantomByEntity.remove(new ViewerEntity(viewerId, entityId));
            return;
        }
        PacketContainer packet = protocol.createPacket(PacketType.Play.Server.ENTITY_DESTROY);
        packet.getIntLists().write(0, List.of(entityId));
        protocol.sendServerPacket(viewer, packet);

        UUID phantomId = phantomByEntity.remove(new ViewerEntity(viewerId, entityId));
        if (phantomId != null) {
            String profileName = profileNameLookup.apply(phantomId);
            if (profileName != null) tabService.hide(viewer, phantomId);
        }
    }

    private Player requireViewer(UUID viewerId) {
        Player viewer = Bukkit.getPlayer(Objects.requireNonNull(viewerId, "viewerId"));
        if (viewer == null || !viewer.isOnline()) {
            throw new IllegalStateException("Phantom viewer is no longer online: " + viewerId);
        }
        return viewer;
    }

    private record ViewerEntity(UUID viewerId, int entityId) { }
}
