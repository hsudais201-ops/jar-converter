package com.vissmp.smartgen.structure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class StructureFileResolverTest {
    @TempDir Path temporaryDirectory;

    @Test void resolvesValidNamesInsideStructuresFolder() throws Exception {
        File folder = temporaryDirectory.resolve("structures").toFile();
        assertTrue(StructureFileResolver.resolve(folder, "Castle_01").toPath()
                .equals(folder.getCanonicalFile().toPath().resolve("castle_01.yml")));
    }

    @Test void rejectsTraversalAndSeparators() {
        File folder = temporaryDirectory.resolve("structures").toFile();
        assertThrows(IllegalArgumentException.class,
                () -> StructureFileResolver.resolve(folder, "../outside"));
        assertThrows(IllegalArgumentException.class,
                () -> StructureFileResolver.resolve(folder, "nested/name"));
        assertThrows(IllegalArgumentException.class,
                () -> StructureFileResolver.resolve(folder, null));
    }

    @Test void rejectsYamlNameThatDoesNotMatchItsFilename() {
        assertThrows(IllegalArgumentException.class,
                () -> StructureFileResolver.validateStoredName("castle", "different"));
    }

    @Test void acceptsCaseDifferencesForExistingNames() {
        assertDoesNotThrow(() -> StructureFileResolver.validateStoredName("castle", "Castle"));
    }

    @Test void rejectsSymlinkThatTargetsOutsideFolder() throws Exception {
        File folder = temporaryDirectory.resolve("structures").toFile();
        java.nio.file.Files.createDirectories(folder.toPath());
        Path outside = temporaryDirectory.resolve("outside.yml");
        java.nio.file.Files.writeString(outside, "safe: true");
        Path link = folder.toPath().resolve("castle.yml");
        try {
            java.nio.file.Files.createSymbolicLink(link, outside);
        } catch (UnsupportedOperationException | java.io.IOException | SecurityException ex) {
            return; // Symlink creation is not supported by every CI filesystem.
        }
        assertThrows(IllegalArgumentException.class,
                () -> StructureFileResolver.resolve(folder, "castle"));
    }
}
