package it.tvbox.radiodisco;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.util.TypedValue;
import android.view.View;

/**
 * Luci strobo su tutta la pagina Radio: un lampo colorato a ogni battito e una palla da discoteca
 * che scende dall'alto, gira a tempo di musica e proietta riflessi colorati sullo schermo.
 * L'intensità dei lampi è moderata (mai bianco pieno) per non affaticare la vista.
 */
final class StrobeView extends View {

    private static final int[] COLORS = {0xFFFFFFFF, 0xFFFF00E5, 0xFF00E5FF, 0xFFFFEA00, 0xFFFF1744, 0xFF2979FF, 0xFF00E676};
    private static final int LAT = 10, LON = 22;   // sfaccettature della palla
    private static final int SPOTS = 22;           // riflessi sullo schermo

    private final MusicAnalyzer a;
    private final float u;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path facet = new Path();
    private final float[] hsv = new float[3];
    private final float[] spotBase = new float[SPOTS], spotY = new float[SPOTS], spotHue = new float[SPOTS];
    private boolean enabled;
    private int lastBeat;
    private int colorIdx;
    private float flash;
    private float ballPos;     // 0 = nascosta sopra lo schermo, 1 = scesa
    private float rot;         // rotazione della palla (radianti)
    private long lastFrame;

