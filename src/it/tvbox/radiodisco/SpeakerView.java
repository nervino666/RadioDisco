package it.tvbox.radiodisco;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.TypedValue;
import android.view.View;

/**
 * Cassa acustica disegnata, in quattro modelli. Il cono "pompa" con i bassi e ha un alone colorato a
 * ogni battito; con la musica forte tutta la cassa trema. Quanto si muove lo decide setStrength.
 */
final class SpeakerView extends View {

    static final int STUDIO = 0, CLUB = 1, VINTAGE = 2, NEON = 3, LINE_ARRAY = 4, REFLEX = 5, HORN = 6,
            BOOKSHELF = 7, GRILL = 8;
    static final String[] TYPES = {"Monitor da studio", "Cassa da club", "Vintage in legno", "Neon LED",
            "Line array da concerto", "Bass reflex", "Tromba da discoteca", "Da scaffale (bianca)",
            "Hi-Fi anni 70 con tela"};
    static final String[] STRENGTH_NAMES = {"Leggero", "Normale", "Forte", "Massimo"};
    static final float[] STRENGTHS = {0.5f, 1f, 1.8f, 2.8f};

    /** Movimento dei coni da 0 a 100 (cursore) → intensità 0,2…3. */
    static float strengthFromPct(int pct) { return 0.2f + Math.max(0, Math.min(100, pct)) / 100f * 2.8f; }
    /** Vecchia scelta (Leggero…Massimo) → percentuale del cursore. */
    static int pctFromLevel(int level) {
        float s = STRENGTHS[Math.max(0, Math.min(STRENGTHS.length - 1, level))];
        return Math.round((s - 0.2f) / 2.8f * 100f);
    }

    private final MusicAnalyzer a;
    private final float u;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final Path path = new Path();
    private int accent = 0xFFFF4081;
    private int type = STUDIO;
    private float strength = 1f;
    private float pump;      // spinta del cono (0..1), segue i bassi
    private float glow;      // alone del battito, si spegne da solo
    private int lastBeat;
    private long lastFrame;
    private final java.util.Random rnd = new java.util.Random();

    SpeakerView(Context c, MusicAnalyzer analyzer) {
        super(c);
        a = analyzer;
        u = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 1, c.getResources().getDisplayMetrics());
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setAccent(int color) { accent = color; invalidate(); }
    void setType(int t) { type = Math.max(0, Math.min(TYPES.length - 1, t)); invalidate(); }
    void setStrength(float s) { strength = s; }

    void kick() { lastFrame = 0; invalidate(); }

