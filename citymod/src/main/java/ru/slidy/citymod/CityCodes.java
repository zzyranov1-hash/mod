package ru.slidy.citymod;

import net.minecraft.util.math.BlockPos;

/**
 * Deterministic 4-digit code for every keypad. The same position always yields the same code,
 * so the code never needs to be stored anywhere.
 */
public final class CityCodes {
    private CityCodes() {
    }

    public static String codeFor(BlockPos pos) {
        long h = 0x9E3779B97F4A7C15L;
        h = (h ^ (long) pos.getX() * 341873128712L) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (long) pos.getY() * 132897987541L) * 0x94D049BB133111EBL;
        h = h ^ (h >>> 29) ^ (long) pos.getZ() * 42317861L;
        h ^= (h >>> 32);
        int value = (int) Math.floorMod(h, 9000L) + 1000;
        return Integer.toString(value);
    }
}
