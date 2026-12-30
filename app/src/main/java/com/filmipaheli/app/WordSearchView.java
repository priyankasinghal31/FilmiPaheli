package com.filmipaheli.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** The letter grid. Drag from one letter to another in a straight line; a correct word stays highlighted. */
public class WordSearchView extends View {

    /** Called when a finger is lifted. Return true if the letters are a word that was still to be found. */
    public interface Listener {
        boolean onSelection(String letters, int row, int col, int dRow, int dCol, int length);
    }

    private static final int[] COLORS = {0xFF19C3A6, 0xFFF0386B, 0xFFFFB224, 0xFF7C6CFF, 0xFF4FC3F7, 0xFFFF8A65, 0xFF9CCC65};

    private static final class Segment {
        final int row, col, dRow, dCol, length, color;

        Segment(int row, int col, int dRow, int dCol, int length, int color) {
            this.row = row;
            this.col = col;
            this.dRow = dRow;
            this.dCol = dCol;
            this.length = length;
            this.color = color;
        }
    }

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;
    private final List<Segment> found = new ArrayList<>();
    private final List<int[]> hinted = new ArrayList<>();
    private char[][] grid;
    private int size;
    private Listener listener;
    private float cell;
    // current drag
    private boolean dragging;
    private int sr, sc, dr, dc, len;

    public WordSearchView(Context c) {
        this(c, null);
    }

    public WordSearchView(Context c, AttributeSet a) {
        super(c, a);
        d = c.getResources().getDisplayMetrics().density;
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        stroke.setStyle(Paint.Style.STROKE);
    }

    void setUp(char[][] grid, Listener listener) {
        this.grid = grid;
        this.size = grid.length;
        this.listener = listener;
        found.clear();
        hinted.clear();
        invalidate();
    }

    /** Marks a whole word as found (used by the Word hint). */
    void addFound(int row, int col, int dRow, int dCol, int length) {
        found.add(new Segment(row, col, dRow, dCol, length, COLORS[found.size() % COLORS.length]));
        invalidate();
    }

    /** Rings one letter (used by the Letter hint). */
    void hintCell(int row, int col) {
        hinted.add(new int[]{row, col});
        invalidate();
    }

    @Override
    protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        setMeasuredDimension(width, width);
    }

    @Override
    protected void onDraw(Canvas c) {
        if (grid == null) return;
        cell = getWidth() / (float) size;
        int ink = getContext().getColor(R.color.ink); // the panel is always cream, so the letters are always dark
        int accent = getContext().getColor(R.color.accent);
        for (Segment s : found) drawCapsule(c, s.row, s.col, s.dRow, s.dCol, s.length, s.color, 0x66);
        if (dragging) drawCapsule(c, sr, sc, dr, dc, len, accent, 0x55);
        stroke.setStrokeWidth(2.5f * d);
        stroke.setColor(getContext().getColor(R.color.marigold));
        for (int[] h : hinted) {
            c.drawCircle((h[1] + 0.5f) * cell, (h[0] + 0.5f) * cell, cell * 0.42f, stroke);
        }
        text.setTextSize(cell * 0.5f);
        text.setColor(ink);
        for (int r = 0; r < size; r++) {
            for (int col = 0; col < size; col++) {
                c.drawText(String.valueOf(grid[r][col]), (col + 0.5f) * cell, (r + 0.5f) * cell + cell * 0.18f, text);
            }
        }
    }

    private void drawCapsule(Canvas c, int row, int col, int dRow, int dCol, int length, int color, int alpha) {
        float x1 = (col + 0.5f) * cell, y1 = (row + 0.5f) * cell;
        float x2 = (col + dCol * (length - 1) + 0.5f) * cell, y2 = (row + dRow * (length - 1) + 0.5f) * cell;
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeWidth(cell * 0.78f);
        stroke.setColor((color & 0x00FFFFFF) | (alpha << 24));
        c.drawLine(x1, y1, x2, y2, stroke);
        stroke.setStrokeCap(Paint.Cap.BUTT);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (grid == null) return false;
        int col = clamp((int) (e.getX() / cell)), row = clamp((int) (e.getY() / cell));
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                getParent().requestDisallowInterceptTouchEvent(true);
                dragging = true;
                sr = row;
                sc = col;
                dr = 0;
                dc = 0;
                len = 1;
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragging) {
                    snap(row, col, e.getX(), e.getY());
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (dragging) {
                    dragging = false;
                    finish();
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                invalidate();
                return true;
            default:
                return true;
        }
    }

    private int clamp(int v) {
        return Math.max(0, Math.min(size - 1, v));
    }

    /** Snaps the drag to the nearest of the 8 straight directions from the first letter. */
    private void snap(int row, int col, float x, float y) {
        float fx = x / cell - (sc + 0.5f), fy = y / cell - (sr + 0.5f);
        float dist = (float) Math.hypot(fx, fy);
        if (dist < 0.6f) {
            dr = 0;
            dc = 0;
            len = 1;
            return;
        }
        double angle = Math.atan2(fy, fx);
        int octant = (int) Math.round(angle / (Math.PI / 4));
        int[][] dirs = {{0, 1}, {1, 1}, {1, 0}, {1, -1}, {0, -1}, {-1, -1}, {-1, 0}, {-1, 1}};
        int[] dir = dirs[((octant % 8) + 8) % 8];
        dr = dir[0];
        dc = dir[1];
        int steps = Math.round(dist * (dr != 0 && dc != 0 ? 0.7071f : 1f));
        int maxR = dr > 0 ? size - 1 - sr : dr < 0 ? sr : Integer.MAX_VALUE;
        int maxC = dc > 0 ? size - 1 - sc : dc < 0 ? sc : Integer.MAX_VALUE;
        len = 1 + Math.max(0, Math.min(steps, Math.min(maxR, maxC)));
    }

    private void finish() {
        if (len < 2 || listener == null) return;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < len; i++) sb.append(grid[sr + dr * i][sc + dc * i]);
        if (listener.onSelection(sb.toString(), sr, sc, dr, dc, len)) {
            found.add(new Segment(sr, sc, dr, dc, len, COLORS[found.size() % COLORS.length]));
        }
    }
}
