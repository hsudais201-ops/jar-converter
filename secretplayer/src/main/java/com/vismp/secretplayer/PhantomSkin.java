package com.vismp.secretplayer;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;

/**
 * Optional Mojang-compatible skin texture property for a phantom GameProfile.
 * The texture value is the Base64-encoded JSON returned by the session profile API.
 */
public record PhantomSkin(String value, String signature) {
    public PhantomSkin {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Texture value is required");
        if (signature != null && signature.isBlank()) signature = null;
    }

    public static Optional<PhantomSkin> fromConfig(String value, String signature) {
        if (value == null || value.isBlank()) return Optional.empty();
        try {
            String json = new String(Base64.getDecoder().decode(value.trim()), StandardCharsets.UTF_8);
            if (!json.contains("\"textures\"") || !json.contains("\"SKIN\"")) return Optional.empty();
            String normalizedSignature = signature == null || signature.isBlank() ? null : signature.trim();
            if (normalizedSignature != null) Base64.getDecoder().decode(normalizedSignature);
            return Optional.of(new PhantomSkin(value.trim(), normalizedSignature));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }
}
