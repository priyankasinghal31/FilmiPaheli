package com.filmipaheli.app;

import android.app.Activity;
import android.app.Application;
import android.content.Context;

import com.google.android.gms.games.AuthenticationResult;
import com.google.android.gms.games.PlayGames;
import com.google.android.gms.games.PlayGamesSdk;
import com.google.android.gms.games.SnapshotsClient;
import com.google.android.gms.games.snapshot.Snapshot;
import com.google.android.gms.games.snapshot.SnapshotMetadataChange;

import org.json.JSONObject;

import java.nio.charset.StandardCharsets;

/**
 * Saves game progress to Google Play Games (Saved Games) so it follows the player to a new phone.
 * It stays switched off until you put your Play Games project id in strings.xml (see RELEASE.md).
 */
public final class CloudSave {

    private static final String FILE = "filmi_progress";
    private static boolean busy;

    private CloudSave() {
    }

    public interface Result {
        void done(boolean ok);
    }

    /** True once a real Play Games project id has been added to strings.xml. */
    public static boolean enabled(Context ctx) {
        return ctx.getString(R.string.game_services_project_id).matches("\\d{6,}");
    }

    public static void init(Application app) {
        if (!enabled(app)) return;
        try {
            PlayGamesSdk.initialize(app);
        } catch (Exception ignored) {
            // Cloud save is optional. The game works without it.
        }
    }

    public static void checkSignedIn(Activity a, Result r) {
        if (!enabled(a)) {
            r.done(false);
            return;
        }
        try {
            PlayGames.getGamesSignInClient(a).isAuthenticated().addOnCompleteListener(t ->
                    r.done(t.isSuccessful() && t.getResult() != null && t.getResult().isAuthenticated()));
        } catch (Exception e) {
            r.done(false);
        }
    }

    public static void signIn(Activity a, Result r) {
        if (!enabled(a)) {
            r.done(false);
            return;
        }
        try {
            PlayGames.getGamesSignInClient(a).signIn().addOnCompleteListener(t -> {
                AuthenticationResult res = t.isSuccessful() ? t.getResult() : null;
                r.done(res != null && res.isAuthenticated());
            });
        } catch (Exception e) {
            r.done(false);
        }
    }

    /**
     * Merges the saved progress into this phone, then saves the merged result back.
     * 'merged' runs on the main thread after the merge so the screen can refresh. It may be null.
     */
    public static void sync(Activity a, Runnable merged) {
        if (!enabled(a) || busy) return;
        busy = true;
        checkSignedIn(a, signedIn -> {
            if (!signedIn) {
                busy = false;
                return;
            }
            try {
                SnapshotsClient client = PlayGames.getSnapshotsClient(a);
                client.open(FILE, true, SnapshotsClient.RESOLUTION_POLICY_MOST_RECENTLY_MODIFIED)
                        .addOnCompleteListener(task -> {
                            try {
                                if (!task.isSuccessful() || task.getResult() == null || task.getResult().isConflict()) {
                                    busy = false;
                                    return;
                                }
                                Snapshot snapshot = task.getResult().getData();
                                Prefs prefs = Prefs.get(a);
                                byte[] data = snapshot.getSnapshotContents().readFully();
                                if (data != null && data.length > 0) {
                                    prefs.mergeProgress(new JSONObject(new String(data, StandardCharsets.UTF_8)));
                                }
                                if (merged != null) merged.run();
                                byte[] out = prefs.exportProgress().toString().getBytes(StandardCharsets.UTF_8);
                                snapshot.getSnapshotContents().writeBytes(out);
                                client.commitAndClose(snapshot, new SnapshotMetadataChange.Builder()
                                                .setDescription("Filmi Paheli progress").build())
                                        .addOnCompleteListener(x -> busy = false);
                            } catch (Exception e) {
                                busy = false;
                            }
                        });
            } catch (Exception e) {
                busy = false;
            }
        });
    }

    // ------------------------------------------------------------ leaderboard

    private static final int RC_LEADERBOARD = 9004;

    /** True once a Play Games leaderboard id has been added to strings.xml. */
    public static boolean leaderboardEnabled(Context ctx) {
        String id = ctx.getString(R.string.leaderboard_daily_id);
        return enabled(ctx) && id.length() > 3;
    }

    /** Sends a daily challenge score. Google keeps the best score of the day for each player. */
    public static void submitScore(Activity a, int score) {
        if (!leaderboardEnabled(a)) return;
        checkSignedIn(a, signedIn -> {
            if (!signedIn) return;
            try {
                PlayGames.getLeaderboardsClient(a).submitScore(a.getString(R.string.leaderboard_daily_id), score);
            } catch (Exception ignored) {
                // The score is optional. The game works without it.
            }
        });
    }

    /** Opens Google's leaderboard screen, asking the player to sign in first if needed. */
    public static void showLeaderboard(Activity a, Runnable notSignedIn) {
        if (!leaderboardEnabled(a)) return;
        checkSignedIn(a, signedIn -> {
            if (!signedIn) {
                if (notSignedIn != null) notSignedIn.run();
                return;
            }
            try {
                PlayGames.getLeaderboardsClient(a).getLeaderboardIntent(a.getString(R.string.leaderboard_daily_id))
                        .addOnSuccessListener(intent -> a.startActivityForResult(intent, RC_LEADERBOARD));
            } catch (Exception ignored) {
                // Not available right now.
            }
        });
    }
}
