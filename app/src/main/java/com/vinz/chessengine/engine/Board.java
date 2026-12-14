package com.vinz.chessengine.engine;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Papan catur 8x8 (indeks 0..63, 0 = a1, 63 = h8) dengan generator langkah lengkap
 * (termasuk castling, en passant, promosi), make/unmake move, dan deteksi
 * check / checkmate / stalemate / draw. Ditulis dari nol tanpa library eksternal.
 */
public class Board {

    public final int[] squares = new int[64];
    public int sideToMove = Piece.WHITE;

    public boolean whiteCastleKing = true;
    public boolean whiteCastleQueen = true;
    public boolean blackCastleKing = true;
    public boolean blackCastleQueen = true;

    public int enPassantSquare = -1; // kotak target en passant, -1 jika tidak ada
    public int halfmoveClock = 0;
    public int fullmoveNumber = 1;

    public long zobristKey = 0L;

    /** Riwayat posisi (zobrist key) untuk deteksi repetisi 3x. */
    private final Map<Long, Integer> positionCounts = new HashMap<>();

    private static class UndoState {
        int[] squares;
        int sideToMove;
        boolean wck, wcq, bck, bcq;
        int enPassantSquare;
        int halfmoveClock;
        int fullmoveNumber;
        long zobristKey;
    }

    private final Deque<UndoState> undoStack = new ArrayDeque<>();

    public Board() {
        setupStartingPosition();
    }

    public static int file(int sq) { return sq % 8; }
    public static int rank(int sq) { return sq / 8; }
    public static int sq(int file, int rank) { return rank * 8 + file; }
    public static boolean onBoard(int f, int r) { return f >= 0 && f < 8 && r >= 0 && r < 8; }

    public void setupStartingPosition() {
        for (int i = 0; i < 64; i++) squares[i] = Piece.NONE;
        int[] backRank = {Piece.ROOK, Piece.KNIGHT, Piece.BISHOP, Piece.QUEEN,
                Piece.KING, Piece.BISHOP, Piece.KNIGHT, Piece.ROOK};
        for (int f = 0; f < 8; f++) {
            squares[sq(f, 0)] = Piece.make(backRank[f], Piece.WHITE);
            squares[sq(f, 1)] = Piece.make(Piece.PAWN, Piece.WHITE);
            squares[sq(f, 6)] = Piece.make(Piece.PAWN, Piece.BLACK);
            squares[sq(f, 7)] = Piece.make(backRank[f], Piece.BLACK);
        }
        sideToMove = Piece.WHITE;
        whiteCastleKing = whiteCastleQueen = blackCastleKing = blackCastleQueen = true;
        enPassantSquare = -1;
        halfmoveClock = 0;
        fullmoveNumber = 1;
        undoStack.clear();
        positionCounts.clear();
        zobristKey = Zobrist.computeKey(this);
        recordPosition();
    }

    private void recordPosition() {
        positionCounts.merge(zobristKey, 1, Integer::sum);
    }

    private void unrecordPosition(long key) {
        Integer c = positionCounts.get(key);
        if (c == null) return;
        if (c <= 1) positionCounts.remove(key);
        else positionCounts.put(key, c - 1);
    }

    public int repetitionCount() {
        Integer c = positionCounts.get(zobristKey);
        return c == null ? 1 : c;
    }

    public int kingSquare(int color) {
        int target = Piece.make(Piece.KING, color);
        for (int i = 0; i < 64; i++) if (squares[i] == target) return i;
        return -1;
    }

    // ---------------------------------------------------------------
    // Deteksi serangan / check
    // ---------------------------------------------------------------

    private static final int[] KNIGHT_OFF_F = {1, 2, 2, 1, -1, -2, -2, -1};
    private static final int[] KNIGHT_OFF_R = {2, 1, -1, -2, -2, -1, 1, 2};
    private static final int[] KING_OFF_F = {1, 1, 0, -1, -1, -1, 0, 1};
    private static final int[] KING_OFF_R = {0, 1, 1, 1, 0, -1, -1, -1};
    private static final int[] BISHOP_DIR_F = {1, 1, -1, -1};
    private static final int[] BISHOP_DIR_R = {1, -1, 1, -1};
    private static final int[] ROOK_DIR_F = {1, -1, 0, 0};
    private static final int[] ROOK_DIR_R = {0, 0, 1, -1};

