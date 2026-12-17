package com.filmipaheli.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TimeZone;

/**
 * The film pool and the daily challenge schedule, read from assets/challenge.json.
 * The pool only ever grows, so a film keeps the same position forever. A challenge is five positions.
 * A downloaded copy of the file can extend the pool and the schedule without an app update.
 */
public final class ChallengeData {

    public static final int FILMS = 5;
    public static final int SECONDS_PER_FILM = 30;
    /** Challenge days change at 11:00 UTC, when Google Play Games resets its daily leaderboard. */
    private static final int DAY_STARTS_UTC_HOUR = 11;
    /** If the schedule has no entry for a day, use this many films from the start of the pool. */
    private static final int FALLBACK_RANGE = 400;

    private static ChallengeData instance;

    private final List<String> pool = new ArrayList<>();
    private final Map<String, int[]> daily = new HashMap<>();

    public static synchronized ChallengeData get(Context ctx) {
        if (instance == null) instance = new ChallengeData(ctx.getApplicationContext());
        return instance;
    }

    private ChallengeData(Context ctx) {
        try (InputStream in = ctx.getAssets().open("challenge.json")) {
            read(new String(readAll(in), "UTF-8"), true);
        } catch (Exception e) {
            // No challenge file: the challenge screens show "not ready".
        }
        File remote = RemoteContent.challengeFile(ctx);
        if (remote.exists()) {
            try (InputStream in = new FileInputStream(remote)) {
                read(new String(readAll(in), "UTF-8"), false);
            } catch (Exception ignored) {
                // A bad download is ignored.
            }
        }
    }

    private static byte[] readAll(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toByteArray();
    }

    /** The bundled file is read as is. A downloaded file counts only if its pool extends the bundled one. */
    private void read(String json, boolean bundled) throws org.json.JSONException {
        JSONObject o = new JSONObject(json);
        JSONArray p = o.getJSONArray("pool");
        if (!bundled) {
            if (p.length() < pool.size()) return;
            for (int i = 0; i < pool.size(); i++) if (!pool.get(i).equals(p.getString(i))) return;
        }
        for (int i = bundled ? 0 : pool.size(); i < p.length(); i++) pool.add(p.getString(i));
        JSONObject d = o.optJSONObject("daily");
        if (d == null) return;
        for (Iterator<String> it = d.keys(); it.hasNext(); ) {
            String day = it.next();
            JSONArray a = d.getJSONArray(day);
            int[] idx = new int[a.length()];
            for (int i = 0; i < idx.length; i++) idx[i] = a.getInt(i);
            daily.put(day, idx);
        }
    }

    public int poolSize() {
        return pool.size();
    }

    /** The puzzle at a pool position, or null if this phone does not have that film. */
    public Puzzle puzzleAt(PuzzleRepository repo, int index) {
        if (index < 0 || index >= pool.size()) return null;
        return repo.find(pool.get(index));
    }

    /** True if every position exists and its film is on this phone. */
    public boolean playable(PuzzleRepository repo, int[] indices) {
        if (indices == null || indices.length != FILMS) return false;
        for (int i : indices) if (puzzleAt(repo, i) == null) return false;
        return true;
    }

    /** The five films for a challenge day. */
    public int[] dailySet(String dayKey) {
        int[] set = daily.get(dayKey);
        if (set != null) return set;
        // No entry for this day: everyone with the same first films gets the same set.
        int range = Math.min(FALLBACK_RANGE, pool.size());
        return randomSet(new Random(dayKey.hashCode()), range);
    }

    public int[] randomSet(Random random) {
        return randomSet(random, pool.size());
    }

    private static int[] randomSet(Random random, int range) {
        List<Integer> all = new ArrayList<>();
        for (int i = 0; i < range; i++) all.add(i);
        java.util.Collections.shuffle(all, random);
        int[] set = new int[FILMS];
        for (int i = 0; i < FILMS; i++) set[i] = all.get(i);
        return set;
    }

    // ------------------------------------------------------------- days

    /** The challenge day key for a moment in time, such as 2026-12-17. */
    public static String dayKey(long nowMillis) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.setTimeInMillis(nowMillis - DAY_STARTS_UTC_HOUR * 3600_000L);
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.format(c.getTime());
    }

    /** Milliseconds until the films change. */
    public static long millisToNextDay(long nowMillis) {
        Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        c.setTimeInMillis(nowMillis);
        c.set(Calendar.HOUR_OF_DAY, DAY_STARTS_UTC_HOUR);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        if (c.getTimeInMillis() <= nowMillis) c.add(Calendar.DAY_OF_YEAR, 1);
        return c.getTimeInMillis() - nowMillis;
    }
}
