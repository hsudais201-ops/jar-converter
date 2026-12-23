package com.vissmp.smartgen.structure;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class SpongeSchematicReaderSafetyTest {
    @Test void allowsInputExactlyAtConfiguredLimit() throws Exception {
        try (var input = new SpongeSchematicReader.BoundedInputStream(
                new ByteArrayInputStream(new byte[]{1, 2}), 2)) {
            assertArrayEquals(new byte[]{1, 2}, input.readAllBytes());
            assertEquals(-1, input.read());
        }
    }

    @Test void rejectsInputThatExceedsConfiguredLimit() throws Exception {
        try (var input = new SpongeSchematicReader.BoundedInputStream(
                new ByteArrayInputStream(new byte[]{1, 2, 3}), 2)) {
            assertEquals(1, input.read());
            assertEquals(2, input.read());
            assertThrows(IOException.class, input::read);
        }
    }

    @Test void enforcesLimitForBulkReadsToo() throws Exception {
        try (var input = new SpongeSchematicReader.BoundedInputStream(
                new ByteArrayInputStream(new byte[]{1, 2, 3}), 2)) {
            byte[] buffer = new byte[8];
            assertEquals(2, input.read(buffer));
            assertThrows(IOException.class, () -> input.read(buffer));
        }
    }
}
