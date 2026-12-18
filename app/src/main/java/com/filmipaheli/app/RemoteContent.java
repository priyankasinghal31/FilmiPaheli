package com.filmipaheli.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Pattern;

/**
 * Downloads new films so you can add content without an app update.
 * The list is read from BuildConfig.CONTENT_URL (a JSON file in the same format as puzzles.json).
 * New films appear the next time the app starts. A failed or bad download is ignored.
 */
public final class RemoteContent {

    private static final long MIN_GAP_MS = 6L * 60 * 60 * 1000; // at most one download every 6 hours
    private static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final Pattern ANSWER = Pattern.compile("[A-Z]+( [A-Z]+)*");

    private RemoteContent() {
    }

    static File challengeFile(Context ctx) {
        return new File(ctx.getFilesDir(), "challenge_remote.json");
    }

    static File trailFile(Context ctx) {
        return new File(ctx.getFilesDir(), "trail_remote.json");
    }

    static File packsFile(Context ctx) {
        return new File(ctx.getFilesDir(), "packs_remote.json");
    }

    static File file(Context ctx) {
        return new File(ctx.getFilesDir(), "puzzles_remote.json");
    }

    public static void refreshInBackground(Context ctx) {
        final Context app = ctx.getApplicationContext();
        Prefs prefs = Prefs.get(app);
        long now = System.currentTimeMillis();
        if (now - prefs.lastContentCheck() < MIN_GAP_MS) return;
        prefs.setLastContentCheck(now);

        new Thread(() -> {
            try {
                String json = download(BuildConfig.CONTENT_URL);
                if (json != null && valid(json)) {
                    File tmp = new File(app.getFilesDir(), "puzzles_remote.tmp");
                    try (FileOutputStream out = new FileOutputStream(tmp)) {
                        out.write(json.getBytes("UTF-8"));
                    }
                    if (!tmp.renameTo(file(app))) tmp.delete();
                }
                // The challenge pool and schedule, so the daily films keep coming without an app update.
                String challenge = download(BuildConfig.CHALLENGE_URL);
                if (challenge != null && validChallenge(challenge)) {
                    File tmp = new File(app.getFilesDir(), "challenge_remote.tmp");
                    try (FileOutputStream out = new FileOutputStream(tmp)) {
                        out.write(challenge.getBytes("UTF-8"));
                    }
                    if (!tmp.renameTo(challengeFile(app))) tmp.delete();
                }
                // The puzzle trail levels, so new levels can appear without an app update.
                String trail = download(BuildConfig.TRAIL_URL);
                if (trail != null && validTrail(trail)) {
                    File tmp = new File(app.getFilesDir(), "trail_remote.tmp");
                    try (FileOutputStream out = new FileOutputStream(tmp)) {
                        out.write(trail.getBytes("UTF-8"));
                    }
                    if (!tmp.renameTo(trailFile(app))) tmp.delete();
                }
                // The pack list, so new packs can appear without an app update.
                String packs = download(BuildConfig.PACKS_URL);
                if (packs != null && validPacks(packs)) {
                    File tmp = new File(app.getFilesDir(), "packs_remote.tmp");
                    try (FileOutputStream out = new FileOutputStream(tmp)) {
                        out.write(packs.getBytes("UTF-8"));
                    }
                    if (!tmp.renameTo(packsFile(app))) tmp.delete();
                }
            } catch (Exception ignored) {
                // Offline or bad link. Try again later.
            }
        }, "content-refresh").start();
    }

    private static String download(String address) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(15000);
        if (c.getResponseCode() != 200) return null;
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > MAX_BYTES) return null;
            }
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    /** Only accepts a trail file that is shaped like trail.json. */
    private static boolean validTrail(String json) {
        try {
            JSONObject o = new JSONObject(json);
            JSONArray zones = o.getJSONArray("zones");
            JSONArray levels = o.getJSONArray("levels");
            if (zones.length() == 0 || levels.length() == 0 || levels.length() > 2000) return false;
            for (int i = 0; i < zones.length(); i++) {
                JSONObject z = zones.getJSONObject(i);
                for (String k : new String[]{"id", "en", "top", "bottom", "path"}) if (z.optString(k, "").isEmpty()) return false;
                for (String k : new String[]{"top", "bottom", "path"}) android.graphics.Color.parseColor(z.getString(k));
            }
            for (int i = 0; i < levels.length(); i++) {
                JSONObject l = levels.getJSONObject(i);
                for (String k : new String[]{"zone", "type", "answer", "emoji", "clue"}) if (l.optString(k, "").isEmpty()) return false;
                if (!ANSWER.matcher(l.getString("answer")).matches()) return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Only accepts a challenge file that is shaped like challenge.json. */
    private static boolean validChallenge(String json) {
        try {
            JSONObject o = new JSONObject(json);
            JSONArray pool = o.getJSONArray("pool");
            if (pool.length() < 400 || pool.length() > 2047) return false;
            JSONObject daily = o.getJSONObject("daily");
            java.util.Iterator<String> it = daily.keys();
            while (it.hasNext()) {
                JSONArray day = daily.getJSONArray(it.next());
                if (day.length() != 5) return false;
                for (int i = 0; i < 5; i++) {
                    int idx = day.getInt(i);
                    if (idx < 0 || idx >= pool.length()) return false;
                }
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Only accepts a pack list that is shaped like packs.json. */
    private static boolean validPacks(String json) {
        try {
            JSONArray arr = new JSONArray(json);
            if (arr.length() == 0) return false;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                if (o.optString("id", "").isEmpty() || o.optString("en", "").isEmpty()) return false;
                if (o.optInt("cost", 0) < 0) return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** Only accepts a list that is shaped like puzzles.json. */
    private static boolean valid(String json) {
        try {
            JSONArray arr = new JSONArray(json);
            if (arr.length() == 0) return false;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                for (String key : new String[]{"id", "pack", "answer", "emoji", "clue", "category", "year"}) {
                    if (o.optString(key, "").isEmpty()) return false;
                }
                if (!ANSWER.matcher(o.getString("answer")).matches()) return false;
            }
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
