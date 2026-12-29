package com.vismp.secretplayer;

/**
 * Chooses the safest visual transport when Geyser/Floodgate may be translating
 * Java entity packets for Bedrock clients.
 *
 * <p>If Floodgate can positively identify the viewer, Java viewers retain the
 * packet-backed player while Bedrock viewers use the server-tracked ArmorStand
 * fallback. If Geyser is installed but Floodgate's API cannot be queried, the
 * policy conservatively uses the fallback rather than sending unsupported
 * player packets to an unknown client.</p>
 */
public final class BedrockCompatibilityPolicy {
    private BedrockCompatibilityPolicy() {
    }

    public static boolean usePacketPlayer(
            boolean geyserInstalled,
            boolean floodgateApiAvailable,
            boolean floodgatePlayer
    ) {
        if (floodgateApiAvailable) return !floodgatePlayer;
        return !geyserInstalled;
    }
}
