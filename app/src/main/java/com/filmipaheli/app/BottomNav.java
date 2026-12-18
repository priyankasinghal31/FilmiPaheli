package com.filmipaheli.app;

import android.app.Activity;
import android.content.Intent;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The bottom bar shared by the main screens. The current screen is highlighted. */
final class BottomNav {

    static final int HOME = 0, PUZZLES = 1, CHALLENGES = 2, AWARDS = 3, SETTINGS = 4;

    private static final String[] ICONS = {"🏠", "🧩", "⚔️", "🏆", "⚙️"};
    private static final int[] LABELS = {R.string.nav_home, R.string.nav_puzzles, R.string.nav_challenges,
            R.string.nav_awards, R.string.nav_settings};
    private static final Class<?>[] SCREENS = {HomeActivity.class, TrailActivity.class, ChallengeActivity.class,
            AchievementsActivity.class, SettingsActivity.class};

    private BottomNav() {
    }

    /** Call after setContentView. Puts the bar under the screen's own layout. */
    static void attach(Activity a, int current) {
        FrameLayout content = a.findViewById(android.R.id.content);
        if (content.getChildCount() == 0) return;
        View screen = content.getChildAt(0);
        content.removeView(screen);

        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.addView(screen, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(bar(a, current), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(root, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private static View bar(Activity a, int current) {
        float d = a.getResources().getDisplayMetrics().density;
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundResource(R.drawable.bg_navbar);
        bar.setPadding(Math.round(6 * d), Math.round(6 * d), Math.round(6 * d), Math.round(6 * d));
        for (int i = 0; i < ICONS.length; i++) {
            final int tab = i;
            boolean on = i == current;
            LinearLayout item = new LinearLayout(a);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, Math.round(5 * d), 0, Math.round(5 * d));
            if (on) item.setBackgroundResource(R.drawable.bg_nav_on);
            item.setContentDescription(a.getString(LABELS[i]));

            TextView icon = new TextView(a);
            icon.setText(ICONS[i]);
            icon.setTextSize(20);
            icon.setGravity(Gravity.CENTER);
            icon.setAlpha(on ? 1f : 0.65f);
            TextView label = new TextView(a);
            label.setText(LABELS[i]);
            label.setTextSize(10.5f);
            label.setSingleLine(true);
            label.setGravity(Gravity.CENTER);
            label.setTypeface(null, on ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            label.setTextColor(a.getColor(on ? R.color.accent : R.color.dim));
            item.addView(icon);
            item.addView(label);

            if (!on) {
                item.setOnClickListener(v -> {
                    Feedback.get(a).tap();
                    open(a, current, tab);
                });
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(Math.round(2 * d), 0, Math.round(2 * d), 0);
            bar.addView(item, lp);
        }
        return bar;
    }

    /** Home stays at the bottom of the stack, so Back from any other screen goes Home. */
    private static void open(Activity a, int current, int target) {
        Intent i = new Intent(a, SCREENS[target]);
        if (target == HOME) i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION);
        a.startActivity(i);
        if (current != HOME) a.finish();
        a.overridePendingTransition(0, 0);
    }
}
