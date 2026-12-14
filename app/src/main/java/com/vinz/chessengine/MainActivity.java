package com.vinz.chessengine;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.vinz.chessengine.activity.GameActivity;
import com.vinz.chessengine.activity.SettingsActivity;
import com.vinz.chessengine.ai.ChessAI;

/** Menu utama: pilih mode (vs Bot / 2 pemain), level bot, pengaturan, dan lanjutkan game tersimpan. */
public class MainActivity extends AppCompatActivity {

    public static final String PREFS = "chess_prefs";
    public static final String KEY_DIFFICULTY = "difficulty";
    public static final String KEY_SOUND = "sound_enabled";
    public static final String KEY_SHOW_HINTS = "show_hints";
    public static final String KEY_SAVED_MOVES = "saved_game_moves";

    private RadioGroup difficultyGroup;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        difficultyGroup = findViewById(R.id.difficultyGroup);
        restoreDifficultySelection();

        Button btnVsBot = findViewById(R.id.btnVsBot);
        Button btnTwoPlayer = findViewById(R.id.btnTwoPlayer);
        Button btnSettings = findViewById(R.id.btnSettings);
        Button btnContinue = findViewById(R.id.btnContinue);

        btnVsBot.setOnClickListener(v -> {
            saveDifficultySelection();
            Intent intent = new Intent(this, GameActivity.class);
            intent.putExtra(GameActivity.EXTRA_MODE, GameActivity.MODE_VS_BOT);
            intent.putExtra(GameActivity.EXTRA_DIFFICULTY, getSelectedDifficulty().name());
            startActivity(intent);
        });

        btnTwoPlayer.setOnClickListener(v -> {
            Intent intent = new Intent(this, GameActivity.class);
            intent.putExtra(GameActivity.EXTRA_MODE, GameActivity.MODE_TWO_PLAYER);
            startActivity(intent);
        });

        btnSettings.setOnClickListener(v -> startActivity(new Intent(this, SettingsActivity.class)));

        String savedMoves = prefs.getString(KEY_SAVED_MOVES, null);
        if (savedMoves == null || savedMoves.trim().isEmpty()) {
            btnContinue.setEnabled(false);
            btnContinue.setAlpha(0.4f);
        }
        btnContinue.setOnClickListener(v -> {
            String moves = prefs.getString(KEY_SAVED_MOVES, null);
            if (moves == null || moves.trim().isEmpty()) {
                Toast.makeText(this, R.string.no_saved_game, Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(this, GameActivity.class);
            intent.putExtra(GameActivity.EXTRA_MODE, GameActivity.MODE_VS_BOT);
            intent.putExtra(GameActivity.EXTRA_DIFFICULTY, getSelectedDifficulty().name());
            intent.putExtra(GameActivity.EXTRA_RESUME_MOVES, moves);
            startActivity(intent);
        });
    }

    private ChessAI.Difficulty getSelectedDifficulty() {
        int checkedId = difficultyGroup.getCheckedRadioButtonId();
        if (checkedId == R.id.radioEasy) return ChessAI.Difficulty.EASY;
        if (checkedId == R.id.radioMedium) return ChessAI.Difficulty.MEDIUM;
        if (checkedId == R.id.radioHard) return ChessAI.Difficulty.HARD;
        return ChessAI.Difficulty.EXPERT;
    }

    private void restoreDifficultySelection() {
        String saved = prefs.getString(KEY_DIFFICULTY, ChessAI.Difficulty.MEDIUM.name());
        int id;
        if (saved.equals(ChessAI.Difficulty.EASY.name())) id = R.id.radioEasy;
        else if (saved.equals(ChessAI.Difficulty.HARD.name())) id = R.id.radioHard;
        else if (saved.equals(ChessAI.Difficulty.EXPERT.name())) id = R.id.radioExpert;
        else id = R.id.radioMedium;
        difficultyGroup.check(id);
    }

    private void saveDifficultySelection() {
        prefs.edit().putString(KEY_DIFFICULTY, getSelectedDifficulty().name()).apply();
    }
}