    /** True jika kotak sq diserang oleh salah satu bidak milik byColor. */
    public boolean isSquareAttacked(int sq, int byColor) {
        int f = file(sq), r = rank(sq);

        for (int i = 0; i < 8; i++) {
            int nf = f + KNIGHT_OFF_F[i], nr = r + KNIGHT_OFF_R[i];
            if (onBoard(nf, nr) && squares[sq(nf, nr)] == Piece.make(Piece.KNIGHT, byColor)) return true;
        }
        for (int i = 0; i < 8; i++) {
            int nf = f + KING_OFF_F[i], nr = r + KING_OFF_R[i];
            if (onBoard(nf, nr) && squares[sq(nf, nr)] == Piece.make(Piece.KING, byColor)) return true;
        }
        for (int d = 0; d < 4; d++) {
            int nf = f + BISHOP_DIR_F[d], nr = r + BISHOP_DIR_R[d];
            while (onBoard(nf, nr)) {
                int p = squares[sq(nf, nr)];
                if (p != Piece.NONE) {
                    if (Piece.color(p) == byColor && (Piece.type(p) == Piece.BISHOP || Piece.type(p) == Piece.QUEEN)) return true;
                    break;
                }
                nf += BISHOP_DIR_F[d]; nr += BISHOP_DIR_R[d];
            }
        }
        for (int d = 0; d < 4; d++) {
            int nf = f + ROOK_DIR_F[d], nr = r + ROOK_DIR_R[d];
            while (onBoard(nf, nr)) {
                int p = squares[sq(nf, nr)];
                if (p != Piece.NONE) {
                    if (Piece.color(p) == byColor && (Piece.type(p) == Piece.ROOK || Piece.type(p) == Piece.QUEEN)) return true;
                    break;
                }
                nf += ROOK_DIR_F[d]; nr += ROOK_DIR_R[d];
            }
        }
        int pawnRankDir = (byColor == Piece.WHITE) ? -1 : 1;
        for (int df : new int[]{-1, 1}) {
            int nf = f + df, nr = r + pawnRankDir;
            if (onBoard(nf, nr) && squares[sq(nf, nr)] == Piece.make(Piece.PAWN, byColor)) return true;
        }
        return false;
    }

    public boolean isInCheck(int color) {
        int ks = kingSquare(color);
        return ks != -1 && isSquareAttacked(ks, Piece.opponent(color));
    }

    // ---------------------------------------------------------------
    // Generator langkah
    // ---------------------------------------------------------------

    /** Semua langkah legal untuk sideToMove saat ini (sudah difilter agar raja sendiri tidak check). */
    public List<Move> generateLegalMoves() {
        List<Move> pseudo = generatePseudoLegalMoves(sideToMove);
        List<Move> legal = new ArrayList<>();
        int mover = sideToMove;
        for (Move m : pseudo) {
            makeMove(m);
            if (!isInCheck(mover)) {
                legal.add(m);
            }
            unmakeMove();
        }
        return legal;
    }

    public List<Move> generateLegalMovesFrom(int fromSquare) {
        List<Move> result = new ArrayList<>();
        for (Move m : generateLegalMoves()) if (m.from == fromSquare) result.add(m);
        return result;
    }

    private List<Move> generatePseudoLegalMoves(int color) {
        List<Move> moves = new ArrayList<>();
        for (int from = 0; from < 64; from++) {
            int piece = squares[from];
            if (piece == Piece.NONE || Piece.color(piece) != color) continue;
            switch (Piece.type(piece)) {
                case Piece.PAWN: genPawnMoves(from, color, moves); break;
                case Piece.KNIGHT: genKnightMoves(from, color, moves); break;
                case Piece.BISHOP: genSlidingMoves(from, color, moves, BISHOP_DIR_F, BISHOP_DIR_R); break;
                case Piece.ROOK: genSlidingMoves(from, color, moves, ROOK_DIR_F, ROOK_DIR_R); break;
                case Piece.QUEEN:
                    genSlidingMoves(from, color, moves, BISHOP_DIR_F, BISHOP_DIR_R);
                    genSlidingMoves(from, color, moves, ROOK_DIR_F, ROOK_DIR_R);
                    break;
                case Piece.KING: genKingMoves(from, color, moves); break;
            }
        }
        return moves;
    }

    private void genPawnMoves(int from, int color, List<Move> moves) {
        int f = file(from), r = rank(from);
        int dir = (color == Piece.WHITE) ? 1 : -1;
        int startRank = (color == Piece.WHITE) ? 1 : 6;
        int promoteRank = (color == Piece.WHITE) ? 7 : 0;
        int piece = squares[from];

        int oneR = r + dir;
        if (onBoard(f, oneR) && squares[sq(f, oneR)] == Piece.NONE) {
            addPawnMoveOrPromotion(from, sq(f, oneR), piece, Piece.NONE, oneR == promoteRank, moves);
            if (r == startRank) {
                int twoR = r + 2 * dir;
                if (squares[sq(f, twoR)] == Piece.NONE) {
                    moves.add(new Move(from, sq(f, twoR), Move.FLAG_DOUBLE_PAWN, piece, Piece.NONE));
                }
            }
        }
        for (int df : new int[]{-1, 1}) {
            int cf = f + df, cr = r + dir;
            if (!onBoard(cf, cr)) continue;
            int to = sq(cf, cr);
            int target = squares[to];
            if (target != Piece.NONE && Piece.color(target) != color) {
                addPawnMoveOrPromotion(from, to, piece, target, cr == promoteRank, moves);
            } else if (target == Piece.NONE && to == enPassantSquare) {
                moves.add(new Move(from, to, Move.FLAG_EN_PASSANT, piece, Piece.make(Piece.PAWN, Piece.opponent(color))));
            }
        }
    }

