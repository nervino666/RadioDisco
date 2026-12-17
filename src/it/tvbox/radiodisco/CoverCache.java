package it.tvbox.radiodisco;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Copertine dei brani lette dai tag (immagine incorporata nell'MP3/M4A/FLAC), ridotte a miniatura.
 * Si caricano una alla volta in background e restano in memoria (max ~8 MB).
 */
final class CoverCache {

    interface Callback { void onCover(String path, Bitmap cover); }

    private static final int SIZE = 160; // lato della miniatura in pixel
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(8 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private static final Set<String> NONE = Collections.synchronizedSet(new HashSet<>());
    private static final Set<String> PENDING = new HashSet<>();
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor();
    private static final Handler UI = new Handler(Looper.getMainLooper());

    private CoverCache() { }

    /** Copertina già pronta, oppure null. */
    static Bitmap get(String path) { return CACHE.get(path); }

    /** True se il brano non ha copertina (già controllato). */
    static boolean hasNone(String path) { return NONE.contains(path); }

    /** Carica la copertina in background; cb viene chiamato sul thread principale (anche con null). */
    static void load(final String path, final Callback cb) {
        if (path == null) return;
        Bitmap b = CACHE.get(path);
        if (b != null || NONE.contains(path)) { cb.onCover(path, b); return; }
        synchronized (PENDING) { if (!PENDING.add(path)) return; }
        EXEC.execute(() -> {
            Bitmap res = decode(path);
            UI.post(() -> {
                synchronized (PENDING) { PENDING.remove(path); }
                if (res != null) CACHE.put(path, res); else NONE.add(path);
                cb.onCover(path, res);
            });
        });
    }

    private static Bitmap decode(String path) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(path);
            byte[] art = r.getEmbeddedPicture();
            if (art == null) return null;
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(art, 0, art.length, o);
            int sample = 1;
            while (Math.min(o.outWidth, o.outHeight) / (sample * 2) >= SIZE) sample *= 2;
            o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            Bitmap b = BitmapFactory.decodeByteArray(art, 0, art.length, o);
            if (b == null) return null;
            // Ritaglio quadrato al centro e riduco alla misura della miniatura.
            int side = Math.min(b.getWidth(), b.getHeight());
            Bitmap sq = Bitmap.createBitmap(b, (b.getWidth() - side) / 2, (b.getHeight() - side) / 2, side, side);
            Bitmap out = side > SIZE ? Bitmap.createScaledBitmap(sq, SIZE, SIZE, true) : sq;
            if (out != sq) sq.recycle();
            if (sq != b && out != b) b.recycle();
            return out;
        } catch (Throwable t) {
            return null;
        } finally {
            try { r.release(); } catch (Throwable ignored) { }
        }
    }
}
