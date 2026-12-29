package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BedrockCompatibilityPolicyTest {
    @Test
    void packetPlayerIsUsedOnOrdinaryJavaServers() {
        assertTrue(BedrockCompatibilityPolicy.usePacketPlayer(false, false, false));
    }

    @Test
    void packetPlayerIsDisabledForFloodgateBedrockViewers() {
        assertFalse(BedrockCompatibilityPolicy.usePacketPlayer(true, true, true));
    }

    @Test
    void packetPlayerRemainsEnabledForJavaViewersOnFloodgateServers() {
        assertTrue(BedrockCompatibilityPolicy.usePacketPlayer(true, true, false));
    }

    @Test
    void unknownGeyserClientUsesSafeServerEntityFallback() {
        assertFalse(BedrockCompatibilityPolicy.usePacketPlayer(true, false, false));
    }
}
