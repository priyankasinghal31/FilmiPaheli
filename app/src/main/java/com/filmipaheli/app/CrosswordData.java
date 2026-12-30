package com.filmipaheli.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** The Crossword levels from assets/crossword.json, numbered from 1 in file order. */
public final class CrosswordData {

    public static final class Entry {
        public final int number;
        public final boolean across;
        public final int row, col;
        public final String answer, clue, clueHi;

        Entry(int number, boolean across, int row, int col, String answer, String clue, String clueHi) {
            this.number = number;
            this.across = across;
            this.row = row;
            this.col = col;
            this.answer = answer;
            this.clue = clue;
            this.clueHi = clueHi;
        }

        public String clueFor(boolean hindi) {
            return hindi && !clueHi.isEmpty() ? clueHi : clue;
        }

        public int rowAt(int i) {
            return across ? row : row + i;
        }

        public int colAt(int i) {
            return across ? col + i : col;
        }
    }

    public static final class Level {
        public final int number, rows, cols;
        public final String en, hi;
        public final List<Entry> entries;
        /** The solution letter in every square, or 0 where there is no square. */
        public final char[][] solution;
        /** The number printed in a square, or 0. */
        public final int[][] numbers;
        /** Index in entries of the across / down word through a square, or -1. */
        public final int[][] acrossAt, downAt;

        Level(int number, String en, String hi, int rows, int cols, List<Entry> entries) {
            this.number = number;
            this.en = en;
            this.hi = hi;
            this.rows = rows;
            this.cols = cols;
            this.entries = entries;
            solution = new char[rows][cols];
            numbers = new int[rows][cols];
            acrossAt = new int[rows][cols];
            downAt = new int[rows][cols];
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    acrossAt[r][c] = -1;
                    downAt[r][c] = -1;
                }
            }
            for (int e = 0; e < entries.size(); e++) {
                Entry en2 = entries.get(e);
                numbers[en2.row][en2.col] = en2.number;
                for (int i = 0; i < en2.answer.length(); i++) {
                    int r = en2.rowAt(i), c = en2.colAt(i);
                    solution[r][c] = en2.answer.charAt(i);
                    if (en2.across) acrossAt[r][c] = e;
                    else downAt[r][c] = e;
                }
            }
        }

        public String theme(boolean hindi) {
            return hindi && !hi.isEmpty() ? hi : en;
        }
    }

    private static CrosswordData instance;
    private final List<Level> levels = new ArrayList<>();

    public static synchronized CrosswordData get(Context ctx) {
        if (instance == null) instance = new CrosswordData(ctx.getApplicationContext());
        return instance;
    }

    private CrosswordData(Context ctx) {
        try (InputStream in = ctx.getAssets().open("crossword.json")) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            JSONArray a = new JSONObject(new String(out.toByteArray(), "UTF-8")).getJSONArray("levels");
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                JSONArray w = o.getJSONArray("words");
                List<Entry> entries = new ArrayList<>();
                for (int k = 0; k < w.length(); k++) {
                    JSONObject e = w.getJSONObject(k);
                    entries.add(new Entry(e.getInt("n"), "A".equals(e.getString("dir")), e.getInt("r"), e.getInt("c"),
                            e.getString("a"), e.getString("clue"), e.optString("clueHi", "")));
                }
                java.util.Collections.sort(entries, (x, y) -> x.number != y.number ? x.number - y.number
                        : (x.across == y.across ? 0 : x.across ? -1 : 1));
                levels.add(new Level(i + 1, o.getString("en"), o.optString("hi", ""),
                        o.getInt("rows"), o.getInt("cols"), entries));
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
