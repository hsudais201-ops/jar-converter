package com.vissmp.smartgen.structure;

import java.io.File;
import java.io.IOException;
import java.util.Locale;

/** Resolves safe Sponge schematic names without assuming the extension's case. */
final class SchematicFileResolver {
    private SchematicFileResolver() {}

    static String normalizeName(String name) {
        if (name != null && name.toLowerCase(Locale.ROOT).endsWith(".schem"))
            name = name.substring(0, name.length() - 6);
        if (name == null || !name.matches("[A-Za-z0-9_-]{1,32}"))
            throw new IllegalArgumentException("Use 1-32 letters, numbers, _ or - (optional .schem extension).");
        return name;
    }

    static File resolve(File folder, String name) throws IOException {
        String normalizedName = normalizeName(name);
        File canonicalFolder = folder.getCanonicalFile();
        File[] matches = folder.listFiles((dir, filename) -> {
            String lower = filename.toLowerCase(Locale.ROOT);
            return lower.endsWith(".schem")
                    && filename.substring(0, filename.length() - 6).equalsIgnoreCase(normalizedName);
        });
        if (matches == null || matches.length == 0) return null;
        if (matches.length > 1) throw new IOException("More than one schematic matches '" + name + "'. Keep only one case-insensitive filename.");
        File result = matches[0].getCanonicalFile();
        if (!result.toPath().startsWith(canonicalFolder.toPath()) || !result.isFile())
            throw new IOException("Schematic path is invalid.");
        return result;
    }
}
