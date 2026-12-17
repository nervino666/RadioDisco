package it.tvbox.radiodisco;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;

import java.io.DataInputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.zip.GZIPInputStream;

/**
 * Effetto "Ballerine": otto sagome di ballerine (ritagliate dai video green screen del pacchetto
 * VirtualDJ "Lets Dance - Silhouettes") che ballano in fila sulla striscia in basso.
 * Colori neon che cambiano a ogni battito, lampo sul colpo, velocità che segue l'energia della musica
 * e riflesso sul pavimento.
 */
final class SilhouetteFx {

    private static final int[] RAW = {R.raw.sil_1, R.raw.sil_2, R.raw.sil_3, R.raw.sil_4,
            R.raw.sil_5, R.raw.sil_6, R.raw.sil_7, R.raw.sil_8};
    /** Ordine in cui le ballerine stanno in fila (alterno pose a terra e in piedi). */
    private static final int[] ORDER = {3, 0, 6, 4, 7, 1, 5, 2};
    private static final float SRC_H = 160f; // altezza dei fotogrammi originali (le sagome mantengono le proporzioni)

    private static volatile Bitmap[][] clips;
    private static volatile int[] clipFps;
    private static volatile boolean loading;

    private final MusicAnalyzer a;
    private final float u;
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
    private final Paint floor = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF dst = new RectF();
    private long last;
    private float phase, flash;
    private int lastBeat, colorStep;

    SilhouetteFx(MusicAnalyzer analyzer, float dp) {
        a = analyzer;
        u = dp;
    }

    /** Carica le sagome in background la prima volta (circa 8 MB di memoria). */
    static void ensureLoaded(final Context c) {
        if (clips != null || loading) return;
        loading = true;
        final Context app = c.getApplicationContext();
        new Thread(() -> {
            Bitmap[][] cl = new Bitmap[RAW.length][];
            int[] fps = new int[RAW.length];
            try {
                for (int k = 0; k < RAW.length; k++) {
                    try (InputStream in = new GZIPInputStream(app.getResources().openRawResource(RAW[k]), 32768)) {
                        DataInputStream d = new DataInputStream(in);
                        if (d.readInt() != 0x53494C31) throw new IllegalStateException("SIL1"); // "SIL1"
                        int w = d.readInt(), h = d.readInt(), n = d.readInt();
                        fps[k] = d.readInt();
                        byte[] row = new byte[w * h];
                        cl[k] = new Bitmap[n];
                        for (int f = 0; f < n; f++) {
                            d.readFully(row);
                            Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8);
                            int stride = bm.getRowBytes();
                            byte[] buf = stride == w ? row : new byte[stride * h];
                            if (stride != w) for (int y = 0; y < h; y++) System.arraycopy(row, y * w, buf, y * stride, w);
                            bm.copyPixelsFromBuffer(ByteBuffer.wrap(buf));
                            cl[k][f] = bm;
                        }
                    }
                }
                clipFps = fps;
                clips = cl;
            } catch (Throwable t) {
                // senza sagome l'effetto mostra solo il pavimento
            } finally {
                loading = false;
            }
        }, "silhouettes").start();
    }

    boolean draw(Context ctx, Canvas c, int w, int h) {
        long now = System.nanoTime();
        float dt = last == 0 ? 0 : Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        boolean running = a.isRunning();

        // Velocità del ballo: lenta a musica ferma, più veloce quando la musica spinge.
        phase += dt * (running ? 0.6f + a.energy * 1.2f : 0.35f);
        if (a.beats != lastBeat) {
            lastBeat = a.beats;
            flash = 1f;
            colorStep++;
        }
        flash = Math.max(0, flash - dt * 4f);

        float floorY = h * 0.80f;
        // Pavimento: linea luminosa e riflesso sfumato.
        floor.setShader(new LinearGradient(0, floorY, 0, h, 0x55FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRect(0, floorY, w, h, floor);
        floor.setShader(null);

        Bitmap[][] cl = clips;
        if (cl == null) {
            ensureLoaded(ctx);
            return true;
        }
        int n = ORDER.length;
        float slot = w / (float) n;
        float scale = (floorY - 4 * u) / SRC_H;
        for (int i = 0; i < n; i++) {
            Bitmap[] frames = cl[ORDER[i]];
            if (frames == null || frames.length == 0) continue;
            int fps = clipFps[ORDER[i]];
            int f = (int) ((phase * fps + i * 7) % frames.length);
            Bitmap bm = frames[f];
            float dw = bm.getWidth() * scale, dh = bm.getHeight() * scale;
            float cx = slot * (i + 0.5f);
            // Colore neon: cambia a ogni battito, ogni ballerina ha la sua tinta.
            float hue = (colorStep * 37 + i * 45) % 360;
            int col = Color.HSVToColor(new float[]{hue, 0.85f - flash * 0.5f, 1f});
            boolean mirror = (i & 1) == 1;
            c.save();
            if (mirror) c.scale(-1, 1, cx, 0);
            // Alone: copia un po' più grande e trasparente.
            float g = 1f + 0.06f + flash * 0.08f;
            dst.set(cx - dw * g / 2, floorY - dh * g, cx + dw * g / 2, floorY);
            paint.setColor((col & 0x00FFFFFF) | ((int) (60 + flash * 90) << 24));
            c.drawBitmap(bm, null, dst, paint);
            // Sagoma piena.
            dst.set(cx - dw / 2, floorY - dh, cx + dw / 2, floorY);
            paint.setColor(col);
            c.drawBitmap(bm, null, dst, paint);
            // Riflesso capovolto sul pavimento.
            c.save();
            c.scale(1, -0.35f, cx, floorY);
            paint.setColor((col & 0x00FFFFFF) | 0x40000000);
            c.drawBitmap(bm, null, dst, paint);
            c.restore();
            c.restore();
        }
        return true;
    }
}
