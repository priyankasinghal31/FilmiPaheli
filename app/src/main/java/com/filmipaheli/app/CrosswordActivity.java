package com.filmipaheli.app;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

/** One Crossword level: tap a square, read the clue, type the letters. */
public class CrosswordActivity extends AppCompatActivity {

    public static final String EX_LEVEL = "cwLevel";
    /** Hints are only offered up to this level, to teach the game. Set to 0 to remove them. */
    private static final int HINTS_UP_TO_LEVEL = 1;
    private static final int COST_LETTER = 20, COST_WORD = 50;
    private static final String[] KEYS = {"QWERTYUIOP", "ASDFGHJKL", "ZXCVBNM"};

    private Prefs prefs;
    private boolean hindi;
    private int number;
    private CrosswordData.Level level;
    private CrosswordView view;
    private TextView clueText, coinsText;
    private int hintsUsed, wrongChecks;
    private boolean adDue, finished;
    private float d;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = Prefs.get(this);
        hindi = "hi".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
        d = getResources().getDisplayMetrics().density;
        CrosswordData data = CrosswordData.get(this);
        number = getIntent().getIntExtra(EX_LEVEL, 1);
        if (number < 1 || number > data.count()) {
            finish();
            return;
        }
        level = data.level(number);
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

        TextView theme = new TextView(this);
        theme.setText(level.theme(hindi));
        theme.setGravity(Gravity.CENTER);
        theme.setTextColor(getColor(R.color.text));
        theme.setTextSize(17);
        theme.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(theme);

