package com.vismp.secretplayer;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class PhantomSkinTest {
    private static String textureJson() {
        return Base64.getEncoder().encodeToString(
                "{\"textures\":{\"SKIN\":{\"url\":\"https://textures.minecraft.net/texture/example\"}}}"
                        .getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void acceptsBase64TextureJsonAndOptionalSignature() {
        PhantomSkin skin = PhantomSkin.fromConfig(textureJson(), null).orElseThrow();
        assertEquals(textureJson(), skin.value());
        assertNull(skin.signature());
    }

    @Test
    void preservesValidSignedTextureProperty() {
        String signature = Base64.getEncoder().encodeToString("signature".getBytes(StandardCharsets.UTF_8));
        PhantomSkin skin = PhantomSkin.fromConfig(textureJson(), signature).orElseThrow();
        assertEquals(signature, skin.signature());
    }

    @Test
    void rejectsMalformedBase64AndNonTextureJson() {
        assertTrue(PhantomSkin.fromConfig("not base64!", null).isEmpty());
        String unrelated = Base64.getEncoder().encodeToString("{\"profile\":{}}".getBytes(StandardCharsets.UTF_8));
        assertTrue(PhantomSkin.fromConfig(unrelated, null).isEmpty());
    }

    @Test
    void rejectsMalformedSignatureWithoutThrowing() {
        assertTrue(PhantomSkin.fromConfig(textureJson(), "invalid signature").isEmpty());
    }

    @Test
    void emptyValueDisablesCustomSkin() {
        assertTrue(PhantomSkin.fromConfig("", "").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> new PhantomSkin(" ", null));
    }
}