    @Override
    protected void onDraw(Canvas c) {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 0.016f : Math.min(0.05f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        a.tick();
        boolean on = a.isRunning();

        // Il cono va avanti veloce con i bassi e torna indietro più lento.
        float target = on ? Math.min(1f, a.bass * 1.3f) : 0f;
        pump += (target - pump) * Math.min(1f, dt * (target > pump ? 30f : 9f));
        if (on && a.beats != lastBeat) { lastBeat = a.beats; glow = 1f; }
        glow = Math.max(0f, glow - dt * 3.5f);

        int w = getWidth(), h = getHeight();
        float shake = on ? (a.energy * 1.6f + pump * 1.2f) * u * strength : 0f;
        float push = Math.min(1f, pump * strength); // spinta già moltiplicata per l'intensità scelta
        c.save();
        c.translate((rnd.nextFloat() - 0.5f) * shake, (rnd.nextFloat() - 0.5f) * shake);
        float m = 4 * u;
        box.set(m, m, w - m, h - m);
        float cx = w / 2f;
        if (type == BOOKSHELF) {
            // Cassetta piccola appoggiata su un piedistallo.
            float bh = box.height() * 0.62f;
            float leg = box.top + bh + 4 * u;
            p.setColor(0xFF2A2A2E);
            c.drawRect(cx - box.width() * 0.08f, leg, cx + box.width() * 0.08f, box.bottom - 6 * u, p);
            c.drawRoundRect(new RectF(cx - box.width() * 0.35f, box.bottom - 8 * u, cx + box.width() * 0.35f, box.bottom), 3 * u, 3 * u, p);
            box.set(box.left + box.width() * 0.08f, box.top + box.height() * 0.06f,
                    box.right - box.width() * 0.08f, box.top + bh);
        }
        drawCabinet(c);
        if (type == LINE_ARRAY) {
            // Quattro moduli impilati, ognuno con due piccoli woofer e la fessura della tromba in mezzo.
            float mh = box.height() / 4f;
            for (int i = 0; i < 4; i++) {
                float t = box.top + i * mh;
                p.setColor(0x55000000);
                c.drawRect(box.left + 2 * u, t + mh - 1.5f * u, box.right - 2 * u, t + mh, p);
                float r = Math.min(box.width() * 0.17f, mh * 0.36f);
                float my = t + mh / 2f;
                drawDriver(c, box.left + box.width() * 0.24f, my, r, push, glow);
                drawDriver(c, box.right - box.width() * 0.24f, my, r, push, glow);
                p.setColor(0xFF050506);
                c.drawRect(cx - box.width() * 0.05f, t + mh * 0.18f, cx + box.width() * 0.05f, t + mh * 0.82f, p);
                p.setColor((accent & 0x00FFFFFF) | ((int) (60 + glow * 170) << 24));
                c.drawRect(cx - u, t + mh * 0.2f, cx + u, t + mh * 0.8f, p);
            }
        } else if (type == REFLEX) {
            // Tweeter piccolo, woofer grande e il condotto reflex largo in basso che "soffia" coi bassi.
            float tr = Math.min(box.width() * 0.13f, box.height() * 0.08f);
            float ty = box.top + tr + 8 * u;
            drawDriver(c, cx, ty, tr, push * 0.4f, glow * 0.6f);
            float portH = box.height() * 0.13f;
            float wTop = ty + tr + 6 * u, wBot = box.bottom - portH - 12 * u;
            float wr = Math.min(box.width() * 0.44f, (wBot - wTop) * 0.5f);
            drawDriver(c, cx, (wTop + wBot) / 2f, wr, push, glow);
            RectF port = new RectF(box.left + box.width() * 0.16f, box.bottom - portH - 6 * u,
                    box.right - box.width() * 0.16f, box.bottom - 6 * u);
            p.setColor(0xFF020203);
            c.drawRoundRect(port, portH / 2f, portH / 2f, p);
            p.setShader(new RadialGradient(port.centerX(), port.centerY(), port.width() * 0.6f,
                    (accent & 0x00FFFFFF) | ((int) (push * 120 + glow * 80) << 24), accent & 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawRoundRect(port, portH / 2f, portH / 2f, p);
            p.setShader(null);
        } else if (type == HORN) {
            // Grande tromba quadrata in alto (si illumina dentro a ogni battito) e woofer sotto.
            float hh = box.height() * 0.42f;
            RectF mouth = new RectF(box.left + 5 * u, box.top + 5 * u, box.right - 5 * u, box.top + hh);
            p.setShader(new LinearGradient(0, mouth.top, 0, mouth.bottom, 0xFF2E2E34, 0xFF08080A, Shader.TileMode.CLAMP));
            c.drawRect(mouth, p);
            p.setShader(null);
            float tw = mouth.width() * 0.16f, th = mouth.height() * 0.16f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.2f * u);
            p.setColor(0x55FFFFFF);
            for (int i = 1; i <= 4; i++) {
                float k = i / 5f;
                c.drawRect(mouth.left + (mouth.width() - tw) / 2f * k, mouth.top + (mouth.height() - th) / 2f * k,
                        mouth.right - (mouth.width() - tw) / 2f * k, mouth.bottom - (mouth.height() - th) / 2f * k, p);
            }
            p.setStyle(Paint.Style.FILL);
            p.setColor((accent & 0x00FFFFFF) | ((int) (90 + glow * 165) << 24));
            c.drawRect(mouth.centerX() - tw / 2f, mouth.centerY() - th / 2f, mouth.centerX() + tw / 2f, mouth.centerY() + th / 2f, p);
            float top = mouth.bottom + 6 * u;
            float wr = Math.min(box.width() * 0.44f, (box.bottom - top) * 0.46f);
            drawDriver(c, cx, top + (box.bottom - top) / 2f, wr, push, glow);
        } else if (type == GRILL) {
            // Tela davanti agli altoparlanti: si vede la trama, che si gonfia e si illumina con i bassi.
            RectF g = new RectF(box.left + 7 * u, box.top + 7 * u, box.right - 7 * u, box.bottom - 16 * u);
            p.setColor(0xFF2B2622);
            c.drawRect(g, p);
            float bulge = push * 0.5f + glow * 0.5f;
            p.setShader(new RadialGradient(g.centerX(), g.top + g.height() * 0.6f, g.width() * 0.75f,
                    (accent & 0x00FFFFFF) | ((int) (bulge * 110) << 24), accent & 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawRect(g, p);
            p.setShader(null);
            p.setStrokeWidth(Math.max(1f, 0.6f * u));
            p.setColor(0x22FFFFFF);
            for (float y = g.top + 2 * u; y < g.bottom; y += 3 * u) c.drawLine(g.left, y, g.right, y, p);
            p.setColor(0x18000000);
            for (float x = g.left + 2 * u; x < g.right; x += 3 * u) c.drawLine(x, g.top, x, g.bottom, p);
            // Targhetta.
            p.setColor(0xFFD4B36A);
            c.drawRoundRect(new RectF(cx - box.width() * 0.16f, box.bottom - 12 * u, cx + box.width() * 0.16f, box.bottom - 7 * u), u, u, p);
        } else if (type == CLUB) {
            // Tromba in alto e due woofer uno sopra l'altro.
            float hornH = box.height() * 0.16f;
            drawHorn(c, cx, box.top + 6 * u, box.width() * 0.62f, hornH);
            float top = box.top + hornH + 12 * u;
            float each = (box.bottom - top) / 2f;
            float r = Math.min(box.width() * 0.4f, each * 0.44f);
            drawDriver(c, cx, top + each / 2f, r, push, glow);
            drawDriver(c, cx, top + each * 1.5f, r, push, glow);
        } else {
            float tr = Math.min(box.width() * 0.17f, box.height() * 0.11f);
            float ty = box.top + tr + 8 * u;
            drawDriver(c, cx, ty, tr, push * 0.4f, glow * 0.6f);
            float top = ty + tr + 6 * u;
            float wr = Math.min(box.width() * 0.42f, (box.bottom - top) * 0.46f);
            drawDriver(c, cx, top + (box.bottom - top) / 2f, wr, push, glow);
        }
        c.restore();

        if (on || pump > 0.01f || glow > 0) postInvalidateOnAnimation();
    }

    private void drawCabinet(Canvas c) {
        float rad = (type == VINTAGE || type == GRILL ? 6 : type == LINE_ARRAY ? 3 : 10) * u;
        switch (type) {
            case VINTAGE:
                p.setShader(new LinearGradient(box.left, 0, box.right, 0,
                        new int[]{0xFF5D3A1E, 0xFF8B5A2B, 0xFF6B4423, 0xFF4A2E17}, null, Shader.TileMode.CLAMP));
                break;
            case NEON:
                p.setShader(new LinearGradient(0, box.top, 0, box.bottom, 0xEE0A0A14, 0xEE141428, Shader.TileMode.CLAMP));
                break;
            case CLUB:
            case HORN:
                p.setShader(new LinearGradient(0, box.top, 0, box.bottom, 0xFF1A1A1A, 0xFF050505, Shader.TileMode.CLAMP));
                break;
            case LINE_ARRAY:
                p.setShader(new LinearGradient(0, box.top, 0, box.bottom, 0xFF2C2C2E, 0xFF161617, Shader.TileMode.CLAMP));
                break;
            case REFLEX:
                p.setShader(new LinearGradient(0, box.top, 0, box.bottom, 0xFF1D2733, 0xFF0B1118, Shader.TileMode.CLAMP));
                break;
            case BOOKSHELF:
                p.setShader(new LinearGradient(box.left, box.top, box.right, box.bottom, 0xFFF4F1EA, 0xFFCFCAC0, Shader.TileMode.CLAMP));
                break;
            case GRILL:
                p.setShader(new LinearGradient(box.left, 0, box.right, 0,
                        new int[]{0xFF4A2C17, 0xFF6E4424, 0xFF4A2C17}, null, Shader.TileMode.CLAMP));
                break;
            default:
                p.setShader(new LinearGradient(0, 0, getWidth(), getHeight(), 0xFF2A2A30, 0xFF0E0E12, Shader.TileMode.CLAMP));
        }
        c.drawRoundRect(box, rad, rad, p);
        p.setShader(null);
        if (type == VINTAGE) {
            // Venature del legno.
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(u);
            p.setColor(0x22000000);
            for (int i = 1; i < 9; i++) {
                float x = box.left + box.width() * i / 9f;
                c.drawLine(x, box.top + 3 * u, x + (i % 2 == 0 ? 2 : -2) * u, box.bottom - 3 * u, p);
            }
            p.setStyle(Paint.Style.FILL);
        }
        p.setStyle(Paint.Style.STROKE);
        if (type == NEON) {
            p.setStrokeWidth(2.5f * u);
            p.setColor((accent & 0x00FFFFFF) | ((int) (120 + glow * 135) << 24));
        } else {
            p.setStrokeWidth(1.5f * u);
            p.setColor(type == VINTAGE || type == GRILL ? 0x55FFD7A0 : type == BOOKSHELF ? 0x33000000 : 0x55FFFFFF);
        }
        c.drawRoundRect(box, rad, rad, p);
        p.setStyle(Paint.Style.FILL);
    }

    /** Tromba (driver a compressione) delle casse da club. */
    private void drawHorn(Canvas c, float cx, float top, float width, float height) {
        path.reset();
        path.moveTo(cx - width / 2f, top);
        path.lineTo(cx + width / 2f, top);
        path.lineTo(cx + width * 0.16f, top + height);
        path.lineTo(cx - width * 0.16f, top + height);
        path.close();
        p.setShader(new LinearGradient(0, top, 0, top + height, 0xFF3A3A40, 0xFF0A0A0C, Shader.TileMode.CLAMP));
        c.drawPath(path, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.2f * u);
        p.setColor((accent & 0x00FFFFFF) | ((int) (70 + glow * 150) << 24));
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
    }

    /** Altoparlante: bordo, cono che si allarga con la spinta, cupola centrale. Colori secondo il modello. */
    private void drawDriver(Canvas c, float cx, float cy, float r, float push, float beat) {
        if (beat > 0.01f) {
            float gr = r * (type == NEON ? 1.6f : 1.35f);
            int ga = (int) (beat * (type == NEON ? 220 : 150));
            p.setShader(new RadialGradient(cx, cy, gr,
                    new int[]{(accent & 0x00FFFFFF) | (ga << 24), accent & 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
            c.drawCircle(cx, cy, gr, p);
            p.setShader(null);
        }
        int flange, surround, c0, c1, c2, cap0, cap1, screws;
        switch (type) {
            case VINTAGE:
                flange = 0xFFB8963E; surround = 0xFF3B2A1A;
                c0 = 0xFFF3E7CF; c1 = 0xFFD8C6A3; c2 = 0xFF9E8A66;
                cap0 = 0xFFFFF6E0; cap1 = 0xFFB89F72; screws = 0xFFE0C068;
                break;
            case NEON:
                flange = 0xFF101018; surround = 0xFF050508;
                c0 = 0xFF2C2C3C; c1 = 0xFF15151F; c2 = 0xFF08080D;
                cap0 = 0xFF8080A0; cap1 = 0xFF1A1A28; screws = 0xFF303040;
                break;
            case CLUB:
                flange = 0xFF262628; surround = 0xFF0C0C0D;
                c0 = 0xFF3E3E44; c1 = 0xFF1C1C20; c2 = 0xFF0A0A0C;
                cap0 = 0xFF707078; cap1 = 0xFF1E1E22; screws = 0xFF505058;
                break;
            default:
                flange = 0xFF3A3A42; surround = 0xFF15151A;
                c0 = 0xFF55555E; c1 = 0xFF26262C; c2 = 0xFF101014;
                cap0 = 0xFF9A9AA6; cap1 = 0xFF2C2C33; screws = 0xFF8A8A94;
        }
        p.setColor(flange);
        c.drawCircle(cx, cy, r, p);
        p.setColor(surround);
        c.drawCircle(cx, cy, r * 0.9f, p);
        // Cono: più grande (e un po' più chiaro) quando spinge in avanti.
        float cr = r * (0.8f + push * 0.12f);
        p.setShader(new RadialGradient(cx - cr * 0.15f, cy - cr * 0.2f, cr * 1.1f,
                new int[]{brighter(c0, push * 0.25f), c1, c2}, new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, cr, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, r * 0.02f));
        p.setColor(type == VINTAGE ? 0x33000000 : 0x33FFFFFF);
        c.drawCircle(cx, cy, cr * 0.75f, p);
        c.drawCircle(cx, cy, cr * 0.55f, p);
        if (type == NEON) {
            // Anello di LED attorno al cono, colorato e pulsante.
            p.setStrokeWidth(Math.max(2f, r * 0.07f));
            float hue = (a.time * 60f) % 360f;
            int led = Color.HSVToColor(new float[]{hue, 0.8f, 1f});
            p.setColor((led & 0x00FFFFFF) | ((int) (150 + beat * 105) << 24));
            c.drawCircle(cx, cy, r * 0.93f, p);
        } else {
            p.setColor((accent & 0x00FFFFFF) | ((int) (60 + beat * 160) << 24));
            c.drawCircle(cx, cy, r * 0.95f, p);
        }
        p.setStyle(Paint.Style.FILL);
        float dr = r * (0.3f + push * 0.09f);
        p.setShader(new RadialGradient(cx - dr * 0.35f, cy - dr * 0.4f, dr * 1.2f, cap0, cap1, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, dr, p);
        p.setShader(null);
        p.setColor(screws);
        for (int i = 0; i < 4; i++) {
            double ang = Math.PI / 4 + i * Math.PI / 2;
            c.drawCircle(cx + (float) Math.cos(ang) * r * 0.95f, cy + (float) Math.sin(ang) * r * 0.95f,
                    Math.max(1.5f, r * 0.035f), p);
        }
    }

    private static int brighter(int col, float k) {
        int r = Color.red(col), g = Color.green(col), b = Color.blue(col);
        return Color.argb(Color.alpha(col), (int) (r + (255 - r) * k), (int) (g + (255 - g) * k), (int) (b + (255 - b) * k));
    }
}
