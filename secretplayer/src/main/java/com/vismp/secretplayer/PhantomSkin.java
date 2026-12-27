package com.vismp.secretplayer;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Optional Mojang-compatible skin texture property for a phantom GameProfile.
 * The value is the Base64-encoded JSON returned by the Minecraft session profile API.
 */
public record PhantomSkin(String value, String signature) {
    private static final int MAX_TEXTURE_JSON_BYTES = 16 * 1024;
    private static final int MAX_SIGNATURE_BYTES = 8 * 1024;
    private static final Pattern SKIN_URL = Pattern.compile(
            "\"textures\"\\s*:\\s*\\{.*?\"SKIN\"\\s*:\\s*\\{.*?\"url\"\\s*:\\s*\"https://textures\\.minecraft\\.net/texture/[0-9a-fA-F]{32,128}\"",
            Pattern.DOTALL
    );

    public PhantomSkin {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Texture value is required");
        }
        if (signature != null && signature.isBlank()) signature = null;
    }

    public static Optional<PhantomSkin> fromConfig(String value, String signature) {
        if (value == null || value.isBlank()) return Optional.empty();
        String normalizedValue = value.trim();
        try {
            byte[] decoded = Base64.getDecoder().decode(normalizedValue);
            if (decoded.length == 0 || decoded.length > MAX_TEXTURE_JSON_BYTES) return Optional.empty();
            String json = new String(decoded, StandardCharsets.UTF_8);
            if (!SKIN_URL.matcher(json).find()) return Optional.empty();

            String normalizedSignature = signature == null || signature.isBlank() ? null : signature.trim();
            if (normalizedSignature != null) {
                byte[] signatureBytes = Base64.getDecoder().decode(normalizedSignature);
                if (signatureBytes.length == 0 || signatureBytes.length > MAX_SIGNATURE_BYTES) {
                    return Optional.empty();
                }
            }
            return Optional.of(new PhantomSkin(normalizedValue, normalizedSignature));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }
}
