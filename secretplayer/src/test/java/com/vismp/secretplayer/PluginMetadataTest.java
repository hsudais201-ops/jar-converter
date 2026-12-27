package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class PluginMetadataTest {
    private static String resource(String name) throws IOException {
        try (InputStream stream = PluginMetadataTest.class.getClassLoader().getResourceAsStream(name)) {
            assertNotNull(stream, "Missing packaged resource: " + name);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void pluginDescriptorDeclaresPaperEntrypointAndOptionalIntegrations() throws IOException {
        String descriptor = resource("plugin.yml");
        assertTrue(descriptor.contains("name: SecretPlayer"));
        assertTrue(descriptor.contains("main: com.vismp.secretplayer.SecretPlayerPlugin"));
        assertTrue(descriptor.contains("api-version: '1.21.4'"));
        assertTrue(descriptor.contains("softdepend: [ProtocolLib, VisSMP]"));
    }

    @Test
    void pluginDescriptorExposesExpectedCommandsAndAdminPermission() throws IOException {
        String descriptor = resource("plugin.yml");
        assertTrue(descriptor.contains("  fake:"));
        assertTrue(descriptor.contains("  calm:"));
        assertTrue(descriptor.contains("secretplayer.admin:"));
        assertTrue(descriptor.contains("secretplayer.scene-effects-opt-out:"));
        assertTrue(descriptor.contains("default: op"));
    }

    @Test
    void defaultConfigEnablesSubtleIdleAnimation() throws IOException {
        String config = resource("config.yml");
        assertTrue(config.contains("idle-animation: true"));
    }

    @Test
    void defaultConfigDefinesSafePhantomAppearanceLoadout() throws IOException {
        String config = resource("config.yml");
        assertTrue(config.contains("helmet: LEATHER_HELMET"));
        assertTrue(config.contains("chestplate: LEATHER_CHESTPLATE"));
        assertTrue(config.contains("main-hand: AIR"));
    }

    @Test
    void defaultConfigKeepsAutopilotOptInAndClueLifetimeBounded() throws IOException {
        String config = resource("config.yml");
        assertTrue(config.contains("enabled: false"));
        assertTrue(config.contains("sign-lifetime-seconds: 300"));
        assertTrue(config.contains("blindness-pulse-ticks: 12"));
    }
}
