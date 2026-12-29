package com.filmipaheli.app;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

/** The Puzzle Trail: levels of song lines, dialogues and trivia, one winding path with a star counter. */
public class TrailActivity extends AppCompatActivity {

    private Prefs prefs;
    private TrailData data;
    private TrailView view;
    private ScrollView scroll;
    private TextView stars;
    private boolean firstShow = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_trail);
        ((android.widget.FrameLayout) findViewById(R.id.modeHolder)).addView(ModeSwitch.create(this, ModeSwitch.TRAIL));
        BottomNav.attach(this, BottomNav.PUZZLES);
        Edge.apply(this);
        prefs = Prefs.get(this);
        data = TrailData.get(this);
        view = findViewById(R.id.trailView);
        scroll = findViewById(R.id.trailScroll);
        stars = findViewById(R.id.trailStars);
        boolean hindi = "hi".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());

        view.setUp(data, prefs, hindi, (number, locked) -> {
            if (locked) {
                Toast.makeText(this, R.string.trail_locked, Toast.LENGTH_SHORT).show();
                return;
            }
            Feedback.get(this).tap();
            Intent i = new Intent(this, GameActivity.class);
            i.putExtra(GameActivity.EX_TRAIL_LEVEL, number);
            startActivity(i);
        });
        findViewById(R.id.btnTrailInfo).setOnClickListener(v -> {
            Feedback.get(this).tap();
            new AlertDialog.Builder(this)
                    .setTitle(R.string.trail_info_title)
                    .setMessage(getString(R.string.trail_info_message, prefs.trailStarTotal(data.count()), data.count() * 3))
                    .setPositiveButton(R.string.bonus_ok, null)
                    .show();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        view.refresh();
        // Stars earned out of the stars possible so far: three for each level that is already played.
        int played = view.solvedLevels();
        int possible = 3 * Math.max(1, played);
        stars.setText(prefs.trailStarTotal(data.count()) + "/" + possible);
        if (firstShow) {
            firstShow = false;
            // Start with the level to play next in view.
            scroll.post(() -> {
                float y = view.levelY(Math.min(played + 1, data.count()));
                scroll.scrollTo(0, Math.max(0, Math.round(y - scroll.getHeight() / 2f)));
            });
        }
    }
}
