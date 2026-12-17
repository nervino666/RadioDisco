package it.tvbox.radiodisco;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.Random;

/**
 * Sfondi del launcher disegnati al volo (niente immagini da scaricare): circuiti stampati, microchip,
 * griglia neon, codice binario, spazio… Ogni "variante" usa un seme diverso e cambia il disegno.
 */
final class Wallpapers {

    static final int CLASSIC = 0, PCB_GREEN = 1, CIRCUIT_BLUE = 2, CIRCUIT_NEON = 3, CIRCUIT_AMBER = 4,
            MICROCHIP = 5, NEON_GRID = 6, BINARY = 7, SPACE = 8, BLACK = 9, CUSTOM = 10,
            DISCO70 = 11, FLOOR70 = 12, LASER90 = 13, CLUB2000 = 14, MIRROR = 15,
            PSYCHO60 = 16, VINYL = 17, STAGE = 18;

    static final String[] NAMES = {
            "Classico (blu sfumato)",
            "Circuito stampato verde",
            "Circuito blu luminoso",
            "Circuito neon viola",
            "Circuito ambra",
            "Microchip",
            "Griglia neon anni '80",
            "Codice binario",
            "Spazio stellato",
            "Nero",
            "Immagine personale",
            "Anni '70 · raggi e strisce",
            "Anni '70 · pista luminosa",
            "Anni '90 · laser",
            "Anni 2000 · club",
            "Palla a specchi",
            "Anni '60 · psichedelico",
            "Vinili e note",
            "Luci da palco",
    };

    /** Colore di evidenziazione consigliato per ogni sfondo (usato con "Automatico"). */
    static final int[] ACCENTS = {
            0xFF4FC3F7, 0xFFFFD54F, 0xFF4FC3F7, 0xFFE040FB, 0xFFFFAB40,
            0xFF40C4FF, 0xFFFF4081, 0xFF69F0AE, 0xFFB39DDB, 0xFF4FC3F7, 0xFF4FC3F7,
            0xFFFFB74D, 0xFFFF80AB, 0xFF64FFDA, 0xFFEA80FC, 0xFF80D8FF,
            0xFFFFD740, 0xFFFF6E40, 0xFF40C4FF,
    };

    /** Gli sfondi con disegno hanno bisogno di tessere più scure per restare leggibili. */
    static boolean busy(int style) {
        return style != CLASSIC && style != BLACK;
    }

    static boolean hasVariants(int style) {
        return style >= PCB_GREEN && style <= SPACE;
    }

    private Wallpapers() { }

    static Bitmap render(int style, int w, int h, long seed, String customPath) {
        if (style == CUSTOM && customPath != null) {
            Bitmap custom = BitmapFactory.decodeFile(customPath);
            if (custom != null) return custom;
            style = CLASSIC;
        }
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Random r = new Random(seed * 31 + style);
        float cell = Math.max(20f, h / 28f);
        switch (style) {
            case PCB_GREEN:
                base(c, w, h, 0xFF04170E, 0xFF0A2E1C);
                dots(c, w, h, cell, 0x1A9CCC65);
                circuit(c, w, h, cell, r, 0x80B8943A, 0xC0C9A23F, false, 0xFF101512, 0xFFB0B0B0, 4);
                break;
            case CIRCUIT_BLUE:
                base(c, w, h, 0xFF030912, 0xFF0A1B33);
                circuit(c, w, h, cell, r, 0x8829B6F6, 0xC080D8FF, true, 0xFF07121F, 0xFF4FC3F7, 3);
                break;
            case CIRCUIT_NEON:
                base(c, w, h, 0xFF0A0414, 0xFF1C0A30);
                circuit(c, w, h, cell, r, 0x88E040FB, 0xC0F8BBFF, true, 0xFF12081C, 0xFFE040FB, 3);
                circuit(c, w, h, cell, r, 0x5518FFFF, 0x99B2FFFF, true, 0, 0, 0);
                break;
            case CIRCUIT_AMBER:
                base(c, w, h, 0xFF0F0703, 0xFF261206);
                circuit(c, w, h, cell, r, 0x88FF8F00, 0xC0FFD180, true, 0xFF140A04, 0xFFFFAB40, 3);
                break;
            case MICROCHIP:
                base(c, w, h, 0xFF02070F, 0xFF071A2E);
                microchip(c, w, h, cell, r);
                break;
            case NEON_GRID:
                neonGrid(c, w, h, r);
                break;
            case BINARY:
                base(c, w, h, 0xFF010A05, 0xFF03140B);
                binary(c, w, h, r);
                break;
            case SPACE:
                space(c, w, h, r);
                break;
            case DISCO70:
                seventies(c, w, h, r);
                break;
            case FLOOR70:
                danceFloor(c, w, h, r);
                break;
            case LASER90:
                lasers(c, w, h, r);
                break;
            case CLUB2000:
                club(c, w, h, r);
                break;
            case MIRROR:
                mirrorBall(c, w, h, r);
                break;
            case PSYCHO60:
                psychedelic(c, w, h, r);
                break;
            case VINYL:
                vinyls(c, w, h, r);
                break;
            case STAGE:
                stage(c, w, h, r);
                break;
            case BLACK:
                c.drawColor(0xFF000000);
                return bmp;
            default:
                base(c, w, h, 0xFF0B1118, 0xFF1A2C3F);
                return bmp;
        }
        shade(c, w, h);
        return bmp;
    }

    /** Ritaglia e scurisce un'immagine scelta dall'utente alle dimensioni dello schermo. */
    static Bitmap prepareCustom(String path, int w, int h) { return prepareCustom(path, w, h, null); }

