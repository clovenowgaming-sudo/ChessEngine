package com.vinz.chessengine.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import com.vinz.chessengine.engine.Board;
import com.vinz.chessengine.engine.Move;
import com.vinz.chessengine.engine.Piece;

import java.util.ArrayList;
import java.util.List;

/**
 * View papan catur 8x8: menggambar papan + bidak (glyph unicode), highlight kotak terpilih,
 * highlight langkah valid, highlight raja saat skak, dan menangani tap untuk memilih/menggerakkan bidak.
 * Papan selalu digambar dengan a1 di kiri bawah untuk sudut pandang putih, atau dibalik untuk hitam.
 */
public class ChessBoardView extends View {

    public interface OnMoveListener {
        /** Dipanggil saat pengguna tap kotak tujuan yang merupakan langkah legal. Dikembalikan true jika dieksekusi. */
        boolean onMoveAttempt(Move move);
        /** Dipanggil saat butuh pilihan promosi; implementasi harus memanggil callback dengan tipe terpilih. */
        void onPromotionNeeded(int fromSquare, int toSquare, PromotionCallback callback);
    }

    public interface PromotionCallback {
        void onPromotionChosen(int pieceType);
    }

    private Board board;
    private boolean flipped = false; // true jika sudut pandang hitam di bawah
    private int selectedSquare = -1;
    private List<Move> legalMovesFromSelected = new ArrayList<>();
    private OnMoveListener listener;
    private boolean inputEnabled = true;

    private final Paint lightSquarePaint = new Paint();
    private final Paint darkSquarePaint = new Paint();
    private final Paint selectedPaint = new Paint();
    private final Paint legalDotPaint = new Paint();
    private final Paint legalCapturePaint = new Paint();
    private final Paint checkPaint = new Paint();
    private final Paint pieceWhitePaint = new Paint();
    private final Paint pieceBlackPaint = new Paint();
    private final Paint coordPaint = new Paint();
    private final Paint lastMoveFromPaint = new Paint();
    private final Paint lastMoveToPaint = new Paint();

    private Move lastMove = null;

    public ChessBoardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        lightSquarePaint.setColor(Color.parseColor("#F0D9B5"));
        darkSquarePaint.setColor(Color.parseColor("#B58863"));
        selectedPaint.setColor(Color.parseColor("#AAFFD54F"));
        legalDotPaint.setColor(Color.parseColor("#5A000000"));
        legalCapturePaint.setColor(Color.parseColor("#80E53935"));
        checkPaint.setColor(Color.parseColor("#B3E53935"));
        lastMoveFromPaint.setColor(Color.parseColor("#55CDDC39"));
        lastMoveToPaint.setColor(Color.parseColor("#55CDDC39"));

        pieceWhitePaint.setColor(Color.parseColor("#FFFFFF"));
        pieceWhitePaint.setAntiAlias(true);
        pieceWhitePaint.setTextAlign(Paint.Align.CENTER);
        pieceWhitePaint.setShadowLayer(3f, 0f, 1f, Color.parseColor("#80000000"));

        pieceBlackPaint.setColor(Color.parseColor("#1A1A1A"));
        pieceBlackPaint.setAntiAlias(true);
        pieceBlackPaint.setTextAlign(Paint.Align.CENTER);

