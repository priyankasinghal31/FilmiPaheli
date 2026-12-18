package com.filmipaheli.app;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Random;

/** Challenge hub: today's daily challenge, a new friend challenge, or a code from a friend. */
public class ChallengeActivity extends AppCompatActivity {

    static final int MAX_TRIES = 3;
    static final int EXTRA_TRY_COINS = 50;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Prefs prefs;
    private PuzzleRepository repo;
    private ChallengeData data;
    private String day;
    private TextView dStatus, coinText;
    private Button btnPlay, btnAd, btnCoins;
    private EditText codeInput;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refresh();
            handler.postDelayed(this, 30000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_challenge);
        BottomNav.attach(this, BottomNav.CHALLENGES);
        Edge.apply(this);
        prefs = Prefs.get(this);
        repo = PuzzleRepository.get(this);
        data = ChallengeData.get(this);

        dStatus = findViewById(R.id.dStatus);
        coinText = findViewById(R.id.coinText);
        btnPlay = findViewById(R.id.btnDailyPlay);
        btnAd = findViewById(R.id.btnDailyExtraAd);
        btnCoins = findViewById(R.id.btnDailyExtraCoins);
        codeInput = findViewById(R.id.codeInput);

        findViewById(R.id.btnBack).setOnClickListener(v -> {
            Feedback.get(this).tap();
            finish();
        });
        btnPlay.setOnClickListener(v -> {
            Feedback.get(this).tap();
            startDaily();
        });
        btnAd.setOnClickListener(v -> {
            Feedback.get(this).tap();
            AdManager ads = AdManager.get(this);
            if (!ads.isReady()) {
                ads.preload();
                Toast.makeText(this, R.string.ad_not_ready, Toast.LENGTH_SHORT).show();
                return;
            }
            ads.showRewarded(this, this::startDaily);
        });
        btnCoins.setOnClickListener(v -> {
            Feedback.get(this).tap();
            if (!prefs.spendCoins(EXTRA_TRY_COINS)) {
                Toast.makeText(this, R.string.challenge_no_coins, Toast.LENGTH_SHORT).show();
                return;
            }
            startDaily();
        });
        findViewById(R.id.btnLeaderboard).setOnClickListener(v -> {
            Feedback.get(this).tap();
            CloudSave.showLeaderboard(this, () ->
                    Toast.makeText(this, R.string.challenge_sign_in, Toast.LENGTH_LONG).show());
        });
        findViewById(R.id.btnFriendNew).setOnClickListener(v -> {
            Feedback.get(this).tap();
            startFriend(data.randomSet(new Random()), -1, null);
        });
        findViewById(R.id.btnPaste).setOnClickListener(v -> {
            Feedback.get(this).tap();
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            ClipData clip = cm == null ? null : cm.getPrimaryClip();
            if (clip != null && clip.getItemCount() > 0 && clip.getItemAt(0).getText() != null) {
                codeInput.setText(clip.getItemAt(0).getText().toString().trim());
                codeInput.setSelection(codeInput.getText().length());
            }
        });
        findViewById(R.id.btnFriendPlay).setOnClickListener(v -> {
            Feedback.get(this).tap();
            playCode();
        });
        findViewById(R.id.btnLeaderboard).setVisibility(
                CloudSave.leaderboardEnabled(this) ? android.view.View.VISIBLE : android.view.View.GONE);
        AdManager.get(this).preload();
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(tick);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(tick);
        super.onPause();
    }

    private void refresh() {
        day = ChallengeData.dayKey(System.currentTimeMillis());
        coinText.setText(String.valueOf(prefs.coins()));
        int tries = prefs.dailyAttempts(day);
        int best = prefs.dailyBest(day);
        long left = ChallengeData.millisToNextDay(System.currentTimeMillis());
        long mins = left / 60000;
        String reset = getString(R.string.challenge_new_in, mins / 60, mins % 60);
        String line = best >= 0 ? getString(R.string.challenge_best_today, best)
                : getString(R.string.challenge_not_played);
        dStatus.setText(line + "\n" + getString(R.string.challenge_tries, tries, MAX_TRIES) + "\n" + reset);

        boolean ready = data.playable(repo, data.dailySet(day));
        boolean out = tries >= MAX_TRIES;
        btnPlay.setVisibility(tries == 0 || out ? android.view.View.VISIBLE : android.view.View.GONE);
        btnPlay.setEnabled(tries == 0 && ready);
        btnPlay.setText(out ? R.string.challenge_done_today : R.string.challenge_play);
        boolean extra = tries > 0 && !out;
        btnAd.setVisibility(extra ? android.view.View.VISIBLE : android.view.View.GONE);
        btnCoins.setVisibility(extra ? android.view.View.VISIBLE : android.view.View.GONE);
        btnAd.setEnabled(ready);
        btnCoins.setEnabled(ready);
    }

    private void startDaily() {
        day = ChallengeData.dayKey(System.currentTimeMillis());
        int[] set = data.dailySet(day);
        if (!data.playable(repo, set) || prefs.dailyAttempts(day) >= MAX_TRIES) {
            refresh();
            return;
        }
        prefs.addDailyAttempt(day);
        launch(set, GameActivity.MODE_DAILY, day, -1);
    }

    private void startFriend(int[] set, int friendScore, String code) {
        if (!data.playable(repo, set)) {
            Toast.makeText(this, R.string.challenge_code_update, Toast.LENGTH_LONG).show();
            return;
        }
        if (code != null) prefs.markChallengeCodeUsed(code);
        launch(set, GameActivity.MODE_FRIEND, "", friendScore);
    }

    private void playCode() {
        String text = codeInput.getText().toString();
        ChallengeCode.Decoded d = ChallengeCode.decode(text, data.poolSize());
        if (d == null) {
            Toast.makeText(this, R.string.challenge_code_invalid, Toast.LENGTH_LONG).show();
            return;
        }
        if (ChallengeCode.needsNewerApp(d, data.poolSize())) {
            Toast.makeText(this, R.string.challenge_code_update, Toast.LENGTH_LONG).show();
            return;
        }
        String normal = ChallengeCode.encode(d.indices, d.score);
        if (prefs.challengeCodeUsed(normal)) {
            Toast.makeText(this, R.string.challenge_code_used, Toast.LENGTH_LONG).show();
            return;
        }
        startFriend(d.indices, d.score, normal);
    }

    private void launch(int[] set, String mode, String dayKey, int friendScore) {
        Intent i = new Intent(this, GameActivity.class);
        i.putExtra(GameActivity.EX_CHALLENGE, true);
        i.putExtra(GameActivity.EX_CH_INDICES, set);
        i.putExtra(GameActivity.EX_CH_MODE, mode);
        i.putExtra(GameActivity.EX_CH_DAY, dayKey);
        i.putExtra(GameActivity.EX_CH_FRIEND_SCORE, friendScore);
        startActivity(i);
    }
}
