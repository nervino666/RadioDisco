package it.tvbox.radiodisco;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

/**
 * Cursori del mixer, uno per banda. Col telecomando: ◀ ▶ scelgono il cursore, ▲ ▼ lo alzano e
 * abbassano di 1 dB. Col dito si trascinano. Sopra i cursori c'è la curva risultante.
 */
final class EqView extends View {

    interface Listener { void onGain(int band, int db); }

    private final float u;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path curve = new Path();
    private int[] gains = new int[AudioEq.FREQS.length];
    private int sel;
    private int accent = 0xFFFF4081;
    private boolean enabled = true;
    private Listener listener;

    EqView(Context c, float unit) {
        super(c);
        u = unit;
        setFocusable(true);
        setFocusableInTouchMode(true);
        setContentDescription("Equalizzatore");
    }

    void setListener(Listener l) { listener = l; }
    void setAccent(int c) { accent = c; invalidate(); }
    void setGains(int[] g) { gains = g.clone(); invalidate(); }
    void setActive(boolean on) { enabled = on; invalidate(); }

    @Override
    protected void onDraw(Canvas c) {
        int n = gains.length;
        float w = getWidth(), h = getHeight();
        float labelH = 22 * u, valueH = 20 * u;
        float top = valueH + 6 * u, bottom = h - labelH - 6 * u;
        float col = w / n;
        int main = enabled ? accent : 0xFF78909C;
        boolean focus = hasFocus();

        // Riga dello 0 dB e righe guida a ±6 e ±12.
        p.setStyle(Paint.Style.STROKE);
        for (int db = -12; db <= 12; db += 6) {
            float y = yOf(db, top, bottom);
            p.setStrokeWidth(db == 0 ? 1.5f * u : u);
            p.setColor(db == 0 ? 0x66FFFFFF : 0x22FFFFFF);
            c.drawLine(col * 0.15f, y, w - col * 0.15f, y, p);
        }

        // Curva dell'equalizzazione, morbida.
        curve.reset();
        int steps = 80;
        for (int i = 0; i <= steps; i++) {
            float t = i / (float) steps;
            float x = col / 2f + t * (w - col);
            double hz = Math.exp(Math.log(AudioEq.FREQS[0]) + t * (Math.log(AudioEq.FREQS[n - 1]) - Math.log(AudioEq.FREQS[0])));
            float y = yOf(AudioEq.gainAt(gains, (float) hz), top, bottom);
            if (i == 0) curve.moveTo(x, y); else curve.lineTo(x, y);
        }
        p.setStrokeWidth(3 * u);
        p.setColor((main & 0x00FFFFFF) | 0x88000000);
        c.drawPath(curve, p);
        p.setStyle(Paint.Style.FILL);

        p.setTextAlign(Paint.Align.CENTER);
        for (int i = 0; i < n; i++) {
            float cx = col * i + col / 2f;
            boolean on = focus && i == sel;
            // Binario del cursore.
            r.set(cx - 3 * u, top, cx + 3 * u, bottom);
            p.setColor(0x44FFFFFF);
            c.drawRoundRect(r, 3 * u, 3 * u, p);
            // Parte colorata dallo 0 al livello.
            float y0 = yOf(0, top, bottom), y = yOf(gains[i], top, bottom);
            r.set(cx - 3 * u, Math.min(y, y0), cx + 3 * u, Math.max(y, y0));
            p.setColor(main);
            c.drawRect(r, p);
            // Manopola.
            float kw = (on ? 26 : 22) * u, kh = (on ? 14 : 11) * u;
            r.set(cx - kw, y - kh, cx + kw, y + kh);
            p.setColor(on ? 0xFFFFFFFF : 0xFFCFD8DC);
            c.drawRoundRect(r, 4 * u, 4 * u, p);
            p.setColor(main);
            c.drawRect(cx - kw + 4 * u, y - u, cx + kw - 4 * u, y + u, p);
            if (on) {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2.5f * u);
                p.setColor(accent);
                r.inset(-4 * u, -4 * u);
                c.drawRoundRect(r, 6 * u, 6 * u, p);
                p.setStyle(Paint.Style.FILL);
            }
            // Valore sopra, frequenza sotto.
            p.setTextSize(14 * u);
            p.setColor(on ? 0xFFFFFFFF : 0xFFB0BEC5);
            c.drawText((gains[i] > 0 ? "+" : "") + gains[i] + " dB", cx, valueH - 4 * u, p);
            p.setTextSize(13 * u);
            c.drawText(AudioEq.FREQ_NAMES[i], cx, h - 6 * u, p);
        }
    }

    private static float yOf(float db, float top, float bottom) {
        return top + (AudioEq.MAX_DB - db) / (2f * AudioEq.MAX_DB) * (bottom - top);
    }

    @Override
    public boolean onKeyDown(int code, KeyEvent e) {
        switch (code) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                if (sel == 0) return false; // esce verso i pulsanti
                sel--; invalidate(); return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                if (sel == gains.length - 1) return false;
                sel++; invalidate(); return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                if (gains[sel] >= AudioEq.MAX_DB) return true;
                change(sel, gains[sel] + 1); return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                if (gains[sel] <= -AudioEq.MAX_DB) return true;
                change(sel, gains[sel] - 1); return true;
        }
        return super.onKeyDown(code, e);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) {
            requestFocus();
            if (a == MotionEvent.ACTION_DOWN) sel = Math.max(0, Math.min(gains.length - 1, (int) (e.getX() / (getWidth() / (float) gains.length))));
            float top = 26 * u, bottom = getHeight() - 28 * u;
            float t = (e.getY() - top) / (bottom - top);
            int db = Math.round(AudioEq.MAX_DB - Math.max(0f, Math.min(1f, t)) * 2 * AudioEq.MAX_DB);
            if (db != gains[sel]) change(sel, db); else invalidate();
            return true;
        }
        return a == MotionEvent.ACTION_UP || super.onTouchEvent(e);
    }

    @Override
    protected void onFocusChanged(boolean f, int dir, android.graphics.Rect prev) {
        super.onFocusChanged(f, dir, prev);
        invalidate();
    }

    private void change(int band, int db) {
        gains[band] = db;
        invalidate();
        if (listener != null) listener.onGain(band, db);
    }
}
