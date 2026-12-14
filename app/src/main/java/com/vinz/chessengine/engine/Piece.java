package com.vinz.chessengine.engine;

/** Representasi bidak catur: tipe + warna, dikemas dalam satu int untuk efisiensi. */
public final class Piece {
    public static final int NONE = 0;
    public static final int PAWN = 1;
    public static final int KNIGHT = 2;
    public static final int BISHOP = 3;
    public static final int ROOK = 4;
    public static final int QUEEN = 5;
    public static final int KING = 6;

    public static final int WHITE = 0;
    public static final int BLACK = 8;

    public static int make(int type, int color) {
        return type | color;
    }

    public static int type(int piece) {
        return piece & 7;
    }

    public static int color(int piece) {
        return piece & 8;
    }

    public static boolean isWhite(int piece) {
        return piece != NONE && color(piece) == WHITE;
    }

    public static boolean isBlack(int piece) {
        return piece != NONE && color(piece) == BLACK;
    }

    public static int opponent(int color) {
        return color == WHITE ? BLACK : WHITE;
    }

    public static char toChar(int piece) {
        int t = type(piece);
        char c;
        switch (t) {
            case PAWN: c = 'p'; break;
            case KNIGHT: c = 'n'; break;
            case BISHOP: c = 'b'; break;
            case ROOK: c = 'r'; break;
            case QUEEN: c = 'q'; break;
            case KING: c = 'k'; break;
            default: return ' ';
        }
        return isWhite(piece) ? Character.toUpperCase(c) : c;
    }

    private Piece() {}
}
