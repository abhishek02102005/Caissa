package com.caissa.engine.search;

import java.util.Arrays;

/**
 * Fixed-size primitive transposition table.
 *
 * One entry is stored per index. Deeper entries are preferred, while entries
 * from an old generation may be replaced by shallower searches.
 */
public final class TranspositionTable {
    public static final int EXACT = 0;
    public static final int LOWER_BOUND = 1;
    public static final int UPPER_BOUND = 2;

    private long[] keys;
    private int[] moves;
    private int[] scores;
    private byte[] depths;
    private byte[] flags;
    private byte[] generations;

    private int mask;
    private int generation = 1;
    private int used;

    public TranspositionTable(int megabytes) {
        resize(megabytes);
    }

    public void resize(int megabytes) {
        if (megabytes < 1) {
            throw new IllegalArgumentException(
                    "Hash size must be at least 1 MB");
        }

        long requestedBytes = megabytes * 1024L * 1024L;
        long estimatedEntryBytes = 24L;
        long requestedEntries = Math.max(
                1_024L,
                requestedBytes / estimatedEntryBytes);

        int capacity = 1;

        while ((long) capacity * 2L <= requestedEntries
                && capacity < (1 << 26)) {
            capacity <<= 1;
        }

        keys = new long[capacity];
        moves = new int[capacity];
        scores = new int[capacity];
        depths = new byte[capacity];
        flags = new byte[capacity];
        generations = new byte[capacity];

        mask = capacity - 1;
        used = 0;
        generation = 1;
    }

    public void clear() {
        Arrays.fill(keys, 0L);
        Arrays.fill(moves, 0);
        Arrays.fill(scores, 0);
        Arrays.fill(depths, (byte) 0);
        Arrays.fill(flags, (byte) 0);
        Arrays.fill(generations, (byte) 0);

        used = 0;
        generation = 1;
    }

    public void newSearch() {
        generation = (generation + 1) & 0xFF;

        if (generation == 0) {
            generation = 1;
        }
    }

    public int find(long key) {
        int index = index(key);

        return keys[index] == key && generations[index] != 0
                ? index
                : -1;
    }

    public void store(
            long key,
            int depth,
            int score,
            int flag,
            int move) {

        int index = index(key);
        boolean occupied = generations[index] != 0;
        boolean sameKey = occupied && keys[index] == key;
        boolean oldGeneration = occupied
                && Byte.toUnsignedInt(generations[index]) != generation;

        if (occupied
                && !sameKey
                && !oldGeneration
                && Byte.toUnsignedInt(depths[index]) > depth) {
            return;
        }

        if (!occupied) {
            used++;
        }

        keys[index] = key;
        moves[index] = move;
        scores[index] = score;
        depths[index] = (byte) Math.min(depth, 127);
        flags[index] = (byte) flag;
        generations[index] = (byte) generation;
    }

    public int move(int index) {
        return moves[index];
    }

    public int score(int index) {
        return scores[index];
    }

    public int depth(int index) {
        return Byte.toUnsignedInt(depths[index]);
    }

    public int flag(int index) {
        return Byte.toUnsignedInt(flags[index]);
    }

    public int hashFull() {
        return (int) Math.min(
                1_000L,
                used * 1_000L / keys.length);
    }

    public int capacity() {
        return keys.length;
    }

    private int index(long key) {
        long mixed = key ^ (key >>> 32);
        return ((int) mixed) & mask;
    }
}
