package com.vinz.chessengine.ai;

import com.vinz.chessengine.engine.Board;
import com.vinz.chessengine.engine.Move;
import com.vinz.chessengine.engine.Piece;

import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Bot catur berbasis Negamax + Alpha-Beta Pruning, dengan quiescence search
 * sederhana untuk menghindari horizon effect pada pertukaran bidak, dan
 * beberapa level kesulitan yang mengatur kedalaman pencarian serta tingkat
 * "noise" acak (biar bot level mudah tidak selalu main sempurna).
 */
public class ChessAI {

    public enum Difficulty {
        EASY(2, 60),
        MEDIUM(3, 25),
        HARD(4, 8),
        EXPERT(5, 0);

        public final int depth;
        public final int randomnessPercent; // peluang memilih langkah bukan terbaik (approx)

        Difficulty(int depth, int randomnessPercent) {
            this.depth = depth;
            this.randomnessPercent = randomnessPercent;
        }
    }

    private final Random random = new Random();
    private long nodeCount = 0;
    private long timeLimitMs = 4000; // batas waktu berpikir per langkah, agar UI tetap responsif
    private long searchStartTime = 0;

    public void setTimeLimitMs(long ms) {
        this.timeLimitMs = ms;
    }

    /** Cari langkah terbaik untuk sideToMove pada board saat ini sesuai level kesulitan. */
    public Move findBestMove(Board board, Difficulty difficulty) {
        List<Move> legalMoves = board.generateLegalMoves();
        if (legalMoves.isEmpty()) return null;
        if (legalMoves.size() == 1) return legalMoves.get(0);

        // Level mudah: kadang asal pilih langkah masuk akal (bukan blunder) untuk variasi.
        if (difficulty == Difficulty.EASY && random.nextInt(100) < difficulty.randomnessPercent) {
            orderMoves(board, legalMoves);
            int pick = Math.min(legalMoves.size() - 1, random.nextInt(Math.max(1, legalMoves.size() / 2)));
            return legalMoves.get(pick);
        }

        nodeCount = 0;
        searchStartTime = System.currentTimeMillis();
        int perspective = (board.sideToMove == Piece.WHITE) ? 1 : -1;

        orderMoves(board, legalMoves);

        Move bestMove = legalMoves.get(0);
        int bestScore = Integer.MIN_VALUE;
        int alpha = Integer.MIN_VALUE + 1;
        int beta = Integer.MAX_VALUE - 1;

        // Sedikit variasi acak di level menengah ke bawah agar bot tidak terasa robotik 100%.
        java.util.List<Move> candidates = legalMoves;

        for (Move m : candidates) {
            board.makeMove(m);
            int score = -negamax(board, difficulty.depth - 1, -beta, -alpha, -perspective);
            board.unmakeMove();

            if (difficulty != Difficulty.EXPERT && difficulty.randomnessPercent > 0) {
                score += random.nextInt(difficulty.randomnessPercent * 2 + 1) - difficulty.randomnessPercent;
            }

            if (score > bestScore) {
                bestScore = score;
                bestMove = m;
            }
            if (score > alpha) alpha = score;
        }
        return bestMove;
    }

    private int negamax(Board board, int depth, int alpha, int beta, int perspective) {
        nodeCount++;
        if (board.isCheckmate()) {
            // Skak mat: makin dekat (depth lebih besar yang tersisa) makin buruk/baik nilainya,
            // supaya bot memilih mat tercepat / menghindari mat terlama.
            return -(100000 + depth);
        }
        if (board.isDraw()) {
            return 0;
        }
        if (depth <= 0) {
            return quiescence(board, alpha, beta, perspective, 4);
        }

        List<Move> moves = board.generateLegalMoves();
        orderMoves(board, moves);

        int best = Integer.MIN_VALUE + 1;
        for (Move m : moves) {
            board.makeMove(m);
            int score = -negamax(board, depth - 1, -beta, -alpha, -perspective);
            board.unmakeMove();

            if (score > best) best = score;
            if (best > alpha) alpha = best;
            if (alpha >= beta) break; // alpha-beta cutoff
        }
        return best;
    }

    /** Quiescence search: lanjutkan cari di jalur yang masih ada tangkapan, biar evaluasi stabil. */
    private int quiescence(Board board, int alpha, int beta, int perspective, int maxExtra) {
        nodeCount++;
        int standPat = perspective * Evaluator.evaluate(board);
        if (standPat >= beta) return beta;
        if (standPat > alpha) alpha = standPat;
        if (maxExtra <= 0) return alpha;

        List<Move> moves = board.generateLegalMoves();
        for (Move m : moves) {
            if (!m.isCapture()) continue;
            board.makeMove(m);
            int score = -quiescence(board, -beta, -alpha, -perspective, maxExtra - 1);
            board.unmakeMove();

            if (score >= beta) return beta;
            if (score > alpha) alpha = score;
        }
        return alpha;
    }

    /** Pengurutan langkah sederhana (MVV-LVA untuk tangkapan) supaya alpha-beta lebih efektif. */
    private void orderMoves(Board board, List<Move> moves) {
        Collections.sort(moves, (a, b) -> {
            int scoreA = moveOrderScore(a);
            int scoreB = moveOrderScore(b);
            return Integer.compare(scoreB, scoreA);
        });
    }

    private int moveOrderScore(Move m) {
        int score = 0;
        if (m.isCapture()) {
            int victim = pieceValueFor(m.capturedPiece);
            int attacker = pieceValueFor(m.movedPiece);
            score += 1000 + victim * 10 - attacker;
        }
        if (m.isPromotion()) score += 900;
        if (m.isCastle()) score += 50;
        return score;
    }

    private int pieceValueFor(int piece) {
        switch (Piece.type(piece)) {
            case Piece.PAWN: return Evaluator.PAWN_VALUE;
            case Piece.KNIGHT: return Evaluator.KNIGHT_VALUE;
            case Piece.BISHOP: return Evaluator.BISHOP_VALUE;
            case Piece.ROOK: return Evaluator.ROOK_VALUE;
            case Piece.QUEEN: return Evaluator.QUEEN_VALUE;
            case Piece.KING: return Evaluator.KING_VALUE;
            default: return 0;
        }
    }

    public long getLastNodeCount() {
        return nodeCount;
    }
}