    StrobeView(Context c, MusicAnalyzer analyzer) {
        super(c);
        a = analyzer;
        u = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 1, c.getResources().getDisplayMetrics());
        setFocusable(false);
        setClickable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        edge.setStyle(Paint.Style.STROKE);
        edge.setStrokeWidth(0.8f * u);
        edge.setColor(0x66202020);
        java.util.Random r = new java.util.Random(7);
        for (int i = 0; i < SPOTS; i++) {
            spotBase[i] = r.nextFloat();
            spotY[i] = 0.12f + r.nextFloat() * 0.8f;
            spotHue[i] = r.nextFloat() * 360;
        }
    }

    void setStrobe(boolean on) {
        enabled = on;
        flash = 0;
        lastBeat = a.beats;
        lastFrame = 0;
        invalidate();
        if (twin != null) twin.setStrobe(on);
    }

    void kick() { invalidate(); if (twin != null) twin.kick(); }

    @Override
    protected void onDraw(Canvas c) {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 0.016f : Math.min(0.05f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        a.tick();

        // La palla scende quando lo strobo è acceso e la musica suona, risale quando si ferma.
        float target = enabled && a.isRunning() ? 1f : 0f;
        if (ballPos < target) ballPos = Math.min(target, ballPos + dt / 1.6f);
        else if (ballPos > target) ballPos = Math.max(target, ballPos - dt / 0.9f);
        rot += dt * (0.7f + a.energy * 2.2f);

        if (enabled && a.beats != lastBeat) {
            lastBeat = a.beats;
            // Sensibilità: con valori bassi lampeggia solo sui battiti con bassi forti.
            if (a.bass >= minBass) {
                flash = 1f;
                colorIdx = (colorIdx + 1) % COLORS.length;
            }
        }
        if (!enabled) flash = 0;

        int w = getWidth(), h = getHeight();
        if (ballPos > 0) {
            if (part != BALL_ONLY) {
                drawSpots(c, w, h);
                drawLamp(c, w, h, true);
                drawLamp(c, w, h, false);
            }
            if (part != NO_BALL) drawBall(c, w);
        }
        if (part == BALL_ONLY) flash = 0; // i lampi li fa la vista davanti
        if (flash > 0) {
            int alpha = (int) (flash * 0.52f * 255);
            c.drawColor((COLORS[colorIdx] & 0x00FFFFFF) | (alpha << 24));
            flash = Math.max(0, flash - dt * 6f); // lampo breve, circa 0,15 s
        }
        if (enabled && a.isRunning() || flash > 0 || ballPos > 0) postInvalidateOnAnimation();
    }

    /** Uscita "morbida" con un piccolo rimbalzo alla fine della discesa. */
    private static float ease(float t) {
        float s = 1 - (1 - t) * (1 - t) * (1 - t);
        return s + (float) Math.sin(t * Math.PI) * 0.06f * t;
    }

    /** Cosa disegna questa vista: tutto, solo la palla (dietro la pagina) o tutto tranne la palla. */
    static final int ALL = 0, BALL_ONLY = 1, NO_BALL = 2;
    private int part = ALL;
    private StrobeView twin; // l'altra metà (palla dietro / luci davanti), comandata insieme a questa

    void setPart(int p) { part = p; }
    void setTwin(StrobeView t) { twin = t; }

    /** Sensibilità dei lampi: bassa = solo battiti forti, alta = ogni battito. */
    static final String[] SENSITIVITY_NAMES = {"Bassa (solo battiti forti)", "Media", "Alta (ogni battito)"};
    private static final float[] MIN_BASS = {0.6f, 0.35f, 0f};
    private float minBass = 0f;
    void setSensitivity(int level) {
        minBass = MIN_BASS[Math.max(0, Math.min(MIN_BASS.length - 1, level))];
        if (twin != null) twin.setSensitivity(level);
    }

    /** Sensibilità dal cursore, 0..100: 100 = lampo a ogni battito, 0 = solo i bassi fortissimi. */
    void setSensitivityPct(int pct) {
        minBass = 0.75f * (1f - Math.max(0, Math.min(100, pct)) / 100f);
        if (twin != null) twin.setSensitivityPct(pct);
    }

    /** Vecchia scelta (Bassa / Media / Alta) → percentuale del cursore. */
    static int pctFromLevel(int level) {
        float mb = MIN_BASS[Math.max(0, Math.min(MIN_BASS.length - 1, level))];
        return Math.round((1f - mb / 0.75f) * 100f);
    }

    /** Riga dei pulsanti: il filo parte da sotto di essa, così non si vede attraverso i tasti. */
    private View hideBehind;
    private final int[] locA = new int[2], locS = new int[2];
    void setStringHiddenBehind(View v) { hideBehind = v; }

    private void drawBall(Canvas c, int w) {
        float R = 46 * u;
        float cx = w / 2f;
        float endY = 128 * u; // un po' più in basso: dietro la barra del tempo
        float cy = -R - 20 * u + (endY + R + 20 * u) * ease(ballPos);

        // Filo e attacco.
        p.setShader(null);
        p.setColor(0xFF9E9E9E);
        p.setStrokeWidth(2 * u);
        float top = 0;
        if (hideBehind != null && hideBehind.isShown() && hideBehind.getHeight() > 0) {
            hideBehind.getLocationOnScreen(locA);
            getLocationOnScreen(locS);
            top = locA[1] - locS[1] + hideBehind.getHeight();
        }
        if (cy - R > top) c.drawLine(cx, top, cx, cy - R, p);
        p.setColor(0xFF616161);
        c.drawRect(cx - 5 * u, cy - R - 6 * u, cx + 5 * u, cy - R + 2 * u, p);

        // Base scura della sfera.
        p.setColor(0xFF2B2B30);
        c.drawCircle(cx, cy, R, p);

        int sparkleTick = (int) (a.time * 9);
        for (int i = 0; i < LAT; i++) {
            double phi0 = -Math.PI / 2 + Math.PI * i / LAT, phi1 = -Math.PI / 2 + Math.PI * (i + 1) / LAT;
            double phiM = (phi0 + phi1) / 2;
            for (int j = 0; j < LON; j++) {
                double th0 = rot + 2 * Math.PI * j / LON, th1 = rot + 2 * Math.PI * (j + 1) / LON;
                double thM = (th0 + th1) / 2;
                if (Math.cos(thM) <= 0.02) continue; // lato nascosto
                facet.reset();
                facet.moveTo(px(cx, R, phi0, th0), py(cy, R, phi0));
                facet.lineTo(px(cx, R, phi0, th1), py(cy, R, phi0));
                facet.lineTo(px(cx, R, phi1, th1), py(cy, R, phi1));
                facet.lineTo(px(cx, R, phi1, th0), py(cy, R, phi1));
                facet.close();
                float light = (float) (0.22 + 0.62 * Math.cos(thM - 0.5) * Math.cos(phiM - 0.35));
                boolean sparkle = ((i * 31 + j * 17 + sparkleTick) % 29) == 0
                        || (flash > 0.5f && ((i * 7 + j * 13 + lastBeat) % 11) == 0);
                int col;
                if (sparkle) {
                    col = 0xFFFFFFFF;
                } else {
                    int g = (int) (Math.max(0.08f, Math.min(1f, light)) * 235);
                    // un leggero riflesso colorato dai lampi
                    int tint = COLORS[(i + j + colorIdx) % COLORS.length];
                    float k = 0.18f + flash * 0.25f;
                    col = Color.rgb((int) (g * (1 - k) + Color.red(tint) * k * light),
                            (int) (g * (1 - k) + Color.green(tint) * k * light),
                            (int) (g * (1 - k) + Color.blue(tint) * k * light));
                }
                p.setColor(col);
                c.drawPath(facet, p);
                c.drawPath(facet, edge);
            }
        }
        // Lucentezza e bordo.
        p.setShader(new RadialGradient(cx - R * 0.35f, cy - R * 0.4f, R * 0.9f, 0x66FFFFFF, 0x00FFFFFF,
                Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, R, p);
        p.setShader(new RadialGradient(cx, cy, R, new int[]{0x00000000, 0x00000000, 0x88000000},
                new float[]{0f, 0.75f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, R, p);
        p.setShader(null);
    }

    /**
     * Faro da palco appeso in un angolo in alto: scende insieme alla palla, oscilla con la musica
     * e lampeggia insieme allo strobo (stesso battito, stesso colore).
     */
    private void drawLamp(Canvas c, int w, int h, boolean left) {
        float s = left ? 1f : -1f;
        final float k = 0.72f;                                        // dimensione del faro
        float ax = left ? 16 * u : w - 16 * u;                       // agganciato proprio nell'angolo
        float ay = -40 * u + 44 * u * ease(ballPos);                  // scende dall'alto
        // Puntato in basso verso il centro, con un'oscillazione a ritmo.
        float swing = (float) Math.sin(a.time * 1.3f + (left ? 0 : 1.7f)) * 0.18f + a.bass * 0.12f * s;
        float ang = s * (-0.62f) + swing;                             // radianti dalla verticale
        float sin = (float) Math.sin(ang), cos = (float) Math.cos(ang);

        // Staffa.
        p.setShader(null);
        p.setColor(0xFF757575);
        p.setStrokeWidth(4 * u);
        c.drawLine(ax, 0, ax, ay, p);
        c.drawCircle(ax, ay, 5 * u, p);

        // Fascio di luce (sotto al corpo del faro).
        int col = COLORS[colorIdx];
        float inten = 0.12f + flash * 0.88f;
        float lx = ax - sin * 34 * u * k, ly = ay + cos * 34 * u * k; // centro della lente
        float len = h * 1.25f, spread = 0.2f;
        float ex1 = lx - (float) Math.sin(ang - spread) * len, ey1 = ly + (float) Math.cos(ang - spread) * len;
        float ex2 = lx - (float) Math.sin(ang + spread) * len, ey2 = ly + (float) Math.cos(ang + spread) * len;
        facet.reset();
        facet.moveTo(lx - cos * 11 * u, ly - sin * 11 * u);
        facet.lineTo(ex1, ey1);
        facet.lineTo(ex2, ey2);
        facet.lineTo(lx + cos * 11 * u, ly + sin * 11 * u);
        facet.close();
        int a0 = (int) (inten * 170);
        p.setShader(new android.graphics.LinearGradient(lx, ly, lx - sin * len, ly + cos * len,
                (col & 0x00FFFFFF) | (a0 << 24), col & 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawPath(facet, p);
        p.setShader(null);

        // Corpo del faro, ruotato verso il fascio.
        c.save();
        c.rotate((float) Math.toDegrees(ang), ax, ay);
        c.scale(k, k, ax, ay);
        p.setColor(0xFF263238);
        c.drawRoundRect(ax - 16 * u, ay - 6 * u, ax + 16 * u, ay + 32 * u, 6 * u, 6 * u, p);
        p.setColor(0xFF37474F);
        c.drawRect(ax - 19 * u, ay + 26 * u, ax + 19 * u, ay + 36 * u, p);
        // Alette di raffreddamento.
        p.setColor(0xFF455A64);
        for (int fin = 0; fin < 4; fin++) c.drawRect(ax - 14 * u, ay + fin * 6 * u, ax + 14 * u, ay + fin * 6 * u + 2 * u, p);
        // Lente: si accende col lampo.
        int lens = (col & 0x00FFFFFF) | ((int) (90 + flash * 165) << 24);
        p.setColor(lens);
        c.drawOval(ax - 15 * u, ay + 31 * u, ax + 15 * u, ay + 39 * u, p);
        c.restore();

        // Bagliore sulla lente al momento del lampo.
        if (flash > 0.05f) {
            float gr = (20 + 30 * flash) * u;
            p.setShader(new RadialGradient(lx, ly, gr, ((int) (flash * 230) << 24) | 0xFFFFFF,
                    (col & 0x00FFFFFF), Shader.TileMode.CLAMP));
            c.drawCircle(lx, ly, gr, p);
            p.setShader(null);
        }
    }

    private static float px(float cx, float R, double phi, double th) {
        return cx + (float) (R * Math.cos(phi) * Math.sin(th));
    }

    private static float py(float cy, float R, double phi) {
        return cy - (float) (R * Math.sin(phi));
    }

    /** Riflessi colorati che girano sullo schermo insieme alla palla. */
    private void drawSpots(Canvas c, int w, int h) {
        float strength = Math.min(1f, ballPos * (0.35f + a.energy * 0.9f + flash * 0.5f));
        for (int i = 0; i < SPOTS; i++) {
            float fx = (float) ((spotBase[i] + rot / (2 * Math.PI) * 0.5f) % 1.0);
            float x = fx * w, y = spotY[i] * h;
            float rad = (10 + (i % 4) * 4) * u;
            hsv[0] = (spotHue[i] + colorIdx * 40) % 360;
            hsv[1] = 0.55f;
            hsv[2] = 1f;
            int col = Color.HSVToColor(hsv);
            int alpha = (int) (strength * 200);
            p.setShader(new RadialGradient(x, y, rad, (col & 0x00FFFFFF) | (alpha << 24), col & 0x00FFFFFF,
                    Shader.TileMode.CLAMP));
            c.drawCircle(x, y, rad, p);
        }
        p.setShader(null);
    }
}
