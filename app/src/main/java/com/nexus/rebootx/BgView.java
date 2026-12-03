package com.nexus.rebootx;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.view.View;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.Locale;
import java.util.Random;

/**
 * NEXUS VOXEL ENGINE v1.1
 * Motor gráfico procedural em Canvas inspirado no mockup cyber-cartoon.
 * Céu vibrante, blocos flutuantes verdes, skyline, grade em perspectiva, partículas neon,
 * paralaxe por sensor e redução automática de efeitos em aparelhos limitados.
 * Cada perfil e parâmetro de Prefs altera o desenho de forma real.
 */
final class BgView extends View implements SensorEventListener {
    static final ArrayList<String> EVENTS = new ArrayList<>();
    private final Prefs p;
    private final Paint pt = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dens;
    private SensorManager sm;
    private boolean sensing;
    private float tx, tTarget, t;
    private long last, winStart;
    private int frames, slow;
    private float ema, fps;
    private boolean adapted;
    private final float[] fx = new float[120], fy = new float[120], fz = new float[120];
    private float[][] far, near, floaters;
    private int sw, sh;
    private Shader sky, sun, vig;
    private ColorMatrixColorFilter cf;
    private int cfKey = -1;
    private int lastScene = -1;

    BgView(Context c, Prefs prefs) {
        super(c);
        p = prefs;
        dens = c.getResources().getDisplayMetrics().density;
        Random r = new Random(42);
        for (int i = 0; i < fx.length; i++) {
            fx[i] = r.nextFloat();
            fy[i] = r.nextFloat();
            fz[i] = r.nextFloat();
        }
    }

    float fps() { return fps; }
    float frameMs() { return ema; }
    boolean adapted() { return adapted; }

    void refresh() {
        adapted = false;
        slow = 0;
        cfKey = -1;
        lastScene = -1;
        stopSensor();
        if (isAttachedToWindow()) startSensor();
        invalidate();
    }

    private static int a(int rgb, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (rgb & 0xFFFFFF);
    }

    private float[][] layer(long seed, float minW, float maxW, float minH, float maxH, int w) {
        Random r = new Random(seed);
        ArrayList<float[]> l = new ArrayList<>();
        float x = -80 * dens;
        while (x < w + 80 * dens) {
            float bw = (minW + r.nextFloat() * (maxW - minW)) * dens;
            float bh = (minH + r.nextFloat() * (maxH - minH));
            l.add(new float[]{x, bw, bh});
            x += bw + r.nextFloat() * 6 * dens;
        }
        return l.toArray(new float[0][]);
    }

    private float[][] makeFloaters(long seed, int count) {
        Random r = new Random(seed);
        float[][] f = new float[count][5]; // x, y, size, speed, hue
        for (int i = 0; i < count; i++) {
            f[i][0] = r.nextFloat();
            f[i][1] = r.nextFloat() * 0.7f;
            f[i][2] = 8 + r.nextFloat() * 28;
            f[i][3] = 0.15f + r.nextFloat() * 0.45f;
            f[i][4] = r.nextFloat();
        }
        return f;
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        sw = w;
        sh = h;
        if (w <= 0 || h <= 0) return;
        rebuildShaders();
        far = layer(3, 12, 32, h * 0.08f, h * 0.22f, w);
        near = layer(7, 18, 48, h * 0.12f, h * 0.32f, w);
        floaters = makeFloaters(19, 18);
    }

    private void rebuildShaders() {
        int scene = p.scene();
        float hor = sh * 0.58f;
        int[] skyColors;
        switch (scene) {
            case 1: // floresta
                skyColors = new int[]{0xFF1A8C5A, 0xFF2ECC71, 0xFF7CFC00};
                break;
            case 2: // noite
                skyColors = new int[]{0xFF0A0E2A, 0xFF1A1F4A, 0xFF2A3A6A};
                break;
            case 3: // futurista
                skyColors = new int[]{0xFF0D1B3A, 0xFF1A3A6A, 0xFF00D4FF};
                break;
            default: // cidade cyber (mockup)
                skyColors = new int[]{0xFF00A8FF, 0xFF00D4C8, 0xFF7CFF3A};
                break;
        }
        sky = new LinearGradient(0, 0, 0, hor, skyColors, new float[]{0, 0.55f, 1f}, Shader.TileMode.CLAMP);
        float R = sw * 0.22f;
        sun = new RadialGradient(sw * 0.5f, hor - R * 0.4f, R,
                new int[]{0xFFFFFFA0, 0xFF00E5FF, 0x0000E5FF}, new float[]{0, 0.4f, 1}, Shader.TileMode.CLAMP);
        vig = new RadialGradient(sw / 2f, sh / 2f, Math.max(sw, sh) * 0.8f,
                new int[]{0x00000000, 0xFF001A2A}, new float[]{0.4f, 1f}, Shader.TileMode.CLAMP);
        lastScene = scene;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (!p.gamer()) {
            c.drawColor(0xFF061422);
            return;
        }
        if (sw <= 0 || sh <= 0) return;
        if (lastScene != p.scene()) rebuildShaders();

        long now = System.nanoTime();
        float dt = 0;
        if (last != 0) {
            dt = (now - last) / 1e9f;
            float ms = dt * 1000f;
            if (ms < 250f) {
                ema = ema == 0 ? ms : ema * 0.92f + ms * 0.08f;
                if (ema > 36f && ++slow > 120 && !adapted && p.profile() != 4) {
                    adapted = true;
                    EVENTS.add(0, new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date())
                            + " quadro lento (" + (int) ema + " ms) → efeitos reduzidos");
                    while (EVENTS.size() > 8) EVENTS.remove(EVENTS.size() - 1);
                }
                if (ema <= 28f) slow = 0;
            }
        }
        last = now;
        frames++;
        if (winStart == 0) winStart = now;
        if (now - winStart >= 1_000_000_000L) {
            fps = frames * 1e9f / (now - winStart);
            frames = 0;
            winStart = now;
        }

