package com.caissa.engine.board;

/**
 * Fixed-capacity list of encoded moves. No allocation after construction,
 * no boxing. Reused by clearing rather than reallocating.
 */
public final class MoveList {
    public static final int MAX_MOVES = 256;

    private final int[] moves = new int[MAX_MOVES];
    private int size;

    public void clear() {
        size = 0;
    }

    public void add(int move) {
        moves[size++] = move;
    }

    public int size() {
        return size;
    }

    public int get(int index) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("Move index: " + index);
        }
        return moves[index];
    }

    public void swap(int first, int second) {
        if (first < 0 || first >= size || second < 0 || second >= size) {
            throw new IndexOutOfBoundsException();
        }

        int temporary = moves[first];
        moves[first] = moves[second];
        moves[second] = temporary;
    }

    public boolean contains(int move) {
        for (int i = 0; i < size; i++) {
            if (moves[i] == move) {
                return true;
            }
        }
        return false;
    }
}
