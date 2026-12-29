package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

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
        assertTrue(descriptor.contains("softdepend: [ProtocolLib, Geyser-Spigot, floodgate]"));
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
    void releaseVersionMatchesMavenCoordinateAndJarName() throws IOException {
        String descriptor = resource("plugin.yml");
        String pom = Files.readString(Path.of("pom.xml"));
        assertTrue(descriptor.contains("version: 1.9.9"));
        assertTrue(pom.contains("<version>1.9.9</version>"));
        assertTrue(pom.contains("<finalName>SecretPlayer-1.9.9</finalName>"));
    }

    @Test
    void readmeBuildAndInstallInstructionsMatchReleaseArtifact() throws IOException {
        String readme = Files.readString(Path.of("README.md"));
        assertTrue(readme.contains("target/SecretPlayer-1.9.9.jar"));
        assertTrue(readme.contains("SecretPlayer-1.9.9.jar"));
        assertFalse(readme.contains("SecretPlayer-1.9.6.jar"),
                "README must not direct users to install an obsolete release artifact");
    }

    @Test
    void defaultConfigDeclaresTabListSectionExactlyOnce() throws IOException {
        String config = resource("config.yml");
        long declarations = config.lines().filter(line -> line.matches("^tab-list\\s*:$")).count();
        assertEquals(1, declarations, "Duplicate root tab-list sections can silently override configuration");
        assertTrue(config.contains("skin:"));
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
    void defaultConfigLeavesOptionalTabSkinUnset() throws IOException {
        String config = resource("config.yml");
        assertTrue(config.contains("display-name-prefix: \"\""));
        assertTrue(config.contains("texture-value: \"\""));
        assertTrue(config.contains("signature: \"\""));
    }

    @Test
    void defaultConfigKeepsAutopilotOptInAndClueLifetimeBounded() throws IOException {
        String config = resource("config.yml");
        assertTrue(config.contains("enabled: false"));
        assertTrue(config.contains("sign-lifetime-seconds: 300"));
        assertTrue(config.contains("blindness-pulse-ticks: 12"));
    }
}
