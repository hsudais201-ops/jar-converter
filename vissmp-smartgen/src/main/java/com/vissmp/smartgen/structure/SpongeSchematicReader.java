package com.vissmp.smartgen.structure;

import org.bukkit.Bukkit;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.GZIPInputStream;

/**
 * Minimal, bounded reader for Sponge Schematic v2/v3 (.schem) files.
 * It intentionally imports block states only; unsupported block-entity payloads
 * are not deserialized into live inventories/signs.
 */
public final class SpongeSchematicReader {
    public record Parsed(int width, int height, int length, List<StructureStore.BlockEntry> blocks) {}
    private static final int MAX_NBT_DEPTH = 64;
    private static final int MAX_COLLECTION = 2_000_000;

    private SpongeSchematicReader() {}

    public static Parsed read(File file, long maxBlocks) throws IOException {
        if (!file.isFile() || !file.getName().toLowerCase(Locale.ROOT).endsWith(".schem"))
            throw new IOException("Expected a Sponge .schem file.");
        long size = Files.size(file.toPath());
        if (size <= 0 || size > 64L * 1024 * 1024) throw new IOException("Schematic must be between 1 byte and 64 MiB.");
        try (BufferedInputStream raw = new BufferedInputStream(Files.newInputStream(file.toPath()));
             InputStream decoded = decompressed(raw);
             DataInputStream in = new DataInputStream(decoded)) {
            int rootType = in.readUnsignedByte();
            if (rootType != 10) throw new IOException("Invalid NBT root tag.");
            readString(in);
            Object rootValue = readPayload(in, 10, 0);
            if (!(rootValue instanceof Map<?, ?> root)) throw new IOException("Invalid schematic root.");
            Map<?, ?> schematic = root.get("Schematic") instanceof Map<?, ?> nested ? nested : root;
            int width = number(schematic.get("Width"), "Width");
            int height = number(schematic.get("Height"), "Height");
            int length = number(schematic.get("Length"), "Length");
            long volume = (long) width * height * length;
            if (width < 1 || height < 1 || length < 1 || volume > maxBlocks || volume > MAX_COLLECTION)
                throw new IOException("Schematic dimensions exceed the configured block limit (" + maxBlocks + ").");

            Object blocksTag = schematic.get("Blocks");
            Map<?, ?> blocks = blocksTag instanceof Map<?, ?> m ? m : schematic;
            Object paletteTag = blocks.get("Palette");
            Object dataTag = blocks.get("Data");
            if (paletteTag == null) paletteTag = schematic.get("Palette");
            if (dataTag == null) dataTag = schematic.get("BlockData");
            if (!(paletteTag instanceof Map<?, ?> palette) || !(dataTag instanceof byte[] packed))
                throw new IOException("Unsupported Sponge schematic: missing Palette or BlockData.");

            Map<Integer, String> states = new HashMap<>();
            for (Map.Entry<?, ?> entry : palette.entrySet()) {
                if (!(entry.getKey() instanceof String state) || !(entry.getValue() instanceof Number id))
                    throw new IOException("Invalid schematic palette.");
                int paletteId = id.intValue();
                if (paletteId < 0 || states.put(paletteId, state) != null)
                    throw new IOException("Duplicate or negative palette id.");
                try { Bukkit.createBlockData(state); }
                catch (IllegalArgumentException ex) { throw new IOException("Unsupported block state in palette: " + state, ex); }
            }
            List<StructureStore.BlockEntry> result = new ArrayList<>((int) volume);
            int cursor = 0;
            for (int y = 0; y < height; y++) for (int z = 0; z < length; z++) for (int x = 0; x < width; x++) {
                int value = 0, shift = 0;
                while (true) {
                    if (cursor >= packed.length || shift > 28) throw new IOException("Truncated or invalid VarInt block data.");
                    int next = packed[cursor++] & 0xff;
                    value |= (next & 0x7f) << shift;
                    if ((next & 0x80) == 0) break;
                    shift += 7;
                }
                String state = states.get(value);
                if (state == null) throw new IOException("Block data references missing palette id " + value + ".");
                result.add(new StructureStore.BlockEntry(x, y, z, state, null, null));
            }
            if (cursor != packed.length) throw new IOException("Unexpected trailing bytes in schematic block data.");
            return new Parsed(width, height, length, List.copyOf(result));
        } catch (EOFException ex) {
            throw new IOException("Schematic NBT data is truncated.", ex);
        }
    }

    private static InputStream decompressed(BufferedInputStream in) throws IOException {
        in.mark(2);
        int a = in.read(), b = in.read();
        in.reset();
        if (a == 0x1f && b == 0x8b) return new GZIPInputStream(in);
        return in;
    }

    private static int number(Object value, String name) throws IOException {
        if (!(value instanceof Number n)) throw new IOException("Missing schematic " + name + ".");
        int result = n.intValue();
        if (result <= 0 || result != n.doubleValue()) throw new IOException("Invalid schematic " + name + ".");
        return result;
    }

    private static Object readPayload(DataInputStream in, int type, int depth) throws IOException {
        if (depth > MAX_NBT_DEPTH) throw new IOException("NBT nesting limit exceeded.");
        return switch (type) {
            case 1 -> in.readByte();
            case 2 -> in.readShort();
            case 3 -> in.readInt();
            case 4 -> in.readLong();
            case 5 -> in.readFloat();
            case 6 -> in.readDouble();
            case 7 -> { int n = checkedLength(in.readInt()); byte[] v = new byte[n]; in.readFully(v); yield v; }
            case 8 -> readString(in);
            case 9 -> {
                int child = in.readUnsignedByte(); int n = checkedLength(in.readInt());
                if (child == 0 && n > 0) throw new IOException("Invalid NBT list.");
                List<Object> list = new ArrayList<>(n);
                for (int i = 0; i < n; i++) list.add(readPayload(in, child, depth + 1));
                yield list;
            }
            case 10 -> {
                Map<String, Object> map = new LinkedHashMap<>();
                while (true) {
                    int child = in.readUnsignedByte();
                    if (child == 0) break;
                    String name = readString(in);
                    if (map.put(name, readPayload(in, child, depth + 1)) != null)
                        throw new IOException("Duplicate NBT compound key.");
                }
                yield map;
            }
            case 11 -> { int n = checkedLength(in.readInt()); int[] v = new int[n]; for (int i=0;i<n;i++) v[i]=in.readInt(); yield v; }
            case 12 -> { int n = checkedLength(in.readInt()); long[] v = new long[n]; for (int i=0;i<n;i++) v[i]=in.readLong(); yield v; }
            default -> throw new IOException("Unknown NBT tag type " + type + ".");
        };
    }

    private static int checkedLength(int n) throws IOException {
        if (n < 0 || n > MAX_COLLECTION) throw new IOException("NBT collection length is out of bounds.");
        return n;
    }

    private static String readString(DataInputStream in) throws IOException {
        int length = in.readUnsignedShort();
        byte[] bytes = new byte[length];
        in.readFully(bytes);
        return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
    }
}