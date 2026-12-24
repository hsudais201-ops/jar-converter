package com.vissmp.smartgen.structure;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.io.BukkitObjectOutputStream;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.GZIPInputStream;

/**
 * Minimal, bounded reader for Sponge Schematic v2/v3 (.schem) files.
 * Imports block states plus supported sign text and basic container item stacks.
 * Unsupported block-entity payloads are ignored rather than interpreted unsafely.
 */
public final class SpongeSchematicReader {
    public record Parsed(int width, int height, int length, List<StructureStore.BlockEntry> blocks) {}
    private static final int MAX_NBT_DEPTH = 64;
    private static final int MAX_COLLECTION = 2_000_000;
    private static final int MAX_NBT_TAGS = 250_000;
    private static final int MAX_COMPOUND_ENTRIES = 100_000;
    private static final long MAX_DECOMPRESSED_BYTES = 128L * 1024 * 1024;

    private SpongeSchematicReader() {}

    public static Parsed read(File file, long maxBlocks) throws IOException {
        if (!file.isFile() || !file.getName().toLowerCase(Locale.ROOT).endsWith(".schem"))
            throw new IOException("Expected a Sponge .schem file.");
        long size = Files.size(file.toPath());
        if (size <= 0 || size > 64L * 1024 * 1024) throw new IOException("Schematic must be between 1 byte and 64 MiB.");
        try (BufferedInputStream raw = new BufferedInputStream(Files.newInputStream(file.toPath()));
             InputStream decoded = new BoundedInputStream(decompressed(raw), MAX_DECOMPRESSED_BYTES);
             DataInputStream in = new DataInputStream(decoded)) {
            int rootType = in.readUnsignedByte();
            if (rootType != 10) throw new IOException("Invalid NBT root tag.");
            readString(in);
            Object rootValue = readPayload(in, 10, 0, new int[]{MAX_NBT_TAGS});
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
                double rawId = id.doubleValue();
                if (!Double.isFinite(rawId) || rawId != Math.rint(rawId)
                        || rawId < 0 || rawId > MAX_COLLECTION)
                    throw new IOException("Invalid or excessive palette id.");
                int paletteId = (int) rawId;
                if (states.put(paletteId, state) != null)
                    throw new IOException("Duplicate palette id.");
                try { Bukkit.createBlockData(state); }
                catch (IllegalArgumentException ex) { throw new IOException("Unsupported block state in palette: " + state, ex); }
            }
            Map<Long, BlockEntityData> blockEntities = readBlockEntities(
                    schematic.get("BlockEntities") != null ? schematic.get("BlockEntities") : blocks.get("BlockEntities"),
                    schematic.get("TileEntities"), width, height, length);
            List<StructureStore.BlockEntry> result = new ArrayList<>((int) volume);
            int cursor = 0;
            for (int y = 0; y < height; y++) for (int z = 0; z < length; z++) for (int x = 0; x < width; x++) {
                int value = 0, shift = 0;
                while (true) {
                    if (cursor >= packed.length || shift > 28) throw new IOException("Truncated or invalid VarInt block data.");
                    int next = packed[cursor++] & 0xff;
                    if (shift == 28 && (next & 0xf0) != 0)
                        throw new IOException("Block data VarInt exceeds 32-bit range.");
                    value |= (next & 0x7f) << shift;
                    if ((next & 0x80) == 0) break;
                    shift += 7;
                }
                String state = states.get(value);
                if (state == null) throw new IOException("Block data references missing palette id " + value + ".");
                BlockEntityData blockEntity = blockEntities.get(positionKey(x, y, z));
                result.add(new StructureStore.BlockEntry(x, y, z, state,
                        blockEntity == null ? null : blockEntity.inventory(),
                        blockEntity == null ? null : blockEntity.signLines()));
            }
            if (cursor != packed.length) throw new IOException("Unexpected trailing bytes in schematic block data.");
            return new Parsed(width, height, length, List.copyOf(result));
        } catch (EOFException ex) {
            throw new IOException("Schematic NBT data is truncated.", ex);
        }
    }


    private record BlockEntityData(String inventory, String[] signLines) {}

    private static Map<Long, BlockEntityData> readBlockEntities(Object modern, Object legacy,
            int width, int height, int length) throws IOException {
        Object raw = modern instanceof List<?> ? modern : legacy;
        if (raw == null) return Map.of();
        if (!(raw instanceof List<?> list) || list.size() > 100_000)
            throw new IOException("Invalid or excessive schematic block-entity list.");
        Map<Long, BlockEntityData> result = new HashMap<>();
        for (Object value : list) {
            if (!(value instanceof Map<?, ?> data)) throw new IOException("Invalid block-entity entry.");
            int[] pos = null;
            if (data.get("Pos") instanceof int[] p && p.length == 3) pos = p;
            if (pos == null && data.get("Pos") instanceof List<?> coordinates && coordinates.size() == 3
                    && coordinates.get(0) instanceof Number x && coordinates.get(1) instanceof Number y
                    && coordinates.get(2) instanceof Number z) {
                pos = new int[]{x.intValue(), y.intValue(), z.intValue()};
            }
            if (pos == null && data.get("x") instanceof Number x
                    && data.get("y") instanceof Number y && data.get("z") instanceof Number z) {
                pos = new int[]{x.intValue(), y.intValue(), z.intValue()};
            }
            if (pos == null || pos[0] < 0 || pos[0] >= width || pos[1] < 0 || pos[1] >= height
                    || pos[2] < 0 || pos[2] >= length) continue;
            Map<?, ?> payload = data.get("Data") instanceof Map<?, ?> nested ? nested : data;
            String id = data.get("Id") instanceof String v ? v
                    : data.get("id") instanceof String v ? v
                    : payload.get("Id") instanceof String v ? v
                    : payload.get("id") instanceof String v ? v : "";
            String inventory = null;
            if (payload.get("Items") instanceof List<?> items) {
                inventory = readContainerItems(id, items);
            }
            String[] sign = readSignLines(payload);
            if (inventory != null || sign != null) {
                long key = positionKey(pos[0], pos[1], pos[2]);
                if (result.put(key, new BlockEntityData(inventory, sign)) != null)
                    throw new IOException("Duplicate schematic block-entity position.");
            }
        }
        return result;
    }

    private static String readContainerItems(String id, List<?> items) throws IOException {
        if (items.size() > 256) throw new IOException("Container item list is excessive.");
        int size = switch (id.toLowerCase(Locale.ROOT)) {
            case "minecraft:hopper" -> 5;
            case "minecraft:dispenser", "minecraft:dropper" -> 9;
            case "minecraft:furnace", "minecraft:blast_furnace", "minecraft:smoker" -> 3;
            case "minecraft:brewing_stand" -> 5;
            default -> 27;
        };
        ItemStack[] contents = new ItemStack[size];
        for (Object value : items) {
            if (!(value instanceof Map<?, ?> item)) throw new IOException("Invalid schematic container item.");
            Object rawId = item.get("id");
            Object rawCount = item.get("Count") instanceof Number ? item.get("Count") : item.get("count");
            Object rawSlot = item.get("Slot") instanceof Number ? item.get("Slot") : item.get("slot");
            if (!(rawId instanceof String materialId) || !(rawCount instanceof Number count)
                    || !(rawSlot instanceof Number slot)) throw new IOException("Incomplete schematic item data.");
            int index = slot.intValue(), amount = count.intValue();
            if (index < 0 || index >= size || amount < 1 || amount > 127)
                throw new IOException("Schematic container item slot or count is out of range.");
            Material material = Material.matchMaterial(materialId);
            if (material == null || !material.isItem()) continue;
            contents[index] = new ItemStack(material, Math.min(amount, material.getMaxStackSize()));
        }
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (BukkitObjectOutputStream out = new BukkitObjectOutputStream(bytes)) {
                out.writeObject(contents);
            }
            return Base64.getEncoder().encodeToString(bytes.toByteArray());
        } catch (IOException ex) {
            throw new IOException("Could not serialize imported container contents.", ex);
        }
    }

    private static String[] readSignLines(Map<?, ?> data) throws IOException {
        String[] lines = new String[8];
        boolean found = false;
        found |= copySignMessages(data.get("front_text"), lines, 0);
        found |= copySignMessages(data.get("back_text"), lines, 4);
        if (!found) {
            for (int i = 0; i < 4; i++) {
                Object legacy = data.get("Text" + (i + 1));
                if (legacy instanceof String text) {
                    lines[i] = plainSignText(text);
                    found = true;
                }
            }
        }
        if (!found) return null;
        for (int i = 0; i < lines.length; i++) if (lines[i] == null) lines[i] = "";
        return lines;
    }

    private static boolean copySignMessages(Object raw, String[] target, int offset) throws IOException {
        if (!(raw instanceof Map<?, ?> side) || !(side.get("messages") instanceof List<?> messages)) return false;
        if (messages.size() > 4) throw new IOException("Sign contains too many text lines.");
        for (int i = 0; i < messages.size(); i++) {
            if (!(messages.get(i) instanceof String text)) throw new IOException("Invalid sign text.");
            target[offset + i] = plainSignText(text);
        }
        return true;
    }

    private static String plainSignText(String raw) {
        try {
            var component = net.kyori.adventure.text.serializer.gson.GsonComponentSerializer.gson().deserialize(raw);
            return net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText()
                    .serialize(component);
        } catch (RuntimeException ignored) {
            return raw.replaceAll("<[^>]*>", "").replace(String.valueOf((char) 0), "");
        }
    }

    private static long positionKey(int x, int y, int z) {
        return (((long) x) << 42) | (((long) y) << 21) | z;
    }

    /** Caps gzip expansion so a small compressed file cannot exhaust server memory. */
    static final class BoundedInputStream extends FilterInputStream {
        private long remaining;
        BoundedInputStream(InputStream input,long limit){super(input);remaining=limit;}
        @Override public int read() throws IOException {
            if(remaining==0){
                if(super.read()==-1)return -1;
                throw new IOException("Decompressed schematic exceeds the 128 MiB safety limit.");
            }
            int value=super.read();
            if(value!=-1)remaining--;
            return value;
        }
        @Override public int read(byte[] buffer,int offset,int length) throws IOException {
            if(length==0)return 0;
            if(remaining==0)return read()==-1?-1:0;
            int count=super.read(buffer,offset,(int)Math.min((long)length,remaining));
            if(count>0)remaining-=count;
            return count;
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

    static Object readPayload(DataInputStream in, int type, int depth, int[] remainingTags) throws IOException {
        if (depth > MAX_NBT_DEPTH) throw new IOException("NBT nesting limit exceeded.");
        if (remainingTags == null || remainingTags.length == 0 || --remainingTags[0] < 0)
            throw new IOException("NBT tag-count limit exceeded.");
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
                // Every list element consumes at least one tag. Reject impossible
                // lengths before allocating an attacker-controlled backing array.
                if (n > remainingTags[0])
                    throw new IOException("NBT list length exceeds the remaining tag budget.");
                List<Object> list = new ArrayList<>(n);
                for (int i = 0; i < n; i++) list.add(readPayload(in, child, depth + 1, remainingTags));
                yield list;
            }
            case 10 -> {
                Map<String, Object> map = new LinkedHashMap<>();
                int entries = 0;
                while (true) {
                    int child = in.readUnsignedByte();
                    if (child == 0) break;
                    if (++entries > MAX_COMPOUND_ENTRIES)
                        throw new IOException("NBT compound entry limit exceeded.");
                    String name = readString(in);
                    if (map.put(name, readPayload(in, child, depth + 1, remainingTags)) != null)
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
