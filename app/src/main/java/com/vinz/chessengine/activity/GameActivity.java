package com.vinz.chessengine.activity;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.vinz.chessengine.MainActivity;
import com.vinz.chessengine.R;
import com.vinz.chessengine.ai.ChessAI;
import com.vinz.chessengine.engine.Board;
import com.vinz.chessengine.engine.Move;
import com.vinz.chessengine.engine.Piece;
import com.vinz.chessengine.ui.ChessBoardView;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Layar permainan catur: mengikat Board (engine) ke ChessBoardView (UI) dan ChessAI (bot). */
public class GameActivity extends AppCompatActivity {

    public static final String EXTRA_MODE = "mode";
    public static final String EXTRA_DIFFICULTY = "difficulty";
    public static final String EXTRA_RESUME_MOVES = "resume_moves";
    public static final int MODE_VS_BOT = 1;
    public static final int MODE_TWO_PLAYER = 2;

    private Board board;
    private ChessBoardView boardView;
    private TextView statusText;
    private TextView turnText;
    private int mode;
    private ChessAI.Difficulty difficulty = ChessAI.Difficulty.MEDIUM;
    private final ChessAI ai = new ChessAI();
    private final ExecutorService aiExecutor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean gameOver = false;
    private final StringBuilder moveHistory = new StringBuilder();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game);

        boardView = findViewById(R.id.chessBoardView);
        statusText = findViewById(R.id.statusText);
        turnText = findViewById(R.id.turnText);
        Button btnNewGame = findViewById(R.id.btnNewGame);
        Button btnResign = findViewById(R.id.btnResign);
        Button btnFlip = findViewById(R.id.btnFlip);

        mode = getIntent().getIntExtra(EXTRA_MODE, MODE_VS_BOT);
        String diffName = getIntent().getStringExtra(EXTRA_DIFFICULTY);
        if (diffName != null) {
            try { difficulty = ChessAI.Difficulty.valueOf(diffName); } catch (Exception ignored) {}
        }

        board = new Board();
        boardView.setBoard(board);
        boardView.setOnMoveListener(new ChessBoardView.OnMoveListener() {
            @Override
            public boolean onMoveAttempt(Move move) {
                return applyPlayerMove(move);
            }

            @Override
            public void onPromotionNeeded(int fromSquare, int toSquare, ChessBoardView.PromotionCallback callback) {
                showPromotionDialog(callback);
            }
        });

        btnNewGame.setOnClickListener(v -> startNewGame());
        btnResign.setOnClickListener(v -> confirmResign());
        btnFlip.setOnClickListener(v -> {
            isBoardFlippedState = !isBoardFlippedState;
            boardView.setFlipped(isBoardFlippedState);
        });

        String resumeMoves = getIntent().getStringExtra(EXTRA_RESUME_MOVES);
        if (resumeMoves != null && !resumeMoves.trim().isEmpty()) {
            replayMoves(resumeMoves);
        }

        updateStatus();
        maybeTriggerBotMove();
    }

    private boolean isBoardFlippedState = false;

    private void replayMoves(String uciMoves) {
        String[] parts = uciMoves.trim().split("\\s+");
        for (String uci : parts) {
            if (uci.isEmpty()) continue;
            Move match = findMoveByUci(uci);
            if (match != null) {
                board.makeMove(match);
                moveHistory.append(uci).append(' ');
            }
        }
        boardView.refresh();
    }

    private Move findMoveByUci(String uci) {
        for (Move m : board.generateLegalMoves()) {
            if (m.toString().equalsIgnoreCase(uci)) return m;
        }
        return null;
    }

    private boolean applyPlayerMove(Move move) {
        if (gameOver) return false;
        // Mode vs bot: hanya izinkan gerak saat giliran putih (manusia selalu putih).
        if (mode == MODE_VS_BOT && board.sideToMove != Piece.WHITE) return false;

        board.makeMove(move);
        moveHistory.append(move.toString()).append(' ');
        boardView.setLastMove(move);
        persistGame();
        boolean ended = checkGameEnd();
        updateStatus();
        if (!ended) maybeTriggerBotMove();
        return true;
    }

    private void maybeTriggerBotMove() {
        if (gameOver || mode != MODE_VS_BOT) return;
        if (board.sideToMove != Piece.BLACK) return;

        boardView.setInputEnabled(false);
        statusText.setText(R.string.bot_thinking);
        aiExecutor.execute(() -> {
            final Move botMove = ai.findBestMove(board, difficulty);
            mainHandler.post(() -> {
                if (botMove != null && !gameOver) {
                    board.makeMove(botMove);
                    moveHistory.append(botMove.toString()).append(' ');
                    boardView.setLastMove(botMove);
                    boardView.refresh();
                    persistGame();
                    checkGameEnd();
                    updateStatus();
                }
                boardView.setInputEnabled(true);
            });
        });
    }

    private boolean checkGameEnd() {
        if (board.isCheckmate()) {
            gameOver = true;
            String winner = (board.sideToMove == Piece.WHITE)
                    ? getString(R.string.black_wins) : getString(R.string.white_wins);
            showGameOverDialog(getString(R.string.checkmate_title), winner);
            clearSavedGame();
            return true;
        }
        if (board.isDraw()) {
            gameOver = true;
            String reason = drawReason();
            showGameOverDialog(getString(R.string.draw_title), reason);
            clearSavedGame();
            return true;
        }
        return false;
    }

    private String drawReason() {
        if (board.isStalemate()) return getString(R.string.draw_stalemate);
        if (board.isFiftyMoveDraw()) return getString(R.string.draw_fifty_move);
        if (board.isThreefoldRepetition()) return getString(R.string.draw_repetition);
        if (board.isInsufficientMaterial()) return getString(R.string.draw_material);
        return "";
    }

    private void updateStatus() {
        boolean whiteToMove = board.sideToMove == Piece.WHITE;
        turnText.setText(whiteToMove ? getString(R.string.white_turn) : getString(R.string.black_turn));
        if (!gameOver) {
            if (board.isInCheck(board.sideToMove)) {
                statusText.setText(R.string.check_indicator);
            } else {
                statusText.setText("");
            }
        }
    }

    private void showPromotionDialog(ChessBoardView.PromotionCallback callback) {
        String[] options = {
                getString(R.string.piece_queen),
                getString(R.string.piece_rook),
                getString(R.string.piece_bishop),
                getString(R.string.piece_knight)
        };
        int[] types = {Piece.QUEEN, Piece.ROOK, Piece.BISHOP, Piece.KNIGHT};
        new AlertDialog.Builder(this)
                .setTitle(R.string.choose_promotion)
                .setCancelable(false)
                .setItems(options, (dialog, which) -> callback.onPromotionChosen(types[which]))
                .show();
    }

    private void showGameOverDialog(String title, String message) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setCancelable(false)
                .setPositiveButton(R.string.new_game, (d, w) -> startNewGame())
                .setNegativeButton(R.string.back_to_menu, (d, w) -> finish())
                .show();
    }

    private void confirmResign() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.resign_title)
                .setMessage(R.string.resign_message)
                .setPositiveButton(R.string.yes, (d, w) -> {
                    gameOver = true;
                    clearSavedGame();
                    finish();
                })
                .setNegativeButton(R.string.no, null)
                .show();
    }

    private void startNewGame() {
        board = new Board();
        gameOver = false;
        moveHistory.setLength(0);
        boardView.setBoard(board);
        boardView.setLastMove(null);
        boardView.setInputEnabled(true);
        clearSavedGame();
        updateStatus();
        maybeTriggerBotMove();
    }

    private void persistGame() {
        if (mode != MODE_VS_BOT) return;
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        prefs.edit().putString(MainActivity.KEY_SAVED_MOVES, moveHistory.toString()).apply();
    }

    private void clearSavedGame() {
        SharedPreferences prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);
        prefs.edit().remove(MainActivity.KEY_SAVED_MOVES).apply();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        aiExecutor.shutdownNow();
    }
}