        int glow = p.param(Prefs.GLOW);
        int sat = p.param(Prefs.SAT);
        int shadow = p.param(Prefs.SHADOW);
        int part = p.param(Prefs.PART);
        int spd = p.param(Prefs.SPEED);
        int par = p.param(Prefs.PARALLAX);
        int quality = p.quality();
        boolean still = p.reduceMotion();

        if (still) {
            par = 0;
            spd = Math.min(spd, 12);
        }
        if (adapted || quality == 0) {
            part = (int) (part * 0.4f);
            glow = (int) (glow * 0.55f);
        }

        float speed = (0.18f + spd / 55f) * (still ? 0.25f : 1f);
        t += dt * speed;
        tx += (tTarget - tx) * 0.11f;

        if (sat != cfKey) {
            ColorMatrix m = new ColorMatrix();
            m.setSaturation(0.4f + sat / 100f * 1.2f);
            cf = new ColorMatrixColorFilter(m);
            cfKey = sat;
        }
        pt.setColorFilter(cf);

        float hor = sh * 0.58f;
        float k = par / 100f;

        // Céu
        pt.setShader(sky);
        pt.setStyle(Paint.Style.FILL);
        c.drawRect(0, 0, sw, hor + 2, pt);
        pt.setShader(null);

        // Sol / orbe
        float R = sw * 0.20f;
        float cy = hor - R * 0.38f;
        c.save();
        c.translate(-tx * k * sw * 0.018f, 0);
        pt.setShader(sun);
        c.drawCircle(sw * 0.5f, cy, R, pt);
        pt.setShader(null);
        // anéis do sol
        pt.setStyle(Paint.Style.STROKE);
        pt.setStrokeWidth(dens * 1.5f);
        pt.setColor(a(0x00E5FF, 90));
        c.drawCircle(sw * 0.5f, cy, R * 1.15f, pt);
        pt.setStyle(Paint.Style.FILL);
        c.restore();

        // Blocos flutuantes (estilo mockup)
        if (floaters != null && quality > 0) {
            for (float[] f : floaters) {
                float x = f[0] * sw - tx * k * f[3] * sw * 0.06f;
                float y = (f[1] + (t * f[3] * 0.04f) % 1.2f) * hor * 0.85f;
                float sz = f[2] * dens * (0.7f + 0.3f * (quality / 2f));
                int base = (f[4] > 0.5f) ? 0x2ECC71 : 0x00E5FF;
                // sombra do bloco
                pt.setColor(a(0x000000, 60));
                c.drawRect(x + dens * 2, y + dens * 2, x + sz + dens * 2, y + sz + dens * 2, pt);
                // bloco principal
                pt.setColor(a(base, 180 + (int) (40 * f[4])));
                c.drawRect(x, y, x + sz, y + sz, pt);
                // highlight
                pt.setColor(a(0xFFFFFF, 90));
                c.drawRect(x, y, x + sz * 0.35f, y + dens * 2, pt);
                // borda neon
                if (glow > 30) {
                    pt.setStyle(Paint.Style.STROKE);
                    pt.setStrokeWidth(dens * 1.2f);
                    pt.setColor(a(0x7CFF00, (int) (glow * 0.7f)));
                    c.drawRect(x, y, x + sz, y + sz, pt);
                    pt.setStyle(Paint.Style.FILL);
                }
            }
        }

        // Skyline longe
        drawLayer(c, far, hor, 0xFF0A5A7A, -tx * k * sw * 0.022f, false, 0);
        // Skyline perto
        drawLayer(c, near, hor, 0xFF063A52, -tx * k * sw * 0.048f, true, glow);

        // Chão
        pt.setColor(0xFF031A28);
        c.drawRect(0, hor, sw, sh, pt);