        ScrollView scroll = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(12), dp(6), dp(12), dp(6));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        view = new CrosswordView(this);
        view.setUp(level, this::onChanged);
        // pick up where the player left off
        String saved = prefs.progress("cw" + number);
        if (!saved.isEmpty() && prefs.cwStars(number) == 0) {
            String[] parts = saved.split("\\|", 3);
            if (parts.length == 3) {
                try {
                    hintsUsed = Integer.parseInt(parts[0]);
                    wrongChecks = Integer.parseInt(parts[1]);
                } catch (NumberFormatException ignored) {
                    // start the counters from zero
                }
                view.restore(parts[2]);
            }
        }
        body.addView(view, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // clue bar with previous and next arrows
        LinearLayout clueBar = new LinearLayout(this);
        clueBar.setGravity(Gravity.CENTER_VERTICAL);
        clueBar.setBackgroundResource(R.drawable.btn_gold);
        clueBar.setPadding(dp(4), dp(6), dp(4), dp(10));
        clueBar.addView(arrow("‹", -1), new LinearLayout.LayoutParams(dp(40), ViewGroup.LayoutParams.WRAP_CONTENT));
        clueText = new TextView(this);
        clueText.setGravity(Gravity.CENTER);
        clueText.setTextColor(getColor(R.color.ink));
        clueText.setTextSize(15);
        clueText.setTypeface(Typeface.DEFAULT_BOLD);
        clueText.setMinLines(3);
        clueBar.addView(clueText, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        clueBar.addView(arrow("›", 1), new LinearLayout.LayoutParams(dp(40), ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams cbp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cbp.topMargin = dp(10);
        body.addView(clueBar, cbp);

        if (number <= HINTS_UP_TO_LEVEL) {
            LinearLayout hints = new LinearLayout(this);
            hints.setGravity(Gravity.CENTER);
            hints.addView(hintButton(getString(R.string.ws_hint_letter, COST_LETTER), v -> hint(false)));
            hints.addView(hintButton(getString(R.string.ws_hint_word, COST_WORD), v -> hint(true)));
            LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            hp.topMargin = dp(10);
            body.addView(hints, hp);
        }

        root.addView(keyboard());
        setContentView(root);
        onChanged();
    }

    private TextView arrow(String glyph, int step) {
        TextView t = new TextView(this);
        t.setText(glyph);
        t.setGravity(Gravity.CENTER);
        t.setTextColor(getColor(R.color.ink));
        t.setTextSize(30);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setOnClickListener(v -> {
            Feedback.get(this).tap();
            view.moveEntry(step);
        });
        return t;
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

    private View keyboard() {
        LinearLayout kb = new LinearLayout(this);
        kb.setOrientation(LinearLayout.VERTICAL);
        kb.setPadding(dp(4), dp(6), dp(4), dp(8));
        kb.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); // letters stay in A-Z order on right-to-left phones
        for (int row = 0; row < KEYS.length; row++) {
            LinearLayout line = new LinearLayout(this);
            line.setGravity(Gravity.CENTER);
            for (char ch : KEYS[row].toCharArray()) line.addView(key(String.valueOf(ch), ch, false));
            if (row == KEYS.length - 1) line.addView(key("⌫", (char) 0, true));
            kb.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return kb;
    }

    private TextView key(String label, final char ch, boolean delete) {
        TextView k = new TextView(this);
        k.setText(label);
        k.setGravity(Gravity.CENTER);
        k.setTextSize(18);
        k.setTypeface(Typeface.DEFAULT_BOLD);
        k.setTextColor(getColor(delete ? R.color.cream : R.color.ink));
        k.setBackgroundResource(delete ? R.drawable.btn_rani : R.drawable.bg_ticket);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), delete ? 1.5f : 1f);
        lp.setMargins(dp(2), dp(3), dp(2), dp(3));
        k.setLayoutParams(lp);
        k.setOnClickListener(v -> {
            if (finished) return;
            Feedback.get(this).tap();
            if (delete) view.backspace();
            else view.type(ch);
            afterEdit();
        });
        return k;
    }

    @Override
    protected void onPause() {
        super.onPause();
        save();
    }

    private void save() {
        if (view == null) return;
        prefs.setProgress("cw" + number, finished ? "" : hintsUsed + "|" + wrongChecks + "|" + view.state());
    }

    private void onChanged() {
        coinsText.setText(String.valueOf(prefs.coins()));
        CrosswordData.Entry e = view.selectedEntry();
        if (e == null) return;
        String dir = getString(e.across ? R.string.cw_across : R.string.cw_down, e.number, e.answer.length());
        clueText.setText(dir + ": " + e.clueFor(hindi));
    }

    /** After a letter is typed: when every square is filled, check the whole grid. */
    private void afterEdit() {
        if (!view.isFull()) return;
        if (view.isSolved()) {
            complete();
        } else {
            wrongChecks++;
            Feedback.get(this).wrong();
            view.markWrong();
            Toast.makeText(this, R.string.cw_wrong, Toast.LENGTH_SHORT).show();
        }
    }

    private void hint(boolean word) {
        Feedback.get(this).tap();
        int cost = word ? COST_WORD : COST_LETTER;
        if (prefs.coins() < cost) {
            Toast.makeText(this, R.string.ws_no_coins, Toast.LENGTH_SHORT).show();
            return;
        }
        boolean did = word ? view.revealWord() : view.revealCell();
        if (!did) return;
        prefs.spendCoins(cost);
        hintsUsed += word ? 2 : 1;
        onChanged();
        afterEdit();
    }

    private void complete() {
        if (finished) return;
        finished = true;
        prefs.setProgress("cw" + number, "");
        int stars = hintsUsed == 0 && wrongChecks == 0 ? 3 : hintsUsed <= 1 && wrongChecks <= 2 ? 2 : 1;
        int gain = prefs.cwStars(number) == 0 ? 10 * stars : 0;
        prefs.setCwStars(number, stars);
        if (gain > 0) prefs.addCoins(gain);
        prefs.countFilmForAds();
        adDue = prefs.filmFinishedAdDue();
        Feedback.get(this).win();
        Achievements.checkAndAnnounce(this);
        StringBuilder star = new StringBuilder();
        for (int i = 0; i < 3; i++) star.append(i < stars ? "★" : "☆");
        boolean last = number >= CrosswordData.get(this).count();
        String msg = star + (gain > 0 ? "\n" + getString(R.string.ws_earned, gain) : "");
        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(R.string.ws_done_title)
                .setMessage(msg)
                .setCancelable(false)
                .setNegativeButton(R.string.ws_levels, (dlg, w) -> proceed(this::finish));
        if (!last) {
            b.setPositiveButton(R.string.ws_next, (dlg, w) -> proceed(() -> {
                Intent i = new Intent(this, CrosswordActivity.class);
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
