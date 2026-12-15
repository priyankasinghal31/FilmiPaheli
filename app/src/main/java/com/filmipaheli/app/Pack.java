package com.filmipaheli.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A themed group of films, shown as a card on the home screen.
 * Packs are read from assets/packs.json, and packs downloaded later can add to or replace them,
 * so new packs can appear without an app update.
 */
public class Pack {

    private static final int[] BACKGROUNDS = {
            R.drawable.bg_pack_1, R.drawable.bg_pack_2, R.drawable.bg_pack_3, R.drawable.bg_pack_4,
            R.drawable.bg_pack_5, R.drawable.bg_pack_6, R.drawable.bg_pack_7, R.drawable.bg_pack_8,
            R.drawable.bg_pack_9, R.drawable.bg_pack_10, R.drawable.bg_pack_11, R.drawable.bg_pack_12};

    public final String id;
    /** Which heading the pack sits under on the home screen, such as "eras" or "stars". */
    public final String section;
    public final String nameEn;
    public final String nameHi;
    public final String glyph;
    /** Colour number from 1 to 12. */
    public final int bg;
    /** Coins needed to unlock. 0 means the pack is open from the start. */
    public final int cost;
    /**
     * True for packs that ask about films in a different way (dialogues, songs, directors...).
     * Solving a film elsewhere does not count as solved here, and the other way round.
     */
    public final boolean variant;

    public Pack(String id, String section, String nameEn, String nameHi, String glyph, int bg, int cost, boolean variant) {
        this.id = id;
        this.section = section;
        this.nameEn = nameEn;
        this.nameHi = nameHi;
        this.glyph = glyph;
        this.bg = bg;
        this.cost = cost;
        this.variant = variant;
    }

    public int background() {
        return BACKGROUNDS[Math.floorMod(bg - 1, BACKGROUNDS.length)];
    }

    /** The name in the app's current language. */
    public String name(Context ctx) {
        boolean hindi = "hi".equals(ctx.getResources().getConfiguration().getLocales().get(0).getLanguage());
        return hindi && !nameHi.isEmpty() ? nameHi : nameEn;
    }

    // ------------------------------------------------------------- loading

    private static List<Pack> cache;

    public static synchronized List<Pack> all(Context ctx) {
        if (cache == null) cache = load(ctx.getApplicationContext());
        return cache;
    }

    public static Pack byId(Context ctx, String id) {
        for (Pack p : all(ctx)) if (p.id.equals(id)) return p;
        return new Pack(id, "special", id, id, "", 1, 0, false);
    }

    private static List<Pack> load(Context ctx) {
        Map<String, Pack> byId = new LinkedHashMap<>();
        try (InputStream in = ctx.getAssets().open("packs.json")) {
            read(new String(readAll(in), "UTF-8"), byId);
        } catch (Exception e) {
            throw new IllegalStateException("Could not read packs.json", e);
        }
        File remote = RemoteContent.packsFile(ctx);
        if (remote.exists()) {
            try (InputStream in = new FileInputStream(remote)) {
                read(new String(readAll(in), "UTF-8"), byId);
            } catch (Exception ignored) {
                // A bad download is ignored. The built-in packs still work.
            }
        }
        return new ArrayList<>(byId.values());
    }

    private static byte[] readAll(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toByteArray();
    }

    private static void read(String json, Map<String, Pack> into) throws org.json.JSONException {
        JSONArray arr = new JSONArray(json);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            Pack p = new Pack(o.getString("id"), o.optString("section", "special"),
                    o.getString("en"), o.optString("hi", ""), o.optString("glyph", ""),
                    o.optInt("bg", 1), o.optInt("cost", 0), o.optBoolean("variant", false));
            into.put(p.id, p);
        }
    }
}
