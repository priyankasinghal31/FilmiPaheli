package com.filmipaheli.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

import java.util.List;
import java.util.Random;

/**
 * The winding level path. Level 1 is at the bottom and the trail climbs upward, one background per zone.
 * If a picture named zone_<id> is placed in res/drawable-nodpi (for example zone_salman.jpg) it is used as
 * that zone's background. Otherwise a drawn background with film symbols is used.
 */
public class TrailView extends View {

    public interface Listener {
        void onLevel(int number, boolean locked);
    }

    private static final int GROUND = 0xFF15102A;

    private final float d = getResources().getDisplayMetrics().density;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();

    private TrailData data;
    private Prefs prefs;
    private boolean hindi;
    private Listener listener;
    private int solved;
    private float[] xs, ys;
    private float[] zoneTop, zoneBottom;
    private float downX, downY;

    public TrailView(Context c, android.util.AttributeSet attrs) {
        super(c, attrs);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setTextAlign(Paint.Align.CENTER);
    }

    void setUp(TrailData data, Prefs prefs, boolean hindi, Listener l) {
        this.data = data;
        this.prefs = prefs;
        this.hindi = hindi;
        this.listener = l;
        refresh();
    }

    /** Reads the saved stars again and redraws. */
    void refresh() {
        if (data == null) return;
        solved = prefs.trailSolved(data.count());
        invalidate();
    }

    int solvedLevels() {
        return solved;
    }

    /** Vertical centre of a level, for scrolling to it. */
    float levelY(int number) {
        return xs == null || number < 1 || number > ys.length ? 0 : ys[number - 1];
    }

    // ----------------------------------------------------------------- layout

    private float step() {
        return 96 * d;
    }

    private float zoneGap() {
        return 70 * d;
    }

    @Override
    protected void onMeasure(int w, int h) {
        int n = data == null ? 0 : data.count();
        int zones = data == null ? 0 : data.zones().size();
        float total = 60 * d + n * step() + zones * zoneGap() + 90 * d;
        setMeasuredDimension(MeasureSpec.getSize(w), Math.round(total));
        layoutNodes(MeasureSpec.getSize(w), total);
    }

    private void layoutNodes(float w, float total) {
        if (data == null) return;
        int n = data.count();
        xs = new float[n];
        ys = new float[n];
        List<TrailData.Zone> zones = data.zones();
        zoneTop = new float[zones.size()];
        zoneBottom = new float[zones.size()];
        float y = total - 40 * d;
        for (int z = 0; z < zones.size(); z++) {
            TrailData.Zone zone = zones.get(z);
            if (zone.first == 0) continue;
            zoneBottom[z] = y + 20 * d;
            y -= zoneGap() * 0.5f;
            for (int num = zone.first; num <= zone.last; num++) {
                xs[num - 1] = w / 2f + (float) Math.sin((num - 1) * 0.9) * w * 0.27f;
                ys[num - 1] = y;
                y -= step();
            }
            y -= zoneGap() * 0.5f;
            zoneTop[z] = y + step() * 0.5f;
        }
    }

    // ----------------------------------------------------------------- drawing

    @Override
    protected void onDraw(Canvas c) {
        if (data == null || xs == null) return;
        float w = getWidth();
        c.drawColor(GROUND);
        List<TrailData.Zone> zones = data.zones();
        for (int z = 0; z < zones.size(); z++) drawZone(c, zones.get(z), z, w);
        drawPath(c);
        for (int z = 0; z < zones.size(); z++) drawZoneLabel(c, zones.get(z), z, w);
        for (int num = 1; num <= data.count(); num++) drawNode(c, num);
    }

