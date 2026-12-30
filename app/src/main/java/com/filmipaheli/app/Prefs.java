package com.filmipaheli.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/** Saved coins, solved puzzles, play days and the ad counter. */
public final class Prefs {

    private static final int START_COINS = 100;

    private final SharedPreferences sp;

    public static Prefs get(Context ctx) {
        return new Prefs(ctx.getApplicationContext());
    }

    private Prefs(Context ctx) {
        sp = ctx.getSharedPreferences("filmi", Context.MODE_PRIVATE);
    }

    // ---- coins ----
    /**
     * Coins are kept as "earned" and "spent", which both only ever go up.
     * That lets progress from two phones merge without bringing back spent coins.
     */
    private void migrateCoins() {
        if (sp.contains("earned") || !sp.contains("coins")) return;
        int extra = sp.getInt("coins", START_COINS) - START_COINS;
        sp.edit().putInt("earned", Math.max(0, extra)).putInt("spent", Math.max(0, -extra)).remove("coins").apply();
    }

    public int coins() {
        migrateCoins();
        return Math.max(0, START_COINS + sp.getInt("earned", 0) - sp.getInt("spent", 0));
    }

    public void addCoins(int n) {
        migrateCoins();
        if (n >= 0) {
            sp.edit().putInt("earned", sp.getInt("earned", 0) + n).apply();
        } else {
            int amount = Math.min(-n, coins());
            sp.edit().putInt("spent", sp.getInt("spent", 0) + amount).apply();
        }
    }

    public boolean spendCoins(int n) {
        if (coins() < n) return false;
        addCoins(-n);
        return true;
    }

    // ---- solved puzzles ----
    private Set<String> set(String key) {
        return new HashSet<>(sp.getStringSet(key, new HashSet<String>()));
    }

    public boolean isSolved(String puzzleId) {
        // Read only, so no copy of the set is needed.
        return sp.getStringSet("solved", java.util.Collections.<String>emptySet()).contains(puzzleId);
    }

    public int solvedCount(Iterable<Puzzle> puzzles) {
        int n = 0;
        for (Puzzle p : puzzles) if (isSolved(p.id)) n++;
        return n;
    }

    public void markSolved(String puzzleId) {
        Set<String> s = set("solved");
        s.add(puzzleId);
        sp.edit().putStringSet("solved", s).apply();
    }

    // ---- unlocked packs ----
    public boolean isUnlocked(Pack pack) {
        return pack.cost == 0 || set("unlocked").contains(pack.id);
    }

    /** Spends the pack's cost and unlocks it. Returns false if the player cannot afford it. */
    public boolean unlock(Pack pack) {
        if (!spendCoins(pack.cost)) return false;
        Set<String> s = set("unlocked");
        s.add(pack.id);
        sp.edit().putStringSet("unlocked", s).apply();
        return true;
    }

