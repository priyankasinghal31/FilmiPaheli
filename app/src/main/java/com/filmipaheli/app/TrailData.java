package com.filmipaheli.app;

import android.content.Context;
import android.graphics.Color;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * The levels of the Puzzle Trail, read from assets/trail.json. Levels are numbered from 1 in file order.
 * A downloaded copy can add levels at the end, so the trail grows without an app update.
 */
public final class TrailData {

    public static final String PACK = "trail";

    public static final class Zone {
        public final String id, en, hi;
        public final int top, bottom, path;
        /** First and last level number (1-based) of this zone. */
        public int first, last;

        Zone(String id, String en, String hi, int top, int bottom, int path) {
            this.id = id;
            this.en = en;
            this.hi = hi;
            this.top = top;
            this.bottom = bottom;
            this.path = path;
        }

        public String name(boolean hindi) {
            return hindi && !hi.isEmpty() ? hi : en;
        }
    }

    public static final class Level {
        public final int number;
        public final Zone zone;
        public final Puzzle puzzle;
        /** eyes, lips, tophalf, lefthalf, righthalf or empty (no photo crop). */
        public final String crop;

        Level(int number, Zone zone, Puzzle puzzle, String crop) {
            this.crop = crop;
            this.number = number;
            this.zone = zone;
            this.puzzle = puzzle;
        }
    }

    private static TrailData instance;

    private final List<Zone> zones = new ArrayList<>();
    private final List<Level> levels = new ArrayList<>();

    public static synchronized TrailData get(Context ctx) {
        if (instance == null) instance = new TrailData(ctx.getApplicationContext());
        return instance;
    }

    private TrailData(Context ctx) {
        try (InputStream in = ctx.getAssets().open("trail.json")) {
            read(new String(readAll(in), "UTF-8"), true);
        } catch (Exception e) {
            // No file: the trail stays empty.
        }
        File remote = RemoteContent.trailFile(ctx);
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

    /** A downloaded file counts only if it has at least the bundled levels, unchanged, in the same order. */
    private void read(String json, boolean bundled) throws org.json.JSONException {
        JSONObject o = new JSONObject(json);
        JSONArray z = o.getJSONArray("zones");
        JSONArray l = o.getJSONArray("levels");
        if (!bundled) {
            if (l.length() < levels.size()) return;
            for (int i = 0; i < levels.size(); i++) {
                JSONObject a = l.getJSONObject(i);
                Puzzle p = levels.get(i).puzzle;
                if (!a.getString("answer").equals(p.answer) || !a.getString("zone").equals(levels.get(i).zone.id)) return;
            }
            zones.clear();
            levels.clear();
        }
        for (int i = 0; i < z.length(); i++) {
            JSONObject a = z.getJSONObject(i);
            zones.add(new Zone(a.getString("id"), a.getString("en"), a.optString("hi", ""),
                    Color.parseColor(a.getString("top")), Color.parseColor(a.getString("bottom")),
                    Color.parseColor(a.getString("path"))));
        }
        for (int i = 0; i < l.length(); i++) {
            JSONObject a = l.getJSONObject(i);
            Zone zone = zoneById(a.getString("zone"));
            if (zone == null) continue;
            int number = levels.size() + 1;
            if (zone.first == 0) zone.first = number;
            zone.last = number;
            Puzzle p = new Puzzle(PACK + "-" + number, PACK, a.getString("answer"), a.getString("emoji"),
                    a.getString("clue"), a.optString("clueHi", null), a.getString("type"), a.optString("source", ""));
            levels.add(new Level(number, zone, p, a.optString("crop", "")));
        }
    }

    private Zone zoneById(String id) {
        for (Zone z : zones) if (z.id.equals(id)) return z;
        return null;
    }

    public int count() {
        return levels.size();
    }

    public List<Zone> zones() {
        return zones;
    }

    /** Level by number (1-based), or null. */
    public Level level(int number) {
        return number >= 1 && number <= levels.size() ? levels.get(number - 1) : null;
    }
}
