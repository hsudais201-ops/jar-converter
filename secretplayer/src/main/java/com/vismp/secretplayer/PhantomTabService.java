package com.vismp.secretplayer;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolManager;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.wrappers.EnumWrappers;
import com.comphenix.protocol.wrappers.PlayerInfoData;
import com.comphenix.protocol.wrappers.WrappedChatComponent;
import com.comphenix.protocol.wrappers.WrappedGameProfile;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.lang.reflect.InvocationTargetException;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Level;

/** Adds client-only player-info entries. These entries are not Bukkit players and do not affect player count. */
public final class PhantomTabService {
    private final SecretPlayerPlugin plugin;
    private final ProtocolManager protocol;

    public PhantomTabService(SecretPlayerPlugin plugin, ProtocolManager protocol) {
        this.plugin = plugin;
        this.protocol = protocol;
    }

    public void showToAll(String name) {
        for (Player viewer : Bukkit.getOnlinePlayers()) show(viewer, name);
    }

    public void show(Player viewer, String name) {
        try {
            UUID uuid = phantomUuid(name);
            WrappedGameProfile profile = new WrappedGameProfile(uuid, name);
            PlayerInfoData data = new PlayerInfoData(
                    uuid, 0, true, EnumWrappers.NativeGameMode.SURVIVAL,
                    profile, WrappedChatComponent.fromText(name), false, 0, null
            );
            PacketContainer packet = protocol.createPacket(PacketType.Play.Server.PLAYER_INFO);
            packet.getPlayerInfoActions().write(0, EnumSet.of(
                    EnumWrappers.PlayerInfoAction.ADD_PLAYER,
                    EnumWrappers.PlayerInfoAction.UPDATE_LISTED,
                    EnumWrappers.PlayerInfoAction.UPDATE_GAME_MODE,
                    EnumWrappers.PlayerInfoAction.UPDATE_LATENCY,
                    EnumWrappers.PlayerInfoAction.UPDATE_DISPLAY_NAME
            ));
            packet.getPlayerInfoDataLists().write(0, List.of(data));
            protocol.sendServerPacket(viewer, packet);
        } catch (InvocationTargetException | RuntimeException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not add phantom Tab entry '" + name + "' for " + viewer.getName(), exception);
        }
    }

    public void hideFromAll(String name) {
        UUID uuid = phantomUuid(name);
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            try {
                PacketContainer packet = protocol.createPacket(PacketType.Play.Server.PLAYER_INFO_REMOVE);
                packet.getUUIDLists().write(0, List.of(uuid));
                protocol.sendServerPacket(viewer, packet);
            } catch (InvocationTargetException | RuntimeException exception) {
                plugin.getLogger().log(Level.WARNING, "Could not remove phantom Tab entry '" + name + "' for " + viewer.getName(), exception);
            }
        }
    }

    public void showAllTo(Player viewer, Iterable<String> names) {
        for (String name : names) show(viewer, name);
    }

    public static UUID phantomUuid(String name) {
        return UUID.nameUUIDFromBytes(("secretplayer:" + name.toLowerCase(Locale.ROOT))
                .getBytes(StandardCharsets.UTF_8));
    }
}
