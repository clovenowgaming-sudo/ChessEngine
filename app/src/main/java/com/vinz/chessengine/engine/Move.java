package com.vinz.chessengine.engine;

/** Satu langkah catur, termasuk flag untuk castling, en passant, dan promosi. */
public final class Move {
    public static final int FLAG_NONE = 0;
    public static final int FLAG_DOUBLE_PAWN = 1;
    public static final int FLAG_EN_PASSANT = 2;
    public static final int FLAG_CASTLE_KINGSIDE = 3;
    public static final int FLAG_CASTLE_QUEENSIDE = 4;
    public static final int FLAG_PROMOTE_QUEEN = 5;
    public static final int FLAG_PROMOTE_ROOK = 6;
    public static final int FLAG_PROMOTE_BISHOP = 7;
    public static final int FLAG_PROMOTE_KNIGHT = 8;

    public final int from;
    public final int to;
    public final int flag;
    public final int movedPiece;
    public final int capturedPiece;

    public Move(int from, int to, int flag, int movedPiece, int capturedPiece) {
        this.from = from;
        this.to = to;
        this.flag = flag;
        this.movedPiece = movedPiece;
        this.capturedPiece = capturedPiece;
    }

    public boolean isPromotion() {
        return flag >= FLAG_PROMOTE_QUEEN && flag <= FLAG_PROMOTE_KNIGHT;
    }

    public int promotionType() {
        switch (flag) {
            case FLAG_PROMOTE_QUEEN: return Piece.QUEEN;
            case FLAG_PROMOTE_ROOK: return Piece.ROOK;
            case FLAG_PROMOTE_BISHOP: return Piece.BISHOP;
            case FLAG_PROMOTE_KNIGHT: return Piece.KNIGHT;
            default: return Piece.NONE;
        }
    }

    public boolean isCapture() {
        return capturedPiece != Piece.NONE || flag == FLAG_EN_PASSANT;
    }

    public boolean isCastle() {
        return flag == FLAG_CASTLE_KINGSIDE || flag == FLAG_CASTLE_QUEENSIDE;
    }

    public static String squareName(int sq) {
        int file = sq % 8;
        int rank = sq / 8;
        return "" + (char) ('a' + file) + (char) ('1' + rank);
    }

    @Override
    public String toString() {
        String s = squareName(from) + squareName(to);
        if (isPromotion()) {
            s += Character.toLowerCase(Piece.toChar(promotionType()));
        }
        return s;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Move)) return false;
        Move m = (Move) o;
        return m.from == from && m.to == to && m.flag == flag;
    }

    @Override
    public int hashCode() {
        return from * 1000 + to * 10 + flag;
    }
}
