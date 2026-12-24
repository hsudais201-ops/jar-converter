package com.vissmp.smartgen.structure;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class SpongeSchematicReaderSafetyTest {
    @Test void rejectsNbtWhenTotalTagBudgetIsExceeded() throws Exception {
        var bytes = new java.io.ByteArrayOutputStream();
        try (var out = new java.io.DataOutputStream(bytes)) {
            out.writeByte(3);
            out.writeShort(1);
            out.writeByte('a');
            out.writeInt(7);
            out.writeByte(0);
        }
        try (var input = new java.io.DataInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            assertThrows(IOException.class,
                    () -> SpongeSchematicReader.readPayload(input, 10, 0, new int[]{1}));
        }
    }

    @Test void acceptsNbtWithinTotalTagBudget() throws Exception {
        var bytes = new java.io.ByteArrayOutputStream();
        try (var out = new java.io.DataOutputStream(bytes)) {
            out.writeByte(3);
            out.writeShort(1);
            out.writeByte('a');
            out.writeInt(7);
            out.writeByte(0);
        }
        try (var input = new java.io.DataInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            Object parsed = SpongeSchematicReader.readPayload(input, 10, 0, new int[]{2});
            assertInstanceOf(java.util.Map.class, parsed);
        }
    }

    @Test void rejectsListLongerThanRemainingTagBudgetBeforeAllocation() throws Exception {
        var bytes = new java.io.ByteArrayOutputStream();
        try (var out = new java.io.DataOutputStream(bytes)) {
            out.writeByte(1); // TAG_Byte list elements
            out.writeInt(2);
        }
        try (var input = new java.io.DataInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            assertThrows(IOException.class,
                    () -> SpongeSchematicReader.readPayload(input, 9, 0, new int[]{2}));
        }
    }

    @Test void acceptsListWithinRemainingTagBudget() throws Exception {
        var bytes = new java.io.ByteArrayOutputStream();
        try (var out = new java.io.DataOutputStream(bytes)) {
            out.writeByte(1);
            out.writeInt(1);
            out.writeByte(7);
        }
        try (var input = new java.io.DataInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            assertEquals(java.util.List.of((byte) 7),
                    SpongeSchematicReader.readPayload(input, 9, 0, new int[]{2}));
        }
    }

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
