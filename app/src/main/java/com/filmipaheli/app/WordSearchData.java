package com.filmipaheli.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** The Word Search levels from assets/wordsearch.json, numbered from 1 in file order. */
public final class WordSearchData {

    public static final int SIZE = 9;

    public static final class Level {
        public final int number;
        public final String en, hi;
        public final List<String> words;

        Level(int number, String en, String hi, List<String> words) {
            this.number = number;
            this.en = en;
            this.hi = hi;
            this.words = words;
        }

        public String theme(boolean hindi) {
            return hindi && !hi.isEmpty() ? hi : en;
        }
    }

    private static WordSearchData instance;
    private final List<Level> levels = new ArrayList<>();

    public static synchronized WordSearchData get(Context ctx) {
        if (instance == null) instance = new WordSearchData(ctx.getApplicationContext());
        return instance;
    }

    private WordSearchData(Context ctx) {
        try (InputStream in = ctx.getAssets().open("wordsearch.json")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            JSONArray a = new JSONObject(new String(out.toByteArray(), "UTF-8")).getJSONArray("levels");
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                JSONArray w = o.getJSONArray("words");
                List<String> words = new ArrayList<>();
                for (int k = 0; k < w.length(); k++) words.add(w.getString(k));
                levels.add(new Level(i + 1, o.getString("en"), o.optString("hi", ""), words));
            }
        } catch (Exception e) {
            // No file: there are no levels.
        }
    }

    public int count() {
        return levels.size();
    }

    public Level level(int number) {
        return levels.get(number - 1);
    }
}