    private void drawZone(Canvas c, TrailData.Zone zone, int index, float w) {
        if (zone.first == 0) return;
        RectF r = new RectF(0, zoneTop[index], w, zoneBottom[index]);
        fill.setShader(new LinearGradient(0, r.top, 0, r.bottom, zone.top, zone.bottom, Shader.TileMode.CLAMP));
        c.drawRect(r, fill);
        fill.setShader(null);

        Drawable pic = zonePicture(zone.id, index);
        if (pic != null) {
            // A picture of the star of this zone, centred and cropped to fill the band, under a dark veil.
            int pw = Math.max(1, pic.getIntrinsicWidth()), ph = Math.max(1, pic.getIntrinsicHeight());
            float scale = Math.max(r.width() / pw, r.height() / ph);
            float dw = pw * scale, dh = ph * scale;
            c.save();
            c.clipRect(r);
            pic.setBounds(Math.round(r.centerX() - dw / 2), Math.round(r.centerY() - dh / 2),
                    Math.round(r.centerX() + dw / 2), Math.round(r.centerY() + dh / 2));
            pic.setAlpha(150);
            pic.draw(c);
            c.restore();
            fill.setColor(0x66000000);
            c.drawRect(r, fill);
        } else {
            drawDecor(c, zone, index, r);
        }
    }

    /** The drawn background (used until a zone picture is added): scattered film symbols only, no names. */
    private void drawDecor(Canvas c, TrailData.Zone zone, int index, RectF r) {
        Random rnd = new Random(zone.id.hashCode());
        String[] glyphs = {"🎬", "⭐", "🎞️", "🎶", "✨", "🍿"};
        text.setTextSize(22 * d);
        text.setColor(0x44FFFFFF);
        int count = Math.max(6, Math.round(r.height() / (130 * d)));
        for (int i = 0; i < count * 3; i++) {
            float x = rnd.nextFloat() * r.width();
            float yy = r.top + rnd.nextFloat() * r.height();
            text.setAlpha(60 + rnd.nextInt(60));
            c.drawText(glyphs[rnd.nextInt(glyphs.length)], x, yy, text);
        }
        text.setAlpha(255);
    }

    private final java.util.Map<Integer, Drawable> pictures = new java.util.HashMap<>();
    private int pictureCount = -1;

    /**
     * Background pictures are decoration only: bg_1.jpg, bg_2.jpg ... in res/drawable-nodpi, used in a
     * fixed shuffled order, one per stage, repeating when there are fewer pictures than stages.
     * A picture named zone_<id> still wins for that stage.
     */
    private Drawable zonePicture(String id, int index) {
        int own = getResources().getIdentifier("zone_" + id, "drawable", getContext().getPackageName());
        if (own != 0) return getContext().getDrawable(own);
        if (pictureCount < 0) {
            pictureCount = 0;
            while (getResources().getIdentifier("bg_" + (pictureCount + 1), "drawable", getContext().getPackageName()) != 0) pictureCount++;
        }
        if (pictureCount == 0) return null;
        java.util.List<Integer> order = new java.util.ArrayList<>();
        for (int i = 1; i <= pictureCount; i++) order.add(i);
        java.util.Collections.shuffle(order, new Random(20240607L));
        int pick = order.get(index % pictureCount);
        Drawable d0 = pictures.get(pick);
        if (d0 == null) {
            int res = getResources().getIdentifier("bg_" + pick, "drawable", getContext().getPackageName());
            d0 = res == 0 ? null : getContext().getDrawable(res);
            if (d0 != null) pictures.put(pick, d0);
        }
        return d0 == null ? null : d0.mutate();
    }

    private void drawPath(Canvas canvas) {
        int n = data.count();
        if (n < 2) return;
        // the road: a wide dark edge, then a lighter surface, then the coloured line on the solved part
        for (int pass = 0; pass < 3; pass++) {
            stroke.setStyle(Paint.Style.STROKE);
            stroke.setStrokeCap(Paint.Cap.ROUND);
            stroke.setStrokeJoin(Paint.Join.ROUND);
            if (pass == 0) {
                stroke.setStrokeWidth(30 * d);
                stroke.setColor(0xFF120D0A);
            } else if (pass == 1) {
                stroke.setStrokeWidth(24 * d);
                stroke.setColor(0xFF4A331C);
            } else {
                stroke.setStrokeWidth(5 * d);
            }
            for (int i = 1; i < n; i++) {
                if (pass == 2) {
                    boolean done = i <= solved;
                    TrailData.Zone z = data.level(i + 1).zone;
                    stroke.setColor(done ? z.path : 0x55B58A3A);
                }
                segment(i - 1, i);
                canvas.drawPath(path, stroke);
            }
        }
        stroke.setStyle(Paint.Style.FILL);
    }

