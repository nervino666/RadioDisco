package it.tvbox.radiodisco;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.TypedValue;
import android.view.View;

import java.util.Random;

/**
 * Effetti a tempo di musica nella parte bassa della pagina Radio:
 * VU meter a LED, fuoco (le fiamme seguono le frequenze, i bassi al centro), onde luminose
 * e i dieci effetti discoteca di DiscoFx.
 */
final class MusicFxView extends View {

    static final int VU = 0, FIRE = 1, WAVES = 2;
    static final String[] NAMES;
    static {
        String[] base = {"VU meter", "Fuoco", "Onde"};
        NAMES = new String[base.length + DiscoFx.NAMES.length + 1];
        System.arraycopy(base, 0, NAMES, 0, base.length);
        System.arraycopy(DiscoFx.NAMES, 0, NAMES, base.length, DiscoFx.NAMES.length);
        NAMES[NAMES.length - 1] = "Ballerine";
    }
    /** Indice dell'effetto "Ballerine" (sagome dal pacchetto VirtualDJ), l'ultimo dell'elenco. */
    static final int SILHOUETTES = 3 + DiscoFx.NAMES.length;
    private final DiscoFx disco;
    private final SilhouetteFx dancers;

    private final MusicAnalyzer a;
    private final float u;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Random rnd = new Random();
    private int mode;
    private int accent = 0xFF4FC3F7;

    // Fuoco: piccola griglia di "calore" ingrandita sullo schermo.
    private static final int FW = 288, FH = 64; // celle quasi quadrate sulla striscia larga in basso
    private final int[] heat = new int[FW * FH];
    private final int[] pixels = new int[FW * FH];
    private final int[] palette = new int[37];
    private final Bitmap fireBmp = Bitmap.createBitmap(FW, FH, Bitmap.Config.ARGB_8888);
    private final Paint firePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect fireSrc = new Rect(0, 0, FW, FH);
    private final RectF fireDst = new RectF();
    private int lastBeat;

    // Onde.
    private final Path wave = new Path();
    private final Paint waveGlow = new Paint(Paint.ANTI_ALIAS_FLAG);

