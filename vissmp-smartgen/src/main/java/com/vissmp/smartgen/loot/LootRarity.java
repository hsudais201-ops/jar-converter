package com.vissmp.smartgen.loot;

import java.util.random.RandomGenerator;

/** Vanilla-style tooltip rarity bands with configurable relative drop weights. */
public enum LootRarity {
    COMMON, UNCOMMON, RARE, EPIC;

    public static LootRarity roll(RandomGenerator random, int common, int uncommon, int rare, int epic) {
        if (random == null) throw new IllegalArgumentException("Random source is required.");
        int total = checkedTotal(common, uncommon, rare, epic);
        return fromRoll(random.nextInt(total), common, uncommon, rare, epic);
    }

    /** Deterministic weighted selection; roll must be in [0, totalWeight). */
    public static LootRarity fromRoll(int roll, int common, int uncommon, int rare, int epic) {
        int total = checkedTotal(common, uncommon, rare, epic);
        if (roll < 0 || roll >= total) throw new IllegalArgumentException("Roll is outside the weight range.");
        if ((roll -= common) < 0) return COMMON;
        if ((roll -= uncommon) < 0) return UNCOMMON;
        if ((roll -= rare) < 0) return RARE;
        return EPIC;
    }

    private static int checkedTotal(int common, int uncommon, int rare, int epic) {
        if (common < 0 || uncommon < 0 || rare < 0 || epic < 0)
            throw new IllegalArgumentException("Rarity weights cannot be negative.");
        int total = Math.addExact(Math.addExact(common, uncommon), Math.addExact(rare, epic));
        if (total < 1) throw new IllegalArgumentException("At least one rarity weight must be positive.");
        return total;
    }
}
