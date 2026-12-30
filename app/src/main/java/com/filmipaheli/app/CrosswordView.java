package com.filmipaheli.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/** The crossword grid. Tap a square to select it, tap it again to switch between across and down. */
public class CrosswordView extends View {

    public interface Listener {
        /** The selection or a letter changed. */
        void onChanged();
    }

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private CrosswordData.Level level;
    private char[][] input;
    private boolean[][] wrong;
    private int selR = -1, selC = -1;
    private boolean across = true;
    private Listener listener;
    private float cell, left;

    public CrosswordView(Context c) {
        this(c, null);
    }

    public CrosswordView(Context c, AttributeSet a) {
        super(c, a);
        d = c.getResources().getDisplayMetrics().density;
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
    }

    void setUp(CrosswordData.Level level, Listener listener) {
        this.level = level;
        this.listener = listener;
        input = new char[level.rows][level.cols];
        wrong = new boolean[level.rows][level.cols];
        // start on the first across word
        across = true;
        CrosswordData.Entry first = level.entries.get(0);
        for (CrosswordData.Entry e : level.entries) {
            if (e.number < first.number || (e.number == first.number && e.across && !first.across)) first = e;
        }
        across = first.across;
        selR = first.row;
        selC = first.col;
        requestLayout();
        invalidate();
    }

    // ------------------------------------------------------------ selection

    /** The word the selected square belongs to in the current direction, or the other direction if there is none. */
    int selectedEntryIndex() {
        if (selR < 0) return -1;
        int a = level.acrossAt[selR][selC], dn = level.downAt[selR][selC];
        if (across) return a >= 0 ? a : dn;
        return dn >= 0 ? dn : a;
    }

    CrosswordData.Entry selectedEntry() {
        int i = selectedEntryIndex();
        return i < 0 ? null : level.entries.get(i);
    }

    private void select(int r, int c) {
        if (level.solution[r][c] == 0) return;
        if (r == selR && c == selC) {
            if (level.acrossAt[r][c] >= 0 && level.downAt[r][c] >= 0) across = !across;
        } else {
            selR = r;
            selC = c;
            boolean hasA = level.acrossAt[r][c] >= 0, hasD = level.downAt[r][c] >= 0;
            if (across && !hasA) across = false;
            else if (!across && !hasD) across = true;
        }
        changed();
    }

    /** Jumps to the next (or previous) clue in number order. */
    void moveEntry(int step) {
        int n = level.entries.size();
        int cur = selectedEntryIndex();
        int next = ((cur + step) % n + n) % n;
        selectEntry(next);
    }

    void selectEntry(int index) {
        CrosswordData.Entry e = level.entries.get(index);
        across = e.across;
        int pick = 0;
        for (int i = 0; i < e.answer.length(); i++) {
            if (input[e.rowAt(i)][e.colAt(i)] == 0) {
                pick = i;
                break;
            }
        }
        selR = e.rowAt(pick);
        selC = e.colAt(pick);
        changed();
    }

    // -------------------------------------------------------------- typing

    void type(char ch) {
        if (selR < 0) return;
        input[selR][selC] = ch;
        wrong[selR][selC] = false;
        CrosswordData.Entry e = selectedEntry();
        if (e != null) {
            int at = indexIn(e, selR, selC);
            // move to the next empty square of this word, or the next square
            for (int i = at + 1; i < e.answer.length(); i++) {
                if (input[e.rowAt(i)][e.colAt(i)] == 0) {
                    selR = e.rowAt(i);
                    selC = e.colAt(i);
                    changed();
                    return;
                }
            }
            if (at + 1 < e.answer.length()) {
                selR = e.rowAt(at + 1);
                selC = e.colAt(at + 1);
            }
        }
        changed();
    }

    void backspace() {
        if (selR < 0) return;
        if (input[selR][selC] != 0) {
            input[selR][selC] = 0;
            wrong[selR][selC] = false;
        } else {
            CrosswordData.Entry e = selectedEntry();
            if (e != null) {
                int at = indexIn(e, selR, selC);
                if (at > 0) {
                    selR = e.rowAt(at - 1);
                    selC = e.colAt(at - 1);
                    input[selR][selC] = 0;
                    wrong[selR][selC] = false;
                }
            }
        }
        changed();
    }

    private int indexIn(CrosswordData.Entry e, int r, int c) {
        for (int i = 0; i < e.answer.length(); i++) if (e.rowAt(i) == r && e.colAt(i) == c) return i;
        return 0;
    }

    /** Fills in the selected square with the right letter. */
    boolean revealCell() {
        if (selR < 0 || input[selR][selC] == level.solution[selR][selC]) return false;
        input[selR][selC] = level.solution[selR][selC];
        wrong[selR][selC] = false;
        changed();
        return true;
    }

    /** Fills in the whole selected word. */
    boolean revealWord() {
        CrosswordData.Entry e = selectedEntry();
        if (e == null) return false;
        boolean any = false;
        for (int i = 0; i < e.answer.length(); i++) {
            int r = e.rowAt(i), c = e.colAt(i);
            if (input[r][c] != level.solution[r][c]) any = true;
            input[r][c] = level.solution[r][c];
            wrong[r][c] = false;
        }
        if (any) changed();
        return any;
    }

