package com.filmipaheli.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Two pills at the top of the Puzzles tab to switch between the Trail and Word Search. */
final class ModeSwitch {

    static final int TRAIL = 0, WORDS = 1, CROSS = 2;

    private ModeSwitch() {
    }

    static View create(Activity a, int current) {
        float d = a.getResources().getDisplayMetrics().density;
        LinearLayout row = new LinearLayout(a);
        row.setGravity(Gravity.CENTER);
        row.setPadding(Math.round(14 * d), 0, Math.round(14 * d), Math.round(8 * d));
        int[] labels = {R.string.mode_trail, R.string.mode_words, R.string.mode_cross};
        for (int i = 0; i < 3; i++) {
            final int mode = i;
            TextView t = new TextView(a);
            t.setText(labels[i]);
            t.setGravity(Gravity.CENTER);
            t.setTextSize(13);
            t.setTypeface(Typeface.DEFAULT_BOLD);
            boolean on = i == current;
            t.setTextColor(a.getColor(on ? R.color.ink : R.color.text));
            t.setBackgroundResource(on ? R.drawable.btn_gold : R.drawable.btn_ghost);
            t.setPadding(0, Math.round(8 * d), 0, Math.round(8 * d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(Math.round(4 * d), 0, Math.round(4 * d), 0);
            t.setLayoutParams(lp);
            if (!on) {
                t.setOnClickListener(v -> {
                    Feedback.get(a).tap();
                    Intent in = new Intent(a, mode == TRAIL ? TrailActivity.class
                            : mode == WORDS ? WordSearchListActivity.class : CrosswordListActivity.class);
                    in.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
                    a.startActivity(in);
                    a.finish();
                    a.overridePendingTransition(0, 0);
                });
            }
            row.addView(t);
        }
        return row;
    }
}
