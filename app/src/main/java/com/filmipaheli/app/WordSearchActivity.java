package com.filmipaheli.app;

import android.content.Intent;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/** One Word Search level: find the hidden words by dragging across the letters. */
public class WordSearchActivity extends AppCompatActivity {

    public static final String EX_LEVEL = "wsLevel";
    private static final int COST_LETTER = 20, COST_WORD = 50;

    private Prefs prefs;
    private boolean hindi;
    private int number;
    private WordSearchData.Level level;
    private WordSearchGen.Result gen;
    private WordSearchView view;
    private final Set<String> found = new HashSet<>();
    private final Set<String> letterHinted = new HashSet<>();
    private final List<TextView> chips = new ArrayList<>();
    private TextView foundText, coinsText;
    private int hintsUsed;
    private boolean adDue;
    private float d;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = Prefs.get(this);
        hindi = "hi".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
        d = getResources().getDisplayMetrics().density;
        WordSearchData data = WordSearchData.get(this);
        number = getIntent().getIntExtra(EX_LEVEL, 1);
        if (number < 1 || number > data.count()) {
            finish();
            return;
        }
        level = data.level(number);
        gen = WordSearchGen.generate(level.words, WordSearchData.SIZE, WordSearchGen.directionsFor(number), number);
        build();
        Edge.apply(this);
    }

    private int dp(float v) {
        return Math.round(v * d);
    }

    private void build() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.bg_screen);

        // top bar
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(14), dp(12), dp(14), dp(6));
        ImageButton back = new ImageButton(this);
        back.setBackgroundResource(R.drawable.bg_iconbtn);
        back.setImageResource(R.drawable.ic_back);
        back.setContentDescription(getString(R.string.ws_levels));
        back.setColorFilter(getColor(R.color.text));
        back.setPadding(dp(9), dp(9), dp(9), dp(9));
        back.setOnClickListener(v -> {
            Feedback.get(this).tap();
            finish();
        });
        bar.addView(back, new LinearLayout.LayoutParams(dp(38), dp(38)));
        TextView title = new TextView(this);
        title.setText(getString(R.string.trail_level, number));
        title.setTextColor(getColor(R.color.accent));
        title.setTextSize(22);
        title.setTypeface(Typeface.SERIF, Typeface.BOLD);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.setMarginStart(dp(12));
        bar.addView(title, tp);
        LinearLayout pill = new LinearLayout(this);
        pill.setBackgroundResource(R.drawable.bg_pill);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(dp(10), 0, dp(12), 0);
        ImageView coin = new ImageView(this);
        coin.setImageResource(R.drawable.ic_coin);
        pill.addView(coin, new LinearLayout.LayoutParams(dp(18), dp(18)));
        coinsText = new TextView(this);
        coinsText.setTextColor(getColor(R.color.text));
        coinsText.setTextSize(15);
        coinsText.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.setMarginStart(dp(6));
        pill.addView(coinsText, cp);
        bar.addView(pill, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));
        root.addView(bar);

        ScrollView scroll = new ScrollView(this);
        scroll.setScrollbarFadingEnabled(true);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(4), dp(16), dp(16));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView theme = new TextView(this);
        theme.setText(level.theme(hindi));
        theme.setGravity(Gravity.CENTER);
        theme.setTextColor(getColor(R.color.text));
        theme.setTextSize(20);
        theme.setTypeface(Typeface.DEFAULT_BOLD);
        body.addView(theme);
        foundText = new TextView(this);
        foundText.setGravity(Gravity.CENTER);
        foundText.setTextColor(getColor(R.color.dim));
        foundText.setTextSize(14);
        body.addView(foundText);

        view = new WordSearchView(this);
        view.setUp(gen.grid, this::onSelection);
        // pick up where the player left off
        String saved = prefs.progress("ws" + number);
        if (!saved.isEmpty() && prefs.wsStars(number) == 0) {
            String[] parts = saved.split("\\|", 2);
            try {
                hintsUsed = Integer.parseInt(parts[0]);
            } catch (NumberFormatException ignored) {
                // start the counter from zero
            }
            if (parts.length == 2) {
                for (String w : parts[1].split(",")) {
                    for (WordSearchGen.Placement p : gen.placements) {
                        if (p.word.equals(w) && found.add(w)) view.addFound(p.row, p.col, p.dRow, p.dCol, w.length());
                    }
                }
            }
        }
        LinearLayout card = new LinearLayout(this);
        card.setBackgroundResource(R.drawable.bg_ticket);
        card.setPadding(dp(8), dp(8), dp(8), dp(8));
        card.addView(view, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams cardP = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardP.topMargin = dp(12);
        body.addView(card, cardP);

        GridLayout chipGrid = new GridLayout(this);
        chipGrid.setColumnCount(3);
        List<String> shown = new ArrayList<>(level.words);
        for (String w : shown) {
            TextView chip = new TextView(this);
            chip.setText(w);
            chip.setGravity(Gravity.CENTER);
            chip.setTextColor(getColor(R.color.cream)); // the chip background is always dark
            chip.setTextSize(13);
            chip.setTypeface(Typeface.DEFAULT_BOLD);
            chip.setBackgroundResource(R.drawable.bg_chip);
            chip.setPadding(dp(10), dp(6), dp(10), dp(6));
            GridLayout.LayoutParams gp = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED, 1f), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            gp.width = 0;
            gp.setMargins(dp(3), dp(3), dp(3), dp(3));
            chipGrid.addView(chip, gp);
            chips.add(chip);
        }
        LinearLayout.LayoutParams gridP = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        gridP.topMargin = dp(14);
        body.addView(chipGrid, gridP);

        LinearLayout hints = new LinearLayout(this);
        hints.setGravity(Gravity.CENTER);
        hints.addView(hintButton(getString(R.string.ws_hint_letter, COST_LETTER), v -> hintLetter()));
        hints.addView(hintButton(getString(R.string.ws_hint_word, COST_WORD), v -> hintWord()));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.topMargin = dp(14);
        // Hints are only offered on the first level, to teach the game. Later levels are found by the player alone.
        if (number == 1) body.addView(hints, hp);

        setContentView(root);
        refresh();
    }

    private TextView hintButton(String label, View.OnClickListener click) {
        TextView b = new TextView(this);
        b.setText(label);
        b.setGravity(Gravity.CENTER);
        b.setTextColor(getColor(R.color.text));
        b.setTextSize(15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setBackgroundResource(R.drawable.btn_ghost);
        b.setPadding(dp(18), dp(10), dp(18), dp(10));
        b.setOnClickListener(click);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(dp(5), 0, dp(5), 0);
        b.setLayoutParams(lp);
        return b;
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (level != null && found.size() < level.words.size()) {
            prefs.setProgress("ws" + number, hintsUsed + "|" + android.text.TextUtils.join(",", found));
        }
    }

    private void refresh() {
        coinsText.setText(String.valueOf(prefs.coins()));
        foundText.setText(getString(R.string.ws_found, found.size(), level.words.size()));
        for (int i = 0; i < chips.size(); i++) {
            boolean done = found.contains(level.words.get(i));
            TextView chip = chips.get(i);
            chip.setAlpha(done ? 0.45f : 1f);
            chip.setPaintFlags(done ? chip.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG
                    : chip.getPaintFlags() & ~Paint.STRIKE_THRU_TEXT_FLAG);
        }
    }

    private boolean onSelection(String letters, int row, int col, int dRow, int dCol, int length) {
        String rev = new StringBuilder(letters).reverse().toString();
        String hit = null;
        for (String w : level.words) {
            if (!found.contains(w) && (w.equals(letters) || w.equals(rev))) {
                hit = w;
                break;
            }
        }
        if (hit == null) {
            Feedback.get(this).wrong();
            return false;
        }
        found.add(hit);
        Feedback.get(this).correct();
        refresh();
        if (found.size() == level.words.size()) view.post(this::complete);
        return true;
    }

    private WordSearchGen.Placement unfoundPlacement(boolean needsUnhinted) {
        List<WordSearchGen.Placement> options = new ArrayList<>();
        for (WordSearchGen.Placement p : gen.placements) {
            if (found.contains(p.word)) continue;
            if (needsUnhinted && letterHinted.contains(p.word)) continue;
            options.add(p);
        }
        if (options.isEmpty()) return null;
        return options.get(new Random().nextInt(options.size()));
    }

    private void hintLetter() {
        Feedback.get(this).tap();
        WordSearchGen.Placement p = unfoundPlacement(true);
        if (p == null) return;
        if (!prefs.spendCoins(COST_LETTER)) {
            Toast.makeText(this, R.string.ws_no_coins, Toast.LENGTH_SHORT).show();
            return;
        }
        hintsUsed++;
        letterHinted.add(p.word);
        view.hintCell(p.row, p.col);
        refresh();
    }

    private void hintWord() {
        Feedback.get(this).tap();
        WordSearchGen.Placement p = unfoundPlacement(false);
        if (p == null) return;
        if (!prefs.spendCoins(COST_WORD)) {
            Toast.makeText(this, R.string.ws_no_coins, Toast.LENGTH_SHORT).show();
            return;
        }
        hintsUsed += 2;
        found.add(p.word);
        view.addFound(p.row, p.col, p.dRow, p.dCol, p.word.length());
        Feedback.get(this).correct();
        refresh();
        if (found.size() == level.words.size()) view.post(this::complete);
    }

    private void complete() {
        prefs.setProgress("ws" + number, "");
        int stars = hintsUsed == 0 ? 3 : hintsUsed <= 2 ? 2 : 1;
        int gain = prefs.wsStars(number) == 0 ? 10 * stars : 0;
        prefs.setWsStars(number, stars);
        if (gain > 0) prefs.addCoins(gain);
        prefs.countFilmForAds();
        adDue = prefs.filmFinishedAdDue();
        Feedback.get(this).win();
        Achievements.checkAndAnnounce(this);
        StringBuilder star = new StringBuilder();
        for (int i = 0; i < 3; i++) star.append(i < stars ? "★" : "☆");
        boolean last = number >= WordSearchData.get(this).count();
        String msg = star + (gain > 0 ? "\n" + getString(R.string.ws_earned, gain) : "");
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(R.string.ws_done_title)
                .setMessage(msg)
                .setCancelable(false)
                .setNegativeButton(R.string.ws_levels, (dlg, w) -> proceed(this::finish));
        if (!last) {
            b.setPositiveButton(R.string.ws_next, (dlg, w) -> proceed(() -> {
                Intent i = new Intent(this, WordSearchActivity.class);
                i.putExtra(EX_LEVEL, number + 1);
                startActivity(i);
                finish();
            }));
        }
        b.show();
    }

    private void proceed(Runnable next) {
        if (adDue) {
            adDue = false;
            prefs.adShown();
            AdManager.get(this).showInterstitial(this, next);
        } else {
            next.run();
        }
    }
}