    // ---- days played and streak ----
    public static String dateKey(long millis) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(millis);
    }

    public static String today() {
        return dateKey(System.currentTimeMillis());
    }

    public boolean hasPlayed(String dateKey) {
        return set("days").contains(dateKey);
    }

    public void markPlayedToday() {
        Set<String> s = set("days");
        s.add(today());
        sp.edit().putStringSet("days", s).apply();
    }

    /** Consecutive days played, ending today (or yesterday if today is still open). */
    public int streak() {
        Set<String> days = set("days");
        Calendar c = Calendar.getInstance();
        if (!days.contains(dateKey(c.getTimeInMillis()))) c.add(Calendar.DAY_OF_YEAR, -1);
        int n = 0;
        while (days.contains(dateKey(c.getTimeInMillis()))) {
            n++;
            c.add(Calendar.DAY_OF_YEAR, -1);
        }
        return n;
    }

    // ---- a lost puzzle waits for an ad before it can be played again ----
    public void setPendingLoss(String puzzleId, String usedLetters) {
        sp.edit().putString("lossId", puzzleId).putString("lossUsed", usedLetters).apply();
    }

    public String pendingLossId() {
        return sp.getString("lossId", null);
    }

    public String pendingLossUsed() {
        return sp.getString("lossUsed", "");
    }

    public void clearPendingLoss() {
        sp.edit().remove("lossId").remove("lossUsed").apply();
    }

    // ---- sound, vibration, reminder, language ----
    public boolean soundOn() {
        return sp.getBoolean("sound", true);
    }

    public void setSoundOn(boolean on) {
        sp.edit().putBoolean("sound", on).apply();
    }

    public boolean vibrateOn() {
        return sp.getBoolean("vibrate", true);
    }

    public void setVibrateOn(boolean on) {
        sp.edit().putBoolean("vibrate", on).apply();
    }

    public boolean reminderOn() {
        return sp.getBoolean("reminder", true);
    }

    public void setReminderOn(boolean on) {
        sp.edit().putBoolean("reminder", on).apply();
    }

    public boolean reminderAsked() {
        return sp.getBoolean("reminderAsked", false);
    }

    public void setReminderAsked() {
        sp.edit().putBoolean("reminderAsked", true).apply();
    }

    /** "en" or "hi". Defaults to the phone's language. */
    public String language() {
        String saved = sp.getString("language", null);
        if (saved != null) return saved;
        return "hi".equals(java.util.Locale.getDefault().getLanguage()) ? "hi" : "en";
    }

    public void setLanguage(String lang) {
        sp.edit().putString("language", lang).apply();
    }

    // ---- theme: "system", "light" or "dark" ----
    public String theme() {
        return sp.getString("theme", "system");
    }

    public void setTheme(String theme) {
        sp.edit().putString("theme", theme).apply();
    }

    /** Applies the saved theme. Call once at app start and again after it changes. */
    public void applyTheme() {
        int mode;
        switch (theme()) {
            case "light":
                mode = androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO;
                break;
            case "dark":
                mode = androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES;
                break;
            default:
                mode = androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        }
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(mode);
    }

    // ---- daily puzzle: played today (win or lose) and bonus ----
    public boolean dailyPlayed() {
        return today().equals(sp.getString("dailyPlayed", ""));
    }

    public void markDailyPlayed() {
        sp.edit().putString("dailyPlayed", today()).apply();
    }

    // ---- daily puzzle bonus ----
    public boolean dailyDone() {
        return today().equals(sp.getString("dailyDone", ""));
    }

    public void markDailyDone() {
        sp.edit().putString("dailyDone", today()).apply();
    }

    // ---- film download throttle ----
    public long lastContentCheck() {
        return sp.getLong("contentCheck", 0L);
    }

    public void setLastContentCheck(long millis) {
        sp.edit().putLong("contentCheck", millis).apply();
    }

    // ---- counters used by achievements ----
    public int stat(String key) {
        return sp.getInt("stat_" + key, 0);
    }

    public void addStat(String key) {
        sp.edit().putInt("stat_" + key, stat(key) + 1).apply();
    }

    public int solvedTotal() {
        return set("solved").size();
    }

    // ---- achievements ----
    public boolean hasAchievement(String id) {
        return set("ach").contains(id);
    }

    public int achievementCount() {
        return set("ach").size();
    }

    public void unlockAchievement(String id) {
        Set<String> s = set("ach");
        s.add(id);
        sp.edit().putStringSet("ach", s).apply();
    }

    // ---- daily login bonus ----
    /** What the player gets for opening the app today. */
    public static final class Bonus {
        public final int coins;
        public final int milestone;
        public final int streak;

        Bonus(int coins, int milestone, int streak) {
            this.coins = coins;
            this.milestone = milestone;
            this.streak = streak;
        }
    }

    /**
     * Every day the app is opened counts towards the streak, so the streak and the login bonus agree.
     * This also fills in earlier days of the current run for players who had the bonus before this rule.
     */
    private void syncLoginDays() {
        String last = sp.getString("loginLast", "");
        int run = sp.getInt("loginStreak", 0);
        if (last.isEmpty() || run <= 0) return;
        Calendar c = Calendar.getInstance();
        try {
            c.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(last));
        } catch (ParseException e) {
            return;
        }
        Set<String> days = set("days");
        boolean changed = false;
        for (int i = 0; i < run; i++) {
            changed |= days.add(dateKey(c.getTimeInMillis()));
            c.add(Calendar.DAY_OF_YEAR, -1);
        }
        if (changed) sp.edit().putStringSet("days", days).apply();
    }

    /** Returns today's bonus once per day, or null if it was already given. */
    public Bonus claimLoginBonus() {
        syncLoginDays();
        String today = today();
        String last = sp.getString("loginLast", "");
        if (today.equals(last)) return null;

        Calendar y = Calendar.getInstance();
        y.add(Calendar.DAY_OF_YEAR, -1);
        int streak = dateKey(y.getTimeInMillis()).equals(last) ? sp.getInt("loginStreak", 0) + 1 : 1;

        int base = 10;
        int milestone = streak % 30 == 0 ? 500 : streak % 7 == 0 ? 150 : streak == 3 ? 50 : 0;
        sp.edit().putString("loginLast", today).putInt("loginStreak", streak).apply();
        markPlayedToday();
        addCoins(base + milestone);
        return new Bonus(base, milestone, streak);
    }

    // ---- spin the wheel ----
    public boolean freeSpinReady() {
        return !today().equals(sp.getString("spinFree", ""));
    }

    public void useFreeSpin() {
        sp.edit().putString("spinFree", today()).apply();
    }

    /** Extra spins per day that need a rewarded ad. */
    public int adSpinsLeft() {
        int used = today().equals(sp.getString("spinAdDate", "")) ? sp.getInt("spinAdCount", 0) : 0;
        return Math.max(0, 3 - used);
    }

    public void useAdSpin() {
        int used = today().equals(sp.getString("spinAdDate", "")) ? sp.getInt("spinAdCount", 0) : 0;
        sp.edit().putString("spinAdDate", today()).putInt("spinAdCount", used + 1).apply();
    }

    // ---- rating prompt: asked at 5, 25 and 75 solved films, never again after "Rate now" ----
    public boolean shouldAskRating(int solved) {
        if (sp.getBoolean("rateDone", false)) return false;
        int lastMark = sp.getInt("rateMark", 0);
        for (int mark : new int[]{5, 25, 75}) {
            if (mark > lastMark && solved >= mark) {
                sp.edit().putInt("rateMark", mark).apply();
                return true;
            }
        }
        return false;
    }

    public void setRateDone() {
        sp.edit().putBoolean("rateDone", true).apply();
    }

    // ---- cloud save: export and merge of the whole game progress ----
    private static final String[] SETS = {"solved", "days", "unlocked", "ach"};
    private static final String[] STATS = {"three", "daily", "spin", "share", "ask", "challenge", "chmax"};

    /** The progress that follows the player to another phone. Settings stay on each phone. */
    public JSONObject exportProgress() throws JSONException {
        migrateCoins();
        JSONObject o = new JSONObject();
        o.put("v", 1);
        o.put("earned", sp.getInt("earned", 0));
        o.put("spent", sp.getInt("spent", 0));
        for (String key : SETS) o.put(key, new JSONArray(set(key)));
        JSONObject stats = new JSONObject();
        for (String k : STATS) stats.put(k, stat(k));
        o.put("stats", stats);
        o.put("loginLast", sp.getString("loginLast", ""));
        o.put("loginStreak", sp.getInt("loginStreak", 0));
        o.put("dailyDone", sp.getString("dailyDone", ""));
        o.put("dailyPlayed", sp.getString("dailyPlayed", ""));
        o.put("spinFree", sp.getString("spinFree", ""));
        o.put("spinAdDate", sp.getString("spinAdDate", ""));
        o.put("spinAdCount", sp.getInt("spinAdCount", 0));
        o.put("rateDone", sp.getBoolean("rateDone", false));
        o.put("rateMark", sp.getInt("rateMark", 0));
        JSONObject trail = new JSONObject();
        for (java.util.Map.Entry<String, ?> en : sp.getAll().entrySet()) {
            if (en.getKey().startsWith("ts_") && en.getValue() instanceof Integer) trail.put(en.getKey().substring(3), en.getValue());
        }
        o.put("trail", trail);
        JSONObject ws = new JSONObject();
        for (java.util.Map.Entry<String, ?> en : sp.getAll().entrySet()) {
            if (en.getKey().startsWith("ws_") && en.getValue() instanceof Integer) ws.put(en.getKey().substring(3), en.getValue());
        }
        o.put("ws", ws);
        JSONObject cw = new JSONObject();
        for (java.util.Map.Entry<String, ?> en : sp.getAll().entrySet()) {
            if (en.getKey().startsWith("cw_") && en.getValue() instanceof Integer) cw.put(en.getKey().substring(3), en.getValue());
        }
        o.put("cw", cw);
        return o;
    }

    private static String newer(String a, String b) {
        return a.compareTo(b) >= 0 ? a : b;
    }

    /** Merges progress from another phone into this one. Nothing is ever lost: sets are joined, counters take the larger value. */
    public void mergeProgress(JSONObject r) throws JSONException {
        migrateCoins();
        SharedPreferences.Editor e = sp.edit();
        e.putInt("earned", Math.max(sp.getInt("earned", 0), r.optInt("earned", 0)));
        e.putInt("spent", Math.max(sp.getInt("spent", 0), r.optInt("spent", 0)));
        for (String key : SETS) {
            Set<String> s = set(key);
            JSONArray a = r.optJSONArray(key);
            if (a != null) for (int i = 0; i < a.length(); i++) s.add(a.getString(i));
            e.putStringSet(key, s);
        }
        JSONObject stats = r.optJSONObject("stats");
        for (String k : STATS) {
            e.putInt("stat_" + k, Math.max(stat(k), stats == null ? 0 : stats.optInt(k, 0)));
        }
        String ll = sp.getString("loginLast", ""), lr = r.optString("loginLast", "");
        if (lr.compareTo(ll) > 0) {
            e.putString("loginLast", lr).putInt("loginStreak", r.optInt("loginStreak", 0));
        } else if (lr.equals(ll)) {
            e.putInt("loginStreak", Math.max(sp.getInt("loginStreak", 0), r.optInt("loginStreak", 0)));
        }
        e.putString("dailyDone", newer(sp.getString("dailyDone", ""), r.optString("dailyDone", "")));
        e.putString("dailyPlayed", newer(sp.getString("dailyPlayed", ""), r.optString("dailyPlayed", "")));
        e.putString("spinFree", newer(sp.getString("spinFree", ""), r.optString("spinFree", "")));
        String dl = sp.getString("spinAdDate", ""), dr = r.optString("spinAdDate", "");
        if (dr.compareTo(dl) > 0) {
            e.putString("spinAdDate", dr).putInt("spinAdCount", r.optInt("spinAdCount", 0));
        } else if (dr.equals(dl)) {
            e.putInt("spinAdCount", Math.max(sp.getInt("spinAdCount", 0), r.optInt("spinAdCount", 0)));
        }
        e.putBoolean("rateDone", sp.getBoolean("rateDone", false) || r.optBoolean("rateDone", false));
        e.putInt("rateMark", Math.max(sp.getInt("rateMark", 0), r.optInt("rateMark", 0)));
        JSONObject trail = r.optJSONObject("trail");
        if (trail != null) {
            java.util.Iterator<String> it = trail.keys();
            while (it.hasNext()) {
                String k = it.next();
                e.putInt("ts_" + k, Math.max(sp.getInt("ts_" + k, 0), trail.optInt(k, 0)));
            }
        }
        JSONObject ws = r.optJSONObject("ws");
        if (ws != null) {
            java.util.Iterator<String> it = ws.keys();
            while (it.hasNext()) {
                String k = it.next();
                e.putInt("ws_" + k, Math.max(sp.getInt("ws_" + k, 0), ws.optInt(k, 0)));
            }
        }
        JSONObject cw = r.optJSONObject("cw");
        if (cw != null) {
            java.util.Iterator<String> it = cw.keys();
            while (it.hasNext()) {
                String k = it.next();
                e.putInt("cw_" + k, Math.max(sp.getInt("cw_" + k, 0), cw.optInt(k, 0)));
            }
        }
        e.apply();
    }

    // ---- challenges ----
    /** Tries used today in the daily challenge. The key is the challenge day, such as 2026-12-17. */
    public int dailyAttempts(String day) {
        return sp.getInt("chAtt_" + day, 0);
    }

    public void addDailyAttempt(String day) {
        sp.edit().putInt("chAtt_" + day, dailyAttempts(day) + 1).apply();
        pruneOldChallengeDays(day);
    }

    /** Best score for a challenge day, or -1 if not played. */
    public int dailyBest(String day) {
        return sp.getInt("chBest_" + day, -1);
    }

    public void setDailyBest(String day, int score) {
        sp.edit().putInt("chBest_" + day, score).putInt("stat_chmax", Math.max(stat("chmax"), score)).apply();
    }

    public boolean challengeCodeUsed(String code) {
        return set("chCodes").contains(code);
    }

    public void markChallengeCodeUsed(String code) {
        Set<String> s = set("chCodes");
        s.add(code);
        sp.edit().putStringSet("chCodes", s).apply();
    }

    /** One small coin reward a day for playing a friend challenge. Returns true the first time each day. */
    public boolean claimFriendRewardToday() {
        String today = today();
        if (today.equals(sp.getString("chFriendDay", ""))) return false;
        sp.edit().putString("chFriendDay", today).apply();
        return true;
    }

    /** Forgets tries and scores from challenge days more than 30 days before 'day'. */
    private void pruneOldChallengeDays(String day) {
        String cutoff;
        try {
            Calendar c = Calendar.getInstance();
            c.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(day));
            c.add(Calendar.DAY_OF_YEAR, -30);
            cutoff = dateKey(c.getTimeInMillis());
        } catch (ParseException e) {
            return;
        }
        SharedPreferences.Editor e = sp.edit();
        for (String key : sp.getAll().keySet()) {
            if ((key.startsWith("chAtt_") || key.startsWith("chBest_")) && key.substring(key.indexOf('_') + 1).compareTo(cutoff) < 0) {
                e.remove(key);
            }
        }
        e.apply();
    }

    // ---- puzzle trail ----
    /** Best stars (0 to 3) for a trail level. 0 means not solved yet. */
    public int trailStars(int level) {
        return sp.getInt("ts_" + level, 0);
    }

    public void setTrailStars(int level, int stars) {
        if (stars > trailStars(level)) sp.edit().putInt("ts_" + level, stars).apply();
    }

    /** How many levels in a row from level 1 are solved. The next level to play is this plus one. */
    public int trailSolved(int total) {
        int n = 0;
        while (n < total && trailStars(n + 1) > 0) n++;
        return n;
    }

    public int trailStarTotal(int upToLevel) {
        int t = 0;
        for (int i = 1; i <= upToLevel; i++) t += trailStars(i);
        return t;
    }

    // ---- word search ----
    /** Best stars (0 to 3) for a word search level. 0 means not solved yet. */
    public int wsStars(int level) {
        return sp.getInt("ws_" + level, 0);
    }

    public void setWsStars(int level, int stars) {
        if (stars > wsStars(level)) sp.edit().putInt("ws_" + level, stars).apply();
    }

    public int wsSolved(int total) {
        int n = 0;
        while (n < total && wsStars(n + 1) > 0) n++;
        return n;
    }

    public int wsStarTotal(int upToLevel) {
        int t = 0;
        for (int i = 1; i <= upToLevel; i++) t += wsStars(i);
        return t;
    }

    // ---- counts used by achievements ----
    /** How many levels of a mode ("ts_" trail, "ws_" word search, "cw_" crossword) have at least minStars stars. */
    public int levelsWithStars(String prefix, int minStars) {
        int n = 0;
        for (java.util.Map.Entry<String, ?> en : sp.getAll().entrySet()) {
            if (en.getKey().startsWith(prefix) && en.getValue() instanceof Integer && (Integer) en.getValue() >= minStars) n++;
        }
        return n;
    }

    /** All stars earned in a mode. */
    public int starSum(String prefix) {
        int n = 0;
        for (java.util.Map.Entry<String, ?> en : sp.getAll().entrySet()) {
            if (en.getKey().startsWith(prefix) && en.getValue() instanceof Integer) n += (Integer) en.getValue();
        }
        return n;
    }

    // ---- unfinished puzzle progress (kept on this phone only) ----
    public String progress(String key) {
        return sp.getString("prog_" + key, "");
    }

    public void setProgress(String key, String value) {
        if (value == null || value.isEmpty()) sp.edit().remove("prog_" + key).apply();
        else sp.edit().putString("prog_" + key, value).apply();
    }

    // ---- crossword ----
    public int cwStars(int level) {
        return sp.getInt("cw_" + level, 0);
    }

    public void setCwStars(int level, int stars) {
        if (stars > cwStars(level)) sp.edit().putInt("cw_" + level, stars).apply();
    }

    public int cwSolved(int total) {
        int n = 0;
        while (n < total && cwStars(n + 1) > 0) n++;
        return n;
    }

    public int cwStarTotal(int upToLevel) {
        int t = 0;
        for (int i = 1; i <= upToLevel; i++) t += cwStars(i);
        return t;
    }

    // ---- interstitial ads between films ----
    /** Counts a finished film. Returns true when an ad is due (every 2nd or 3rd film, and never in the first 2). */
    public boolean filmFinishedAdDue() {
        int done = sp.getInt("adFilms", 0) + 1;
        int next = sp.getInt("adEvery", 0);
        if (next == 0) next = 2 + (int) (Math.random() * 2);
        sp.edit().putInt("adFilms", done).putInt("adEvery", next).apply();
        return done >= next && sp.getInt("adTotal", 0) >= 2;
    }

    public void adShown() {
        sp.edit().putInt("adFilms", 0).putInt("adEvery", 2 + (int) (Math.random() * 2)).apply();
    }

    public void countFilmForAds() {
        sp.edit().putInt("adTotal", sp.getInt("adTotal", 0) + 1).apply();
    }
}