    private void addPawnMoveOrPromotion(int from, int to, int piece, int captured, boolean promote, List<Move> moves) {
        if (promote) {
            moves.add(new Move(from, to, Move.FLAG_PROMOTE_QUEEN, piece, captured));
            moves.add(new Move(from, to, Move.FLAG_PROMOTE_ROOK, piece, captured));
            moves.add(new Move(from, to, Move.FLAG_PROMOTE_BISHOP, piece, captured));
            moves.add(new Move(from, to, Move.FLAG_PROMOTE_KNIGHT, piece, captured));
        } else {
            moves.add(new Move(from, to, Move.FLAG_NONE, piece, captured));
        }
    }

    private void genKnightMoves(int from, int color, List<Move> moves) {
        int f = file(from), r = rank(from);
        int piece = squares[from];
        for (int i = 0; i < 8; i++) {
            int nf = f + KNIGHT_OFF_F[i], nr = r + KNIGHT_OFF_R[i];
            if (!onBoard(nf, nr)) continue;
            int to = sq(nf, nr);
            int target = squares[to];
            if (target == Piece.NONE || Piece.color(target) != color) {
                moves.add(new Move(from, to, Move.FLAG_NONE, piece, target));
            }
        }
    }

    private void genKingMoves(int from, int color, List<Move> moves) {
        int f = file(from), r = rank(from);
        int piece = squares[from];
        for (int i = 0; i < 8; i++) {
            int nf = f + KING_OFF_F[i], nr = r + KING_OFF_R[i];
            if (!onBoard(nf, nr)) continue;
            int to = sq(nf, nr);
            int target = squares[to];
            if (target == Piece.NONE || Piece.color(target) != color) {
                moves.add(new Move(from, to, Move.FLAG_NONE, piece, target));
            }
        }
        int opp = Piece.opponent(color);
        if (!isSquareAttacked(from, opp)) {
            int homeRank = (color == Piece.WHITE) ? 0 : 7;
            boolean kSide = (color == Piece.WHITE) ? whiteCastleKing : blackCastleKing;
            boolean qSide = (color == Piece.WHITE) ? whiteCastleQueen : blackCastleQueen;
            if (kSide && squares[sq(5, homeRank)] == Piece.NONE && squares[sq(6, homeRank)] == Piece.NONE
                    && squares[sq(7, homeRank)] == Piece.make(Piece.ROOK, color)
                    && !isSquareAttacked(sq(5, homeRank), opp) && !isSquareAttacked(sq(6, homeRank), opp)) {
                moves.add(new Move(from, sq(6, homeRank), Move.FLAG_CASTLE_KINGSIDE, piece, Piece.NONE));
            }
            if (qSide && squares[sq(3, homeRank)] == Piece.NONE && squares[sq(2, homeRank)] == Piece.NONE
                    && squares[sq(1, homeRank)] == Piece.NONE
                    && squares[sq(0, homeRank)] == Piece.make(Piece.ROOK, color)
                    && !isSquareAttacked(sq(3, homeRank), opp) && !isSquareAttacked(sq(2, homeRank), opp)) {
                moves.add(new Move(from, sq(2, homeRank), Move.FLAG_CASTLE_QUEENSIDE, piece, Piece.NONE));
            }
        }
    }

    private void genSlidingMoves(int from, int color, List<Move> moves, int[] dirF, int[] dirR) {
        int f = file(from), r = rank(from);
        int piece = squares[from];
        for (int d = 0; d < 4; d++) {
            int nf = f + dirF[d], nr = r + dirR[d];
            while (onBoard(nf, nr)) {
                int to = sq(nf, nr);
                int target = squares[to];
                if (target == Piece.NONE) {
                    moves.add(new Move(from, to, Move.FLAG_NONE, piece, Piece.NONE));
                } else {
                    if (Piece.color(target) != color) {
                        moves.add(new Move(from, to, Move.FLAG_NONE, piece, target));
                    }
                    break;
                }
                nf += dirF[d]; nr += dirR[d];
            }
        }
    }

    // ---------------------------------------------------------------
    // Make / Unmake (berbasis snapshot — sederhana dan selalu akurat)
    // ---------------------------------------------------------------

