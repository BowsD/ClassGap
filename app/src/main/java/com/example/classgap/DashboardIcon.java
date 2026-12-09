package com.example.classgap;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

final class DashboardIcon extends Drawable {
    private final String symbol;
    private final int size;
    private static final int EDGE = 0xFF164691;
    private static final int GLINT = 0xFFBCE8FF;
    private final int color;
    private final boolean layered;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    DashboardIcon(String symbol, int size, int color) {
        this(symbol, size, color, false);
    }

    private DashboardIcon(String symbol, int size, int color, boolean layered) {
        this.symbol = symbol;
        this.size = size;
        this.color = color;
        this.layered = layered;
    }

    static DashboardIcon layered(String symbol, int size) {
        return new DashboardIcon(symbol, size, EDGE, true);
    }

    @Override
    public int getIntrinsicWidth() {
        return size;
    }

    @Override
    public int getIntrinsicHeight() {
        return size;
    }

    @Override
    public void draw(Canvas canvas) {
        Rect bounds = getBounds();
        float scale = Math.min(bounds.width(), bounds.height()) / 24f;
        canvas.save();
        canvas.translate(bounds.exactCenterX() - 12 * scale, bounds.exactCenterY() - 12 * scale);
        canvas.scale(scale, scale);
        if (layered) {
            drawLayered(canvas);
            canvas.restore();
            return;
        }
        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.8f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);