        // Grade em perspectiva (estilo cyber)
        float vpx = sw * 0.5f - tx * k * sw * 0.07f;
        pt.setStyle(Paint.Style.STROKE);
        int passes = (quality >= 2 && !adapted) ? 2 : 1;
        for (int pass = 0; pass < passes; pass++) {
            pt.setStrokeWidth(pass == 0 && passes > 1 ? dens * 3.5f : dens * 1.1f);
            int al = pass == 0 && passes > 1 ? (int) (glow * 0.85f) : 160;
            pt.setColor(a(0x00E5FF, al));
            for (int i = -10; i <= 10; i++) {
                c.drawLine(vpx, hor, vpx + i * sw * 0.26f, sh, pt);
            }
            float off = t % 1f;
            for (int j = 0; j < 14; j++) {
                float z = (j + off) / 14f;
                float y = hor + (sh - hor) * z * z;
                pt.setColor(a(0x7CFF00, (int) ((pass == 0 ? glow * 0.7f : 180) * (0.2f + z * 0.8f))));
                c.drawLine(0, y, sw, y, pt);
            }
        }
        // linha do horizonte
        pt.setColor(a(0x00E5FF, 220));
        pt.setStrokeWidth(dens * 2f);
        c.drawLine(0, hor, sw, hor, pt);

        // Partículas
        pt.setStyle(Paint.Style.FILL);
        int n = (int) (fx.length * part / 100f * (adapted ? 0.45f : 1f));
        for (int i = 0; i < n; i++) {
            float z = fz[i];
            float y = ((fy[i] - t * (0.018f + 0.055f * z)) % 1f + 1f) % 1f;
            float x = fx[i] * sw - tx * k * z * sw * 0.07f;
            float sz = (1.2f + 3.2f * z) * dens;
            int col = (i % 3 == 0) ? 0x7CFF00 : ((i % 3 == 1) ? 0x00E5FF : 0xFFFFFF);
            pt.setColor(a(col, 50 + (int) (160 * z)));
            c.drawRect(x, y * sh, x + sz, y * sh + sz, pt);
        }

        // Vinheta
        if (shadow > 5) {
            pt.setShader(vig);
            pt.setColor(0xFF000000);
            pt.setAlpha((int) (shadow * 1.9f));
            c.drawRect(0, 0, sw, sh, pt);
            pt.setShader(null);
        }
        pt.setColorFilter(null);

        if (isShown()) postInvalidateOnAnimation();
    }

    private void drawLayer(Canvas c, float[][] l, float hor, int col, float dx, boolean neonEdge, int glow) {
        if (l == null) return;
        c.save();
        c.translate(dx, 0);
        pt.setStyle(Paint.Style.FILL);
        pt.setColor(col);
        for (float[] b : l) {
            c.drawRect(b[0], hor - b[2], b[0] + b[1], hor, pt);
        }
        if (neonEdge) {
            pt.setStyle(Paint.Style.STROKE);
            pt.setStrokeWidth(dens * 1.1f);
            pt.setColor(a(0x7CFF00, 140));
            for (float[] b : l) {
                c.drawLine(b[0], hor - b[2], b[0] + b[1], hor - b[2], pt);
            }
            pt.setStyle(Paint.Style.FILL);
            if (glow > 25) {
                for (int i = 0; i < l.length; i++) {
                    float[] b = l[i];
                    int cols = Math.max(1, (int) (b[1] / (8 * dens)));
                    int rows = Math.max(1, (int) (b[2] / (11 * dens)));
                    for (int cx = 0; cx < cols; cx++) {
                        for (int ry = 0; ry < rows; ry++) {
                            int h = i * 37 + cx * 19 + ry * 13;
                            if ((h + (int) (t * 2.2f)) % 6 != 0) continue;
                            float wx = b[0] + cx * 8 * dens + dens;
                            float wy = hor - b[2] + ry * 11 * dens + dens;
                            pt.setColor(a((h & 1) == 0 ? 0x00E5FF : 0x7CFF00, 150 + (glow / 4)));
                            c.drawRect(wx, wy, wx + 4 * dens, wy + 3 * dens, pt);
                        }
                    }
                }
            }
        }
        c.restore();
    }

    private void startSensor() {
        if (sensing) return;
        try {
            sm = (SensorManager) getContext().getSystemService(Context.SENSOR_SERVICE);
            if (sm == null) return;
            Sensor s = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
            if (s != null) {
                sm.registerListener(this, s, SensorManager.SENSOR_DELAY_GAME);
                sensing = true;
            }
        } catch (Exception ignored) {}
    }

    private void stopSensor() {
        if (!sensing || sm == null) return;
        try {
            sm.unregisterListener(this);
        } catch (Exception ignored) {}
        sensing = false;
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        if (e.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            tTarget = Math.max(-1.2f, Math.min(1.2f, -e.values[0] / 7f));
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {}

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startSensor();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopSensor();
        super.onDetachedFromWindow();
    }
}
