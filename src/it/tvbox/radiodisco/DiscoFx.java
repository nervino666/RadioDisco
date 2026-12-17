package it.tvbox.radiodisco;

import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.Random;

/**
 * Dieci effetti "da discoteca" originali per la striscia in basso della pagina Radio,
 * tutti guidati dalla musica (livelli per banda, energia, battito, forma d'onda).
 */
final class DiscoFx {

    static final String[] NAMES = {
            "Pista da ballo", "Laser", "Fari", "Specchio neon", "Scintille",
            "Onde d'urto", "Plasma", "Velocità luce", "Oscilloscopio", "Insegna DISCO", "Scritta personalizzata"};

    /** Testo della "Scritta personalizzata" (lo sceglie l'utente). */
    private String customText = "LITE DISCO";
    private float marquee;      // scorrimento quando la scritta non ci sta

    void setCustomText(String s) {
        customText = s == null || s.trim().isEmpty() ? "LITE DISCO" : s.trim();
        marquee = 0;
    }

    private final MusicAnalyzer a;
    private final float u;
    private final Random rnd = new Random();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF();
    private final float[] hsv = new float[3];
    private int lastBeat;
    private float beatFlash;    // 1 al battito, poi scende
    private int beatCount;
    private long lastFrame;
    private float dt = 0.016f;

    // Scintille / onde d'urto / stelle.
    private final float[][] sparks = new float[500][]; // x, y, vx, vy, vita, tinta
    private final float[][] rings = new float[40][];   // x, y, raggio, alfa, tinta
    private final float[][] stars = new float[260][];  // x, y, z
    // Plasma.
    private static final int PW = 192, PH = 24;
    private final Bitmap plasmaBmp = Bitmap.createBitmap(PW, PH, Bitmap.Config.ARGB_8888);
    private final int[] plasmaPx = new int[PW * PH];
    private final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect plasmaSrc = new Rect(0, 0, PW, PH);

    DiscoFx(MusicAnalyzer analyzer, float dp) {
        a = analyzer;
        u = dp;
        glow.setStyle(Paint.Style.STROKE);
        glow.setStrokeCap(Paint.Cap.ROUND);
        glow.setStrokeJoin(Paint.Join.ROUND);
        glow.setMaskFilter(new BlurMaskFilter(7 * dp, BlurMaskFilter.Blur.NORMAL));
        for (int i = 0; i < stars.length; i++) stars[i] = newStar(true);
    }

