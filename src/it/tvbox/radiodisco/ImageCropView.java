package it.tvbox.radiodisco;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

/**
 * Anteprima a tutto schermo per scegliere quale parte della foto usare come sfondo (cellulare):
 * due dita per ingrandire, un dito per spostare, doppio tocco per tornare a tutta foto.
 * La foto copre sempre tutto lo schermo, quindi lo sfondo non ha mai bordi vuoti.
 */
final class ImageCropView extends View {

    private final Bitmap bmp;
    private final Matrix m = new Matrix();
    private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
    private float scale, minScale, tx, ty;
    private final ScaleGestureDetector pinch;
    private final GestureDetector drag;

    ImageCropView(Context c, Bitmap b) {
        super(c);
        bmp = b;
        pinch = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                float ns = Math.max(minScale, Math.min(minScale * 6f, scale * d.getScaleFactor()));
                float f = ns / scale;
                // Ingrandisco attorno al punto tra le due dita.
                tx = d.getFocusX() - (d.getFocusX() - tx) * f;
                ty = d.getFocusY() - (d.getFocusY() - ty) * f;
                scale = ns;
                clamp();
                return true;
            }
        });
        drag = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) { return true; }
            @Override public boolean onScroll(MotionEvent a, MotionEvent b, float dx, float dy) {
                tx -= dx;
                ty -= dy;
                clamp();
                return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) { fit(); return true; }
        });
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        fit();
    }

    /** Foto intera a coprire lo schermo, centrata. */
    private void fit() {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0) return;
        minScale = Math.max(w / (float) bmp.getWidth(), h / (float) bmp.getHeight());
        scale = minScale;
        tx = (w - bmp.getWidth() * scale) / 2f;
        ty = (h - bmp.getHeight() * scale) / 2f;
        clamp();
    }

    /** La foto non deve mai lasciare scoperti i bordi dello schermo. */
    private void clamp() {
        float bw = bmp.getWidth() * scale, bh = bmp.getHeight() * scale;
        tx = Math.min(0, Math.max(getWidth() - bw, tx));
        ty = Math.min(0, Math.max(getHeight() - bh, ty));
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        pinch.onTouchEvent(e);
        if (!pinch.isInProgress()) drag.onTouchEvent(e);
        return true;
    }

    @Override
    protected void onDraw(Canvas c) {
        m.setScale(scale, scale);
        m.postTranslate(tx, ty);
        c.drawBitmap(bmp, m, p);
    }

    /** Parte della foto visibile, in frazioni (0..1) della foto. */
    RectF crop() {
        float bw = bmp.getWidth() * scale, bh = bmp.getHeight() * scale;
        return new RectF(-tx / bw, -ty / bh, (getWidth() - tx) / bw, (getHeight() - ty) / bh);
    }
}
