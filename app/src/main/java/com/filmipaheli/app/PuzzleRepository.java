package com.filmipaheli.app;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Reads puzzles.json once and answers questions about it. */
public final class PuzzleRepository {

    private static PuzzleRepository instance;
    private final List<Puzzle> all = new ArrayList<>();
    private final List<Pack> packs;
    private final java.util.Set<String> variantPacks = new java.util.HashSet<>();
    private final java.util.Map<String, List<Puzzle>> byAnswer = new java.util.HashMap<>();

    public static synchronized PuzzleRepository get(Context ctx) {
        if (instance == null) instance = new PuzzleRepository(ctx.getApplicationContext());
        return instance;
    }

    private PuzzleRepository(Context ctx) {
        // Built-in films first, then films downloaded later. Downloaded ones can add or replace by id.
        java.util.LinkedHashMap<String, Puzzle> byId = new java.util.LinkedHashMap<>();
        try (InputStream in = ctx.getAssets().open("puzzles.json")) {
            read(new String(readAll(in), "UTF-8"), byId);
        } catch (Exception e) {
            throw new IllegalStateException("Could not read puzzles.json", e);
        }
        java.io.File remote = RemoteContent.file(ctx);
        if (remote.exists()) {
            try (InputStream in = new java.io.FileInputStream(remote)) {
                read(new String(readAll(in), "UTF-8"), byId);
            } catch (Exception ignored) {
                // A bad download is ignored. The built-in films still work.
            }
        }
        all.addAll(byId.values());

        packs = Pack.all(ctx);
        for (Pack p : packs) if (p.variant) variantPacks.add(p.id);
        for (Puzzle p : all) {
            List<Puzzle> same = byAnswer.get(p.answer);
            if (same == null) {
                same = new ArrayList<>();
                byAnswer.put(p.answer, same);
            }
            same.add(p);
        }
    }

    public List<Pack> packs() {
        return packs;
    }

    /**
     * True if the player has solved this puzzle. A film that appears in several ordinary packs
     * counts as solved in all of them. Packs that ask in a different way (songs, dialogues...) keep their own progress.
     */
    public boolean isSolved(Prefs prefs, Puzzle puzzle) {
        if (prefs.isSolved(puzzle.id)) return true;
        if (variantPacks.contains(puzzle.pack)) return false;
        List<Puzzle> same = byAnswer.get(puzzle.answer);
        if (same != null) {
            for (Puzzle q : same) {
                if (!q.id.equals(puzzle.id) && !variantPacks.contains(q.pack) && prefs.isSolved(q.id)) return true;
            }
        }
        return false;
    }

    public int solvedCount(Prefs prefs, List<Puzzle> list) {
        int n = 0;
        for (Puzzle p : list) if (isSolved(prefs, p)) n++;
        return n;
    }

    /** Number of different films the player has solved, counting each film once. */
    public int solvedFilmCount(Prefs prefs) {
        java.util.Set<String> films = new java.util.HashSet<>();
        for (Puzzle p : all) if (prefs.isSolved(p.id)) films.add(p.answer);
        return films.size();
    }

    private static byte[] readAll(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toByteArray();
    }

    private static void read(String json, java.util.Map<String, Puzzle> into) throws org.json.JSONException {
        JSONArray arr = new JSONArray(json);
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            Puzzle p = new Puzzle(
                    o.getString("id"), o.getString("pack"), o.getString("answer"),
                    o.getString("emoji"), o.getString("clue"), o.optString("clueHi", null),
                    o.getString("category"), o.getString("year"));
            into.put(p.id, p);
        }
    }

    public List<Puzzle> all() {
        return all;
    }

    public List<Puzzle> inPack(String packId) {
        List<Puzzle> list = new ArrayList<>();
        for (Puzzle p : all) if (p.pack.equals(packId)) list.add(p);
        return list;
    }

    /** The puzzle with this id, or null if this phone does not have it. */
    public Puzzle find(String id) {
        for (Puzzle p : all) if (p.id.equals(id)) return p;
        return null;
    }

    public Puzzle byId(String id) {
        for (Puzzle p : all) if (p.id.equals(id)) return p;
        return all.get(0);
    }

    /** Same film for everyone on a given calendar day. */
    public Puzzle daily() {
        Calendar c = Calendar.getInstance();
        int seed = c.get(Calendar.YEAR) * 366 + c.get(Calendar.DAY_OF_YEAR);
        return all.get(seed % all.size());
    }

    /** First puzzle in the pack that is not solved yet, or the first one if all are solved. */
    public Puzzle firstToPlay(String packId, Prefs prefs) {
        List<Puzzle> list = inPack(packId);
        for (Puzzle p : list) if (!isSolved(prefs, p)) return p;
        return list.get(0);
    }

    /** The puzzle to show after 'current': next unsolved one, else the next one in order. */
    public Puzzle next(String packId, String currentId, Prefs prefs) {
        List<Puzzle> list = inPack(packId);
        for (Puzzle p : list) if (!p.id.equals(currentId) && !isSolved(prefs, p)) return p;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(currentId)) return list.get((i + 1) % list.size());
        }
        return list.get(0);
    }
}