    /** Disegna l'effetto n. Ritorna true se c'è ancora qualcosa in movimento. */
    boolean draw(int n, Canvas c, int w, int h) {
        long now = System.nanoTime();
        dt = lastFrame == 0 ? 0.016f : Math.min(0.05f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        if (a.beats != lastBeat) { lastBeat = a.beats; beatFlash = 1f; beatCount++; onBeat(n, w, h); }
        else beatFlash = Math.max(0, beatFlash - dt * 3.5f);

        switch (n) {
            case 0: floor(c, w, h); break;
            case 1: lasers(c, w, h); break;
            case 2: spots(c, w, h); break;
            case 3: mirror(c, w, h); break;
            case 4: return sparks(c, w, h) || a.active();
            case 5: return rings(c, w, h) || a.active();
            case 6: plasma(c, w, h); break;
            case 7: warp(c, w, h); break;
            case 8: scope(c, w, h); break;
            case 9: neon(c, w, h); break;
            default: customText(c, w, h);
        }
        return a.active() || beatFlash > 0;
    }

    private void onBeat(int n, int w, int h) {
        if (n == 4) for (int k = 0; k < 70; k++) spawnSpark(rnd.nextFloat() * w, h, 1.3f);
        if (n == 5) {
            int count = 1 + rnd.nextInt(2);
            for (int k = 0; k < count; k++) addRing(rnd.nextFloat() * w, h * (0.3f + rnd.nextFloat() * 0.4f));
        }
    }

    private int hue(float deg, float sat, float val) {
        hsv[0] = ((deg % 360) + 360) % 360;
        hsv[1] = sat;
        hsv[2] = Math.max(0, Math.min(1, val));
        return Color.HSVToColor(hsv);
    }

    private float band(float x01) {
        int b = Math.min(MusicAnalyzer.BANDS - 1, (int) (x01 * MusicAnalyzer.BANDS));
        return a.level[b];
    }

    // 1. Pista da ballo: mattonelle colorate che si accendono con le frequenze.
    private void floor(Canvas c, int w, int h) {
        int cols = 20, rows = 3;
        float gap = 5 * u, tw = (w - gap * (cols - 1)) / cols, th = (h - gap * (rows - 1)) / rows;
        int shift = beatCount * 47;
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < cols; col++) {
                float lv = band(Math.abs(col - cols / 2f + 0.5f) / (cols / 2f));
                float need = (rows - row) / (float) (rows + 1); // la fila bassa si accende prima
                boolean on = lv > need * 0.7f || (beatFlash > 0.6f && ((col + row + beatCount) % 3 == 0));
                int col0 = hue(col * 18 + row * 40 + shift, 0.85f, on ? 0.95f : 0.18f);
                r.set(col * (tw + gap), row * (th + gap), col * (tw + gap) + tw, row * (th + gap) + th);
                p.setColor(col0);
                p.setAlpha(on ? 235 : 90);
                c.drawRoundRect(r, 6 * u, 6 * u, p);
                if (on) {
                    p.setColor(0x55FFFFFF);
                    r.inset(tw * 0.3f, th * 0.3f);
                    c.drawRoundRect(r, 4 * u, 4 * u, p);
                }
            }
        }
    }

    // 2. Laser: fasci colorati che partono dal basso e oscillano a ritmo.
    private void lasers(Canvas c, int w, int h) {
        float t = a.time;
        float[] ox = {w * 0.08f, w * 0.5f, w * 0.92f};
        int beams = 7;
        for (int o = 0; o < ox.length; o++) {
            for (int i = 0; i < beams; i++) {
                float lv = band((o * beams + i) / (float) (ox.length * beams));
                float ang = (float) (Math.sin(t * (0.8f + o * 0.3f) + i * 0.7f) * 1.25f);
                if (o == 0) ang = Math.abs(ang) * 0.9f + 0.1f;      // sinistra: verso destra
                if (o == 2) ang = -(Math.abs(ang) * 0.9f + 0.1f);   // destra: verso sinistra
                float len = h * 6;
                float x2 = ox[o] + (float) Math.sin(ang) * len, y2 = h - (float) Math.cos(ang) * len;
                int col = hue(t * 40 + o * 120 + i * 12, 1f, 1f);
                int alpha = (int) (60 + 195 * Math.min(1f, lv * 1.3f + beatFlash * 0.4f));
                glow.setColor(col);
                glow.setAlpha(alpha / 2);
                glow.setStrokeWidth((4 + 6 * beatFlash) * u);
                c.drawLine(ox[o], h, x2, y2, glow);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.6f * u);
                p.setColor(col);
                p.setAlpha(alpha);
                c.drawLine(ox[o], h, x2, y2, p);
                p.setStyle(Paint.Style.FILL);
            }
        }
    }

    // 3. Fari: coni di luce che si muovono, più luminosi sui bassi.
    private void spots(Canvas c, int w, int h) {
        float t = a.time;
        int n = 6;
        for (int i = 0; i < n; i++) {
            float x = w * (i + 0.5f) / n;
            float ang = (float) Math.sin(t * 0.9f + i * 1.3f) * 0.6f;
            float top = -h * 0.2f, spread = h * 0.55f;
            float tx = x + (float) Math.tan(ang) * h;
            int col = hue(i * 60 + t * 25 + beatCount * 30, 0.8f, 1f);
            float inten = Math.min(1f, 0.25f + a.bass * 0.9f + beatFlash * 0.4f);
            path.reset();
            path.moveTo(x - 6 * u, h);
            path.lineTo(tx - spread, top);
            path.lineTo(tx + spread, top);
            path.lineTo(x + 6 * u, h);
            path.close();
            p.setShader(new LinearGradient(x, h, tx, top, (col & 0x00FFFFFF) | ((int) (inten * 200) << 24),
                    col & 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawPath(path, p);
            p.setShader(null);
            p.setColor(0xFFFFFFFF);
            p.setAlpha((int) (inten * 255));
            c.drawCircle(x, h - 3 * u, 7 * u, p);
        }
    }

    // 4. Specchio neon: barre arcobaleno che si allungano sopra e sotto la linea centrale.
    private void mirror(Canvas c, int w, int h) {
        int n = MusicAnalyzer.BANDS * 2;
        float bw = w / (float) n, mid = h / 2f;
        for (int i = 0; i < n; i++) {
            int b = i < n / 2 ? n / 2 - 1 - i : i - n / 2; // bassi al centro
            float v = a.level[b] * mid * 0.95f + 1.5f * u;
            int col = hue(i * (360f / n) + a.time * 60, 0.9f, 1f);
            p.setColor(col);
            r.set(i * bw + bw * 0.15f, mid - v, (i + 1) * bw - bw * 0.15f, mid + v);
            c.drawRoundRect(r, bw * 0.3f, bw * 0.3f, p);
            p.setColor(0x66FFFFFF);
            c.drawRect(i * bw + bw * 0.15f, mid - 1, (i + 1) * bw - bw * 0.15f, mid + 1, p);
        }
    }

    // 5. Scintille: fontane di particelle colorate a ogni battito.
    private void spawnSpark(float x, float y, float power) {
        for (int i = 0; i < sparks.length; i++) {
            if (sparks[i] == null || sparks[i][4] <= 0) {
                float ang = (float) ((rnd.nextFloat() - 0.5f) * 1.1f);
                float sp = (120 + rnd.nextFloat() * 260) * u * power;
                sparks[i] = new float[]{x, y, (float) Math.sin(ang) * sp, -(float) Math.cos(ang) * sp,
                        0.8f + rnd.nextFloat() * 0.9f, rnd.nextFloat() * 360};
                return;
            }
        }
    }

    private boolean sparks(Canvas c, int w, int h) {
        if (a.isRunning()) {
            int cont = (int) (a.energy * 10);
            for (int k = 0; k < cont; k++) spawnSpark(rnd.nextFloat() * w, h, 0.7f + a.energy);
        }
        boolean any = false;
        for (float[] s : sparks) {
            if (s == null || s[4] <= 0) continue;
            any = true;
            s[0] += s[2] * dt;
            s[1] += s[3] * dt;
            s[3] += 420 * u * dt; // gravità
            s[4] -= dt;
            int col = hue(s[5], 0.7f, 1f);
            p.setColor(col);
            p.setAlpha((int) (Math.min(1f, s[4]) * 255));
            c.drawCircle(s[0], s[1], 2.4f * u, p);
            p.setAlpha((int) (Math.min(1f, s[4]) * 70));
            c.drawCircle(s[0], s[1], 6 * u, p);
        }
        return any;
    }

    // 6. Onde d'urto: anelli neon che si allargano dai battiti.
    private void addRing(float x, float y) {
        for (int i = 0; i < rings.length; i++) {
            if (rings[i] == null || rings[i][3] <= 0) {
                rings[i] = new float[]{x, y, 4 * u, 1f, rnd.nextFloat() * 360};
                return;
            }
        }
    }

    private boolean rings(Canvas c, int w, int h) {
        if (a.isRunning() && rnd.nextFloat() < a.energy * 0.15f) addRing(rnd.nextFloat() * w, h * rnd.nextFloat());
        boolean any = false;
        for (float[] g : rings) {
            if (g == null || g[3] <= 0) continue;
            any = true;
            g[2] += (140 + 260 * a.energy) * u * dt;
            g[3] -= dt * 0.7f;
            int col = hue(g[4], 0.9f, 1f);
            glow.setColor(col);
            glow.setAlpha((int) (Math.max(0, g[3]) * 160));
            glow.setStrokeWidth(8 * u);
            c.drawCircle(g[0], g[1], g[2], glow);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * u);
            p.setColor(col);
            p.setAlpha((int) (Math.max(0, g[3]) * 255));
            c.drawCircle(g[0], g[1], g[2], p);
            p.setStyle(Paint.Style.FILL);
        }
        return any;
    }

    // 7. Plasma: colori psichedelici che ondeggiano, più veloci e accesi con la musica.
    private void plasma(Canvas c, int w, int h) {
        float t = a.time * (0.6f + a.energy * 2.5f);
        float bright = 0.25f + Math.min(0.75f, a.energy * 1.4f + beatFlash * 0.3f);
        for (int y = 0; y < PH; y++) {
            for (int x = 0; x < PW; x++) {
                double v = Math.sin(x * 0.07 + t) + Math.sin(y * 0.35 + t * 1.3)
                        + Math.sin((x * 0.05 + y * 0.2) + t * 0.7)
                        + Math.sin(Math.sqrt((x - PW / 2.0) * (x - PW / 2.0) * 0.01 + (y - PH / 2.0) * (y - PH / 2.0)) * 0.9 - t);
                plasmaPx[y * PW + x] = hue((float) (v * 60 + a.time * 30), 0.85f, bright);
            }
        }
        plasmaBmp.setPixels(plasmaPx, 0, PW, 0, 0, PW, PH);
        r.set(0, 0, w, h);
        c.drawBitmap(plasmaBmp, plasmaSrc, r, bmpPaint);
    }

    // 8. Velocità luce: stelle che sfrecciano verso di te, più veloci con la musica.
    private float[] newStar(boolean anyZ) {
        return new float[]{(rnd.nextFloat() - 0.5f) * 2, (rnd.nextFloat() - 0.5f) * 2, anyZ ? rnd.nextFloat() : 1f};
    }

    private void warp(Canvas c, int w, int h) {
        float speed = 0.15f + a.energy * 1.6f + beatFlash * 0.8f;
        float cx = w / 2f, cy = h / 2f, scale = w * 0.5f;
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < stars.length; i++) {
            float[] s = stars[i];
            float z0 = s[2];
            s[2] -= speed * dt;
            if (s[2] <= 0.02f) { stars[i] = newStar(false); continue; }
            float x0 = cx + s[0] / z0 * scale * 0.12f, y0 = cy + s[1] / z0 * h * 0.12f;
            float x1 = cx + s[0] / s[2] * scale * 0.12f, y1 = cy + s[1] / s[2] * h * 0.12f;
            if (x1 < 0 || x1 > w || y1 < 0 || y1 > h) { stars[i] = newStar(false); continue; }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth((1 - s[2]) * 3 * u + 0.5f * u);
            p.setColor(hue(i * 7 + a.time * 20, 0.35f, 1f));
            p.setAlpha((int) ((1 - s[2]) * 255));
            c.drawLine(x0, y0, x1, y1, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    // 9. Oscilloscopio: la forma d'onda della musica, luminosa e sdoppiata.
    private void scope(Canvas c, int w, int h) {
        float[] wv = a.wave;
        int n = wv.length;
        for (int layer = 0; layer < 2; layer++) {
            path.reset();
            for (int i = 0; i < n; i++) {
                float x = i * w / (float) (n - 1);
                float y = h / 2f + wv[i] * h * 0.45f * (layer == 0 ? 1f : -0.6f);
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            int col = layer == 0 ? hue(a.time * 50, 0.8f, 1f) : hue(a.time * 50 + 180, 0.8f, 1f);
            glow.setColor(col);
            glow.setAlpha(150);
            glow.setStrokeWidth((6 + 8 * beatFlash) * u);
            c.drawPath(path, glow);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2 * u);
            p.setColor(col);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
        }
    }

    // 11. Scritta personalizzata: le lettere saltano a tempo, cambiano colore al battito
    //     e, se il testo è lungo, scorre come un'insegna luminosa.
    private void customText(Canvas c, int w, int h) {
        String text = customText;
        p.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        // Grande quanto basta per riempire la striscia, ma non più alta del 62%.
        float size = h * 0.62f;
        p.setTextSize(size);
        float spacing = 1.08f;
        float natural = p.measureText(text) * spacing;
        float minSize = h * 0.42f;
        if (natural > w * 0.94f) {
            size = Math.max(minSize, size * w * 0.94f / natural);
            p.setTextSize(size);
            natural = p.measureText(text) * spacing;
        }
        p.setTextAlign(Paint.Align.CENTER);
        glow.setTypeface(p.getTypeface());
        glow.setTextSize(size);
        glow.setTextAlign(Paint.Align.CENTER);

        float x0;
        boolean scroll = natural > w * 0.96f;
        if (scroll) {
            // Scorre da destra a sinistra; la velocità aumenta con la musica.
            marquee += dt * (90 + a.energy * 160) * u;
            float loop = natural + w * 0.3f;
            if (marquee > loop) marquee -= loop;
            x0 = w - marquee;
        } else {
            x0 = (w - natural) / 2f;
        }
        float base = h * 0.5f + size * 0.36f;
        int n = text.length();
        for (int pass = 0; pass < (scroll ? 2 : 1); pass++) {
            float x = x0 + pass * (natural + w * 0.3f);
            int letter = 0;
            for (int i = 0; i < n; i++) {
                String ch = text.substring(i, i + 1);
                float cw = p.measureText(ch) * spacing;
                float cxL = x + cw / 2f;
                x += cw;
                if (ch.equals(" ")) continue;
                if (cxL < -cw || cxL > w + cw) { letter++; continue; }
                float lv = band((letter % 12) / 12f * 0.85f);
                // Salto: ogni lettera sobbalza con la sua banda e tutte insieme sul battito.
                float jump = (lv * 0.22f + beatFlash * 0.12f) * h;
                float wave = (float) Math.sin(a.time * 6 + letter * 0.7f) * h * 0.03f * (0.3f + a.energy);
                float y = base - jump + wave;
                float scale = 1f + lv * 0.18f + beatFlash * 0.08f;
                float inten = Math.min(1f, 0.3f + lv * 1.1f + beatFlash * 0.35f);
                int col = hue(letter * 33 + beatCount * 50 + a.time * 30, 0.85f, 1f);
                c.save();
                c.scale(scale, scale, cxL, y - size * 0.35f);
                glow.setStyle(Paint.Style.FILL_AND_STROKE);
                glow.setStrokeWidth(7 * u);
                glow.setColor(col);
                glow.setAlpha((int) (inten * 210));
                c.drawText(ch, cxL, y, glow);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(3 * u);
                p.setColor(col);
                p.setAlpha((int) (110 + inten * 145));
                c.drawText(ch, cxL, y, p);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFFFFFFFF);
                p.setAlpha((int) (40 + inten * inten * 150));
                c.drawText(ch, cxL, y, p);
                c.restore();
                letter++;
            }
        }
        glow.setStyle(Paint.Style.STROKE);
        p.setTextAlign(Paint.Align.LEFT);
    }

    // 10. Insegna DISCO: lettere al neon che si accendono con le frequenze.
    private void neon(Canvas c, int w, int h) {
        String word = "DISCO";
        p.setTypeface(Typeface.create("sans-serif-black", Typeface.BOLD));
        p.setTextSize(h * 0.72f);
        p.setTextAlign(Paint.Align.CENTER);
        glow.setTypeface(p.getTypeface());
        glow.setTextSize(p.getTextSize());
        glow.setTextAlign(Paint.Align.CENTER);
        float total = p.measureText(word) * 1.15f;
        float x0 = (w - total) / 2f;
        float base = h * 0.78f;
        for (int i = 0; i < word.length(); i++) {
            float lv = band(i / (float) word.length() * 0.8f);
            boolean flicker = rnd.nextFloat() < 0.03f;
            float inten = flicker ? 0.15f : Math.min(1f, 0.2f + lv * 1.2f + beatFlash * 0.3f);
            int col = hue(i * 72 + beatCount * 40, 0.85f, 1f);
            float cw = p.measureText(word.substring(i, i + 1)) * 1.15f;
            float x = x0 + cw / 2f;
            String ch = word.substring(i, i + 1);
            glow.setStyle(Paint.Style.FILL_AND_STROKE);
            glow.setStrokeWidth(6 * u);
            glow.setColor(col);
            glow.setAlpha((int) (inten * 200));
            c.drawText(ch, x, base, glow);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3 * u);
            p.setColor(col);
            p.setAlpha((int) (80 + inten * 175));
            c.drawText(ch, x, base, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(0xFFFFFFFF);
            p.setAlpha((int) (inten * inten * 120));
            c.drawText(ch, x, base, p);
            x0 += cw;
        }
        glow.setStyle(Paint.Style.STROKE);
        p.setTextAlign(Paint.Align.LEFT);
    }
}
