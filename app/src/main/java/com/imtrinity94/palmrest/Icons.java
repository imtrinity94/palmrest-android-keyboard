package com.imtrinity94.palmrest;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;

/** Small line icons. s is half the icon's size. */
final class Icons {
    private static final Path path = new Path();
    private static final RectF box = new RectF();

    static void draw(Canvas c, Paint p, int code, float x, float y, float s, boolean filled) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(s * 0.19f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        path.reset();
        switch (code) {
            case Key.FACT + Facts.EMAIL:
                box.set(x - s, y - s * .75f, x + s, y + s * .75f);
                c.drawRoundRect(box, s * .25f, s * .25f, p);
                path.moveTo(x - s * .9f, y - s * .5f); path.lineTo(x, y + s * .15f); path.lineTo(x + s * .9f, y - s * .5f);
                c.drawPath(path, p);
                break;
            case Key.FACT + Facts.PHONE:
                box.set(x - s * .6f, y - s, x + s * .6f, y + s);
                c.drawRoundRect(box, s * .25f, s * .25f, p);
                c.drawLine(x - s * .15f, y + s * .65f, x + s * .15f, y + s * .65f, p);
                break;
            case Key.FACT + Facts.NAME:
                c.drawCircle(x, y - s * .4f, s * .45f, p);
                box.set(x - s * .85f, y + s * .25f, x + s * .85f, y + s * 1.75f);
                c.drawArc(box, 180, 180, false, p);
                break;
            case Key.SHIFT:
                path.moveTo(x, y - s); path.lineTo(x + s, y + s * .05f); path.lineTo(x + s * .45f, y + s * .05f);
                path.lineTo(x + s * .45f, y + s * .8f); path.lineTo(x - s * .45f, y + s * .8f);
                path.lineTo(x - s * .45f, y + s * .05f); path.lineTo(x - s, y + s * .05f); path.close();
                if (filled) p.setStyle(Paint.Style.FILL_AND_STROKE);
                c.drawPath(path, p);
                break;
            case Key.BACKSPACE:
                path.moveTo(x - s * 1.2f, y); path.lineTo(x - s * .5f, y - s * .75f); path.lineTo(x + s * 1.1f, y - s * .75f);
                path.lineTo(x + s * 1.1f, y + s * .75f); path.lineTo(x - s * .5f, y + s * .75f); path.close();
                c.drawPath(path, p);
                c.drawLine(x, y - s * .3f, x + s * .6f, y + s * .3f, p);
                c.drawLine(x + s * .6f, y - s * .3f, x, y + s * .3f, p);
                break;
            case Key.ENTER:
                path.moveTo(x + s, y - s * .7f); path.lineTo(x + s, y + s * .2f); path.lineTo(x - s, y + s * .2f);
                c.drawPath(path, p);
                chevron(c, p, x - s, y + s * .2f, s * .5f, -1, 0);
                break;
            case Key.LEFT: c.drawLine(x - s * .8f, y, x + s * .8f, y, p); chevron(c, p, x - s * .8f, y, s * .55f, -1, 0); break;
            case Key.RIGHT: c.drawLine(x - s * .8f, y, x + s * .8f, y, p); chevron(c, p, x + s * .8f, y, s * .55f, 1, 0); break;
            case Key.UP: c.drawLine(x, y - s * .8f, x, y + s * .8f, p); chevron(c, p, x, y - s * .8f, s * .55f, 0, -1); break;
            case Key.DOWN: c.drawLine(x, y - s * .8f, x, y + s * .8f, p); chevron(c, p, x, y + s * .8f, s * .55f, 0, 1); break;
            case Key.MIC:
                box.set(x - s * .36f, y - s, x + s * .36f, y + s * .3f);
                c.drawRoundRect(box, s * .36f, s * .36f, p);
                box.set(x - s * .72f, y - s * .75f, x + s * .72f, y + s * .68f);
                c.drawArc(box, 15, 150, false, p);
                c.drawLine(x, y + s * .7f, x, y + s, p);
                break;
            case Key.EMOJI:
                c.drawCircle(x, y, s, p);
                box.set(x - s * .5f, y - s * .5f, x + s * .5f, y + s * .5f);
                c.drawArc(box, 25, 130, false, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(x - s * .36f, y - s * .25f, s * .14f, p);
                c.drawCircle(x + s * .36f, y - s * .25f, s * .14f, p);
                break;
            case Key.HIDE: case Key.CLOSE: chevron(c, p, x, y + s * .4f, s * .8f, 0, 1); break;
            case Key.UP_SMALL: chevron(c, p, x, y - s * .4f, s * .8f, 0, -1); break;
            case Key.CLIPS:
                box.set(x - s * .75f, y - s * .75f, x + s * .75f, y + s);
                c.drawRoundRect(box, s * .2f, s * .2f, p);
                c.drawLine(x - s * .3f, y - s * .85f, x + s * .3f, y - s * .85f, p);
                c.drawLine(x - s * .35f, y - s * .15f, x + s * .35f, y - s * .15f, p);
                c.drawLine(x - s * .35f, y + s * .35f, x + s * .35f, y + s * .35f, p);
                break;
            case Key.GRID:
                for (int i = 0; i < 4; i++) {
                    float cx = x + (i % 2 == 0 ? -.5f : .5f) * s, cy = y + (i < 2 ? -.5f : .5f) * s;
                    box.set(cx - s * .33f, cy - s * .33f, cx + s * .33f, cy + s * .33f);
                    c.drawRoundRect(box, s * .1f, s * .1f, p);
                }
                break;
            case Key.CHIP_X: case Key.OFF_X:
            case Key.TOOLS:
                c.drawLine(x - s * .6f, y - s * .6f, x + s * .6f, y + s * .6f, p);
                c.drawLine(x - s * .6f, y + s * .6f, x + s * .6f, y - s * .6f, p);
                break;
            case Key.SETTINGS:
                c.drawCircle(x, y, s * .28f, p);
                c.drawCircle(x, y, s * .7f, p);
                for (int i = 0; i < 8; i++) {
                    float dx = (float) Math.cos(i * Math.PI / 4), dy = (float) Math.sin(i * Math.PI / 4);
                    c.drawLine(x + dx * s * .75f, y + dy * s * .75f, x + dx * s, y + dy * s, p);
                }
                break;
            case Key.TERM:
                box.set(x - s * 1.1f, y - s * .85f, x + s * 1.1f, y + s * .85f);
                c.drawRoundRect(box, s * .25f, s * .25f, p);
                chevron(c, p, x - s * .15f, y - s * .05f, s * .38f, 1, 0);
                c.drawLine(x + s * .15f, y + s * .4f, x + s * .65f, y + s * .4f, p);
                break;
            case Key.MODE:             // a small window in front of a big one
                path.moveTo(x - s * .2f, y + s * .8f); path.lineTo(x - s * 1.1f, y + s * .8f); path.lineTo(x - s * 1.1f, y - s * .8f);
                path.lineTo(x + s * 1.1f, y - s * .8f); path.lineTo(x + s * 1.1f, y - s * .25f);
                c.drawPath(path, p);
                box.set(x + s * .1f, y + s * .05f, x + s * 1.1f, y + s * .8f);
                c.drawRoundRect(box, s * .15f, s * .15f, p);
                break;
            case Key.PAD:
                box.set(x - s * 1.1f, y - s * .8f, x + s * 1.1f, y + s * .8f);
                c.drawRoundRect(box, s * .25f, s * .25f, p);
                c.drawLine(x - s * 1.1f, y + s * .25f, x + s * 1.1f, y + s * .25f, p);
                c.drawLine(x, y + s * .25f, x, y + s * .8f, p);
                break;
        }
        p.setStyle(Paint.Style.FILL);
    }

    private static void chevron(Canvas c, Paint p, float x, float y, float a, int dx, int dy) {
        c.drawLine(x, y, x - dx * a + dy * a, y - dy * a + dx * a, p);
        c.drawLine(x, y, x - dx * a - dy * a, y - dy * a - dx * a, p);
    }

    /** The mouse arrow, with its tip at x, y. */
    static void pointer(Path a, float x, float y, float s) {
        a.reset();
        a.moveTo(x, y); a.lineTo(x, y + s * .86f); a.lineTo(x + s * .2f, y + s * .68f);
        a.lineTo(x + s * .34f, y + s); a.lineTo(x + s * .48f, y + s * .94f); a.lineTo(x + s * .35f, y + s * .62f);
        a.lineTo(x + s * .61f, y + s * .61f); a.close();
    }
}