    private void segment(int from, int to) {
        path.reset();
        path.moveTo(xs[from], ys[from]);
        float my = (ys[from] + ys[to]) / 2f;
        path.cubicTo(xs[from], my, xs[to], my, xs[to], ys[to]);
    }

    private void drawZoneLabel(Canvas c, TrailData.Zone zone, int index, float w) {
        if (zone.first == 0) return;
        String name = getContext().getString(R.string.trail_stage, index + 1);
        text.setTextSize(16 * d);
        float tw = text.measureText(name);
        float cx = xs[zone.first - 1];
        float cy = ys[zone.first - 1] + 62 * d;
        RectF r = new RectF(cx - tw / 2 - 18 * d, cy - 20 * d, cx + tw / 2 + 18 * d, cy + 12 * d);
        fill.setColor(0xFF120D0A);
        c.drawRoundRect(r, 14 * d, 14 * d, fill);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(2 * d);
        stroke.setColor(zone.path);
        c.drawRoundRect(r, 14 * d, 14 * d, stroke);
        stroke.setStyle(Paint.Style.FILL);
        text.setColor(zone.path);
        c.drawText(name, cx, cy + 2 * d, text);
    }

    private void drawNode(Canvas c, int num) {
        float x = xs[num - 1], y = ys[num - 1], r = 34 * d;
        boolean done = prefs.trailStars(num) > 0;
        boolean open = num <= solved + 1;
        boolean now = num == solved + 1;
        TrailData.Zone zone = data.level(num).zone;

        Path hex = hexagon(x, y, r);
        if (now) {
            fill.setColor(0x44FFFFFF);
            c.drawPath(hexagon(x, y, r + 9 * d), fill);
        }
        if (done) {
            fill.setShader(new LinearGradient(x, y - r, x, y + r, 0xFFFFC94A, 0xFFE58A00, Shader.TileMode.CLAMP));
        } else {
            fill.setShader(null);
            fill.setColor(open ? 0xFF3A2A5E : 0xFF241A2E);
        }
        c.drawPath(hex, fill);
        fill.setShader(null);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(3 * d);
        stroke.setColor(open ? zone.path : 0xFF4D4160);
        c.drawPath(hex, stroke);
        stroke.setStyle(Paint.Style.FILL);

        if (open) {
            text.setColor(done ? 0xFF2A1A05 : 0xFFFFF0D2);
            text.setTextSize(24 * d);
            c.drawText(String.valueOf(num), x, y + 8.5f * d, text);
        } else {
            text.setColor(0xFFB5A8CC);
            text.setTextSize(22 * d);
            c.drawText("🔒", x, y + 8 * d, text);
        }
        if (open) drawStars(c, x, y + r + 14 * d, prefs.trailStars(num));
    }

    private void drawStars(Canvas c, float cx, float cy, int stars) {
        RectF pill = new RectF(cx - 36 * d, cy - 14 * d, cx + 36 * d, cy + 8 * d);
        fill.setColor(0xCC120D0A);
        c.drawRoundRect(pill, 11 * d, 11 * d, fill);
        text.setTextSize(15 * d);
        for (int i = 0; i < 3; i++) {
            text.setColor(i < stars ? 0xFFFFB224 : 0xFF6B5B8E);
            c.drawText(i < stars ? "★" : "☆", cx + (i - 1) * 22 * d, cy + 4 * d, text);
        }
    }

    private Path hexagon(float x, float y, float r) {
        Path p = new Path();
        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(60 * i - 90);
            float px = (float) (x + r * Math.cos(a)), py = (float) (y + r * Math.sin(a));
            if (i == 0) p.moveTo(px, py);
            else p.lineTo(px, py);
        }
        p.close();
        return p;
    }

    // ----------------------------------------------------------------- touch

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (data == null || xs == null) return false;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                return true;
            case MotionEvent.ACTION_UP:
                if (Math.abs(e.getX() - downX) < slop && Math.abs(e.getY() - downY) < slop) {
                    for (int num = 1; num <= data.count(); num++) {
                        float dx = e.getX() - xs[num - 1], dy = e.getY() - ys[num - 1];
                        if (dx * dx + dy * dy <= (44 * d) * (44 * d)) {
                            if (listener != null) listener.onLevel(num, num > solved + 1);
                            performClick();
                            break;
                        }
                    }
                }
                return true;
            default:
                return true;
        }
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }
}
