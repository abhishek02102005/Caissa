package com.caissa.engine.board;

/**
 * Legal move-generation validation.
 *
 * Move lists are preallocated by ply so recursion does not allocate a new
 * list at every node.
 */
public final class Perft {
    private static final int MAX_DEPTH = 128;

    private final MoveGenerator generator = new MoveGenerator();
    private final MoveList[] moveLists = new MoveList[MAX_DEPTH];

    public Perft() {
        for (int index = 0; index < moveLists.length; index++) {
            moveLists[index] = new MoveList();
        }
    }

    public long run(Board board, int depth) {
        if (depth < 0 || depth >= MAX_DEPTH) {
            throw new IllegalArgumentException(
                    "Depth must be between 0 and " + (MAX_DEPTH - 1));
        }

        return search(board, depth, 0);
    }

    private long search(Board board, int depth, int ply) {
        if (depth == 0) {
            return 1L;
        }

        MoveList moves = moveLists[ply];
        generator.generateLegal(board, moves);

        if (depth == 1) {
            return moves.size();
        }

        long nodes = 0L;

        for (int index = 0; index < moves.size(); index++) {
            int move = moves.get(index);

            board.makeMove(move);
            nodes += search(board, depth - 1, ply + 1);
            board.unmakeMove();
        }

        return nodes;
    }

    public void divide(Board board, int depth) {
        if (depth < 1) {
            throw new IllegalArgumentException(
                    "Divide depth must be at least 1");
        }

        MoveList rootMoves = new MoveList();
        generator.generateLegal(board, rootMoves);

        long total = 0L;

        for (int index = 0; index < rootMoves.size(); index++) {
            int move = rootMoves.get(index);

            board.makeMove(move);
            long nodes = search(board, depth - 1, 1);
            board.unmakeMove();

            total += nodes;
            System.out.println(Move.toUci(move) + ": " + nodes);
        }

        System.out.println("Total: " + total);
    }
}
