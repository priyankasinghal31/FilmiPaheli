package com.filmipaheli.app;

import android.animation.ObjectAnimator;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The puzzle screen: clue ticket, blanks, hints and the on-screen keyboard. */
public class GameActivity extends AppCompatActivity {

    public static final String EX_PACK = "pack";
    public static final String EX_PUZZLE = "puzzle";
    public static final String EX_DAILY = "daily";
    /** Puzzle Trail level number (1 and up). 0 means a normal pack puzzle. */
    public static final String EX_TRAIL_LEVEL = "trailLevel";
    // Challenge mode: five films in a row, timed, no hints.
    public static final String EX_CHALLENGE = "challenge";
    public static final String EX_CH_INDICES = "chIndices";
    public static final String EX_CH_MODE = "chMode";
    public static final String EX_CH_DAY = "chDay";
    public static final String EX_CH_FRIEND_SCORE = "chFriendScore";
    public static final String MODE_DAILY = "daily";
    public static final String MODE_FRIEND = "friend";

    private static final int MAX_LIVES = 3;
    private static final int HINT_COST = 20;
    private static final String[] ROWS = {"QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM"};

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Map<Character, Button> keys = new HashMap<>();
    private final Set<Character> used = new HashSet<>();     // every letter tapped
    private final Set<Character> hinted = new HashSet<>();   // letters revealed by a hint

    private Prefs prefs;
    private PuzzleRepository repo;
    private Puzzle puzzle;
    private boolean daily;
    private boolean locked;
    private int lives = MAX_LIVES;
    private long lastFreeHint;

    private int trailLevel;

