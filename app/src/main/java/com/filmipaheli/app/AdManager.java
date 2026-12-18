package com.filmipaheli.app;

import android.app.Activity;
import android.content.Context;
import android.widget.Toast;

import androidx.annotation.NonNull;

import com.google.android.gms.ads.AdError;
import com.google.android.gms.ads.AdRequest;
import com.google.android.gms.ads.FullScreenContentCallback;
import com.google.android.gms.ads.LoadAdError;
import com.google.android.gms.ads.MobileAds;
import com.google.android.gms.ads.interstitial.InterstitialAd;
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback;
import com.google.android.gms.ads.rewarded.RewardedAd;
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback;

/**
 * Loads and shows AdMob ads. Rewarded ads appear only when the player taps a button to watch one.
 * A short interstitial ad can appear between films, never during a puzzle or a challenge.
 * The ad unit id comes from BuildConfig: Google's test id in debug builds, your real id in release.
 */
public final class AdManager {

    private static AdManager instance;

    private final Context app;
    private RewardedAd rewarded;
    private boolean loading;
    private InterstitialAd interstitial;
    private boolean loadingInterstitial;

    public static synchronized AdManager get(Context ctx) {
        if (instance == null) instance = new AdManager(ctx.getApplicationContext());
        return instance;
    }

    private AdManager(Context app) {
        this.app = app;
    }

    public void init() {
        MobileAds.initialize(app, status -> {
            loadRewarded();
            loadInterstitial();
        });
    }

    private void loadRewarded() {
        if (loading || rewarded != null) return;
        loading = true;
        RewardedAd.load(app, BuildConfig.REWARDED_ID, new AdRequest.Builder().build(), new RewardedAdLoadCallback() {
            @Override
            public void onAdLoaded(@NonNull RewardedAd ad) {
                rewarded = ad;
                loading = false;
            }

            @Override
            public void onAdFailedToLoad(@NonNull LoadAdError error) {
                rewarded = null;
                loading = false;
            }
        });
    }

    private void loadInterstitial() {
        if (BuildConfig.INTERSTITIAL_ID.isEmpty() || loadingInterstitial || interstitial != null) return;
        loadingInterstitial = true;
        InterstitialAd.load(app, BuildConfig.INTERSTITIAL_ID, new AdRequest.Builder().build(), new InterstitialAdLoadCallback() {
            @Override
            public void onAdLoaded(@NonNull InterstitialAd ad) {
                interstitial = ad;
                loadingInterstitial = false;
            }

            @Override
            public void onAdFailedToLoad(@NonNull LoadAdError error) {
                interstitial = null;
                loadingInterstitial = false;
            }
        });
    }

    /**
     * Shows the between-films ad if one is loaded, then runs 'next'. If there is no ad, 'next' runs at once,
     * so the player never waits for an ad that is not there.
     */
    public void showInterstitial(Activity activity, Runnable next) {
        if (interstitial == null) {
            loadInterstitial();
            next.run();
            return;
        }
        final InterstitialAd ad = interstitial;
        interstitial = null;
        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override
            public void onAdDismissedFullScreenContent() {
                loadInterstitial();
                next.run();
            }

            @Override
            public void onAdFailedToShowFullScreenContent(@NonNull AdError error) {
                loadInterstitial();
                next.run();
            }
        });
        ad.show(activity);
    }

    /** True when a rewarded ad is loaded and can be shown right now. */
    public boolean isReady() {
        return rewarded != null;
    }

    /** Starts loading an ad now, for when the player asked for one and none was ready. */
    public void preload() {
        loadRewarded();
    }

    /**
     * Out of hearts: shows an ad, then gives the player another chance.
     * 'onGrant' runs when the ad was watched. 'onDeclined' runs if it was closed early.
     * If no ad can be shown (offline, no fill) the chance is granted anyway, so nobody gets stuck.
     */
    public void showForChance(Activity activity, Runnable onGrant, Runnable onDeclined) {
        if (rewarded == null) {
            loadRewarded();
            onGrant.run();
            return;
        }
        final RewardedAd ad = rewarded;
        rewarded = null;
        final boolean[] earned = {false};
        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override
            public void onAdDismissedFullScreenContent() {
                loadRewarded();
                if (earned[0]) onGrant.run();
                else onDeclined.run();
            }

            @Override
            public void onAdFailedToShowFullScreenContent(@NonNull AdError error) {
                loadRewarded();
                onGrant.run();
            }
        });
        ad.show(activity, item -> earned[0] = true);
    }

    /** Shows a rewarded ad. 'onReward' runs after the ad closes, only if the viewer earned the reward. */
    public void showRewarded(Activity activity, Runnable onReward) {
        if (rewarded == null) {
            Toast.makeText(activity, app.getString(R.string.ad_not_ready), Toast.LENGTH_SHORT).show();
            loadRewarded();
            return;
        }
        final RewardedAd ad = rewarded;
        rewarded = null;
        final boolean[] earned = {false};
        ad.setFullScreenContentCallback(new FullScreenContentCallback() {
            @Override
            public void onAdDismissedFullScreenContent() {
                loadRewarded();
                if (earned[0]) onReward.run();
            }

            @Override
            public void onAdFailedToShowFullScreenContent(@NonNull AdError error) {
                loadRewarded();
                Toast.makeText(activity, app.getString(R.string.ad_failed), Toast.LENGTH_SHORT).show();
            }
        });
        ad.show(activity, item -> earned[0] = true);
    }
}
