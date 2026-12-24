package com.vissmp.smartgen.structure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class SchematicFileResolverTest {
    @TempDir Path temp;

    @Test void resolvesMixedCaseSchematicExtension() throws Exception {
        Path file = Files.writeString(temp.resolve("Castle.SCHEM"), "test");
        assertEquals(file.toFile().getCanonicalFile(),
                SchematicFileResolver.resolve(temp.toFile(), "Castle"));
    }

    @Test void rejectsAmbiguousCaseInsensitiveNames() throws Exception {
        Files.writeString(temp.resolve("castle.schem"), "one");
        Files.writeString(temp.resolve("CASTLE.SCHEM"), "two");
        assertThrows(java.io.IOException.class,
                () -> SchematicFileResolver.resolve(temp.toFile(), "Castle"));
    }

    @Test void returnsNullForMissingSchematic() throws Exception {
        assertNull(SchematicFileResolver.resolve(temp.toFile(), "missing"));
    }

    @Test void acceptsOptionalSchemExtension() throws Exception {
        Path file = Files.writeString(temp.resolve("Castle.SCHEM"), "test");
        assertEquals(file.toFile().getCanonicalFile(),
                SchematicFileResolver.resolve(temp.toFile(), "Castle.schem"));
    }

    @Test void rejectsUnsafeNames() {
        assertThrows(IllegalArgumentException.class,
                () -> SchematicFileResolver.resolve(temp.toFile(), "../castle"));
    }
}
