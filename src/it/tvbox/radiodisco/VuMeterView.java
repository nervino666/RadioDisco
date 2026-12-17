package it.tvbox.radiodisco;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.TypedValue;
import android.view.View;

/**
 * VU meter accanto al nome della radio in onda: due barre a LED (sinistra / destra) verdi, gialle e rosse,
 * con il picco che resta acceso un attimo. Si muove con la musica (stessa analisi degli effetti).
 */
final class VuMeterView extends View {

    private static final int SEG = 16;
    private final MusicAnalyzer a;
    private final float u;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float[] lvl = new float[2], peak = new float[2];
    private final long[] peakAt = new long[2];
    private long last;

    VuMeterView(Context c, MusicAnalyzer analyzer) {
        super(c);
        a = analyzer;
        u = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 1, c.getResources().getDisplayMetrics());
        setFocusable(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override
    protected void onDraw(Canvas c) {
        long now = System.nanoTime();
        float dt = last == 0 ? 0.016f : Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        boolean on = a.isRunning();
        // Canale sinistro dai bassi e medi, destro dai medi e acuti: così le due barre si muovono diverse.
        float[] target = new float[2];
        if (on) {
            int n = MusicAnalyzer.BANDS;
            float sl = 0, sr = 0;
            for (int i = 0; i < n * 2 / 3; i++) sl += a.level[i];
            for (int i = n / 3; i < n; i++) sr += a.level[i];
            // Livello medio con una curva che lascia il rosso solo ai picchi.
            float l = sl / (n * 2 / 3f), rr = sr / (n * 2 / 3f);
            target[0] = Math.min(1f, (float) Math.pow(l, 1.6) * 1.15f);
            target[1] = Math.min(1f, (float) Math.pow(rr, 1.6) * 1.3f);
        }
        long ms = System.currentTimeMillis();
        for (int ch = 0; ch < 2; ch++) {
            // Sale subito, scende piano (come i VU veri).
            lvl[ch] = target[ch] > lvl[ch] ? target[ch] : Math.max(target[ch], lvl[ch] - dt * 1.6f);
            if (lvl[ch] >= peak[ch]) { peak[ch] = lvl[ch]; peakAt[ch] = ms; }
            else if (ms - peakAt[ch] > 700) peak[ch] = Math.max(lvl[ch], peak[ch] - dt * 0.8f);
        }

        float w = getWidth(), h = getHeight();
        float gap = 2 * u, rowH = (h - gap) / 2f;
        float segW = (w - gap * (SEG - 1)) / SEG;
        for (int ch = 0; ch < 2; ch++) {
            float top = ch * (rowH + gap);
            int lit = Math.round(lvl[ch] * SEG);
            int pk = Math.min(SEG - 1, Math.round(peak[ch] * SEG) - 1);
            for (int i = 0; i < SEG; i++) {
                float x = i * (segW + gap);
                r.set(x, top, x + segW, top + rowH);
                int col = i < SEG * 0.6f ? 0xFF00E676 : i < SEG * 0.85f ? 0xFFFFEA00 : 0xFFFF1744;
                boolean litNow = i < lit || (on && i == pk && pk > 0);
                p.setColor(litNow ? col : (col & 0x00FFFFFF) | 0x26000000);
                c.drawRoundRect(r, u, u, p);
            }
        }
        if (on || lvl[0] > 0.001f || lvl[1] > 0.001f) postInvalidateOnAnimation();
    }

    /** Riparte l'animazione (quando torna la musica). */
    void kick() { last = 0; invalidate(); }
}