    /** The letters typed so far, one row per segment ("." for an empty square), to be saved and restored. */
    String state() {
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < level.rows; r++) {
            if (r > 0) sb.append('/');
            for (int c = 0; c < level.cols; c++) sb.append(input[r][c] == 0 ? '.' : input[r][c]);
        }
        return sb.toString();
    }

    void restore(String state) {
        String[] rows = state.split("/");
        if (rows.length != level.rows) return;
        for (int r = 0; r < level.rows; r++) {
            if (rows[r].length() != level.cols) return;
        }
        for (int r = 0; r < level.rows; r++) {
            for (int c = 0; c < level.cols; c++) {
                char ch = rows[r].charAt(c);
                input[r][c] = ch >= 'A' && ch <= 'Z' && level.solution[r][c] != 0 ? ch : 0;
            }
        }
        invalidate();
    }

    boolean isFull() {
        for (int r = 0; r < level.rows; r++) {
            for (int c = 0; c < level.cols; c++) {
                if (level.solution[r][c] != 0 && input[r][c] == 0) return false;
            }
        }
        return true;
    }

    boolean isSolved() {
        for (int r = 0; r < level.rows; r++) {
            for (int c = 0; c < level.cols; c++) {
                if (level.solution[r][c] != input[r][c]) return false;
            }
        }
        return true;
    }

    /** Marks every wrong letter in red until it is changed. Returns how many there are. */
    int markWrong() {
        int n = 0;
        for (int r = 0; r < level.rows; r++) {
            for (int c = 0; c < level.cols; c++) {
                boolean bad = level.solution[r][c] != 0 && input[r][c] != 0 && input[r][c] != level.solution[r][c];
                wrong[r][c] = bad;
                if (bad) n++;
            }
        }
        invalidate();
        return n;
    }

    private void changed() {
        invalidate();
        if (listener != null) listener.onChanged();
    }

    // -------------------------------------------------------------- drawing

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        if (level == null) {
            setMeasuredDimension(width, 0);
            return;
        }
        float maxCell = 46 * d;
        cell = Math.min(width / (float) level.cols, maxCell);
        setMeasuredDimension(width, Math.round(cell * level.rows));
    }

    @Override
    protected void onDraw(Canvas c) {
        if (level == null) return;
        cell = Math.min(getWidth() / (float) level.cols, 46 * d);
        left = (getWidth() - cell * level.cols) / 2f;
        CrosswordData.Entry sel = selectedEntry();
        int cream = getContext().getColor(R.color.card);
        int edge = getContext().getColor(R.color.card_stroke);
        int ink = getContext().getColor(R.color.ink);
        float pad = cell * 0.05f;
        for (int r = 0; r < level.rows; r++) {
            for (int col = 0; col < level.cols; col++) {
                if (level.solution[r][col] == 0) continue;
                RectF rect = new RectF(left + col * cell + pad, r * cell + pad, left + (col + 1) * cell - pad, (r + 1) * cell - pad);
                boolean inWord = false;
                if (sel != null) {
                    for (int i = 0; i < sel.answer.length(); i++) {
                        if (sel.rowAt(i) == r && sel.colAt(i) == col) inWord = true;
                    }
                }
                int color = cream;
                if (r == selR && col == selC) color = getContext().getColor(R.color.marigold);
                else if (inWord) color = 0xFFBFE0FF;
                fill.setColor(color);
                c.drawRoundRect(rect, cell * 0.16f, cell * 0.16f, fill);
                fill.setColor(edge);
                fill.setStyle(Paint.Style.STROKE);
                fill.setStrokeWidth(1.5f * d);
                c.drawRoundRect(rect, cell * 0.16f, cell * 0.16f, fill);
                fill.setStyle(Paint.Style.FILL);
                if (level.numbers[r][col] != 0) {
                    text.setTextSize(cell * 0.26f);
                    text.setColor(ink);
                    text.setTextAlign(Paint.Align.LEFT);
                    c.drawText(String.valueOf(level.numbers[r][col]), rect.left + cell * 0.07f, rect.top + cell * 0.27f, text);
                    text.setTextAlign(Paint.Align.CENTER);
                }
                if (input[r][col] != 0) {
                    text.setTextSize(cell * 0.55f);
                    text.setColor(wrong[r][col] ? 0xFFD32F2F : ink);
                    c.drawText(String.valueOf(input[r][col]), rect.centerX(), rect.centerY() + cell * 0.2f, text);
                }
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (level == null) return false;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) return true;
        if (e.getActionMasked() == MotionEvent.ACTION_UP) {
            int col = (int) ((e.getX() - left) / cell), r = (int) (e.getY() / cell);
            if (col >= 0 && col < level.cols && r >= 0 && r < level.rows) select(r, col);
            performClick();
            return true;
        }
        return super.onTouchEvent(e);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
