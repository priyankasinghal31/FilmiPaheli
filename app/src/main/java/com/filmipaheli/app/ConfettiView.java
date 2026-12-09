package com.filmipaheli.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** A short burst of confetti. Add it over a screen, call burst(), and it removes itself when finished. */
public class ConfettiView extends View {

    private static final int[] COLORS = {0xFFF0386B, 0xFF19C3A6, 0xFFFFB224, 0xFF6B4FD1, 0xFFFFF0D2};

    private static final class Piece {
        float x, y, vx, vy, rot, vrot, size;
        int color;
    }

    private final List<Piece> pieces = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random = new Random();
    private long last;

    public ConfettiView(Context context) {
        super(context);
        setClickable(false);
        setFocusable(false);
    }

    /** Shoots pieces up and outwards from the point, and lets them fall. */
    public void burst(float cx, float cy, int count) {
        float density = getResources().getDisplayMetrics().density;
        for (int i = 0; i < count; i++) {
            Piece p = new Piece();
            double angle = Math.toRadians(-90 + (random.nextFloat() - 0.5f) * 150);
            float speed = (260 + random.nextFloat() * 520) * density;
            p.x = cx;
            p.y = cy;
            p.vx = (float) Math.cos(angle) * speed;
            p.vy = (float) Math.sin(angle) * speed;
            p.rot = random.nextFloat() * 360;
            p.vrot = (random.nextFloat() - 0.5f) * 720;
            p.size = (6 + random.nextFloat() * 6) * density;
            p.color = COLORS[random.nextInt(COLORS.length)];
            pieces.add(p);
        }
        last = SystemClock.uptimeMillis();
        postInvalidateOnAnimation();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        long now = SystemClock.uptimeMillis();
        float dt = Math.min(0.05f, (now - last) / 1000f);
        last = now;
        float gravity = 900f * getResources().getDisplayMetrics().density;

        for (int i = pieces.size() - 1; i >= 0; i--) {
            Piece p = pieces.get(i);
            p.vy += gravity * dt;
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.rot += p.vrot * dt;
            if (p.y > getHeight() + 80) {
                pieces.remove(i);
                continue;
            }
            paint.setColor(p.color);
            canvas.save();
            canvas.rotate(p.rot, p.x, p.y);
            canvas.drawRect(p.x - p.size / 2, p.y - p.size, p.x + p.size / 2, p.y + p.size, paint);
            canvas.restore();
        }
        if (pieces.isEmpty()) {
            post(() -> {
                if (getParent() instanceof android.view.ViewGroup) {
                    ((android.view.ViewGroup) getParent()).removeView(this);
                }
            });
        } else {
            postInvalidateOnAnimation();
        }
    }
}