    /**
     * Sfondo personale w×h sempre in proporzione, dalla foto originale (già raddrizzata):
     * - con crop (parte scelta col dito sul cellulare) della stessa forma dello schermo: quella parte;
     * - foto di forma simile allo schermo: la riempie tagliando appena i bordi;
     * - foto di forma diversa (es. copertina quadrata sul TV): intera e in proporzione, con ai lati
     *   la stessa foto sfocata e scura, così non va ingrandita e tagliata (e si sgrana molto meno).
     */
    static Bitmap composeCustom(Bitmap src, int w, int h, RectF crop) {
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint pf = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG);
        float target = w / (float) h;
        if (crop != null) {
            float cw = crop.width() * src.getWidth(), ch = crop.height() * src.getHeight();
            if (ch > 0 && Math.abs((cw / ch) / target - 1f) < 0.03f) {
                android.graphics.Rect s = new android.graphics.Rect(
                        Math.round(crop.left * src.getWidth()), Math.round(crop.top * src.getHeight()),
                        Math.round(crop.right * src.getWidth()), Math.round(crop.bottom * src.getHeight()));
                c.drawBitmap(src, s, new RectF(0, 0, w, h), pf);
                finishCustom(c, w, h);
                return out;
            }
        }
        float ratio = (src.getWidth() / (float) src.getHeight()) / target;
        float cover = Math.max(w / (float) src.getWidth(), h / (float) src.getHeight());
        RectF full = new RectF((w - src.getWidth() * cover) / 2f, (h - src.getHeight() * cover) / 2f,
                (w + src.getWidth() * cover) / 2f, (h + src.getHeight() * cover) / 2f);
        if (ratio > 0.82f && ratio < 1.22f) {
            c.drawBitmap(src, null, full, pf);
        } else {
            // Fondo: la foto rimpicciolita e riallargata (= sfocata), più scura.
            int sw = Math.max(2, Math.round(src.getWidth() / 24f)), sh = Math.max(2, Math.round(src.getHeight() / 24f));
            Bitmap tiny = Bitmap.createScaledBitmap(src, sw, sh, true);
            c.drawBitmap(tiny, null, full, pf);
            tiny.recycle();
            c.drawColor(0x99000000);
            float fit = Math.min(w / (float) src.getWidth(), h / (float) src.getHeight());
            float dw = src.getWidth() * fit, dh = src.getHeight() * fit;
            c.drawBitmap(src, null, new RectF((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f), pf);
        }
        finishCustom(c, w, h);
        return out;
    }

    private static void finishCustom(Canvas c, int w, int h) {
        c.drawColor(0x55000000); // un po' più scura, così le scritte si leggono
        shade(c, w, h);
    }

