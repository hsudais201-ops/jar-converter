package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class PhantomSkinTest {
    private static final String TEXTURE_HASH = "0123456789abcdef".repeat(4);

    private static String encode(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String textureJson() {
        return encode("{\"textures\":{\"SKIN\":{\"url\":\"https://textures.minecraft.net/texture/"
                + TEXTURE_HASH + "\"}}}");
    }

    @Test
    void acceptsValidMojangTextureUrlAndOptionalSignature() {
        PhantomSkin skin = PhantomSkin.fromConfig(textureJson(), null).orElseThrow();
        assertEquals(textureJson(), skin.value());
        assertNull(skin.signature());
    }

    @Test
    void preservesSyntacticallyValidSignedTextureProperty() {
        String signature = Base64.getEncoder().encodeToString(new byte[256]);
        PhantomSkin skin = PhantomSkin.fromConfig(textureJson(), signature).orElseThrow();
        assertEquals(signature, skin.signature());
    }

    @Test
    void rejectsMalformedBase64AndUnrelatedJson() {
        assertTrue(PhantomSkin.fromConfig("not base64!", null).isEmpty());
        assertTrue(PhantomSkin.fromConfig(encode("{\"profile\":{}}"), null).isEmpty());
    }

    @Test
    void rejectsExternalAndMalformedTextureUrls() {
        assertTrue(PhantomSkin.fromConfig(encode(
                "{\"textures\":{\"SKIN\":{\"url\":\"https://example.com/texture/" + TEXTURE_HASH + "\"}}}"), null).isEmpty());
        assertTrue(PhantomSkin.fromConfig(encode(
                "{\"textures\":{\"SKIN\":{\"url\":\"https://textures.minecraft.net/texture/not-a-hash\"}}}"), null).isEmpty());
    }

    @Test
    void rejectsMissingSkinUrlAndOversizedPayload() {
        assertTrue(PhantomSkin.fromConfig(encode("{\"textures\":{\"CAPE\":{}}}"), null).isEmpty());
        assertTrue(PhantomSkin.fromConfig(encode("x".repeat(17 * 1024)), null).isEmpty());
    }

    @Test
    void rejectsMalformedAndOversizedSignatures() {
        assertTrue(PhantomSkin.fromConfig(textureJson(), "invalid signature").isEmpty());
        assertTrue(PhantomSkin.fromConfig(textureJson(),
                Base64.getEncoder().encodeToString(new byte[8193])).isEmpty());
    }

    @Test
    void emptyValueDisablesCustomSkin() {
        assertTrue(PhantomSkin.fromConfig("", "").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new PhantomSkin(" ", null));
    }
}
