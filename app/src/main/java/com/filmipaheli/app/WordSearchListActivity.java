package com.filmipaheli.app;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/** The Word Search levels as a grid of numbered tiles with stars. Levels open one after another. */
public class WordSearchListActivity extends AppCompatActivity {

    private Prefs prefs;
    private WordSearchData data;
    private LinearLayout root;
    private GridLayout grid;
    private TextView starsText;
    private float d;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = Prefs.get(this);
        data = WordSearchData.get(this);
        d = getResources().getDisplayMetrics().density;

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.bg_screen);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(14), dp(14), dp(14), dp(10));
        TextView title = new TextView(this);
        title.setText(R.string.ws_title);
        title.setTextColor(getColor(R.color.accent));
        title.setTextSize(26);
        title.setTypeface(Typeface.SERIF, Typeface.BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout pill = new LinearLayout(this);
        pill.setBackgroundResource(R.drawable.bg_pill);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(dp(10), 0, dp(12), 0);
        ImageView star = new ImageView(this);
        star.setImageResource(R.drawable.ic_star);
        star.setColorFilter(getColor(R.color.marigold));
        pill.addView(star, new LinearLayout.LayoutParams(dp(18), dp(18)));
        starsText = new TextView(this);
        starsText.setTextColor(getColor(R.color.text));
        starsText.setTextSize(15);
        starsText.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sp.setMarginStart(dp(6));
        pill.addView(starsText, sp);
        header.addView(pill, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)));
        root.addView(header);
        root.addView(ModeSwitch.create(this, ModeSwitch.WORDS));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        grid = new GridLayout(this);
        grid.setColumnCount(4);
        grid.setPadding(dp(10), dp(4), dp(10), dp(16));
        scroll.addView(grid);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        BottomNav.attach(this, BottomNav.PUZZLES);
        Edge.apply(this);
    }

    private int dp(float v) {
        return Math.round(v * d);
    }

    @Override
    protected void onResume() {
        super.onResume();
        int total = data.count();
        int solved = prefs.wsSolved(total);
        starsText.setText(prefs.wsStarTotal(total) + "/" + (3 * Math.max(1, solved)));
        grid.removeAllViews();
        for (int n = 1; n <= total; n++) {
            final int number = n;
            boolean open = n <= solved + 1;
            int stars = prefs.wsStars(n);
            TextView t = new TextView(this);
            StringBuilder sb = new StringBuilder(String.valueOf(n));
            if (!open) {
                sb.append("\n🔒");
            } else {
                sb.append('\n');
                for (int i = 0; i < 3; i++) sb.append(i < stars ? "★" : "☆");
            }
            t.setText(sb);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(16);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            // every tile is cream or gold, so the text is always dark
            t.setTextColor(getColor(open ? R.color.ink : R.color.marigold_dark));
            t.setAlpha(open ? 1f : 0.6f);
            t.setBackgroundResource(n == solved + 1 ? R.drawable.btn_gold : R.drawable.bg_ticket);
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                    GridLayout.spec(GridLayout.UNDEFINED, 1f), GridLayout.spec(GridLayout.UNDEFINED, 1f));
            lp.width = 0;
            lp.height = dp(64);
            lp.setMargins(dp(5), dp(5), dp(5), dp(5));
            t.setLayoutParams(lp);
            t.setOnClickListener(v -> {
                if (!open) {
                    Toast.makeText(this, R.string.trail_locked, Toast.LENGTH_SHORT).show();
                    return;
                }
                Feedback.get(this).tap();
                Intent i = new Intent(this, WordSearchActivity.class);
                i.putExtra(WordSearchActivity.EX_LEVEL, number);
                startActivity(i);
            });
            grid.addView(t);
        }
    }
}
