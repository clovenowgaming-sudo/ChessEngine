package com.vinz.chessengine.ai;

import com.vinz.chessengine.engine.Board;
import com.vinz.chessengine.engine.Piece;

/**
 * Fungsi evaluasi posisi: nilai material + piece-square table klasik.
 * Skor positif = menguntungkan putih, negatif = menguntungkan hitam.
 */
public final class Evaluator {

    public static final int PAWN_VALUE = 100;
    public static final int KNIGHT_VALUE = 320;
    public static final int BISHOP_VALUE = 330;
    public static final int ROOK_VALUE = 500;
    public static final int QUEEN_VALUE = 900;
    public static final int KING_VALUE = 20000;

    private static int pieceValue(int type) {
        switch (type) {
            case Piece.PAWN: return PAWN_VALUE;
            case Piece.KNIGHT: return KNIGHT_VALUE;
            case Piece.BISHOP: return BISHOP_VALUE;
            case Piece.ROOK: return ROOK_VALUE;
            case Piece.QUEEN: return QUEEN_VALUE;
            case Piece.KING: return KING_VALUE;
            default: return 0;
        }
    }

    // Piece-square table (sudut pandang putih, rank 0 = baris 1). Nilai dalam centipawn.
    private static final int[] PAWN_PST = {
            0, 0, 0, 0, 0, 0, 0, 0,
            5, 10, 10, -20, -20, 10, 10, 5,
            5, -5, -10, 0, 0, -10, -5, 5,
            0, 0, 0, 20, 20, 0, 0, 0,
            5, 5, 10, 25, 25, 10, 5, 5,
            10, 10, 20, 30, 30, 20, 10, 10,
            50, 50, 50, 50, 50, 50, 50, 50,
            0, 0, 0, 0, 0, 0, 0, 0
    };
    private static final int[] KNIGHT_PST = {
            -50, -40, -30, -30, -30, -30, -40, -50,
            -40, -20, 0, 5, 5, 0, -20, -40,
            -30, 5, 10, 15, 15, 10, 5, -30,
            -30, 0, 15, 20, 20, 15, 0, -30,
            -30, 5, 15, 20, 20, 15, 5, -30,
            -30, 0, 10, 15, 15, 10, 0, -30,
            -40, -20, 0, 0, 0, 0, -20, -40,
            -50, -40, -30, -30, -30, -30, -40, -50
    };
    private static final int[] BISHOP_PST = {
            -20, -10, -10, -10, -10, -10, -10, -20,
            -10, 5, 0, 0, 0, 0, 5, -10,
            -10, 10, 10, 10, 10, 10, 10, -10,
            -10, 0, 10, 10, 10, 10, 0, -10,
            -10, 5, 5, 10, 10, 5, 5, -10,
            -10, 0, 5, 10, 10, 5, 0, -10,
            -10, 0, 0, 0, 0, 0, 0, -10,
            -20, -10, -10, -10, -10, -10, -10, -20
    };
    private static final int[] ROOK_PST = {
            0, 0, 0, 5, 5, 0, 0, 0,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            -5, 0, 0, 0, 0, 0, 0, -5,
            5, 10, 10, 10, 10, 10, 10, 5,
            0, 0, 0, 0, 0, 0, 0, 0
    };
    private static final int[] QUEEN_PST = {
            -20, -10, -10, -5, -5, -10, -10, -20,
            -10, 0, 0, 0, 0, 0, 0, -10,
            -10, 0, 5, 5, 5, 5, 0, -10,
            -5, 0, 5, 5, 5, 5, 0, -5,
            0, 0, 5, 5, 5, 5, 0, -5,
            -10, 5, 5, 5, 5, 5, 0, -10,
            -10, 0, 5, 0, 0, 0, 0, -10,
            -20, -10, -10, -5, -5, -10, -10, -20
    };
    private static final int[] KING_PST_MIDDLE = {
            20, 30, 10, 0, 0, 10, 30, 20,
            20, 20, 0, 0, 0, 0, 20, 20,
            -10, -20, -20, -20, -20, -20, -20, -10,
            -20, -30, -30, -40, -40, -30, -30, -20,
            -30, -40, -40, -50, -50, -40, -40, -30,
            -30, -40, -40, -50, -50, -40, -40, -30,
            -30, -40, -40, -50, -50, -40, -40, -30,
            -30, -40, -40, -50, -50, -40, -40, -30
    };
    private static final int[] KING_PST_END = {
            -50, -30, -30, -30, -30, -30, -30, -50,
            -30, -30, 0, 0, 0, 0, -30, -30,
            -30, -10, 20, 30, 30, 20, -10, -30,
            -30, -10, 30, 40, 40, 30, -10, -30,
            -30, -10, 30, 40, 40, 30, -10, -30,
            -30, -10, 20, 30, 30, 20, -10, -30,
            -30, -20, -10, 0, 0, -10, -20, -30,
            -50, -40, -30, -20, -20, -30, -40, -50
    };

    private static int pstValue(int type, int square, int color, boolean endgame) {
        int idx = (color == Piece.WHITE) ? (56 - (square / 8) * 8 + (square % 8)) : square;
        // Konversi index agar PST (ditulis dari sudut pandang rank8->rank1) sesuai; lihat flip di bawah.
        idx = flipIndexForColor(square, color);
        switch (type) {
            case Piece.PAWN: return PAWN_PST[idx];
            case Piece.KNIGHT: return KNIGHT_PST[idx];
            case Piece.BISHOP: return BISHOP_PST[idx];
            case Piece.ROOK: return ROOK_PST[idx];
            case Piece.QUEEN: return QUEEN_PST[idx];
            case Piece.KING: return endgame ? KING_PST_END[idx] : KING_PST_MIDDLE[idx];
            default: return 0;
        }
    }

    /** Tabel di atas ditulis dengan baris pertama = rank 8 (sudut pandang putih melihat dari atas). */
    private static int flipIndexForColor(int square, int color) {
        int file = square % 8;
        int rank = square / 8;
        if (color == Piece.WHITE) {
            int tableRow = 7 - rank;
            return tableRow * 8 + file;
        } else {
            int tableRow = rank;
            return tableRow * 8 + file;
        }
    }

    private static boolean isEndgame(Board b) {
        int queens = 0, nonPawnMaterial = 0;
        for (int p : b.squares) {
            if (p == Piece.NONE) continue;
            int t = Piece.type(p);
            if (t == Piece.QUEEN) queens++;
            if (t != Piece.PAWN && t != Piece.KING) nonPawnMaterial += pieceValue(t);
        }
        return queens == 0 || nonPawnMaterial < 1600;
    }

    /** Evaluasi statis posisi dari sudut pandang putih (positif = bagus untuk putih). */
    public static int evaluate(Board b) {
        int score = 0;
        boolean endgame = isEndgame(b);
        for (int s = 0; s < 64; s++) {
            int p = b.squares[s];
            if (p == Piece.NONE) continue;
            int type = Piece.type(p);
            int color = Piece.color(p);
            int value = pieceValue(type) + pstValue(type, s, color, endgame);
            score += (color == Piece.WHITE) ? value : -value;
        }
        return score;
    }
}
