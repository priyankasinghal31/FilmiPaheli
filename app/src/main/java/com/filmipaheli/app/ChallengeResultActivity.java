package com.filmipaheli.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

/** Score for a finished challenge, with a share button. Names are shown only for films that were solved. */
public class ChallengeResultActivity extends AppCompatActivity {

    public static final String EX_POINTS = "points";
    public static final String EX_SOLVED = "solved";
    private static final int MAX_SCORE = 1100;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_challenge_result);
        Edge.apply(this);

        Prefs prefs = Prefs.get(this);
        PuzzleRepository repo = PuzzleRepository.get(this);
        ChallengeData data = ChallengeData.get(this);
        Intent in = getIntent();
        int[] indices = in.getIntArrayExtra(GameActivity.EX_CH_INDICES);
        int[] points = in.getIntArrayExtra(EX_POINTS);
        boolean[] solved = in.getBooleanArrayExtra(EX_SOLVED);
        String mode = in.getStringExtra(GameActivity.EX_CH_MODE);
        String day = in.getStringExtra(GameActivity.EX_CH_DAY);
        int friendScore = in.getIntExtra(GameActivity.EX_CH_FRIEND_SCORE, -1);
        if (indices == null || points == null || solved == null || points.length != indices.length) {
            finish();
            return;
        }
        boolean daily = GameActivity.MODE_DAILY.equals(mode);
        int total = 0;
        int count = 0;
        for (int i = 0; i < points.length; i++) {
            total += points[i];
            if (solved[i]) count++;
        }
        final int score = total;

        // Rewards are given once, not again when the screen is rebuilt.
        int reward = 0;
        if (savedInstanceState == null) {
            prefs.addStat("challenge");
            prefs.markPlayedToday();
            if (daily) {
                boolean first = prefs.dailyBest(day) < 0;
                if (score > prefs.dailyBest(day)) prefs.setDailyBest(day, score);
                if (first) reward = 10 + score / 25;
                CloudSave.submitScore(this, score);
            } else if (prefs.claimFriendRewardToday()) {
                reward = 10;
            }
            if (reward > 0) prefs.addCoins(reward);
            Achievements.checkAndAnnounce(this);
            CloudSave.sync(this, null);
        }

        ((TextView) findViewById(R.id.crTitle)).setText(count == 5 ? R.string.challenge_result_perfect
                : count >= 3 ? R.string.challenge_result_good : R.string.challenge_result_done);
        ((TextView) findViewById(R.id.crScore)).setText(String.valueOf(score));
        ((TextView) findViewById(R.id.crOutOf)).setText(getString(R.string.challenge_result_out_of, MAX_SCORE, count, points.length));

        TextView compare = findViewById(R.id.crCompare);
        if (friendScore >= 0) {
            compare.setVisibility(View.VISIBLE);
            compare.setText(score > friendScore ? getString(R.string.challenge_result_won, friendScore)
                    : score == friendScore ? getString(R.string.challenge_result_tied, friendScore)
                    : getString(R.string.challenge_result_lost, friendScore));
        } else {
            compare.setVisibility(View.GONE);
        }
        TextView rewardText = findViewById(R.id.crReward);
        if (reward > 0) rewardText.setText(getString(R.string.challenge_result_reward, reward));
        else rewardText.setVisibility(View.GONE);

        LinearLayout rows = findViewById(R.id.crRows);
        for (int i = 0; i < indices.length; i++) {
            Puzzle p = data.puzzleAt(repo, indices[i]);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(5), 0, dp(5));
            TextView name = new TextView(this);
            name.setTextColor(getColor(R.color.ink));
            name.setTextSize(14);
            name.setTypeface(null, android.graphics.Typeface.BOLD);
            // A missed film stays hidden, so the game is not spoiled for people who still play the same set.
            name.setText((i + 1) + ".  " + (solved[i] && p != null ? p.answer : getString(R.string.challenge_result_missed)));
            TextView pts = new TextView(this);
            pts.setTextColor(getColor(solved[i] ? R.color.ink : R.color.rani_dark));
            pts.setTextSize(14);
            pts.setTypeface(null, android.graphics.Typeface.BOLD);
            pts.setText(String.valueOf(points[i]));
            row.addView(name, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(pts);
            rows.addView(row);
        }

        final String code = ChallengeCode.encode(indices, Math.min(score, 2047));
        TextView codeText = findViewById(R.id.crCode);
        if (daily) {
            codeText.setVisibility(View.GONE);
        } else {
            codeText.setText(getString(R.string.challenge_result_code, code));
        }
        String link = "https://play.google.com/store/apps/details?id=" + getPackageName();
        android.widget.Button share = findViewById(R.id.btnCrShare);
        share.setText(daily ? R.string.challenge_result_share_daily : R.string.challenge_result_share_friend);
        share.setOnClickListener(v -> {
            Feedback.get(this).tap();
            prefs.addStat("share");
            Achievements.checkAndAnnounce(this);
            String text = daily ? getString(R.string.challenge_share_daily, day, score, link)
                    : getString(R.string.challenge_share_friend, score, code, link);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(send, getString(R.string.share_chooser)));
        });

        // Challenge a friend with the same films, and share the score to beat.
        View friend = findViewById(R.id.btnCrFriend);
        friend.setVisibility(daily ? View.VISIBLE : View.GONE);
        friend.setOnClickListener(v -> {
            Feedback.get(this).tap();
            String c = ChallengeCode.encode(indices, Math.min(score, 2047));
            String text = getString(R.string.challenge_share_friend, score, c, link);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(send, getString(R.string.share_chooser)));
        });

        View board = findViewById(R.id.btnCrBoard);
        board.setVisibility(daily && CloudSave.leaderboardEnabled(this) ? View.VISIBLE : View.GONE);
        board.setOnClickListener(v -> {
            Feedback.get(this).tap();
            CloudSave.showLeaderboard(this, () ->
                    Toast.makeText(this, R.string.challenge_sign_in, Toast.LENGTH_LONG).show());
        });
        findViewById(R.id.btnCrBack).setOnClickListener(v -> {
            Feedback.get(this).tap();
            finish();
        });
        if (count == 5) Feedback.get(this).win();
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