    MusicFxView(Context c, MusicAnalyzer analyzer) {
        super(c);
        a = analyzer;
        disco = new DiscoFx(analyzer, TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 1,
                c.getResources().getDisplayMetrics()));
        u = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 1, c.getResources().getDisplayMetrics());
        dancers = new SilhouetteFx(analyzer, u);
        setFocusable(false);
        buildPalette();
        waveGlow.setStyle(Paint.Style.STROKE);
        waveGlow.setStrokeJoin(Paint.Join.ROUND);
        waveGlow.setMaskFilter(new BlurMaskFilter(6 * u, BlurMaskFilter.Blur.NORMAL));
        setLayerType(LAYER_TYPE_SOFTWARE, null); // serve per il bagliore delle onde
    }

    void setMode(int m) {
        mode = m;
        if (m == SILHOUETTES) SilhouetteFx.ensureLoaded(getContext());
        invalidate();
    }
    void setAccent(int c) { accent = c; }
    void setCustomText(String s) { disco.setCustomText(s); invalidate(); }
    /** Indice dell'effetto "Scritta personalizzata". */
    static final int CUSTOM_TEXT = 3 + DiscoFx.NAMES.length - 1;
    void kick() { invalidate(); }

    /** Nero trasparente → rosso scuro → rosso → arancio → giallo → bianco. */
    private void buildPalette() {
        int[][] stops = {{0, 0x000000}, {6, 0x5A0A00}, {12, 0xB51A00}, {18, 0xE84A00},
                {24, 0xFF8C00}, {30, 0xFFD23F}, {36, 0xFFFFE8}};
        for (int i = 0; i < 37; i++) {
            int s = 0;
            while (s < stops.length - 2 && i > stops[s + 1][0]) s++;
            float t = (i - stops[s][0]) / (float) (stops[s + 1][0] - stops[s][0]);
            int c0 = stops[s][1], c1 = stops[s + 1][1];
            int rr = (int) (((c0 >> 16) & 255) * (1 - t) + ((c1 >> 16) & 255) * t);
            int gg = (int) (((c0 >> 8) & 255) * (1 - t) + ((c1 >> 8) & 255) * t);
            int bb = (int) ((c0 & 255) * (1 - t) + (c1 & 255) * t);
            int alpha = Math.min(255, i * 24);
            palette[i] = (alpha << 24) | (rr << 16) | (gg << 8) | bb;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        a.tick();
        boolean alive;
        switch (mode) {
            case FIRE: alive = drawFire(c); break;
            case WAVES: drawWaves(c); alive = a.active(); break;
            case VU: drawVu(c); alive = a.active(); break;
            default:
                alive = mode == SILHOUETTES
                        ? dancers.draw(getContext(), c, getWidth(), getHeight()) && a.active()
                        : disco.draw(mode - 3, c, getWidth(), getHeight());
        }
        if (alive) postInvalidateOnAnimation();
    }

    // ---------------------------------------------------------------- VU meter

    private void drawVu(Canvas c) {
        final int bands = MusicAnalyzer.BANDS, leds = 18;
        int w = getWidth(), h = getHeight();
        float gap = 4 * u;
        float bw = (w - gap * (bands - 1)) / bands;
        float lh = (h - 2 * u) / leds;
        float ledGap = Math.max(1.5f * u, lh * 0.22f);
        for (int b = 0; b < bands; b++) {
            float x = b * (bw + gap);
            int lit = Math.round(a.level[b] * leds);
            int pk = Math.min(leds - 1, Math.round(a.peak[b] * leds));
            for (int i = 0; i < leds; i++) {
                float y1 = h - (i + 1) * lh;
                r.set(x, y1 + ledGap, x + bw, y1 + lh);
                int color = ledColor((float) i / leds);
                if (i < lit || (i == pk && a.peak[b] > 0.03f)) paint.setColor(color);
                else paint.setColor((color & 0x00FFFFFF) | 0x1E000000);
                c.drawRoundRect(r, 2 * u, 2 * u, paint);
            }
        }
    }

    private static int ledColor(float f) {
        if (f < 0.6f) return 0xFF00E676;
        if (f < 0.85f) return 0xFFFFD600;
        return 0xFFFF1744;
    }

    // ---------------------------------------------------------------- Fuoco

    /** Fuoco "a celle": il calore entra dal basso in base alla musica e sale raffreddandosi. */
    private boolean drawFire(Canvas c) {
        boolean beat = a.beats != lastBeat;
        lastBeat = a.beats;
        boolean running = a.isRunning();
        // Riga di fondo: i bassi al centro, gli acuti ai lati.
        for (int x = 0; x < FW; x++) {
            int band = Math.min(MusicAnalyzer.BANDS - 1,
                    Math.abs(x - FW / 2) * MusicAnalyzer.BANDS * 2 / FW);
            int v = 0;
            if (running) {
                float lv = a.level[band] * 1.45f + (beat ? 0.25f : 0f);
                v = Math.min(36, Math.max(0, Math.round(lv * 36) - rnd.nextInt(4)));
            }
            heat[(FH - 1) * FW + x] = v;
        }
        // Le fiamme salgono, si spostano un po' di lato e si raffreddano.
        boolean any = false;
        for (int y = 1; y < FH; y++) {
            for (int x = 0; x < FW; x++) {
                int src = y * FW + x;
                int p = heat[src];
                if (p == 0) {
                    heat[src - FW] = 0;
                } else {
                    int rn = rnd.nextInt(4);
                    int dst = src - FW - rn + 1;
                    if (dst < 0) dst = 0;
                    if (dst >= heat.length) dst = heat.length - 1;
                    heat[dst] = Math.max(0, p - (rn & 1));
                    any = true;
                }
            }
        }
        for (int i = 0; i < heat.length; i++) pixels[i] = palette[heat[i]];
        fireBmp.setPixels(pixels, 0, FW, 0, 0, FW, FH);
        fireDst.set(0, 0, getWidth(), getHeight());
        c.drawBitmap(fireBmp, fireSrc, fireDst, firePaint);
        return running || any;
    }

    // ---------------------------------------------------------------- Onde

    /** Tre onde luminose a specchio (bassi al centro) che si alzano con la musica. */
    private void drawWaves(Canvas c) {
        int w = getWidth(), h = getHeight();
        int[] colors = {accent, 0xFFFF4081, 0xFF18FFFF};
        float[] scale = {1f, 0.72f, 0.48f};
        final int n = MusicAnalyzer.BANDS;
        for (int layer = 2; layer >= 0; layer--) {
            wave.reset();
            int pts = n * 2;
            float step = w / (float) (pts - 1);
            float prevX = 0, prevY = h;
            wave.moveTo(0, h);
            for (int i = 0; i < pts; i++) {
                int band = i < n ? n - 1 - i : i - n; // specchio: bassi al centro
                float v = a.level[band] * scale[layer];
                float x = i * step;
                float y = h - 4 * u - v * (h - 8 * u);
                if (i == 0) wave.lineTo(x, y);
                else wave.quadTo(prevX, prevY, (prevX + x) / 2, (prevY + y) / 2);
                prevX = x;
                prevY = y;
            }
            wave.lineTo(w, prevY);
            wave.lineTo(w, h);
            wave.close();
            int col = colors[layer];
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0, h * 0.1f, 0, h,
                    (col & 0x00FFFFFF) | 0x99000000, (col & 0x00FFFFFF) | 0x10000000, Shader.TileMode.CLAMP));
            c.drawPath(wave, paint);
            paint.setShader(null);
            waveGlow.setColor(col);
            waveGlow.setStrokeWidth(5 * u);
            c.drawPath(wave, waveGlow);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2 * u);
            paint.setColor(col);
            c.drawPath(wave, paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }
}
