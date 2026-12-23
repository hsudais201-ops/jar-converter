package com.vissmp.smartgen.structure;

import java.io.File;
import java.io.IOException;
import java.util.Locale;

/** Resolves structure files without allowing names or symlinks to escape the structures directory. */
public final class StructureFileResolver {
    private StructureFileResolver() {}

    /** Ensures a YAML file cannot register itself under a different cache key. */
    public static void validateStoredName(String fileName, String storedName) {
        if (fileName == null || storedName == null || !fileName.equalsIgnoreCase(storedName)) {
            throw new IllegalArgumentException("Structure name must match its YAML filename.");
        }
    }

    public static File resolve(File folder, String name) throws IOException {
        if (name == null || !name.matches("[A-Za-z0-9_-]{1,32}")) {
            throw new IllegalArgumentException("Invalid structure name.");
        }

        File canonicalFolder = folder.getCanonicalFile();
        File candidate = new File(canonicalFolder, name.toLowerCase(Locale.ROOT) + ".yml").getCanonicalFile();
        if (!canonicalFolder.equals(candidate.getParentFile())) {
            throw new IllegalArgumentException("Structure file must remain inside the structures directory.");
        }
        return candidate;
    }
}
