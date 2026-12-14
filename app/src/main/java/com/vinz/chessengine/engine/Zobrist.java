package com.vinz.chessengine.engine;

import java.util.Random;

/** Hashing Zobrist untuk mendeteksi posisi berulang (threefold repetition) & transposition table AI. */
public final class Zobrist {
    private static final long[][] PIECE_SQUARE = new long[16][64]; // index piece (0-15) x square
    private static final long SIDE_TO_MOVE;
    private static final long[] CASTLING = new long[4]; // wck, wcq, bck, bcq
    private static final long[] EN_PASSANT_FILE = new long[8];

    static {
        Random rnd = new Random(0xC0FFEE123456L);
        for (int p = 0; p < 16; p++) {
            for (int s = 0; s < 64; s++) {
                PIECE_SQUARE[p][s] = rnd.nextLong();
            }
        }
        SIDE_TO_MOVE = rnd.nextLong();
        for (int i = 0; i < 4; i++) CASTLING[i] = rnd.nextLong();
        for (int i = 0; i < 8; i++) EN_PASSANT_FILE[i] = rnd.nextLong();
    }

    public static long computeKey(Board b) {
        long key = 0L;
        for (int s = 0; s < 64; s++) {
            int p = b.squares[s];
            if (p != Piece.NONE) key ^= PIECE_SQUARE[p][s];
        }
        if (b.sideToMove == Piece.BLACK) key ^= SIDE_TO_MOVE;
        if (b.whiteCastleKing) key ^= CASTLING[0];
        if (b.whiteCastleQueen) key ^= CASTLING[1];
        if (b.blackCastleKing) key ^= CASTLING[2];
        if (b.blackCastleQueen) key ^= CASTLING[3];
        if (b.enPassantSquare != -1) key ^= EN_PASSANT_FILE[Board.file(b.enPassantSquare)];
        return key;
    }

    private Zobrist() {}
}