    /**
     * Sfondo personale w×h dalla foto. crop = parte della foto da usare, in frazioni (0..1) della foto già
     * raddrizzata; null = riempie lo schermo tagliando i bordi in eccesso, centrata.
     */
    static Bitmap prepareCustom(String path, int w, int h, RectF crop) {
        Bitmap src = decode(path, Math.min(2560, Math.max(w, h) * 3 / 2));
        if (src == null) return null;
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint pf = new Paint(Paint.FILTER_BITMAP_FLAG);
        if (crop != null) {
            android.graphics.Rect s = new android.graphics.Rect(
                    Math.round(crop.left * src.getWidth()), Math.round(crop.top * src.getHeight()),
                    Math.round(crop.right * src.getWidth()), Math.round(crop.bottom * src.getHeight()));
            c.drawBitmap(src, s, new RectF(0, 0, w, h), pf);
        } else {
            float scale = Math.max(w / (float) src.getWidth(), h / (float) src.getHeight());
            float dw = src.getWidth() * scale, dh = src.getHeight() * scale;
            RectF dst = new RectF((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f);
            c.drawBitmap(src, null, dst, pf);
        }
        src.recycle();
        c.drawColor(0x55000000); // un po' più scura, così le scritte si leggono
        shade(c, w, h);
        return out;
    }

    /**
     * Apre una foto ridotta (lato più lungo al massimo maxSide circa) e la raddrizza secondo l'EXIF:
     * le foto del telefono spesso sono salvate "di lato" con l'indicazione di girarle.
     */
    static Bitmap decode(String path, int maxSide) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, o);
        if (o.outWidth <= 0 || o.outHeight <= 0) return null;
        int sample = 1;
        while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= maxSide) sample *= 2;
        o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        Bitmap b = BitmapFactory.decodeFile(path, o);
        if (b == null) return null;
        int deg = 0;
        try {
            int or = new android.media.ExifInterface(path).getAttributeInt(
                    android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL);
            if (or == android.media.ExifInterface.ORIENTATION_ROTATE_90) deg = 90;
            else if (or == android.media.ExifInterface.ORIENTATION_ROTATE_180) deg = 180;
            else if (or == android.media.ExifInterface.ORIENTATION_ROTATE_270) deg = 270;
        } catch (Exception ignored) { }
        if (deg == 0) return b;
        android.graphics.Matrix m = new android.graphics.Matrix();
        m.postRotate(deg);
        Bitmap r = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
        if (r != b) b.recycle();
        return r;
    }

    // ---------------------------------------------------------------- pezzi comuni

    private static void base(Canvas c, int w, int h, int dark, int light) {
        Paint p = new Paint();
        p.setShader(new LinearGradient(0, 0, w, h, dark, light, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
    }

    /** Scurisce bordi e parte alta (dove ci sono ora e pulsanti) per tenere tutto leggibile. */
    private static void shade(Canvas c, int w, int h) {
        Paint p = new Paint();
        p.setShader(new LinearGradient(0, 0, 0, h * 0.4f, 0xCC000000, 0x00000000, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h * 0.4f, p);
        p.setShader(new RadialGradient(w / 2f, h / 2f, Math.max(w, h) * 0.75f,
                new int[]{0x00000000, 0x00000000, 0x88000000}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
    }

    private static void dots(Canvas c, int w, int h, float cell, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        for (float y = cell / 2; y < h; y += cell)
            for (float x = cell / 2; x < w; x += cell)
                c.drawCircle(x, y, cell * 0.06f, p);
    }

    private static final int[] DX = {1, 1, 0, -1, -1, -1, 0, 1};
    private static final int[] DY = {0, 1, 1, 1, 0, -1, -1, -1};

    /**
     * Circuito stampato: qualche chip con i piedini da cui partono le piste, più piste libere.
     * Le piste corrono su una griglia, girano di 45° e non si incrociano.
     */
    private static void circuit(Canvas c, int w, int h, float cell, Random r, int traceColor, int padColor,
                                boolean glow, int chipFill, int pinColor, int chips) {
        int cols = (int) (w / cell) + 1, rows = (int) (h / cell) + 1;
        boolean[][] used = new boolean[cols][rows];
        Painter pt = new Painter(c, cell, traceColor, padColor, glow);

        for (int k = 0; k < chips; k++) {
            int cw = 3 + r.nextInt(5), ch = 2 + r.nextInt(3);
            for (int tries = 0; tries < 30; tries++) {
                int x0 = 2 + r.nextInt(Math.max(1, cols - cw - 4)), y0 = 2 + r.nextInt(Math.max(1, rows - ch - 4));
                if (!free(used, x0 - 2, y0 - 2, cw + 4, ch + 4)) continue;
                mark(used, x0 - 1, y0, cw + 3, ch + 1); // i nodi dei piedini (sopra e sotto) restano liberi
                drawChip(c, cell, x0, y0, cw, ch, chipFill, pinColor);
                // Piste che escono dai lati lunghi, tutte nella stessa direzione come un vero bus.
                int[] plan = plan(r, 4 + r.nextInt(14));
                for (int i = 0; i <= cw; i++) {
                    if (r.nextFloat() < 0.8f) pt.walk(used, cols, rows, x0 + i, y0 - 1, 6, plan, true);
                    if (r.nextFloat() < 0.8f) pt.walk(used, cols, rows, x0 + i, y0 + ch + 1, 2, mirror(plan), true);
                }
                break;
            }
        }
        int attempts = cols * rows / 10;
        for (int k = 0; k < attempts; k++) {
            int x = r.nextInt(cols), y = r.nextInt(rows);
            if (used[x][y]) continue;
            int dir = r.nextFloat() < 0.75f ? r.nextInt(4) * 2 : r.nextInt(8);
            pt.walk(used, cols, rows, x, y, dir, plan(r, 2 + r.nextInt(16)), false);
        }
        // Qualche foro passante isolato.
        Paint via = new Paint(Paint.ANTI_ALIAS_FLAG);
        via.setStyle(Paint.Style.STROKE);
        via.setStrokeWidth(cell * 0.07f);
        via.setColor(padColor & 0x77FFFFFF);
        for (int k = 0; k < attempts / 6; k++) {
            int x = r.nextInt(cols), y = r.nextInt(rows);
            if (used[x][y]) continue;
            used[x][y] = true;
            c.drawCircle(x * cell, y * cell, cell * 0.14f, via);
        }
    }

    /** Sequenza di svolte: 0 = dritto, +1/-1 = gira di 45°. */
    private static int[] plan(Random r, int len) {
        int[] p = new int[len];
        int since = 0;
        for (int i = 0; i < len; i++) {
            if (since > 1 && r.nextFloat() < 0.22f) { p[i] = r.nextBoolean() ? 1 : -1; since = 0; }
            since++;
        }
        return p;
    }

    private static int[] mirror(int[] plan) {
        int[] m = new int[plan.length];
        for (int i = 0; i < plan.length; i++) m[i] = -plan[i];
        return m;
    }

    private static boolean free(boolean[][] used, int x, int y, int w, int h) {
        for (int i = x; i < x + w; i++)
            for (int j = y; j < y + h; j++)
                if (i < 0 || j < 0 || i >= used.length || j >= used[0].length || used[i][j]) return false;
        return true;
    }

    private static void mark(boolean[][] used, int x, int y, int w, int h) {
        for (int i = Math.max(0, x); i < Math.min(used.length, x + w); i++)
            for (int j = Math.max(0, y); j < Math.min(used[0].length, y + h); j++)
                used[i][j] = true;
    }

    private static void drawChip(Canvas c, float cell, int x0, int y0, int cw, int ch, int fill, int pin) {
        if (fill == 0) return;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        // Piedini.
        p.setColor(pin);
        float pw = cell * 0.18f, pl = cell; // il piedino arriva fino al nodo da cui parte la pista
        for (int i = 0; i <= cw; i++) {
            float x = (x0 + i) * cell;
            c.drawRect(x - pw, y0 * cell - pl, x + pw, y0 * cell + 2, p);
            c.drawRect(x - pw, (y0 + ch) * cell - 2, x + pw, (y0 + ch) * cell + pl, p);
        }
        // Corpo.
        RectF body = new RectF(x0 * cell - cell * 0.4f, y0 * cell, (x0 + cw) * cell + cell * 0.4f, (y0 + ch) * cell);
        p.setColor(fill);
        c.drawRoundRect(body, cell * 0.15f, cell * 0.15f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(cell * 0.06f);
        p.setColor(pin & 0x55FFFFFF);
        c.drawRoundRect(body, cell * 0.15f, cell * 0.15f, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(pin & 0x66FFFFFF);
        c.drawCircle(body.left + cell * 0.45f, body.top + cell * 0.45f, cell * 0.16f, p);
    }

    /** Disegna le piste (con alone luminoso se richiesto) e le piazzole alle estremità. */
    private static final class Painter {
        final Canvas c;
        final float cell;
        final Paint trace, glowPaint, pad, padHole;

        Painter(Canvas c, float cell, int traceColor, int padColor, boolean glow) {
            this.c = c;
            this.cell = cell;
            trace = new Paint(Paint.ANTI_ALIAS_FLAG);
            trace.setStyle(Paint.Style.STROKE);
            trace.setStrokeWidth(cell * 0.11f);
            trace.setStrokeCap(Paint.Cap.ROUND);
            trace.setStrokeJoin(Paint.Join.ROUND);
            trace.setColor(traceColor);
            if (glow) {
                glowPaint = new Paint(trace);
                glowPaint.setStrokeWidth(cell * 0.32f);
                glowPaint.setColor((traceColor & 0x00FFFFFF) | 0x40000000);
                glowPaint.setMaskFilter(new BlurMaskFilter(cell * 0.3f, BlurMaskFilter.Blur.NORMAL));
            } else {
                glowPaint = null;
            }
            pad = new Paint(Paint.ANTI_ALIAS_FLAG);
            pad.setColor(padColor);
            padHole = new Paint(Paint.ANTI_ALIAS_FLAG);
            padHole.setColor(0xFF000000);
            padHole.setAlpha(170);
        }

        void walk(boolean[][] used, int cols, int rows, int x, int y, int dir, int[] plan, boolean fromPin) {
            if (x < 0 || y < 0 || x >= cols || y >= rows || used[x][y]) return;
            Path path = new Path();
            path.moveTo(x * cell, y * cell);
            used[x][y] = true;
            int sx = x, sy = y, n = 0;
            for (int step : plan) {
                int d = (dir + step + 8) % 8;
                int nx = x + DX[d], ny = y + DY[d];
                if (nx < 0 || ny < 0 || nx >= cols || ny >= rows || used[nx][ny]) break;
                // Niente incroci in diagonale con piste già tracciate.
                if (d % 2 == 1 && used[x + DX[d]][y] && used[x][y + DY[d]]) break;
                dir = d;
                x = nx;
                y = ny;
                used[x][y] = true;
                path.lineTo(x * cell, y * cell);
                n++;
            }
            if (n == 0) {
                if (!fromPin) used[sx][sy] = false;
                return;
            }
            if (glowPaint != null) c.drawPath(path, glowPaint);
            c.drawPath(path, trace);
            if (!fromPin) drawPad(sx, sy);
            drawPad(x, y);
        }

        void drawPad(int x, int y) {
            c.drawCircle(x * cell, y * cell, cell * 0.24f, pad);
            c.drawCircle(x * cell, y * cell, cell * 0.1f, padHole);
        }
    }

    /** Un grande processore al centro con le piste che corrono fino ai bordi dello schermo. */
    private static void microchip(Canvas c, int w, int h, float cell, Random r) {
        int cols = (int) (w / cell) + 1, rows = (int) (h / cell) + 1;
        boolean[][] used = new boolean[cols][rows];
        int size = Math.max(6, rows / 3);
        // In basso a destra, dove di solito la Home ha spazio libero.
        int x0 = cols * 3 / 4 - size / 2, y0 = rows * 2 / 3 - size / 2;
        mark(used, x0 - 1, y0 - 1, size + 3, size + 3);

        Painter pt = new Painter(c, cell, 0xBB40C4FF, 0xFF80D8FF, true);
        for (int i = 1; i < size; i++) {
            int[] up = straightThenTurn(r, rows), down = straightThenTurn(r, rows);
            int[] left = straightThenTurn(r, cols), right = straightThenTurn(r, cols);
            pt.walk(used, cols, rows, x0 + i, y0 - 2, 6, up, true);
            pt.walk(used, cols, rows, x0 + i, y0 + size + 2, 2, down, true);
            pt.walk(used, cols, rows, x0 - 2, y0 + i, 4, left, true);
            pt.walk(used, cols, rows, x0 + size + 2, y0 + i, 0, right, true);
        }
        int attempts = cols * rows / 12;
        for (int k = 0; k < attempts; k++) {
            int x = r.nextInt(cols), y = r.nextInt(rows);
            if (used[x][y]) continue;
            pt.walk(used, cols, rows, x, y, r.nextInt(4) * 2, plan(r, 2 + r.nextInt(10)), false);
        }

        // Processore: alone, piedini, corpo, "die" centrale.
        float L = x0 * cell, T = y0 * cell, S = size * cell;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0x5540C4FF);
        p.setMaskFilter(new BlurMaskFilter(cell * 1.2f, BlurMaskFilter.Blur.NORMAL));
        c.drawRect(L - cell, T - cell, L + S + cell, T + S + cell, p);
        p.setMaskFilter(null);
        p.setColor(0xFF90A4AE);
        float pw = cell * 0.16f;
        for (int i = 1; i < size; i++) {
            float o = i * cell;
            c.drawRect(L + o - pw, T - cell * 2, L + o + pw, T, p);
            c.drawRect(L + o - pw, T + S, L + o + pw, T + S + cell * 2, p);
            c.drawRect(L - cell * 2, T + o - pw, L, T + o + pw, p);
            c.drawRect(L + S, T + o - pw, L + S + cell * 2, T + o + pw, p);
        }
        RectF body = new RectF(L, T, L + S, T + S);
        p.setShader(new LinearGradient(L, T, L + S, T + S, 0xFF1C2A38, 0xFF0A121A, Shader.TileMode.CLAMP));
        c.drawRoundRect(body, cell * 0.3f, cell * 0.3f, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(cell * 0.08f);
        p.setColor(0xAA40C4FF);
        c.drawRoundRect(body, cell * 0.3f, cell * 0.3f, p);
        RectF die = new RectF(L + S * 0.28f, T + S * 0.28f, L + S * 0.72f, T + S * 0.72f);
        p.setStrokeWidth(cell * 0.05f);
        p.setColor(0x6640C4FF);
        c.drawRect(die, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x8840C4FF);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        p.setTextSize(S * 0.1f);
        c.drawText("S912", L + S / 2, T + S / 2 + S * 0.035f, p);
    }

    private static int[] straightThenTurn(Random r, int len) {
        int[] p = new int[len];
        int a = 1 + r.nextInt(5);
        if (a < len) p[a] = r.nextBoolean() ? 1 : -1;
        int b = a + 2 + r.nextInt(4);
        if (b < len) p[b] = -p[a];
        return p;
    }

    /** Griglia in prospettiva con sole al tramonto, stile anni '80. */
    private static void neonGrid(Canvas c, int w, int h, Random r) {
        float horizon = h * 0.55f;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, horizon,
                new int[]{0xFF05020E, 0xFF1A0633, 0xFF4A0E4E}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, horizon, p);
        p.setShader(new LinearGradient(0, horizon, 0, h, 0xFF12031F, 0xFF05010A, Shader.TileMode.CLAMP));
        c.drawRect(0, horizon, w, h, p);
        p.setShader(null);

        // Stelle.
        for (int i = 0; i < 160; i++) {
            p.setColor(0xFFFFFFFF);
            p.setAlpha(40 + r.nextInt(150));
            c.drawCircle(r.nextFloat() * w, r.nextFloat() * horizon * 0.8f, 0.6f + r.nextFloat() * 1.4f, p);
        }

        // Sole a strisce.
        float sr = h * 0.2f, cx = w * (0.3f + r.nextFloat() * 0.4f);
        c.save();
        c.clipRect(0, 0, w, horizon);
        p.setShader(new LinearGradient(0, horizon - sr * 2, 0, horizon, 0xFFFFD54F, 0xFFFF4081, Shader.TileMode.CLAMP));
        c.drawCircle(cx, horizon, sr, p);
        p.setShader(null);
        p.setColor(0xFF2A0840);
        for (int i = 0; i < 6; i++) {
            float y = horizon - sr * 0.08f - i * sr * 0.16f;
            c.drawRect(cx - sr, y, cx + sr, y + sr * 0.025f * (6 - i), p);
        }
        c.restore();

        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(2.5f);
        line.setColor(0xFFFF4081);
        Paint glow = new Paint(line);
        glow.setStrokeWidth(9f);
        glow.setColor(0x66FF4081);
        glow.setMaskFilter(new BlurMaskFilter(8f, BlurMaskFilter.Blur.NORMAL));
        // Linee orizzontali sempre più fitte verso l'orizzonte.
        for (int i = 1; i < 16; i++) {
            float y = horizon + (h - horizon) * (float) Math.pow(i / 15f, 2.2);
            c.drawLine(0, y, w, y, glow);
            c.drawLine(0, y, w, y, line);
        }
        c.drawLine(0, horizon, w, horizon, glow);
        // Linee che convergono verso il punto di fuga.
        for (int i = -24; i <= 24; i++) {
            float xb = cx + i * w / 14f;
            c.drawLine(cx + i * w / 140f, horizon, xb, h, glow);
            c.drawLine(cx + i * w / 140f, horizon, xb, h, line);
        }
    }

    /** Colonne di 0 e 1 più o meno luminose. */
    private static void binary(Canvas c, int w, int h, Random r) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(Typeface.MONOSPACE);
        float size = h / 42f;
        p.setTextSize(size);
        float colW = size * 0.95f;
        for (float x = 0; x < w; x += colW) {
            float bright = r.nextFloat();
            int head = r.nextInt(48);
            int len = 6 + r.nextInt(24);
            for (int row = 0; row * size < h + size; row++) {
                int dist = head - row;
                int alpha;
                if (dist >= 0 && dist < len) alpha = (int) (40 + 180 * bright * (1f - dist / (float) len));
                else alpha = (int) (14 + 20 * bright);
                p.setColor(dist == 0 ? 0xFFCCFFDD : 0xFF00E676);
                p.setAlpha(Math.min(255, alpha));
                c.drawText(r.nextBoolean() ? "1" : "0", x, row * size, p);
            }
        }
    }

    /** Cielo stellato con qualche nebulosa. */
    private static void space(Canvas c, int w, int h, Random r) {
        c.drawColor(0xFF020309);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int[] neb = {0x553949AB, 0x447B1FA2, 0x330097A7, 0x44C2185B};
        for (int i = 0; i < 4; i++) {
            float x = r.nextFloat() * w, y = r.nextFloat() * h, rad = h * (0.35f + r.nextFloat() * 0.45f);
            p.setShader(new RadialGradient(x, y, rad, neb[r.nextInt(neb.length)], 0, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, rad, p);
        }
        p.setShader(null);
        for (int i = 0; i < 900; i++) {
            float s = r.nextFloat();
            p.setColor(s > 0.97f ? 0xFFB3E5FC : s > 0.94f ? 0xFFFFE0B2 : 0xFFFFFFFF);
            p.setAlpha(50 + r.nextInt(206));
            c.drawCircle(r.nextFloat() * w, r.nextFloat() * h, 0.5f + s * s * 1.8f, p);
        }
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < 12; i++) {
            float x = r.nextFloat() * w, y = r.nextFloat() * h;
            glow.setShader(new RadialGradient(x, y, 14, 0x99FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, 14, glow);
            p.setColor(0xFFFFFFFF);
            c.drawCircle(x, y, 2f, p);
        }
    }

    // ---------------------------------------------------------------- modelli disco per epoca

    /** Anni '70: tramonto arancio, raggi dal centro e strisce ondulate color ocra, arancio e marrone. */
    private static void seventies(Canvas c, int w, int h, Random r) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h, new int[]{0xFF1E0B05, 0xFF5A1F0A, 0xFFB34712}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        float cx = w / 2f, cy = h * 0.62f;
        // Raggi alternati.
        int rays = 28;
        for (int i = 0; i < rays; i++) {
            if (i % 2 == 1) continue;
            double a0 = Math.PI * 2 * i / rays, a1 = Math.PI * 2 * (i + 1) / rays;
            Path ray = new Path();
            ray.moveTo(cx, cy);
            ray.lineTo(cx + (float) Math.cos(a0) * w * 1.5f, cy + (float) Math.sin(a0) * w * 1.5f);
            ray.lineTo(cx + (float) Math.cos(a1) * w * 1.5f, cy + (float) Math.sin(a1) * w * 1.5f);
            ray.close();
            p.setColor(0x22FFB74D);
            c.drawPath(ray, p);
        }
        // Sole.
        p.setShader(new RadialGradient(cx, cy, h * 0.3f, new int[]{0xFFFFE082, 0xFFFF9800, 0x00FF6D00}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy, h * 0.3f, p);
        p.setShader(null);
        // Strisce ondulate in basso.
        int[] bands = {0xFFF9A825, 0xFFEF6C00, 0xFFC62828, 0xFF6D2E12, 0xFF3E1A0B};
        float bh = h * 0.055f, base = h * 0.7f;
        for (int b = 0; b < bands.length; b++) {
            Path wave = new Path();
            float y0 = base + b * bh;
            wave.moveTo(0, h);
            for (int x = 0; x <= w; x += 8) {
                float y = y0 + (float) Math.sin(x / (float) w * Math.PI * 2.2 + b * 0.35) * h * 0.035f;
                wave.lineTo(x, y);
            }
            wave.lineTo(w, h);
            wave.close();
            p.setColor(bands[b]);
            c.drawPath(wave, p);
        }
        sparkles(c, w, h * 0.6f, r, 70, 0xFFFFF3E0);
    }

    /** Anni '70: pista da ballo a quadri luminosi in prospettiva, con fari colorati dall'alto. */
    private static void danceFloor(Canvas c, int w, int h, Random r) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        float horizon = h * 0.45f;
        p.setShader(new LinearGradient(0, 0, 0, horizon, 0xFF06020C, 0xFF240A35, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, horizon, p);
        p.setShader(null);
        p.setColor(0xFF07030B);
        c.drawRect(0, horizon, w, h, p);
        int[] cols = {0xFFFF4081, 0xFFFFEA00, 0xFF00E5FF, 0xFF76FF03, 0xFFE040FB, 0xFFFF9100};
        int rows = 9, perRow = 12;
        float vx = w / 2f;
        for (int i = 0; i < rows; i++) {
            float t0 = (float) Math.pow(i / (float) rows, 1.6), t1 = (float) Math.pow((i + 1) / (float) rows, 1.6);
            float y0 = horizon + (h - horizon) * t0, y1 = horizon + (h - horizon) * t1;
            float half0 = w * (0.25f + 0.9f * t0), half1 = w * (0.25f + 0.9f * t1);
            for (int j = 0; j < perRow; j++) {
                float a = j / (float) perRow, b = (j + 1) / (float) perRow;
                Path q = new Path();
                q.moveTo(vx - half0 + 2 * half0 * a, y0);
                q.lineTo(vx - half0 + 2 * half0 * b, y0);
                q.lineTo(vx - half1 + 2 * half1 * b, y1);
                q.lineTo(vx - half1 + 2 * half1 * a, y1);
                q.close();
                int col = cols[r.nextInt(cols.length)];
                int alpha = r.nextFloat() < 0.45f ? 0xDD : 0x33;
                p.setColor((col & 0x00FFFFFF) | (alpha << 24));
                c.drawPath(q, p);
            }
        }
        // Fughe nere tra i quadri.
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setColor(0xFF07030B);
        line.setStrokeWidth(Math.max(2f, h / 300f));
        for (int i = 0; i <= rows; i++) {
            float t = (float) Math.pow(i / (float) rows, 1.6);
            c.drawLine(0, horizon + (h - horizon) * t, w, horizon + (h - horizon) * t, line);
        }
        for (int j = 0; j <= perRow; j++) {
            float a = j / (float) perRow;
            c.drawLine(vx - w * 0.25f + 2 * w * 0.25f * a, horizon, vx - w * 1.15f + 2 * w * 1.15f * a, h, line);
        }
        // Fari dall'alto.
        for (int k = 0; k < 4; k++) {
            float x = w * (0.12f + 0.25f * k);
            Path beam = new Path();
            beam.moveTo(x - w * 0.01f, 0);
            beam.lineTo(x + w * 0.01f, 0);
            beam.lineTo(x + w * 0.12f, horizon * 1.4f);
            beam.lineTo(x - w * 0.12f, horizon * 1.4f);
            beam.close();
            int col = cols[(k * 2 + 1) % cols.length];
            p.setShader(new LinearGradient(0, 0, 0, horizon * 1.4f, (col & 0x00FFFFFF) | 0x55000000, col & 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawPath(beam, p);
        }
        p.setShader(null);
    }

    /** Anni '90: buio blu, fasci laser verdi, ciano e fucsia che partono dal basso, forme geometriche. */
    private static void lasers(Canvas c, int w, int h, Random r) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h, 0xFF010208, 0xFF0A0F2A, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w / 2f, h, h * 0.9f, 0x3300E5FF, 0x00000000, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p); // foschia
        p.setShader(null);
        int[] cols = {0xFF00FF66, 0xFF00E5FF, 0xFFFF00C8, 0xFFFFFF00};
        float[][] src = {{0, h}, {w, h}, {w / 2f, h}, {w * 0.25f, h}, {w * 0.75f, h}};
        Paint glow = new Paint(Paint.ANTI_ALIAS_FLAG);
        glow.setStrokeCap(Paint.Cap.ROUND);
        glow.setMaskFilter(new BlurMaskFilter(h / 90f, BlurMaskFilter.Blur.NORMAL));
        Paint core = new Paint(Paint.ANTI_ALIAS_FLAG);
        core.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 26; i++) {
            float[] s = src[r.nextInt(src.length)];
            float tx = r.nextFloat() * w, ty = r.nextFloat() * h * 0.5f;
            int col = cols[r.nextInt(cols.length)];
            glow.setColor((col & 0x00FFFFFF) | 0x66000000);
            glow.setStrokeWidth(h / 140f);
            c.drawLine(s[0], s[1], tx, ty, glow);
            core.setColor((col & 0x00FFFFFF) | 0xCC000000);
            core.setStrokeWidth(Math.max(1.5f, h / 700f));
            c.drawLine(s[0], s[1], tx, ty, core);
        }
        // Forme anni '90: triangoli e zigzag semitrasparenti.
        Paint shape = new Paint(Paint.ANTI_ALIAS_FLAG);
        shape.setStyle(Paint.Style.STROKE);
        shape.setStrokeWidth(h / 220f);
        for (int i = 0; i < 9; i++) {
            float x = r.nextFloat() * w, y = r.nextFloat() * h, s = h * (0.04f + r.nextFloat() * 0.06f);
            shape.setColor((cols[r.nextInt(cols.length)] & 0x00FFFFFF) | 0x66000000);
            Path pa = new Path();
            if (i % 2 == 0) {
                pa.moveTo(x, y - s); pa.lineTo(x + s, y + s); pa.lineTo(x - s, y + s); pa.close();
            } else {
                pa.moveTo(x - s * 1.5f, y);
                for (int k = 1; k <= 6; k++) pa.lineTo(x - s * 1.5f + k * s * 0.5f, y + (k % 2 == 1 ? -s * 0.4f : s * 0.4f));
            }
            c.drawPath(pa, shape);
        }
    }

    /** Anni 2000: viola e blu con luci sfocate (bokeh) e scie luminose in diagonale. */
    private static void club(Canvas c, int w, int h, Random r) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, w, h, new int[]{0xFF0B0320, 0xFF2A0A4A, 0xFF0A1A4A}, null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        int[] cols = {0xFFEA80FC, 0xFF80D8FF, 0xFFFF80AB, 0xFFB388FF, 0xFF84FFFF};
        for (int i = 0; i < 70; i++) {
            float x = r.nextFloat() * w, y = r.nextFloat() * h, rad = h * (0.015f + r.nextFloat() * 0.07f);
            int col = cols[r.nextInt(cols.length)];
            int a = 0x22 + r.nextInt(0x50);
            p.setShader(new RadialGradient(x, y, rad, new int[]{(col & 0x00FFFFFF) | (a << 24), (col & 0x00FFFFFF) | ((a / 2) << 24), col & 0x00FFFFFF},
                    new float[]{0f, 0.8f, 1f}, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, rad, p);
        }
        p.setShader(null);
        Paint streak = new Paint(Paint.ANTI_ALIAS_FLAG);
        streak.setStrokeWidth(h / 160f);
        streak.setMaskFilter(new BlurMaskFilter(h / 120f, BlurMaskFilter.Blur.NORMAL));
        for (int i = 0; i < 7; i++) {
            float y = r.nextFloat() * h * 1.4f - h * 0.2f;
            streak.setShader(new LinearGradient(0, y, w, y - h * 0.5f, 0x00FFFFFF, (cols[i % cols.length] & 0x00FFFFFF) | 0x88000000, Shader.TileMode.MIRROR));
            c.drawLine(0, y, w, y - h * 0.5f, streak);
        }
    }

    /** Riflessi di una palla a specchi: tante macchie di luce su fondo blu notte, alone in alto. */
    private static void mirrorBall(Canvas c, int w, int h, Random r) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h, 0xFF050814, 0xFF0C1230, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(new RadialGradient(w / 2f, 0, h * 0.7f, 0x55B3E5FC, 0x00000000, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        int[] cols = {0xFFFFFFFF, 0xFFB3E5FC, 0xFFFFF59D, 0xFFF8BBD0, 0xFFE1BEE7};
        for (int i = 0; i < 420; i++) {
            float x = r.nextFloat() * w, y = r.nextFloat() * h;
            float s = h * (0.004f + r.nextFloat() * 0.012f);
            p.setColor((cols[r.nextInt(cols.length)] & 0x00FFFFFF) | ((0x40 + r.nextInt(0xA0)) << 24));
            c.save();
            c.rotate(r.nextFloat() * 90, x, y);
            c.drawRect(x - s, y - s * 0.6f, x + s, y + s * 0.6f, p);
            c.restore();
        }
        sparkles(c, w, h, r, 40, 0xFFFFFFFF);
    }

    /** Piccoli luccichii a croce. */
    private static void sparkles(Canvas c, int w, float h, Random r, int n, int color) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < n; i++) {
            float x = r.nextFloat() * w, y = r.nextFloat() * h, s = 3 + r.nextFloat() * 9;
            p.setColor((color & 0x00FFFFFF) | ((0x60 + r.nextInt(0x9F)) << 24));
            p.setStrokeWidth(1.2f + s / 8f);
            c.drawLine(x - s, y, x + s, y, p);
            c.drawLine(x, y - s, x, y + s, p);
        }
    }

    /** Anni '60: cerchi concentrici ondulati in colori accesi, stile op-art psichedelico. */
    private static void psychedelic(Canvas c, int w, int h, Random r) {
        c.drawColor(0xFF1A0626);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        int[] cols = {0xFFFF6F00, 0xFFFFD600, 0xFFD500F9, 0xFF00E5FF, 0xFFFF1744, 0xFF76FF03};
        float cx = w * (0.35f + r.nextFloat() * 0.3f), cy = h * (0.4f + r.nextFloat() * 0.2f);
        float maxR = (float) Math.hypot(w, h);
        int rings = 26;
        for (int i = rings; i >= 1; i--) {
            float base = maxR * i / rings;
            Path wave = new Path();
            for (int k = 0; k <= 180; k++) {
                double a = Math.PI * 2 * k / 180;
                float rr = base * (1f + 0.06f * (float) Math.sin(a * 6 + i * 0.7));
                float x = cx + (float) Math.cos(a) * rr, y = cy + (float) Math.sin(a) * rr;
                if (k == 0) wave.moveTo(x, y); else wave.lineTo(x, y);
            }
            wave.close();
            p.setColor(cols[i % cols.length]);
            c.drawPath(wave, p);
        }
        // Velo scuro, così colori così forti non disturbano le scritte.
        c.drawColor(0x88000000);
    }

    /** Dischi in vinile sparsi con le etichette colorate e note musicali. */
    private static void vinyls(Canvas c, int w, int h, Random r) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, w, h, 0xFF120A1E, 0xFF2B0F2E, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        int[] labels = {0xFFFF6E40, 0xFFFFD740, 0xFF40C4FF, 0xFFE040FB, 0xFF69F0AE};
        for (int i = 0; i < 7; i++) {
            float x = r.nextFloat() * w, y = r.nextFloat() * h, rad = h * (0.16f + r.nextFloat() * 0.18f);
            p.setColor(0xFF0B0B0D);
            c.drawCircle(x, y, rad, p);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, rad / 90f));
            for (float k = 0.4f; k < 0.98f; k += 0.035f) {
                p.setColor(k % 0.14f < 0.035f ? 0x33FFFFFF : 0x1AFFFFFF);
                c.drawCircle(x, y, rad * k, p);
            }
            p.setStyle(Paint.Style.FILL);
            // Riflesso.
            p.setShader(new LinearGradient(x - rad, y - rad, x + rad, y + rad,
                    new int[]{0x00FFFFFF, 0x22FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
            c.drawCircle(x, y, rad, p);
            p.setShader(null);
            p.setColor(labels[r.nextInt(labels.length)]);
            c.drawCircle(x, y, rad * 0.33f, p);
            p.setColor(0xFF0B0B0D);
            c.drawCircle(x, y, rad * 0.04f, p);
        }
        // Note musicali.
        Paint note = new Paint(Paint.ANTI_ALIAS_FLAG);
        note.setTextAlign(Paint.Align.CENTER);
        String[] glyphs = {"♪", "♫", "♬", "♩"};
        for (int i = 0; i < 26; i++) {
            note.setTextSize(h * (0.03f + r.nextFloat() * 0.05f));
            note.setColor((labels[r.nextInt(labels.length)] & 0x00FFFFFF) | ((0x50 + r.nextInt(0x70)) << 24));
            c.drawText(glyphs[r.nextInt(glyphs.length)], r.nextFloat() * w, r.nextFloat() * h, note);
        }
        c.drawColor(0x44000000);
    }

    /** Palco: traliccio in alto con fari colorati, fasci nella nebbia e pubblico in controluce. */
    private static void stage(Canvas c, int w, int h, Random r) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h, 0xFF03040C, 0xFF0D1030, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        int[] cols = {0xFF40C4FF, 0xFFFF4081, 0xFFFFD740, 0xFF7C4DFF, 0xFF69F0AE, 0xFFFF6E40};
        float trussY = h * 0.06f;
        int n = 9;
        for (int i = 0; i < n; i++) {
            float x = w * (i + 0.5f) / n;
            int col = cols[r.nextInt(cols.length)];
            float tx = x + (r.nextFloat() - 0.5f) * w * 0.5f, spread = w * (0.05f + r.nextFloat() * 0.06f);
            Path beam = new Path();
            beam.moveTo(x - 4, trussY);
            beam.lineTo(x + 4, trussY);
            beam.lineTo(tx + spread, h);
            beam.lineTo(tx - spread, h);
            beam.close();
            p.setShader(new LinearGradient(0, trussY, 0, h, (col & 0x00FFFFFF) | 0x66000000, col & 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawPath(beam, p);
            p.setShader(new RadialGradient(x, trussY, h * 0.03f, (col & 0x00FFFFFF) | 0xFF000000, col & 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawCircle(x, trussY, h * 0.03f, p);
        }
        p.setShader(null);
        // Traliccio.
        Paint truss = new Paint(Paint.ANTI_ALIAS_FLAG);
        truss.setColor(0xFF3A3F4A);
        truss.setStrokeWidth(Math.max(2f, h / 300f));
        float th = h * 0.025f;
        c.drawLine(0, trussY - th, w, trussY - th, truss);
        c.drawLine(0, trussY - th * 0.2f, w, trussY - th * 0.2f, truss);
        for (float x = 0; x < w; x += th * 1.4f) c.drawLine(x, trussY - th, x + th * 0.7f, trussY - th * 0.2f, truss);
        // Pubblico in controluce: teste e braccia alzate.
        Paint crowd = new Paint(Paint.ANTI_ALIAS_FLAG);
        crowd.setColor(0xFF020206);
        float baseY = h * 0.93f;
        c.drawRect(0, baseY, w, h, crowd);
        for (float x = -20; x < w + 20; x += h * (0.035f + r.nextFloat() * 0.02f)) {
            float hr = h * (0.022f + r.nextFloat() * 0.01f), hy = baseY - hr * (0.6f + r.nextFloat() * 0.8f);
            c.drawCircle(x, hy, hr, crowd);
            c.drawRect(x - hr * 1.3f, hy, x + hr * 1.3f, h, crowd);
            if (r.nextFloat() < 0.3f) {
                crowd.setStrokeWidth(hr * 0.5f);
                crowd.setStrokeCap(Paint.Cap.ROUND);
                c.drawLine(x + hr, hy, x + hr * 1.8f, hy - hr * 3.2f, crowd);
            }
        }
    }
}