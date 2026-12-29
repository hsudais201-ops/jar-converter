package com.vismp.secretplayer;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolManager;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.wrappers.EnumWrappers;
import com.comphenix.protocol.wrappers.PlayerInfoData;
import com.comphenix.protocol.wrappers.WrappedChatComponent;
import com.comphenix.protocol.wrappers.WrappedGameProfile;
import com.comphenix.protocol.wrappers.WrappedSignedProperty;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;

/** Adds client-only player-info entries. These entries are not Bukkit players and do not affect player count. */
public final class PhantomTabService {
    private final SecretPlayerPlugin plugin;
    private final ProtocolManager protocol;
    private final Optional<PhantomSkin> skin;
    private final String displayNamePrefix;

    public PhantomTabService(SecretPlayerPlugin plugin, ProtocolManager protocol) {
        this.plugin = plugin;
        this.protocol = protocol;
        this.displayNamePrefix = plugin.getConfig().getString("tab-list.display-name-prefix", "");
        String textureValue = plugin.getConfig().getString("tab-list.skin.texture-value");
        this.skin = PhantomSkin.fromConfig(
                textureValue,
                plugin.getConfig().getString("tab-list.skin.signature")
        );
        if (textureValue != null && !textureValue.isBlank() && skin.isEmpty()) {
            plugin.getLogger().warning("Ignoring invalid tab-list skin texture data; expected Base64 texture JSON and an optional Base64 signature.");
        }
    }

    public void showToAll(String name) {
        for (Player viewer : Bukkit.getOnlinePlayers()) show(viewer, name);
    }

    public boolean show(Player viewer, String name) {
        try {
            PhantomProfile phantom = PhantomProfile.forName(name);
            UUID uuid = phantom.uniqueId();
            WrappedGameProfile profile = new WrappedGameProfile(uuid, phantom.name());
            skin.ifPresent(texture -> profile.getProperties().put("textures",
                    new WrappedSignedProperty("textures", texture.value(), texture.signature())));
            PlayerInfoData data = new PlayerInfoData(
                    uuid, 0, true, EnumWrappers.NativeGameMode.SURVIVAL,
                    profile, WrappedChatComponent.fromText(displayNamePrefix + name), false, 0, null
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
            return true;
        } catch (LinkageError | RuntimeException exception) {
            plugin.getLogger().log(Level.WARNING, "Could not add phantom Tab entry '" + name + "' for " + viewer.getName(), exception);
            return false;
        }
    }

    public void hideFromAll(String name) {
        UUID uuid = phantomUuid(name);
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            try {
                PacketContainer packet = protocol.createPacket(PacketType.Play.Server.PLAYER_INFO_REMOVE);
                packet.getUUIDLists().write(0, List.of(uuid));
                protocol.sendServerPacket(viewer, packet);
            } catch (LinkageError | RuntimeException exception) {
                plugin.getLogger().log(Level.WARNING, "Could not remove phantom Tab entry '" + name + "' for " + viewer.getName(), exception);
            }
        }
    }

    public boolean hide(Player viewer, UUID phantomId) {
        try {
            PacketContainer packet = protocol.createPacket(PacketType.Play.Server.PLAYER_INFO_REMOVE);
            packet.getUUIDLists().write(0, List.of(phantomId));
            protocol.sendServerPacket(viewer, packet);
            return true;
        } catch (LinkageError | RuntimeException exception) {
            plugin.getLogger().log(Level.WARNING,
                    "Could not remove phantom Tab entry " + phantomId + " for " + viewer.getName(), exception);
            return false;
        }
    }

    public void showAllTo(Player viewer, Iterable<String> names) {
        for (String name : names) show(viewer, name);
    }

    public static UUID phantomUuid(String name) {
        return PhantomProfile.forName(name).uniqueId();
    }
}