    // challenge state
    private boolean challenge;
    private int[] chIndices;
    private int chPos;
    private int[] chPoints = new int[ChallengeData.FILMS];
    private boolean[] chSolved = new boolean[ChallengeData.FILMS];
    private long filmStart;
    private boolean filmDone;
    private boolean hindi;
    private TextView chFilm, chTimer, chScore;
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (filmDone || isFinishing()) return;
            int left = ChallengeData.SECONDS_PER_FILM - (int) ((SystemClock.elapsedRealtime() - filmStart) / 1000);
            if (left <= 0) {
                chTimer.setText("0");
                locked = true;
                endFilm(false);
                return;
            }
            chTimer.setText(String.valueOf(left));
            chTimer.setTextColor(getColor(left <= 10 ? R.color.rani : R.color.text));
            handler.postDelayed(this, 250);
        }
    };

    private LinearLayout livesBox, answerBox, keyboard;
    private TextView coinText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game);
        Edge.apply(this);
        prefs = Prefs.get(this);
        repo = PuzzleRepository.get(this);

        Intent in = getIntent();
        String packId = in.getStringExtra(EX_PACK);
        String puzzleId = in.getStringExtra(EX_PUZZLE);
        daily = in.getBooleanExtra(EX_DAILY, false);
        challenge = in.getBooleanExtra(EX_CHALLENGE, false);
        if (challenge) {
            chIndices = in.getIntArrayExtra(EX_CH_INDICES);
            ChallengeData data = ChallengeData.get(this);
            if (chIndices == null || !data.playable(repo, chIndices)) {
                finish();
                return;
            }
            // A restored screen would be a free restart of a try that was already used.
            if (savedInstanceState != null) {
                finish();
                return;
            }
            puzzle = data.puzzleAt(repo, chIndices[0]);
        } else if (in.getIntExtra(EX_TRAIL_LEVEL, 0) > 0) {
            trailLevel = in.getIntExtra(EX_TRAIL_LEVEL, 0);
            TrailData.Level lv = TrailData.get(this).level(trailLevel);
            if (lv == null) {
                finish();
                return;
            }
            puzzle = lv.puzzle;
        } else {
            puzzle = puzzleId != null ? repo.byId(puzzleId) : repo.firstToPlay(packId, prefs);
        }

        // The player left while out of hearts. Bring back the same letters and ask for the ad again.
        if (!challenge && puzzle.id.equals(prefs.pendingLossId())) {
            for (char c : prefs.pendingLossUsed().toCharArray()) used.add(c);
            lives = 0;
        }

        livesBox = findViewById(R.id.lives);
        answerBox = findViewById(R.id.answerBox);
        keyboard = findViewById(R.id.keyboard);
        // Answers are typed in English letters, so the boxes and keys stay left to right even on right-to-left phones.
        answerBox.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        keyboard.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        coinText = findViewById(R.id.coinText);

        hindi = "hi".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
        chFilm = findViewById(R.id.chFilm);
        chTimer = findViewById(R.id.chTimer);
        chScore = findViewById(R.id.chScore);
        bindPuzzle();

        findViewById(R.id.btnBack).setOnClickListener(v -> {
            Feedback.get(this).tap();
            if (challenge) confirmQuit();
            else finish();
        });
        if (challenge) {
            getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
                @Override
                public void handleOnBackPressed() {
                    confirmQuit();
                }
            });
            findViewById(R.id.chBar).setVisibility(View.VISIBLE);
            findViewById(R.id.hintRow).setVisibility(View.GONE);
            findViewById(R.id.btnAsk).setVisibility(View.GONE);
        }
        findViewById(R.id.btnAsk).setOnClickListener(v -> {
            Feedback.get(this).tap();
            askFriend(hindi);
        });
        findViewById(R.id.hintCoin).setOnClickListener(v -> onCoinHint());
        findViewById(R.id.hintAd).setOnClickListener(v -> onAdHint());

        buildKeyboard();
        refreshAll();
        if (challenge) {
            startFilm();
        } else if (isSolved()) {
            finishRound();
        } else if (lives <= 0) {
            promptAd();
        }
    }

    /** Fills the ticket with the current puzzle's texts. */
    private void bindPuzzle() {
        if (challenge) {
            ((TextView) findViewById(R.id.packTitle)).setText(
                    MODE_DAILY.equals(getIntent().getStringExtra(EX_CH_MODE))
                            ? getString(R.string.challenge_daily_title) : getString(R.string.challenge_friend_title));
            ((TextView) findViewById(R.id.countText)).setText(getString(R.string.challenge_film_of, chPos + 1, ChallengeData.FILMS));
        } else if (trailLevel > 0) {
            TrailData.Level lv = TrailData.get(this).level(trailLevel);
            ((TextView) findViewById(R.id.packTitle)).setText(getString(R.string.trail_stage, TrailData.get(this).zones().indexOf(lv.zone) + 1));
            ((TextView) findViewById(R.id.countText)).setText(getString(R.string.trail_level, trailLevel));
        } else {
            ((TextView) findViewById(R.id.packTitle)).setText(daily ? getString(R.string.daily_puzzle) : Pack.byId(this, puzzle.pack).name(this));
            List<Puzzle> inPack = repo.inPack(puzzle.pack);
            int index = 0;
            for (int i = 0; i < inPack.size(); i++) if (inPack.get(i).id.equals(puzzle.id)) index = i;
            ((TextView) findViewById(R.id.countText)).setText(
                    daily ? getString(R.string.daily_puzzle) : getString(R.string.puzzle_count, index + 1, inPack.size()));
        }
        ((TextView) findViewById(R.id.emojiText)).setText(puzzle.emoji);
        showActorCrop();
        ((TextView) findViewById(R.id.clueText)).setText(puzzle.clueFor(hindi));
        ((TextView) findViewById(R.id.chipCat)).setText(puzzle.category);
        TextView year = findViewById(R.id.chipYear);
        year.setText(puzzle.year);
        year.setVisibility(puzzle.year == null || puzzle.year.isEmpty() ? View.GONE : View.VISIBLE);
    }

    // ------------------------------------------------------------- challenge

    private void startFilm() {
        filmDone = false;
        filmStart = SystemClock.elapsedRealtime();
        chTimer.setText(String.valueOf(ChallengeData.SECONDS_PER_FILM));
        chTimer.setTextColor(getColor(R.color.text));
        chScore.setText(getString(R.string.challenge_score_now, totalPoints()));
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    private int totalPoints() {
        int t = 0;
        for (int p : chPoints) t += p;
        return t;
    }

    /** A film ends because it was solved, hearts ran out or time ran out. */
    private void endFilm(boolean solved) {
        if (filmDone) return;
        filmDone = true;
        handler.removeCallbacks(ticker);
        locked = true;
        if (solved) {
            int seconds = (int) ((SystemClock.elapsedRealtime() - filmStart) / 1000);
            chPoints[chPos] = 100 + lives * 20 + 2 * Math.max(0, ChallengeData.SECONDS_PER_FILM - seconds);
            chSolved[chPos] = true;
            chScore.setText(getString(R.string.challenge_score_now, totalPoints()));
        } else {
            Toast.makeText(this, used.isEmpty() || lives > 0 ? R.string.challenge_time_up : R.string.challenge_no_hearts,
                    Toast.LENGTH_SHORT).show();
        }
        handler.postDelayed(this::nextFilm, solved ? 800 : 1100);
    }

    private void nextFilm() {
        if (isFinishing()) return;
        chPos++;
        if (chPos >= ChallengeData.FILMS) {
            finishChallenge();
            return;
        }
        puzzle = ChallengeData.get(this).puzzleAt(repo, chIndices[chPos]);
        used.clear();
        hinted.clear();
        lives = MAX_LIVES;
        locked = false;
        bindPuzzle();
        for (Button b : keys.values()) {
            b.setEnabled(true);
            b.setBackgroundResource(R.drawable.key_bg);
            b.setTextColor(getColor(R.color.ink));
        }
        renderLives();
        renderAnswer(null);
        startFilm();
    }

    private void finishChallenge() {
        Intent i = new Intent(this, ChallengeResultActivity.class);
        i.putExtra(EX_CH_INDICES, chIndices);
        i.putExtra(EX_CH_MODE, getIntent().getStringExtra(EX_CH_MODE));
        i.putExtra(EX_CH_DAY, getIntent().getStringExtra(EX_CH_DAY));
        i.putExtra(EX_CH_FRIEND_SCORE, getIntent().getIntExtra(EX_CH_FRIEND_SCORE, -1));
        i.putExtra(ChallengeResultActivity.EX_POINTS, chPoints);
        i.putExtra(ChallengeResultActivity.EX_SOLVED, chSolved);
        startActivity(i);
        finish();
    }

    private void confirmQuit() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.challenge_quit_title)
                .setMessage(R.string.challenge_quit_message)
                .setPositiveButton(R.string.challenge_quit_yes, (d, w) -> finish())
                .setNegativeButton(R.string.challenge_quit_no, null)
                .show();
    }

    // ------------------------------------------------------------ game rules

    private boolean isSolved() {
        for (char c : puzzle.letters().toCharArray()) if (!used.contains(c)) return false;
        return true;
    }

    private void guess(char c, boolean fromHint) {
        if (locked || used.contains(c)) return;
        used.add(c);
        boolean hit = puzzle.answer.indexOf(c) >= 0;
        if (hit) {
            if (fromHint) hinted.add(c);
            Feedback.get(this).correct();
            renderAnswer(c);
        } else {
            lives--;
            if (lives <= 0) Feedback.get(this).lose();
            else Feedback.get(this).wrong();
            renderLives();
            shake(livesBox);
        }
        updateKey(c);
        if (challenge) {
            if (isSolved()) endFilm(true);
            else if (lives <= 0) endFilm(false);
            return;
        }
        if (isSolved()) {
            locked = true;
            handler.postDelayed(this::finishRound, 750);
        } else if (lives <= 0) {
            // Out of hearts. Remember it, so leaving the screen does not skip the ad.
            locked = true;
            prefs.setPendingLoss(puzzle.id, usedLetters());
            handler.postDelayed(this::promptAd, 600);
        }
    }

    /** Shares the clue (never the answer) so a friend can help guess. */
    private void askFriend(boolean hindi) {
        StringBuilder lengths = new StringBuilder();
        for (String w : puzzle.answer.split(" ")) {
            if (lengths.length() > 0) lengths.append(" + ");
            lengths.append(w.length());
        }
        String link = "https://play.google.com/store/apps/details?id=" + getPackageName();
        String text = getString(R.string.ask_text, puzzle.emoji, puzzle.clueFor(hindi), lengths, link);
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, text);
        prefs.addStat("ask");
        startActivity(Intent.createChooser(send, getString(R.string.share_chooser)));
    }

    private String usedLetters() {
        StringBuilder sb = new StringBuilder();
        for (char c : used) sb.append(c);
        return sb.toString();
    }

    /** Out of hearts: an ad gives one more chance to guess a letter. The film name is never shown. */
    private void promptAd() {
        if (isFinishing() || isDestroyed()) return;
        locked = true;
        new AlertDialog.Builder(this)
                .setTitle(R.string.oh_title)
                .setMessage(R.string.oh_message)
                .setCancelable(false)
                .setPositiveButton(R.string.oh_watch, (d, w) ->
                        AdManager.get(this).showForChance(this, () -> {
                            prefs.clearPendingLoss();
                            lives = 1;
                            locked = false;
                            renderLives();
                        }, this::promptAd))
                .setNegativeButton(R.string.back_home, (d, w) -> finish())
                .show();
    }

    private void onCoinHint() {
        if (locked) return;
        if (prefs.coins() < HINT_COST) {
            // Not enough coins. If ads are down too, the player gets a free letter instead of being stuck.
            if (!AdManager.get(this).isReady()) {
                AdManager.get(this).preload();
                giveFreeLetter();
                return;
            }
            Toast.makeText(this, R.string.toast_no_coins, Toast.LENGTH_SHORT).show();
            shake(coinText);
            return;
        }
        prefs.spendCoins(HINT_COST);
        coinText.setText(String.valueOf(prefs.coins()));
        revealRandomLetter();
    }

    private void onAdHint() {
        if (locked) return;
        AdManager ads = AdManager.get(this);
        if (ads.isReady()) {
            ads.showRewarded(this, this::revealRandomLetter);
            return;
        }
        ads.preload();
        if (prefs.coins() < HINT_COST) {
            giveFreeLetter(); // no ad and no coins: do not block the player
        } else {
            Toast.makeText(this, R.string.ad_not_ready_use_coins, Toast.LENGTH_SHORT).show();
        }
    }

    /** A free letter for a player with no ad and no coins. Limited to one every 20 seconds. */
    private void giveFreeLetter() {
        long now = SystemClock.elapsedRealtime();
        if (lastFreeHint != 0 && now - lastFreeHint < 20000) {
            Toast.makeText(this, R.string.hint_wait, Toast.LENGTH_SHORT).show();
            return;
        }
        lastFreeHint = now;
        Toast.makeText(this, R.string.hint_free_no_ads, Toast.LENGTH_SHORT).show();
        revealRandomLetter();
    }

    private void revealRandomLetter() {
        List<Character> left = new ArrayList<>();
        for (char c : puzzle.letters().toCharArray()) if (!used.contains(c) && !left.contains(c)) left.add(c);
        if (left.isEmpty()) return;
        guess(left.get((int) (Math.random() * left.size())), true);
    }

    /** Works out stars and coins, saves progress, then opens the result screen. */
    private void finishRound() {
        if (isFinishing()) return;
        // Stars follow the hearts left. Needing an ad for another chance leaves one heart at most.
        int stars = lives >= 3 ? 3 : lives == 2 ? 2 : 1;
        int gain = 0;
        if (trailLevel > 0) {
            if (prefs.trailStars(trailLevel) == 0) gain += 10 * stars;
            prefs.setTrailStars(trailLevel, stars);
        } else if (!repo.isSolved(prefs, puzzle)) {
            gain += 10 * stars;
        }
        if (stars == 3) prefs.addStat("three");
        if (daily) prefs.markDailyPlayed();
        if (daily && !prefs.dailyDone()) {
            prefs.addStat("daily");
            gain += 50;
            prefs.markDailyDone();
        }
        if (trailLevel == 0) prefs.markSolved(puzzle.id);
        prefs.markPlayedToday();
        prefs.addCoins(gain);
        prefs.clearPendingLoss();

        Intent i = new Intent(this, ResultActivity.class);
        i.putExtra(ResultActivity.EX_STARS, stars);
        i.putExtra(ResultActivity.EX_GAIN, gain);
        i.putExtra(EX_PACK, puzzle.pack);
        i.putExtra(EX_PUZZLE, puzzle.id);
        i.putExtra(EX_DAILY, daily);
        i.putExtra(EX_TRAIL_LEVEL, trailLevel);
        startActivity(i);
        finish();
    }

    // ------------------------------------------------------------- rendering

    private void refreshAll() {
        coinText.setText(String.valueOf(prefs.coins()));
        renderLives();
        renderAnswer(null);
        for (char c : keys.keySet()) updateKey(c);
    }

    private void renderLives() {
        livesBox.removeAllViews();
        for (int i = 0; i < MAX_LIVES; i++) {
            ImageView h = new ImageView(this);
            h.setImageResource(R.drawable.ic_heart);
            h.setColorFilter(getColor(i < lives ? R.color.rani : R.color.outline));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(22), dp(22));
            lp.setMargins(dp(3), 0, dp(3), 0);
            livesBox.addView(h, lp);
        }
    }

    /** Lays the answer out as tiles, packing whole words into rows that fit the screen. */
    private void renderAnswer(Character pop) {
        answerBox.removeAllViews();
        String[] words = puzzle.answer.split(" ");
        int avail = getResources().getDisplayMetrics().widthPixels - dp(28);
        int gap = dp(6), wordGap = dp(18);

        int longest = 1;
        for (String w : words) longest = Math.max(longest, w.length());
        int tile = Math.min(dp(38), (avail - (longest - 1) * gap) / longest);
        int tileH = Math.round(tile * 1.2f);

        LinearLayout row = newRow();
        int rowWidth = 0;
        for (String w : words) {
            int wWidth = w.length() * tile + (w.length() - 1) * gap;
            boolean empty = row.getChildCount() == 0;
            if (!empty && rowWidth + wordGap + wWidth > avail) {
                answerBox.addView(row);
                row = newRow();
                rowWidth = 0;
                empty = true;
            }
            LinearLayout word = new LinearLayout(this);
            word.setOrientation(LinearLayout.HORIZONTAL);
            for (char c : w.toCharArray()) {
                TextView t = new TextView(this);
                t.setGravity(Gravity.CENTER);
                t.setTypeface(Typeface.DEFAULT_BOLD);
                t.setTextSize(tile >= dp(34) ? 22 : 18);
                t.setTextColor(getColor(R.color.ink));
                boolean shown = used.contains(c);
                if (shown) {
                    t.setText(String.valueOf(c));
                    t.setBackgroundResource(hinted.contains(c) ? R.drawable.tile_hint : R.drawable.tile_on);
                    if (pop != null && pop == c) popIn(t);
                } else {
                    t.setBackgroundResource(R.drawable.tile_empty);
                }
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(tile, tileH);
                lp.setMarginEnd(gap);
                word.addView(t, lp);
            }
            LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (!empty) wl.setMarginStart(wordGap - gap);
            row.addView(word, wl);
            rowWidth += (empty ? 0 : wordGap) + wWidth;
        }
        answerBox.addView(row);
    }

    private LinearLayout newRow() {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER);
        r.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        r.setPadding(0, 0, 0, dp(6));
        return r;
    }

    private void buildKeyboard() {
        float[] pad = {0f, 0.5f, 1.5f}; // spacer weight at each end, so shorter rows stay centred
        for (int r = 0; r < ROWS.length; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(46));
            rl.topMargin = r == 0 ? 0 : dp(7);
            if (pad[r] > 0) addSpacer(row, pad[r]);
            for (char c : ROWS[r].toCharArray()) {
                Button b = new Button(this);
                b.setText(String.valueOf(c));
                b.setAllCaps(false);
                b.setTextSize(17);
                b.setTypeface(Typeface.DEFAULT_BOLD);
                b.setTextColor(getColor(R.color.ink));
                b.setBackgroundResource(R.drawable.key_bg);
                b.setStateListAnimator(null);
                b.setPadding(0, 0, 0, dp(3));
                b.setMinWidth(0);
                b.setMinHeight(0);
                b.setOnClickListener(v -> guess(c, false));
                LinearLayout.LayoutParams kl = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f);
                kl.setMargins(dp(2), 0, dp(2), 0);
                row.addView(b, kl);
                keys.put(c, b);
            }
            if (pad[r] > 0) addSpacer(row, pad[r]);
            keyboard.addView(row, rl);
        }
    }

    private void addSpacer(LinearLayout row, float weight) {
        View s = new View(this);
        row.addView(s, new LinearLayout.LayoutParams(0, 1, weight));
    }

    private void updateKey(char c) {
        Button b = keys.get(c);
        if (b == null) return;
        if (!used.contains(c)) {
            b.setEnabled(true);
            return;
        }
        boolean hit = puzzle.answer.indexOf(c) >= 0;
        b.setEnabled(false);
        b.setBackgroundResource(hit ? R.drawable.key_ok : R.drawable.key_no);
        b.setTextColor(getColor(hit ? R.color.ink : R.color.outline));
    }

    // -------------------------------------------------------------- helpers

    private void popIn(View v) {
        v.setScaleX(0.5f);
        v.setScaleY(0.5f);
        v.animate().scaleX(1f).scaleY(1f).setDuration(300)
                .setInterpolator(new android.view.animation.OvershootInterpolator(3f)).start();
    }

    private void shake(View v) {
        ObjectAnimator.ofFloat(v, "translationX", 0, -dp(6), dp(6), -dp(4), dp(4), 0)
                .setDuration(350).start();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    /**
     * "Guess the actor" trail levels show only a part of a photo (eyes, lips ...) when the
     * app contains a licensed picture named res/drawable-nodpi/actor_<name>.jpg; otherwise the
     * text clue is used.
     */
    private void showActorCrop() {
        android.widget.ImageView view = findViewById(R.id.actorImage);
        view.setVisibility(View.GONE);
        if (trailLevel <= 0) return;
        String crop = TrailData.get(this).level(trailLevel).crop;
        if (crop == null || crop.isEmpty()) return;
        String name = "actor_" + puzzle.answer.toLowerCase(java.util.Locale.ROOT).replace(' ', '_');
        int res = getResources().getIdentifier(name, "drawable", getPackageName());
        if (res == 0) return;
        try {
            android.graphics.Bitmap src = android.graphics.BitmapFactory.decodeResource(getResources(), res);
            if (src == null) return;
            int w = src.getWidth(), h = src.getHeight();
            int x = 0, y = 0, cw = w, ch = h;
            switch (crop) {
                case "eyes": y = h * 25 / 100; ch = h * 20 / 100; x = w * 10 / 100; cw = w * 80 / 100; break;
                case "lips": y = h * 58 / 100; ch = h * 18 / 100; x = w * 25 / 100; cw = w * 50 / 100; break;
                case "tophalf": ch = h / 2; break;
                case "lefthalf": cw = w / 2; break;
                case "righthalf": x = w / 2; cw = w - x; break;
                default: return;
            }
            view.setImageBitmap(android.graphics.Bitmap.createBitmap(src, x, y, cw, ch));
            view.setVisibility(View.VISIBLE);
            findViewById(R.id.emojiText).setVisibility(View.GONE);
        } catch (RuntimeException | OutOfMemoryError e) {
            view.setVisibility(View.GONE);
        }
    }
}
