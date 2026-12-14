package com.vinz.chessengine.activity;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.CompoundButton;
import android.widget.Switch;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;

import com.vinz.chessengine.MainActivity;
import com.vinz.chessengine.R;

/** Layar pengaturan: suara efek & highlight langkah valid. */
public class SettingsActivity extends AppCompatActivity {

    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        Toolbar toolbar = findViewById(R.id.settingsToolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        prefs = getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE);

        Switch switchSound = findViewById(R.id.switchSound);
        Switch switchHints = findViewById(R.id.switchHints);

        switchSound.setChecked(prefs.getBoolean(MainActivity.KEY_SOUND, true));
        switchHints.setChecked(prefs.getBoolean(MainActivity.KEY_SHOW_HINTS, true));

        switchSound.setOnCheckedChangeListener((CompoundButton b, boolean checked) ->
                prefs.edit().putBoolean(MainActivity.KEY_SOUND, checked).apply());
        switchHints.setOnCheckedChangeListener((CompoundButton b, boolean checked) ->
                prefs.edit().putBoolean(MainActivity.KEY_SHOW_HINTS, checked).apply());
    }
}
