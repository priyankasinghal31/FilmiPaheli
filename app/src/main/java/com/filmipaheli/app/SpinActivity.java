package com.filmipaheli.app;

import android.animation.ValueAnimator;
import android.os.Bundle;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/** One free spin a day, and up to three more for a rewarded ad each. */
public class SpinActivity extends AppCompatActivity {

    private Prefs prefs;
    private WheelView wheel;
    private TextView coinText, result;
    private Button btnFree, btnAd;
    private boolean spinning;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_spin);
        Edge.apply(this);
        prefs = Prefs.get(this);

        wheel = findViewById(R.id.wheel);
        // The wheel is a square centred in a taller area. Keep the pointer touching its top edge.
        final android.view.View pointer = findViewById(R.id.spinPointer);
        wheel.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                pointer.setTranslationY(t - 14 * getResources().getDisplayMetrics().density));
        coinText = findViewById(R.id.coinText);
        result = findViewById(R.id.spinResult);
        btnFree = findViewById(R.id.btnSpinFree);
        btnAd = findViewById(R.id.btnSpinAd);

        findViewById(R.id.btnBack).setOnClickListener(v -> {
            Feedback.get(this).tap();
            finish();
        });

        btnFree.setOnClickListener(v -> {
            if (spinning || !prefs.freeSpinReady()) return;
            prefs.useFreeSpin();
            spin();
        });
        btnAd.setOnClickListener(v -> {
            if (spinning || prefs.adSpinsLeft() == 0) return;
            AdManager.get(this).showRewarded(this, () -> {
                prefs.useAdSpin();
                spin();
            });
        });
        refresh();
    }

    private void spin() {
        spinning = true;
        result.setText(R.string.spin_prompt);
        refresh();
        int index = wheel.pickIndex();
        wheel.spinTo(index, () -> {
            int won = WheelView.PRIZES[index];
            int before = prefs.coins();
            prefs.addCoins(won);
            prefs.addStat("spin");
            spinning = false;
            Feedback.get(this).win();
            boolean big = won >= 50;
            result.setText(getString(big ? R.string.spin_jackpot : R.string.spin_won, won));
            celebrate(before, prefs.coins(), big);
            refresh();
            Achievements.checkAndAnnounce(this);
            coinText.setText(String.valueOf(prefs.coins()));
            CloudSave.sync(this, null);
        });
    }

    /** Confetti, a pop on the prize text, a pulse on the wheel and the coin total counting up. */
    private void celebrate(int from, int to, boolean big) {
        ViewGroup content = findViewById(android.R.id.content);
        ConfettiView confetti = new ConfettiView(this);
        content.addView(confetti, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        int[] w = new int[2], c = new int[2];
        wheel.getLocationInWindow(w);
        content.getLocationInWindow(c);
        float cx = w[0] - c[0] + wheel.getWidth() / 2f;
        float cy = w[1] - c[1] + wheel.getHeight() / 2f;
        confetti.burst(cx, cy, big ? 170 : 90);

        result.setScaleX(0.5f);
        result.setScaleY(0.5f);
        result.animate().scaleX(1f).scaleY(1f).setDuration(500).setInterpolator(new OvershootInterpolator(3f)).start();

        wheel.animate().scaleX(1.07f).scaleY(1.07f).setDuration(160)
                .withEndAction(() -> wheel.animate().scaleX(1f).scaleY(1f).setDuration(220).start()).start();

        ValueAnimator count = ValueAnimator.ofInt(from, to);
        count.setDuration(900);
        count.addUpdateListener(a -> coinText.setText(String.valueOf((int) a.getAnimatedValue())));
        count.start();
        coinText.animate().scaleX(1.25f).scaleY(1.25f).setDuration(200)
                .withEndAction(() -> coinText.animate().scaleX(1f).scaleY(1f).setDuration(300).start()).start();
    }

    private void refresh() {
        coinText.setText(String.valueOf(prefs.coins()));
        btnFree.setEnabled(!spinning && prefs.freeSpinReady());
        btnFree.setAlpha(btnFree.isEnabled() ? 1f : 0.45f);
        int left = prefs.adSpinsLeft();
        btnAd.setText(getString(R.string.spin_ad_btn, left));
        btnAd.setEnabled(!spinning && left > 0);
        btnAd.setAlpha(btnAd.isEnabled() ? 1f : 0.45f);
    }
}