        switch (symbol) {
            case "home":
                line(canvas, 3, 11, 12, 3, 21, 11, 19, 11, 19, 21, 14, 21,
                        14, 15, 10, 15, 10, 21, 5, 21, 5, 11, 3, 11);
                break;
            case "calendar":
                box(canvas, 3, 5, 21, 21);
                line(canvas, 3, 10, 21, 10);
                line(canvas, 8, 3, 8, 7);
                line(canvas, 16, 3, 16, 7);
                line(canvas, 8, 14, 10, 14);
                line(canvas, 14, 14, 16, 14);
                line(canvas, 8, 17, 10, 17);
                break;
            case "book":
                line(canvas, 12, 6, 7, 3.5f, 3, 4, 3, 19, 7, 18.5f, 12, 21,
                        17, 18.5f, 21, 19, 21, 4, 17, 3.5f, 12, 6, 12, 21);
                line(canvas, 6, 8, 9, 9.5f);
                line(canvas, 15, 9.5f, 18, 8);
                break;
            case "task":
                box(canvas, 4, 4, 20, 20);
                line(canvas, 8, 12, 11, 15, 16, 9);
                break;
            case "work":
                box(canvas, 2.5f, 7, 21.5f, 20);
                line(canvas, 8, 7, 8, 4, 16, 4, 16, 7);
                line(canvas, 3, 11, 9, 14, 15, 14, 21, 11);
                line(canvas, 12, 12, 12, 15);
                break;
            case "settings":
                canvas.drawCircle(12, 12, 7, paint);
                canvas.drawCircle(12, 12, 2.6f, paint);
                for (int index = 0; index < 8; index++) {
                    canvas.save();
                    canvas.rotate(index * 45, 12, 12);
                    line(canvas, 12, 2.5f, 12, 5);
                    canvas.restore();
                }
                break;
            case "school":
                line(canvas, 2, 8, 12, 3.5f, 22, 8, 12, 12.5f, 2, 8);
                line(canvas, 6, 10, 6, 16.5f, 12, 19.5f, 18, 16.5f, 18, 10);
                line(canvas, 22, 8, 22, 15);
                break;
            case "school-brand":
                paint.setStyle(Paint.Style.FILL);
                line(canvas, 1, 8, 12, 3, 23, 8, 12, 13, 1, 8);
                Path band = new Path();
                band.moveTo(5.5f, 11.8f);
                band.lineTo(12, 15);
                band.lineTo(18.5f, 11.8f);
                band.lineTo(18.5f, 17);
                band.quadTo(12, 22, 5.5f, 17);
                band.close();
                canvas.drawPath(band, paint);
                canvas.drawRoundRect(20, 9, 22, 18, 1, 1, paint);
                canvas.drawCircle(21, 18, 1.5f, paint);
                break;
            case "check":
                canvas.drawCircle(12, 12, 9, paint);
                line(canvas, 7.5f, 12.3f, 10.5f, 15.3f, 16.5f, 9.2f);
                break;
            case "progress":
                line(canvas, 3, 10, 9, 5, 13, 8, 21, 2, 17, 2);
                line(canvas, 21, 2, 21, 6);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawRoundRect(3, 14, 7, 21, 1, 1, paint);
                canvas.drawRoundRect(10, 11, 14, 21, 1, 1, paint);
                canvas.drawRoundRect(17, 8, 21, 21, 1, 1, paint);
                break;
            case "time":
                canvas.drawCircle(12, 12, 9, paint);
                line(canvas, 12, 6, 12, 12, 16, 12);
                break;
            case "bell":
            case "bell-alert":
                line(canvas, 12, 3, 8, 5, 7, 8, 7, 13, 4, 17, 20, 17,
                        17, 13, 17, 8, 16, 5, 12, 3);
                canvas.drawArc(9, 16, 15, 21, 5, 170, false, paint);
                if (symbol.equals("bell-alert")) {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setColor(0xFFFFD087);
                    canvas.drawCircle(18, 5, 2.7f, paint);
                }
                break;
            default:
                throw new IllegalArgumentException("Unknown dashboard icon: " + symbol);
        }
        canvas.restore();
    }

    private void drawLayered(Canvas canvas) {
        face(0x200A2870);
        canvas.drawOval(3, 20, 21, 23, paint);
        switch (symbol) {
            case "home":
                face(EDGE);
                rounded(canvas, 5, 9, 19, 21, 2);
                enamel(0xFF65C5FF, 0xFF246AD6);
                rounded(canvas, 5, 8, 19, 19.5f, 2);
                line(canvas, 2.5f, 11, 12, 2, 21.5f, 11, 19, 13, 12, 6.5f, 5, 13);
                face(0xFFE2F4FF);
                rounded(canvas, 10, 13, 14, 20, 1);
                break;
            case "calendar":
                face(EDGE);
                rounded(canvas, 3, 6, 21, 21.5f, 3);
                enamel(0xFF64BFFF, 0xFF245AC1);
                rounded(canvas, 3, 5, 21, 20, 3);
                face(0xFFE0F2FF);
                rounded(canvas, 5, 10, 19, 18, 1.5f);
                face(0xFF347BCF);
                for (int y = 12; y <= 15; y += 3) {
                    for (int x = 7; x <= 15; x += 4) {
                        rounded(canvas, x, y, x + 2, y + 1.75f, .5f);
                    }
                }
                detail(GLINT);
                line(canvas, 8, 3.5f, 8, 6.5f);
                line(canvas, 16, 3.5f, 16, 6.5f);
                break;
            case "book":
                face(EDGE);
                line(canvas, 2, 4.5f, 7, 4, 12, 6, 17, 4, 22, 4.5f, 22, 20, 17, 19.5f,
                        12, 21.5f, 7, 19.5f, 2, 20);
                enamel(0xFF6CD3FF, 0xFF2262CB);
                line(canvas, 3, 4, 7, 3.5f, 12, 5.5f, 17, 3.5f, 21, 4, 21, 18, 17, 17.5f,
                        12, 20, 7, 17.5f, 3, 18);
                face(0xFFE5F4FF);
                line(canvas, 5, 6, 7, 5.7f, 11, 7, 11, 17, 7.5f, 15.5f, 5, 15.7f);
                line(canvas, 13, 7, 17, 5.7f, 19, 6, 19, 15.7f, 16.5f, 15.5f, 13, 17);
                detail(0xFF468DD9);
                line(canvas, 6.5f, 9, 9.5f, 9.8f);
                line(canvas, 14.5f, 9.8f, 17.5f, 9);
                line(canvas, 6.5f, 12, 9.5f, 12.8f);
                line(canvas, 14.5f, 12.8f, 17.5f, 12);
                break;
            case "work":
                detail(0xFF4599EF);
                line(canvas, 8.5f, 7, 8.5f, 4.5f, 15.5f, 4.5f, 15.5f, 7);
                face(EDGE);
                rounded(canvas, 2.5f, 8, 21.5f, 21, 3);
                enamel(0xFF56B8FD, 0xFF245CC5);
                rounded(canvas, 2.5f, 7, 21.5f, 19.5f, 3);
                face(0xFF2871D0);
                line(canvas, 3, 9.5f, 21, 9.5f, 21, 12, 16, 14.5f, 8, 14.5f, 3, 12);
                face(GLINT);
                rounded(canvas, 10, 12.5f, 14, 15.5f, 1);
                break;
            case "settings":
                enamel(0xFF64C3FE, 0xFF2459BD);
                for (int index = 0; index < 8; index++) {
                    canvas.save();
                    canvas.rotate(index * 45f, 12, 12);
                    rounded(canvas, 10, 2, 14, 7, 1.25f);
                    canvas.restore();
                }
                canvas.drawCircle(12, 12, 8.2f, paint);
                face(EDGE);
                canvas.drawCircle(12, 12, 4.2f, paint);
                face(GLINT);
                canvas.drawCircle(12, 11.5f, 2.7f, paint);
                break;
            case "school":
            case "school-brand":
                enamel(0xFF6ED4FF, 0xFF2470D3);
                rounded(canvas, 5.5f, 9.5f, 18.5f, 19.8f, 3.7f);
                face(EDGE);
                line(canvas, 1, 9.3f, 12, 5, 23, 9.3f, 12, 14.6f);
                enamel(0xFFC6F0FF, 0xFF4BABF7);
                line(canvas, 1, 8.3f, 12, 3, 23, 8.3f, 12, 13.1f);
                detail(GLINT);
                line(canvas, 21, 10, 21, 15);
                face(0xFF60C8FF);
                canvas.drawCircle(21, 15.8f, 1.3f, paint);
                break;
            case "task":
            case "check":
                face(EDGE);
                rounded(canvas, 3, 3.5f, 21, 21.5f, 5);
                enamel(0xFF65CBFE, 0xFF2366CB);
                rounded(canvas, 3, 2.5f, 21, 20, 5);
                detail(0xFFF2FCFF);
                line(canvas, 7.5f, 11.3f, 10.6f, 14.3f, 16.4f, 8.5f);
                break;
            case "time":
                face(EDGE);
                canvas.drawCircle(12, 12.8f, 9.5f, paint);
                enamel(0xFF68CBFF, 0xFF2363C9);
                canvas.drawCircle(12, 11.8f, 9.5f, paint);
                face(0xFFE7F5FF);
                canvas.drawCircle(12, 11.8f, 6.5f, paint);
                detail(EDGE);
                line(canvas, 12, 7.5f, 12, 11.8f, 15.5f, 11.8f);
                break;
            case "bell":
            case "bell-alert":
                face(EDGE);
                rounded(canvas, 4, 15, 20, 18.8f, 1.8f);
                canvas.drawCircle(12, 19, 2, paint);
                enamel(0xFF78D0FF, 0xFF2363C9);
                rounded(canvas, 6.3f, 5, 17.7f, 17.5f, 5);
                rounded(canvas, 4, 14.5f, 20, 17.8f, 1.65f);
                if (symbol.equals("bell-alert")) {
                    face(0xFFFFCC77);
                    canvas.drawCircle(18, 5, 2.65f, paint);
                }
                break;
            case "progress":
                enamel(0xFF65C7FF, 0xFF246AD6);
                rounded(canvas, 3, 14, 7.5f, 21, 1.25f);
                rounded(canvas, 9.8f, 10.5f, 14.3f, 21, 1.25f);
                rounded(canvas, 16.5f, 6, 21, 21, 1.25f);
                detail(EDGE);
                line(canvas, 3, 10.5f, 9, 5.5f, 13, 6.8f, 20, 2.5f, 16, 2.5f);
                break;
            default:
                throw new IllegalArgumentException("Unknown dashboard icon: " + symbol);
        }
        paint.setShader(null);
    }

    private void enamel(int light, int dark) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFFFFFFFF);
        paint.setShader(new LinearGradient(3, 2, 20, 22, light, dark, Shader.TileMode.CLAMP));
    }

    private void face(int color) {
        paint.setShader(null);
        paint.setColor(color);
        paint.setStyle(Paint.Style.FILL);
    }

    private void detail(int color) {
        face(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.55f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    private void rounded(Canvas canvas, float left, float top, float right, float bottom, float radius) {
        canvas.drawRoundRect(left, top, right, bottom, radius, radius, paint);
    }

    private void box(Canvas canvas, float left, float top, float right, float bottom) {
        canvas.drawRoundRect(left, top, right, bottom, 2, 2, paint);
    }

    private void line(Canvas canvas, float... points) {
        Path path = new Path();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            path.lineTo(points[i], points[i + 1]);
        }
        canvas.drawPath(path, paint);
    }

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
        paint.setColorFilter(filter);
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    static final class HeaderBackdrop extends Drawable {
        private final Paint basePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ribbonPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint wavePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path broadWave = new Path();
        private final Path bottomWave = new Path();
        private int alpha = 255;

        HeaderBackdrop() {
            basePaint.setShader(new LinearGradient(0, 0, 0.8f, 1,
                    new int[]{0xFF183254, 0xFF245383, 0xFF3679AD},
                    new float[]{0, 0.63f, 1}, Shader.TileMode.CLAMP));
            ribbonPaint.setShader(new LinearGradient(0.4f, 0.9f, 1, 0.4f,
                    0x003E83C4, 0x446DB3F1, Shader.TileMode.CLAMP));
            wavePaint.setColor(0x30478FCE);

            broadWave.moveTo(0.30f, 1);
            broadWave.cubicTo(0.48f, 0.76f, 0.68f, 0.61f, 1, 0.15f);
            broadWave.lineTo(1, 1);
            broadWave.close();
            bottomWave.moveTo(0.18f, 1);
            bottomWave.cubicTo(0.56f, 0.95f, 0.77f, 0.59f, 1, 0.43f);
            bottomWave.lineTo(1, 1);
            bottomWave.close();
        }

        @Override public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            if (bounds.isEmpty() || alpha == 0) return;
            int checkpoint = canvas.save();
            if (alpha < 255) {
                canvas.saveLayerAlpha(bounds.left, bounds.top, bounds.right, bounds.bottom, alpha);
            }
            canvas.translate(bounds.left, bounds.top);
            canvas.scale(bounds.width(), bounds.height());
            canvas.drawRect(0, 0, 1, 1, basePaint);
            canvas.drawPath(broadWave, ribbonPaint);
            canvas.drawPath(bottomWave, wavePaint);
            canvas.restoreToCount(checkpoint);
        }

        @Override public void setAlpha(int alpha) {
            if (this.alpha != alpha) {
                this.alpha = alpha;
                invalidateSelf();
            }
        }

        @Override public int getAlpha() {
            return alpha;
        }

        @Override public void setColorFilter(ColorFilter filter) {
            basePaint.setColorFilter(filter);
            ribbonPaint.setColorFilter(filter);
            wavePaint.setColorFilter(filter);
            invalidateSelf();
        }

        @Override public int getOpacity() {
            return alpha == 255 ? PixelFormat.OPAQUE : PixelFormat.TRANSLUCENT;
        }
    }

    static final class Timeline extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int color;
        private final boolean before;
        private final boolean after;
        private final float density;

        private final int trackColor;

        Timeline(int color, int trackColor, boolean before, boolean after, float density) {
            this.trackColor = trackColor;
            this.color = color;
            this.before = before;
            this.after = after;
            this.density = density;
        }

        @Override public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            float x = bounds.exactCenterX();
            float y = bounds.exactCenterY();
            paint.setColor(trackColor);
            paint.setStrokeWidth(1.5f * density);
            if (before) canvas.drawLine(x, bounds.top, x, y, paint);
            if (after) canvas.drawLine(x, y, x, bounds.bottom, paint);
            paint.setColor(color);
            canvas.drawCircle(x, y, 4 * density, paint);
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    static final class Ring extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float density;

        private final int activeColor;
        private final int trackColor;

        Ring(float density, int activeColor, int trackColor) {
            this.activeColor = activeColor;
            this.trackColor = trackColor;
            this.density = density;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override public void draw(Canvas canvas) {
            Rect bounds = getBounds();
            float radius = Math.min(bounds.width(), bounds.height()) / 2f - 5 * density;
            if (radius <= 0) return;

            float x = bounds.exactCenterX();
            float y = bounds.exactCenterY();
            paint.setStrokeWidth(5 * density);
            paint.setColor(trackColor);
            canvas.drawCircle(x, y, radius, paint);
            if (getLevel() > 0) {
                paint.setColor(activeColor);
                canvas.drawArc(x - radius, y - radius, x + radius, y + radius,
                        -90, getLevel() * 0.036f, false, paint);
            }
        }

        @Override protected boolean onLevelChange(int level) {
            invalidateSelf();
            return true;
        }

        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