    public void makeMove(Move m) {
        UndoState u = new UndoState();
        u.squares = squares.clone();
        u.sideToMove = sideToMove;
        u.wck = whiteCastleKing; u.wcq = whiteCastleQueen;
        u.bck = blackCastleKing; u.bcq = blackCastleQueen;
        u.enPassantSquare = enPassantSquare;
        u.halfmoveClock = halfmoveClock;
        u.fullmoveNumber = fullmoveNumber;
        u.zobristKey = zobristKey;
        undoStack.push(u);

        int moving = squares[m.from];
        int color = Piece.color(moving);
        int type = Piece.type(moving);

        squares[m.from] = Piece.NONE;

        if (m.flag == Move.FLAG_EN_PASSANT) {
            int capturedSq = sq(file(m.to), rank(m.from));
            squares[capturedSq] = Piece.NONE;
            squares[m.to] = moving;
        } else if (m.isPromotion()) {
            squares[m.to] = Piece.make(m.promotionType(), color);
        } else {
            squares[m.to] = moving;
        }

        if (m.flag == Move.FLAG_CASTLE_KINGSIDE) {
            int homeRank = rank(m.from);
            squares[sq(5, homeRank)] = squares[sq(7, homeRank)];
            squares[sq(7, homeRank)] = Piece.NONE;
        } else if (m.flag == Move.FLAG_CASTLE_QUEENSIDE) {
            int homeRank = rank(m.from);
            squares[sq(3, homeRank)] = squares[sq(0, homeRank)];
            squares[sq(0, homeRank)] = Piece.NONE;
        }

        if (type == Piece.KING) {
            if (color == Piece.WHITE) { whiteCastleKing = false; whiteCastleQueen = false; }
            else { blackCastleKing = false; blackCastleQueen = false; }
        }
        if (m.from == sq(0, 0) || m.to == sq(0, 0)) whiteCastleQueen = false;
        if (m.from == sq(7, 0) || m.to == sq(7, 0)) whiteCastleKing = false;
        if (m.from == sq(0, 7) || m.to == sq(0, 7)) blackCastleQueen = false;
        if (m.from == sq(7, 7) || m.to == sq(7, 7)) blackCastleKing = false;

        enPassantSquare = (m.flag == Move.FLAG_DOUBLE_PAWN)
                ? sq(file(m.from), (rank(m.from) + rank(m.to)) / 2)
                : -1;

        if (type == Piece.PAWN || m.capturedPiece != Piece.NONE || m.flag == Move.FLAG_EN_PASSANT) {
            halfmoveClock = 0;
        } else {
            halfmoveClock++;
        }
        if (color == Piece.BLACK) fullmoveNumber++;

        sideToMove = Piece.opponent(color);
        zobristKey = Zobrist.computeKey(this);
        recordPosition();
    }

    public void unmakeMove() {
        unrecordPosition(zobristKey);
        UndoState u = undoStack.pop();
        System.arraycopy(u.squares, 0, squares, 0, 64);
        sideToMove = u.sideToMove;
        whiteCastleKing = u.wck; whiteCastleQueen = u.wcq;
        blackCastleKing = u.bck; blackCastleQueen = u.bcq;
        enPassantSquare = u.enPassantSquare;
        halfmoveClock = u.halfmoveClock;
        fullmoveNumber = u.fullmoveNumber;
        zobristKey = u.zobristKey;
    }

    // ---------------------------------------------------------------
    // Status permainan
    // ---------------------------------------------------------------

    public boolean isCheckmate() {
        return isInCheck(sideToMove) && generateLegalMoves().isEmpty();
    }

    public boolean isStalemate() {
        return !isInCheck(sideToMove) && generateLegalMoves().isEmpty();
    }

    public boolean isFiftyMoveDraw() {
        return halfmoveClock >= 100; // 100 half-move = 50 langkah penuh
    }

    public boolean isThreefoldRepetition() {
        return repetitionCount() >= 3;
    }

    public boolean isInsufficientMaterial() {
        int minorCountWhite = 0, minorCountBlack = 0;
        boolean hasHeavyOrPawn = false;
        for (int p : squares) {
            if (p == Piece.NONE) continue;
            int t = Piece.type(p);
            if (t == Piece.KING) continue;
            if (t == Piece.PAWN || t == Piece.ROOK || t == Piece.QUEEN) { hasHeavyOrPawn = true; break; }
            if (t == Piece.KNIGHT || t == Piece.BISHOP) {
                if (Piece.color(p) == Piece.WHITE) minorCountWhite++; else minorCountBlack++;
            }
        }
        if (hasHeavyOrPawn) return false;
        return (minorCountWhite + minorCountBlack) <= 1 || (minorCountWhite == 1 && minorCountBlack == 1);
    }

    public boolean isDraw() {
        return isStalemate() || isFiftyMoveDraw() || isThreefoldRepetition() || isInsufficientMaterial();
    }

    public boolean isGameOver() {
        return isCheckmate() || isDraw();
    }
}
