package com.filmipaheli.app;

import android.content.Context;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Badges the player earns, each with a small coin reward. */
public final class Achievements {

    interface Rule {
        boolean met(Prefs prefs, PuzzleRepository repo);
    }

    public static final class Item {
        public final String id;
        public final int titleRes;
        public final int descRes;
        public final int reward;
        final Rule rule;

        Item(String id, int titleRes, int descRes, int reward, Rule rule) {
            this.id = id;
            this.titleRes = titleRes;
            this.descRes = descRes;
            this.reward = reward;
            this.rule = rule;
        }
    }

    public static final List<Item> ALL = Arrays.asList(
            new Item("first_film", R.string.ach_first_film_t, R.string.ach_first_film_d, 20,
                    (p, r) -> r.solvedFilmCount(p) >= 1),
            new Item("films_10", R.string.ach_films_10_t, R.string.ach_films_10_d, 50,
                    (p, r) -> r.solvedFilmCount(p) >= 10),
            new Item("films_50", R.string.ach_films_50_t, R.string.ach_films_50_d, 150,
                    (p, r) -> r.solvedFilmCount(p) >= 50),
            new Item("films_100", R.string.ach_films_100_t, R.string.ach_films_100_d, 300,
                    (p, r) -> r.solvedFilmCount(p) >= 100),
            new Item("films_250", R.string.ach_films_250_t, R.string.ach_films_250_d, 600,
                    (p, r) -> r.solvedFilmCount(p) >= 250),
            new Item("films_500", R.string.ach_films_500_t, R.string.ach_films_500_d, 1000,
                    (p, r) -> r.solvedFilmCount(p) >= 500),
            new Item("pack_done", R.string.ach_pack_done_t, R.string.ach_pack_done_d, 100,
                    (p, r) -> {
                        for (Pack pack : r.packs()) {
                            if (!p.isUnlocked(pack)) continue;
                            List<Puzzle> list = r.inPack(pack.id);
                            if (!list.isEmpty() && r.solvedCount(p, list) == list.size()) return true;
                        }
                        return false;
                    }),
            new Item("three_star_10", R.string.ach_three_star_10_t, R.string.ach_three_star_10_d, 100,
                    (p, r) -> p.stat("three") >= 10),
            new Item("streak_7", R.string.ach_streak_7_t, R.string.ach_streak_7_d, 100,
                    (p, r) -> p.streak() >= 7),
            new Item("streak_30", R.string.ach_streak_30_t, R.string.ach_streak_30_d, 500,
                    (p, r) -> p.streak() >= 30),
            new Item("daily_7", R.string.ach_daily_7_t, R.string.ach_daily_7_d, 100,
                    (p, r) -> p.stat("daily") >= 7),
            new Item("rich", R.string.ach_rich_t, R.string.ach_rich_d, 50,
                    (p, r) -> p.coins() >= 1000),
            new Item("spinner", R.string.ach_spinner_t, R.string.ach_spinner_d, 50,
                    (p, r) -> p.stat("spin") >= 10),
            new Item("sharer", R.string.ach_sharer_t, R.string.ach_sharer_d, 30,
                    (p, r) -> p.stat("share") >= 1 || p.stat("ask") >= 1)
            ,new Item("streak_3", R.string.ach_streak_3_t, R.string.ach_streak_3_d, 30,
                    (p, r) -> p.streak() >= 3)
            ,new Item("streak_14", R.string.ach_streak_14_t, R.string.ach_streak_14_d, 200,
                    (p, r) -> p.streak() >= 14)
            ,new Item("streak_100", R.string.ach_streak_100_t, R.string.ach_streak_100_d, 1000,
                    (p, r) -> p.streak() >= 100)
            ,new Item("daily_30", R.string.ach_daily_30_t, R.string.ach_daily_30_d, 300,
                    (p, r) -> p.stat("daily") >= 30)
            ,new Item("three_star_50", R.string.ach_three_star_50_t, R.string.ach_three_star_50_d, 250,
                    (p, r) -> p.stat("three") >= 50)
            ,new Item("three_star_100", R.string.ach_three_star_100_t, R.string.ach_three_star_100_d, 500,
                    (p, r) -> p.stat("three") >= 100)
            ,new Item("rich_5000", R.string.ach_rich_5000_t, R.string.ach_rich_5000_d, 200,
                    (p, r) -> p.coins() >= 5000)
            ,new Item("spinner_50", R.string.ach_spinner_50_t, R.string.ach_spinner_50_d, 150,
                    (p, r) -> p.stat("spin") >= 50)
            ,new Item("sharer_5", R.string.ach_sharer_5_t, R.string.ach_sharer_5_d, 100,
                    (p, r) -> p.stat("share") + p.stat("ask") >= 5)
            ,new Item("trail_1", R.string.ach_trail_1_t, R.string.ach_trail_1_d, 20,
                    (p, r) -> p.levelsWithStars("ts_", 1) >= 1)
            ,new Item("trail_10", R.string.ach_trail_10_t, R.string.ach_trail_10_d, 50,
                    (p, r) -> p.levelsWithStars("ts_", 1) >= 10)
            ,new Item("trail_30", R.string.ach_trail_30_t, R.string.ach_trail_30_d, 100,
                    (p, r) -> p.levelsWithStars("ts_", 1) >= 30)
            ,new Item("trail_100", R.string.ach_trail_100_t, R.string.ach_trail_100_d, 300,
                    (p, r) -> p.levelsWithStars("ts_", 1) >= 100)
            ,new Item("trail_stars_100", R.string.ach_trail_stars_100_t, R.string.ach_trail_stars_100_d, 150,
                    (p, r) -> p.starSum("ts_") >= 100)
            ,new Item("trail_stars_300", R.string.ach_trail_stars_300_t, R.string.ach_trail_stars_300_d, 400,
                    (p, r) -> p.starSum("ts_") >= 300)
            ,new Item("ws_1", R.string.ach_ws_1_t, R.string.ach_ws_1_d, 20,
                    (p, r) -> p.levelsWithStars("ws_", 1) >= 1)
            ,new Item("ws_10", R.string.ach_ws_10_t, R.string.ach_ws_10_d, 60,
                    (p, r) -> p.levelsWithStars("ws_", 1) >= 10)
            ,new Item("ws_30", R.string.ach_ws_30_t, R.string.ach_ws_30_d, 200,
                    (p, r) -> p.levelsWithStars("ws_", 1) >= 30)
            ,new Item("ws_70", R.string.ach_ws_70_t, R.string.ach_ws_70_d, 400,
                    (p, r) -> p.levelsWithStars("ws_", 1) >= 70)
            ,new Item("ws_three_20", R.string.ach_ws_three_20_t, R.string.ach_ws_three_20_d, 150,
                    (p, r) -> p.levelsWithStars("ws_", 3) >= 20)
            ,new Item("cw_1", R.string.ach_cw_1_t, R.string.ach_cw_1_d, 20,
                    (p, r) -> p.levelsWithStars("cw_", 1) >= 1)
            ,new Item("cw_10", R.string.ach_cw_10_t, R.string.ach_cw_10_d, 100,
                    (p, r) -> p.levelsWithStars("cw_", 1) >= 10)
            ,new Item("cw_25", R.string.ach_cw_25_t, R.string.ach_cw_25_d, 250,
                    (p, r) -> p.levelsWithStars("cw_", 1) >= 25)
            ,new Item("cw_three_10", R.string.ach_cw_three_10_t, R.string.ach_cw_three_10_d, 150,
                    (p, r) -> p.levelsWithStars("cw_", 3) >= 10)
            ,new Item("challenge_1", R.string.ach_challenge_1_t, R.string.ach_challenge_1_d, 30,
                    (p, r) -> p.stat("challenge") >= 1)
            ,new Item("challenge_10", R.string.ach_challenge_10_t, R.string.ach_challenge_10_d, 150,
                    (p, r) -> p.stat("challenge") >= 10)
            ,new Item("challenge_900", R.string.ach_challenge_900_t, R.string.ach_challenge_900_d, 200,
                    (p, r) -> p.stat("chmax") >= 900)
            ,new Item("all_rounder", R.string.ach_all_rounder_t, R.string.ach_all_rounder_d, 100,
                    (p, r) -> p.levelsWithStars("ts_", 1) >= 1 && p.levelsWithStars("ws_", 1) >= 1 && p.levelsWithStars("cw_", 1) >= 1 && r.solvedFilmCount(p) >= 1)
    );

    private Achievements() {
    }

    /** Unlocks any newly earned badges, pays the coins and tells the player with a toast. */
    public static List<Item> checkAndAnnounce(Context ctx) {
        Prefs prefs = Prefs.get(ctx);
        PuzzleRepository repo = PuzzleRepository.get(ctx);
        List<Item> fresh = new ArrayList<>();
        for (Item item : ALL) {
            if (prefs.hasAchievement(item.id) || !item.rule.met(prefs, repo)) continue;
            prefs.unlockAchievement(item.id);
            prefs.addCoins(item.reward);
            fresh.add(item);
            Toast.makeText(ctx, ctx.getString(R.string.ach_unlocked_toast,
                    ctx.getString(item.titleRes), item.reward), Toast.LENGTH_LONG).show();
        }
        return fresh;
    }
}
