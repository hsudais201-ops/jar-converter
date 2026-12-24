package com.vissmp.smartgen.generation;

import org.bukkit.block.structure.StructureRotation;
import java.util.Locale;

/** Pure validation for administrator-adjustable generation settings. */
public final class GenerationSettingsValidator {
    public record Setting(String path, Object value) {}
    private GenerationSettingsValidator() {}

    public static Setting parse(String key, String raw) {
        if (key == null || raw == null) throw new IllegalArgumentException("Setting and value are required.");
        return switch (key.toLowerCase(Locale.ROOT)) {
            case "chance" -> {
                double n = number(raw, 0, 1, "Chance must be between 0 and 1.");
                yield new Setting("generation.chance-per-chunk", n);
            }
            case "spacing" -> new Setting("generation.min-spacing",
                    number(raw, 0, 10_000_000, "Spacing must be between 0 and 10000000."));
            case "mindistance" -> new Setting("generation.min-distance-from-spawn",
                    number(raw, 0, 10_000_000, "Minimum distance must be between 0 and 10000000."));
            case "maxdistance" -> new Setting("generation.max-distance-from-spawn",
                    number(raw, 0, 10_000_000, "Maximum distance must be between 0 and 10000000."));
            case "attempts" -> {
                int n;
                try { n = Integer.parseInt(raw); }
                catch (NumberFormatException ex) { throw new IllegalArgumentException("Attempts must be an integer."); }
                if (n < 1 || n > 16) throw new IllegalArgumentException("Attempts must be between 1 and 16.");
                yield new Setting("generation.placement-attempts-per-structure", n);
            }
            case "candidates" -> {
                int n;
                try { n = Integer.parseInt(raw); }
                catch (NumberFormatException ex) { throw new IllegalArgumentException("Candidates must be an integer."); }
                if (n < 1 || n > 20) throw new IllegalArgumentException("Candidates must be between 1 and 20.");
                yield new Setting("generation.max-candidates-per-chunk", n);
            }
            case "repeatcooldown" -> {
                int n;
                try { n = Integer.parseInt(raw); }
                catch (NumberFormatException ex) { throw new IllegalArgumentException("Repeat cooldown must be an integer."); }
                if (n < 0 || n > 100) throw new IllegalArgumentException("Repeat cooldown must be between 0 and 100.");
                yield new Setting("generation.structure-repeat-cooldown", n);
            }
            case "terrain" -> {
                int n;
                try { n = Integer.parseInt(raw); }
                catch (NumberFormatException ex) { throw new IllegalArgumentException("Terrain delta must be an integer."); }
                if (n < 0 || n > 64) throw new IllegalArgumentException("Terrain delta must be between 0 and 64.");
                yield new Setting("generation.max-terrain-delta", n);
            }
            case "searchradius" -> {
                int n = integer(raw, "Search radius must be an integer.");
                if (n < 0 || n > 64) throw new IllegalArgumentException("Search radius must be between 0 and 64.");
                yield new Setting("generation.manual-search-radius", n);
            }
            case "searchstep" -> {
                int n = integer(raw, "Search step must be an integer.");
                if (n < 1 || n > 8) throw new IllegalArgumentException("Search step must be between 1 and 8.");
                yield new Setting("generation.manual-search-step", n);
            }
            case "searchcandidates" -> {
                int n = integer(raw, "Search candidates must be an integer.");
                if (n < 1 || n > 512) throw new IllegalArgumentException("Search candidates must be between 1 and 512.");
                yield new Setting("generation.manual-search-max-candidates", n);
            }
            case "searchsamples" -> {
                int n = integer(raw, "Search sample budget must be an integer.");
                if (n < 1 || n > 50_000_000) throw new IllegalArgumentException("Search sample budget must be between 1 and 50000000.");
                yield new Setting("generation.manual-search-max-sample-blocks", n);
            }
            case "rotation" -> {
                String value = raw.toUpperCase(Locale.ROOT);
                if (!value.equals("RANDOM")) {
                    try { StructureRotation.valueOf(value); }
                    catch (IllegalArgumentException ex) { throw new IllegalArgumentException("Invalid rotation."); }
                }
                yield new Setting("generation.rotation", value);
            }
            case "mirror" -> {
                if (!raw.equalsIgnoreCase("true") && !raw.equalsIgnoreCase("false"))
                    throw new IllegalArgumentException("Mirror must be true or false.");
                yield new Setting("generation.random-mirror", Boolean.parseBoolean(raw));
            }
            case "mode" -> {
                String value = raw.toUpperCase(Locale.ROOT);
                try { PlacementModeCalculator.Mode.valueOf(value); }
                catch (IllegalArgumentException ex) {
                    throw new IllegalArgumentException("Mode must be SKY, LAND or UNDERGROUND.");
                }
                yield new Setting("generation.placement-mode", value);
            }
            default -> throw new IllegalArgumentException("Unknown setting. Use chance, spacing, mindistance, maxdistance, terrain, repeatcooldown, attempts, candidates, rotation, mirror, mode, searchradius, searchstep, searchcandidates or searchsamples.");
        };
    }

    private static int integer(String raw, String message) {
        try { return Integer.parseInt(raw); }
        catch (NumberFormatException ex) { throw new IllegalArgumentException(message); }
    }

    private static double number(String raw, double min, double max, String message) {
        final double value;
        try { value = Double.parseDouble(raw); }
        catch (NumberFormatException ex) { throw new IllegalArgumentException(message); }
        if (!Double.isFinite(value) || value < min || value > max) throw new IllegalArgumentException(message);
        return value;
    }
}