        coordPaint.setColor(Color.parseColor("#80000000"));
        coordPaint.setAntiAlias(true);
        coordPaint.setTextAlign(Paint.Align.LEFT);
    }

    public void setBoard(Board board) {
        this.board = board;
        selectedSquare = -1;
        legalMovesFromSelected.clear();
        invalidate();
    }

    public void setFlipped(boolean flipped) {
        this.flipped = flipped;
        invalidate();
    }

    public void setOnMoveListener(OnMoveListener l) {
        this.listener = l;
    }

    public void setInputEnabled(boolean enabled) {
        this.inputEnabled = enabled;
    }

    public void setLastMove(Move m) {
        this.lastMove = m;
        invalidate();
    }

    public void clearSelection() {
        selectedSquare = -1;
        legalMovesFromSelected.clear();
        invalidate();
    }

    public void refresh() {
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = MeasureSpec.getSize(heightMeasureSpec);
        int size = Math.min(w, h);
        setMeasuredDimension(size, size);
    }

    private int squareSize() {
        return getWidth() / 8;
    }

    /** Konversi indeks papan (0..63, a1=0) ke kolom layar berdasarkan orientasi. */
    private int screenCol(int square) {
        int file = Board.file(square);
        return flipped ? 7 - file : file;
    }

    private int screenRow(int square) {
        int rank = Board.rank(square);
        return flipped ? rank : 7 - rank;
    }

    private int squareFromScreen(float x, float y) {
        int s = squareSize();
        if (s == 0) return -1;
        int col = (int) (x / s);
        int row = (int) (y / s);
        if (col < 0 || col > 7 || row < 0 || row > 7) return -1;
        int file = flipped ? 7 - col : col;
        int rank = flipped ? row : 7 - row;
        return Board.sq(file, rank);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (board == null) return;
        int s = squareSize();

        int checkedKingSquare = -1;
        if (board.isInCheck(board.sideToMove)) {
            checkedKingSquare = board.kingSquare(board.sideToMove);
        }

        for (int square = 0; square < 64; square++) {
            int col = screenCol(square);
            int row = screenRow(square);
            float left = col * s, top = row * s;
            Paint bg = ((Board.file(square) + Board.rank(square)) % 2 == 0) ? darkSquarePaint : lightSquarePaint;
            canvas.drawRect(left, top, left + s, top + s, bg);

            if (lastMove != null && (square == lastMove.from || square == lastMove.to)) {
                canvas.drawRect(left, top, left + s, top + s, lastMoveFromPaint);
            }
            if (square == checkedKingSquare) {
                canvas.drawRect(left, top, left + s, top + s, checkPaint);
            }
            if (square == selectedSquare) {
                canvas.drawRect(left, top, left + s, top + s, selectedPaint);
            }
        }

        // Highlight langkah legal
        for (Move m : legalMovesFromSelected) {
            int col = screenCol(m.to);
            int row = screenRow(m.to);
            float cx = col * s + s / 2f, cy = row * s + s / 2f;
            if (m.isCapture()) {
                canvas.drawCircle(cx, cy, s * 0.46f, legalCapturePaint);
            } else {
                canvas.drawCircle(cx, cy, s * 0.14f, legalDotPaint);
            }
        }

        // Koordinat tepi papan
        coordPaint.setTextSize(s * 0.16f);
        for (int f = 0; f < 8; f++) {
            int col = flipped ? 7 - f : f;
            char fileChar = (char) ('a' + f);
            canvas.drawText(String.valueOf(fileChar), col * s + 3, getHeight() - 4, coordPaint);
        }

        // Gambar bidak
        pieceWhitePaint.setTextSize(s * 0.72f);
        pieceBlackPaint.setTextSize(s * 0.72f);
        Paint.FontMetrics fm = pieceWhitePaint.getFontMetrics();
        float dy = (fm.ascent + fm.descent) / 2f;

        for (int square = 0; square < 64; square++) {
            int piece = board.squares[square];
            if (piece == Piece.NONE) continue;
            int col = screenCol(square);
            int row = screenRow(square);
            float cx = col * s + s / 2f;
            float cy = row * s + s / 2f - dy;
            String glyph = glyphFor(piece);
            canvas.drawText(glyph, cx, cy, Piece.isWhite(piece) ? pieceWhitePaint : pieceBlackPaint);
        }
    }

    private String glyphFor(int piece) {
        // Pakai glyph unicode catur standar (selalu bentuk "putih" lalu diwarnai lewat Paint).
        switch (Piece.type(piece)) {
            case Piece.KING: return "\u2654";
            case Piece.QUEEN: return "\u2655";
            case Piece.ROOK: return "\u2656";
            case Piece.BISHOP: return "\u2657";
            case Piece.KNIGHT: return "\u2658";
            case Piece.PAWN: return "\u2659";
            default: return "";
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!inputEnabled || board == null) return true;
        if (event.getAction() != MotionEvent.ACTION_DOWN) return true;

        int square = squareFromScreen(event.getX(), event.getY());
        if (square == -1) return true;

        if (selectedSquare == -1) {
            int piece = board.squares[square];
            if (piece != Piece.NONE && Piece.color(piece) == board.sideToMove) {
                selectedSquare = square;
                legalMovesFromSelected = board.generateLegalMovesFrom(square);
                invalidate();
            }
            return true;
        }

        if (square == selectedSquare) {
            clearSelection();
            return true;
        }

        Move chosen = null;
        boolean needsPromotionChoice = false;
        for (Move m : legalMovesFromSelected) {
            if (m.to == square) {
                if (m.isPromotion()) {
                    needsPromotionChoice = true;
                } else {
                    chosen = m;
                    break;
                }
            }
        }

        if (needsPromotionChoice && listener != null) {
            final int from = selectedSquare;
            listener.onPromotionNeeded(from, square, pieceType -> {
                for (Move m : legalMovesFromSelected) {
                    if (m.to == square && m.isPromotion() && m.promotionType() == pieceType) {
                        if (listener.onMoveAttempt(m)) {
                            lastMove = m;
                        }
                        clearSelection();
                        return;
                    }
                }
            });
            return true;
        }

        if (chosen != null) {
            if (listener.onMoveAttempt(chosen)) {
                lastMove = chosen;
            }
            clearSelection();
            return true;
        }

        // Tap di kotak lain milik sendiri -> pindah seleksi
        int piece = board.squares[square];
        if (piece != Piece.NONE && Piece.color(piece) == board.sideToMove) {
            selectedSquare = square;
            legalMovesFromSelected = board.generateLegalMovesFrom(square);
            invalidate();
        } else {
            clearSelection();
        }
        return true;
    }
}
