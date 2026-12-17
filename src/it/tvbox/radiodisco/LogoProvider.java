package it.tvbox.radiodisco;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.ParcelFileDescriptor;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;

/**
 * Immagini per Android Auto (l'auto le chiede con un indirizzo content://), disegnate con lo stile di Radio Disco:
 *  /genre/<n>            riquadro del genere: luce colorata, solchi di vinile, emoji con ombra (n = generi: Preferiti);
 *  /card/<nome>?w=&r=    radio: il suo logo su una "cartolina" scura con alone colorato; senza logo, le iniziali.
 * Le immagini pronte restano in cache, così l'auto le riceve subito le volte dopo.
 */
public class LogoProvider extends ContentProvider {

    static final String AUTHORITY = "it.tvbox.radiodisco.logos";
    private static final int SIZE = 384;
    private static final String VER = "v4"; // cambia quando cambia il disegno: rifà le immagini in cache

    /** Emoji di ogni genere (stesso ordine di RadioActivity.GENRE_NAMES), l'ultima è Preferiti. */
    static final String[] GENRE_ICONS = {"📻", "📍", "🎤", "🌟", "💃", "🎛", "🎸", "🌼", "🕺", "💿", "📀",
            "🎙", "🎷", "🎺", "🍸", "🎧", "🌴", "🎻", "📰", "🛼", "⭐"};
    /** Colori (chiaro, scuro) di ogni genere, scelti a mano perché stiano bene vicini. */
    private static final int[][] GENRE_COLORS = {
            {0xFF42A5F5, 0xFF0D2B6B}, {0xFF26C6DA, 0xFF004D57}, {0xFF66BB6A, 0xFF0E3D14}, {0xFFFF6E9C, 0xFF6A0F33},
            {0xFFE040FB, 0xFF3F0A5C}, {0xFF7C4DFF, 0xFF1A0A55}, {0xFFFF7043, 0xFF5A1300}, {0xFFFFCA28, 0xFF6B3D00},
            {0xFFEC407A, 0xFF4A0626}, {0xFF29B6F6, 0xFF06304D}, {0xFFAB47BC, 0xFF2E0B3A}, {0xFFFFA726, 0xFF5A2600},
            {0xFF8D6E63, 0xFF2B1A14}, {0xFFFF5252, 0xFF4D0606}, {0xFF4DB6AC, 0xFF0A3A35}, {0xFF9CCC65, 0xFF243D0B},
            {0xFFFFB74D, 0xFF5C2A00}, {0xFFB39DDB, 0xFF2A1F4A}, {0xFF90A4AE, 0xFF1C2830}, {0xFFEF5350, 0xFF4A0A0A}, {0xFFFFD54F, 0xFF8A4B00}};

    /** Sfondo scelto (stile_seme): fa da fondo ai loghi delle radio in auto. Lo aggiorna il servizio di Android Auto. */
    static volatile String background = "";

    static void readBackground(android.content.SharedPreferences prefs) {
        background = prefs.getInt("radio_bg", Wallpapers.NEON_GRID) + "_" + prefs.getLong("bg_seed", 1);
    }

    /** Anteprima di uno sfondo (per il menu Sfondo in auto). */
    static Uri wallUri(int style, long seed) { return wallUri(style, seed, null); }

    /** label = nome scritto al centro dell'anteprima (con ✓ se è lo sfondo attivo). */
    static Uri wallUri(int style, long seed, String label) {
        Uri.Builder b = new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("wall")
                .appendPath(VER + "_" + style + "_" + seed);
        if (label != null) b.appendQueryParameter("n", label);
        return mark(b).build();
    }

    /** Miniatura di una foto del telefono (per scegliere l'immagine personale dall'auto). */
    static Uri imgUri(String path, boolean active) {
        Uri.Builder b = new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("img")
                .appendPath(VER + "_" + Integer.toHexString(path.hashCode())).appendQueryParameter("p", path);
        if (active) b.appendQueryParameter("a", "1");
        return b.build();
    }

    static Uri genreUri(int g) {
        String n = g >= 0 && g < RadioActivity.GENRE_NAMES.length ? RadioActivity.GENRE_NAMES[g] : "Preferiti";
        return mark(new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("genre")
                .appendPath(VER + "_" + g).appendQueryParameter("n", n)).build();
    }

    /** Riquadro di una regione (colori e 📍 del genere Regioni, con il nome della regione e quante radio ha). */
    static Uri regionUri(int r, int count) {
        String n = RadioOnline.REGION_NAMES[r] + " (" + count + ")";
        return mark(new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("genre")
                .appendPath(VER + "_" + RadioOnline.REGION_GENRE).appendQueryParameter("n", n)
                .appendQueryParameter("e", RadioOnline.REGION_ICONS[r])
                .appendQueryParameter("i", String.valueOf(RadioOnline.regionIconRes(r)))).build();
    }

    /** Immagini "compatte" per gli elenchi: niente scritta dentro, icona più grande (il nome è accanto). */
    static volatile boolean compact = false;
    /** Quanto è grande il disegno dentro il riquadro (il resto è trasparente): un po' più piccolo, meno ingombrante. */
    private static final float SCALE = 0.8f;

    private static Uri.Builder mark(Uri.Builder b) { return compact ? b.appendQueryParameter("c", "1") : b; }

    /** Scritta bianca centrata (si rimpicciolisce finché ci sta; se è lunghissima va su due righe). */
    private static void drawLabel(Canvas c, String text, float cy, float maxSize) {
        if (text == null || text.isEmpty()) return;
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFFFFFFFF);
        p.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        p.setTextAlign(Paint.Align.CENTER);
        p.setShadowLayer(SIZE / 40f, 0, SIZE / 120f, 0xCC000000);
        float max = SIZE * 0.86f, ts = maxSize;
        p.setTextSize(ts);
        while (p.measureText(text) > max && ts > SIZE * 0.1f) { ts -= 2; p.setTextSize(ts); }
        if (p.measureText(text) <= max) { c.drawText(text, SIZE / 2f, cy, p); return; }
        // Due righe, spezzando allo spazio più vicino a metà.
        int mid = text.length() / 2, cut = -1;
        for (int d = 0; d < mid && cut < 0; d++) {
            if (mid + d < text.length() && text.charAt(mid + d) == ' ') cut = mid + d;
            else if (mid - d > 0 && text.charAt(mid - d) == ' ') cut = mid - d;
        }
        String a = cut > 0 ? text.substring(0, cut) : text.substring(0, mid), b = cut > 0 ? text.substring(cut + 1) : text.substring(mid);
        while ((p.measureText(a) > max || p.measureText(b) > max) && ts > SIZE * 0.07f) { ts -= 2; p.setTextSize(ts); }
        c.drawText(a, SIZE / 2f, cy - ts * 0.55f, p);
        c.drawText(b, SIZE / 2f, cy + ts * 0.55f, p);
    }

    /**
     * Icona di un preset dell'equalizzatore (-1 = spento): le 5 barre del mixer all'altezza del preset.
     * Nel nome c'è anche la curva, così "Personale" si ridisegna quando cambia.
     */
    static Uri eqUri(android.content.SharedPreferences prefs, int preset) { return eqUri(prefs, preset, false); }

    /** active = preset in uso: nel riquadro compare "✓". */
    static Uri eqUri(android.content.SharedPreferences prefs, int preset, boolean active) {
        String curve = preset < 0 ? "off" : java.util.Arrays.toString(AudioEq.gainsOf(prefs, preset)).replaceAll("[^0-9,-]", "");
        Uri.Builder b = new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("eq")
                .appendPath(VER + "_" + preset).appendQueryParameter("g", curve).appendQueryParameter("s", "2")
                .appendQueryParameter("n", (active ? "✓ " : "") + (preset < 0 ? "Spento" : AudioEq.PRESETS[Math.min(preset, AudioEq.PRESETS.length - 1)]));
        return mark(b).build();
    }

    /** Logo di una voce (radio) per l'auto: il logo del sito, oppure quello disegnato nell'app, oppure le iniziali. */
    static Uri stationUri(Object[] s) {
        Uri.Builder b = new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("card")
                .appendPath(VER + "_" + s[0]);
        if (!background.isEmpty()) b.appendQueryParameter("b", background);
        if (RadioOnline.isFavorite((String) s[0])) b.appendQueryParameter("f", "1");
        if (s.length > 4 && s[4] instanceof String && !((String) s[4]).isEmpty()) b.appendQueryParameter("w", (String) s[4]);
        else if ((Integer) s[2] != R.drawable.ic_radio) b.appendQueryParameter("r", String.valueOf(s[2]));
        return mark(b).build();
    }

    static Uri resUri(int res) {
        return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("card")
                .appendPath(VER + "_Radio Disco").appendQueryParameter("r", String.valueOf(res)).build();
    }


    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        java.util.List<String> seg = uri.getPathSegments();
        if (seg.size() < 2) throw new FileNotFoundException(uri.toString());
        String kind = seg.get(0), arg = seg.get(1);
        boolean small = "1".equals(uri.getQueryParameter("c"));
        File dir = new File(getContext().getCacheDir(), "aa");
        dir.mkdirs();
        File f = new File(dir, kind + "_" + Integer.toHexString(uri.toString().hashCode()) + ".png");
        if (!f.exists() || f.length() == 0) {
            Bitmap b = null;
            try {
                String name = arg.startsWith(VER + "_") ? arg.substring(VER.length() + 1) : arg;
                if ("genre".equals(kind)) b = genreTile(Integer.parseInt(name), small ? null : uri.getQueryParameter("n"),
                        uri.getQueryParameter("e"), iconRes(uri.getQueryParameter("i")));
                else if ("card".equals(kind)) b = stationCard(name, uri.getQueryParameter("w"), uri.getQueryParameter("r"),
                        uri.getQueryParameter("b"), "1".equals(uri.getQueryParameter("f")), small);
                else if ("img".equals(kind)) b = photoTile(uri.getQueryParameter("p"), "1".equals(uri.getQueryParameter("a")));
                else if ("wall".equals(kind)) b = wallTile(name, small ? null : uri.getQueryParameter("n"));
                else if ("eq".equals(kind)) b = eqTile(Integer.parseInt(name), uri.getQueryParameter("g"), small ? null : uri.getQueryParameter("n"));
            } catch (Throwable ignored) { }
            if (b == null) throw new FileNotFoundException(uri.toString());
            if (SCALE < 1f) {
                // Disegno rimpicciolito al centro, con margine trasparente intorno.
                Bitmap shrunk = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
                float m = SIZE * (1f - SCALE) / 2f;
                new Canvas(shrunk).drawBitmap(b, null, new RectF(m, m, SIZE - m, SIZE - m), new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
                b.recycle();
                b = shrunk;
            }
            try (FileOutputStream os = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, os); }
            catch (Exception e) { throw new FileNotFoundException(e.toString()); }
            b.recycle();
        }
        return ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY);
    }

    // ---------------------------------------------------------------- riquadri dei generi

    private static int iconRes(String s) {
        try { return s == null ? 0 : Integer.parseInt(s); } catch (NumberFormatException e) { return 0; }
    }

    /** Contesto per disegnare le icone delle risorse (impostato in onCreate del provider). */
    private static android.content.Context appContext;

    @Override
    public boolean onCreate() {
        appContext = getContext() == null ? null : getContext().getApplicationContext();
        return true;
    }

    /**
     * emoji = icona al posto di quella del genere (es. quella della regione); null = icona del genere.
     * res = icona disegnata (es. maschera dei Mamuthones) al posto dell'emoji; 0 = nessuna.
     */
    private static Bitmap genreTile(int g, String label, String emoji, int res) {
        int idx = Math.max(0, Math.min(GENRE_ICONS.length - 1, g));
        int light = GENRE_COLORS[idx][0], dark = GENRE_COLORS[idx][1];
        Bitmap out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF box = new RectF(0, 0, SIZE, SIZE);
        float r = SIZE * 0.18f;
        // Fondo: luce dall'alto a sinistra che sfuma nel colore scuro.
        p.setShader(new RadialGradient(SIZE * 0.3f, SIZE * 0.25f, SIZE * 1.1f,
                new int[]{light, mix(light, dark, 0.55f), dark}, new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
        c.drawRoundRect(box, r, r, p);
        p.setShader(null);
        c.save();
        android.graphics.Path clip = new android.graphics.Path();
        clip.addRoundRect(box, r, r, android.graphics.Path.Direction.CW);
        c.clipPath(clip);
        // Disco in vinile che esce dall'angolo in basso a destra, con i solchi.
        float cx = SIZE * 0.92f, cy = SIZE * 0.92f, vr = SIZE * 0.62f;
        p.setColor(0x55000000);
        c.drawCircle(cx, cy, vr, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(SIZE / 192f);
        for (float rr = vr * 0.35f; rr < vr; rr += SIZE / 40f) {
            p.setColor(0x22FFFFFF);
            c.drawCircle(cx, cy, rr, p);
        }
        p.setStyle(Paint.Style.FILL);
        p.setColor(mix(light, 0xFFFFFFFF, 0.2f));
        c.drawCircle(cx, cy, vr * 0.22f, p);
        p.setColor(0xFF111111);
        c.drawCircle(cx, cy, vr * 0.04f, p);
        // Riflesso lucido in alto.
        p.setShader(new LinearGradient(0, 0, 0, SIZE * 0.5f, 0x40FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, SIZE, SIZE * 0.5f, p);
        p.setShader(null);
        c.restore();
        // Emoji più piccola in alto, con ombra morbida; sotto, al centro, il nome del genere.
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(SIZE * (label == null ? 0.46f : 0.28f));
        Paint.FontMetrics fm = p.getFontMetrics();
        float tx = SIZE / 2f, ty = SIZE * (label == null ? 0.48f : 0.34f) - (fm.ascent + fm.descent) / 2f;
        p.setShadowLayer(SIZE / 24f, 0, SIZE / 64f, 0x99000000);
        android.graphics.drawable.Drawable icon = null;
        if (res != 0 && appContext != null) try { icon = appContext.getDrawable(res); } catch (Exception ignored) { }
        if (icon != null) {
            // Icona disegnata, grande come l'emoji e nello stesso punto.
            float s = p.getTextSize() * 1.1f, cyIcon = ty + (fm.ascent + fm.descent) / 2f;
            icon.setBounds((int) (tx - s / 2), (int) (cyIcon - s / 2), (int) (tx + s / 2), (int) (cyIcon + s / 2));
            icon.draw(c);
        } else {
            c.drawText(emoji != null && !emoji.isEmpty() ? emoji : GENRE_ICONS[idx], tx, ty, p);
        }
        p.clearShadowLayer();
        drawLabel(c, label, SIZE * 0.76f, SIZE * 0.15f);
        // Bordo sottile chiaro.
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(SIZE / 128f);
        p.setColor(0x40FFFFFF);
        c.drawRoundRect(new RectF(1, 1, SIZE - 1, SIZE - 1), r, r, p);
        return out;
    }

    // ---------------------------------------------------------------- icone dell'equalizzatore

    /** Colore di ogni preset (Piatto, Disco, Dance, Techno, Bassi, Voce, Rock, Pop, Personale). */
    private static final int[] EQ_COLORS = {0xFF90A4AE, 0xFFE040FB, 0xFFFF4081, 0xFF7C4DFF, 0xFFFF6D00,
            0xFF26C6DA, 0xFFFF5252, 0xFFFFCA28, 0xFF66BB6A};

    private static Bitmap eqTile(int preset, String curve, String label) {
        boolean off = preset < 0;
        int accent = off ? 0xFF607D8B : EQ_COLORS[Math.max(0, Math.min(EQ_COLORS.length - 1, preset))];
        Bitmap out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        RectF box = new RectF(0, 0, SIZE, SIZE);
        float r = SIZE * 0.18f;
        p.setShader(new LinearGradient(0, 0, 0, SIZE, 0xFF241A36, 0xFF0B0812, Shader.TileMode.CLAMP));
        c.drawRoundRect(box, r, r, p);
        p.setShader(new RadialGradient(SIZE / 2f, SIZE * 0.6f, SIZE * 0.7f,
                (accent & 0x00FFFFFF) | 0x77000000, accent & 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRoundRect(box, r, r, p);
        p.setShader(null);
        if (off) {
            // Spento: simbolo di accensione grigio.
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(SIZE * 0.06f);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setColor(0xFFCFD8DC);
            if (label == null) {
                c.drawArc(new RectF(SIZE * 0.28f, SIZE * 0.28f, SIZE * 0.72f, SIZE * 0.72f), -60, 300, false, p);
                c.drawLine(SIZE / 2f, SIZE * 0.22f, SIZE / 2f, SIZE * 0.48f, p);
            } else {
                c.drawArc(new RectF(SIZE * 0.38f, SIZE * 0.16f, SIZE * 0.62f, SIZE * 0.40f), -60, 300, false, p);
                c.drawLine(SIZE / 2f, SIZE * 0.13f, SIZE / 2f, SIZE * 0.27f, p);
            }
        } else {
            int[] g = new int[AudioEq.FREQS.length];
            if (curve != null) {
                String[] s = curve.split(",");
                for (int i = 0; i < g.length && i < s.length; i++) try { g[i] = Integer.parseInt(s[i].trim()); } catch (Exception ignored) { }
            }
            // Cinque cursori: binario, barra colorata dallo 0 al livello e manopola bianca.
            // Cursori piccoli in alto: al centro del riquadro c'è il nome del preset.
            boolean big = label == null;
            float left = SIZE * (big ? 0.16f : 0.3f), right = SIZE * (big ? 0.84f : 0.7f),
                    top = SIZE * (big ? 0.2f : 0.12f), bottom = SIZE * (big ? 0.8f : 0.44f);
            float col = (right - left) / g.length, mid = (top + bottom) / 2f;
            p.setStrokeCap(Paint.Cap.ROUND);
            for (int i = 0; i < g.length; i++) {
                float cx = left + col * i + col / 2f;
                float y = mid - g[i] / (float) AudioEq.MAX_DB * (bottom - top) / 2f;
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(SIZE * 0.035f);
                p.setColor(0x33FFFFFF);
                c.drawLine(cx, top, cx, bottom, p);
                p.setStrokeWidth(SIZE * 0.05f);
                p.setShader(new LinearGradient(0, top, 0, bottom, mix(accent, 0xFFFFFFFF, 0.35f), accent, Shader.TileMode.CLAMP));
                c.drawLine(cx, mid, cx, y == mid ? mid + 0.1f : y, p);
                p.setShader(null);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFFFFFFFF);
                p.setShadowLayer(SIZE / 60f, 0, SIZE / 120f, 0x88000000);
                c.drawRoundRect(new RectF(cx - col * 0.32f, y - SIZE * 0.025f, cx + col * 0.32f, y + SIZE * 0.025f),
                        SIZE * 0.02f, SIZE * 0.02f, p);
                p.clearShadowLayer();
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(SIZE / 200f);
            p.setColor(0x55FFFFFF);
            c.drawLine(left, mid, right, mid, p);
        }
        // Nome del preset, grande e centrato.
        if (label != null) {
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            p.setColor(0xFFFFFFFF);
            p.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            p.setTextAlign(Paint.Align.CENTER);
            // Stessa grandezza per tutti i preset: quella in cui ci sta il nome più lungo ("✓ Bassi potenziati").
            float ts = SIZE * 0.17f;
            p.setTextSize(ts);
            String longest = "✓ ";
            for (String n : AudioEq.PRESETS) if (("✓ " + n).length() > longest.length()) longest = "✓ " + n;
            while (p.measureText(longest) > SIZE * 0.88f && ts > SIZE * 0.06f) { ts -= 1; p.setTextSize(ts); }
            p.setShadowLayer(SIZE / 40f, 0, SIZE / 120f, 0xAA000000);
            c.drawText(label, SIZE / 2f, SIZE * 0.70f, p);
            p.clearShadowLayer();
        }
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(SIZE / 128f);
        p.setColor((accent & 0x00FFFFFF) | 0x77000000);
        c.drawRoundRect(new RectF(1, 1, SIZE - 1, SIZE - 1), r, r, p);
        return out;
    }

    // ---------------------------------------------------------------- cartoline delle radio

    /** Sfondo stile_seme ritagliato quadrato (per l'immagine personale: ricomposto dalla foto). */
    private Bitmap wallpaper(String key, int size) {
        try {
            String[] p = key.split("_");
            int style = Integer.parseInt(p[0]);
            long seed = p.length > 1 ? Long.parseLong(p[1]) : 1;
            if (style == Wallpapers.CUSTOM) {
                File orig = new File(getContext().getFilesDir(), "sfondo_originale.jpg");
                if (orig.isFile()) {
                    Bitmap src = BitmapFactory.decodeFile(orig.getPath());
                    if (src != null) { Bitmap b = Wallpapers.composeCustom(src, size, size, null); src.recycle(); return b; }
                }
                style = Wallpapers.NEON_GRID;
            }
            return Wallpapers.render(style, size, size, seed, null);
        } catch (Exception e) {
            return null;
        }
    }

    /** Riquadro di anteprima dello sfondo, con gli angoli arrotondati e un bordo leggero. */
    private Bitmap wallTile(String key, String label) {
        Bitmap w = wallpaper(key, SIZE);
        if (w == null) return null;
        Bitmap out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        float r = SIZE * 0.18f;
        p.setShader(new BitmapShader(w, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        c.drawRoundRect(new RectF(0, 0, SIZE, SIZE), r, r, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(SIZE / 128f);
        p.setColor(0x55FFFFFF);
        c.drawRoundRect(new RectF(1, 1, SIZE - 1, SIZE - 1), r, r, p);
        w.recycle();
        if (label != null) {
            // Fascia scura in basso per leggere il nome sopra qualsiasi sfondo.
            Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
            band.setShader(new LinearGradient(0, SIZE * 0.55f, 0, SIZE, 0x00000000, 0xCC000000, Shader.TileMode.CLAMP));
            c.drawRoundRect(new RectF(0, SIZE * 0.55f, SIZE, SIZE), r, r, band);
            drawLabel(c, label, SIZE * 0.80f, SIZE * 0.12f);
        }
        return out;
    }

    private static Bitmap photoTile(String path, boolean active) {
        if (path == null) return null;
        Bitmap src = Wallpapers.decode(path, SIZE * 2);
        if (src == null) return null;
        Bitmap out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        float s = Math.max((float) SIZE / src.getWidth(), (float) SIZE / src.getHeight());
        Matrix m = new Matrix();
        m.setScale(s, s);
        m.postTranslate((SIZE - src.getWidth() * s) / 2f, (SIZE - src.getHeight() * s) / 2f);
        BitmapShader sh = new BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        sh.setLocalMatrix(m);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setShader(sh);
        float r = SIZE * 0.18f;
        c.drawRoundRect(new RectF(0, 0, SIZE, SIZE), r, r, p);
        if (active) {
            Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
            band.setShader(new LinearGradient(0, SIZE * 0.55f, 0, SIZE, 0x00000000, 0xCC000000, Shader.TileMode.CLAMP));
            c.drawRoundRect(new RectF(0, SIZE * 0.55f, SIZE, SIZE), r, r, band);
            drawLabel(c, "✓ Attiva", SIZE * 0.82f, SIZE * 0.12f);
        }
        src.recycle();
        return out;
    }

    private Bitmap stationCard(String name, String web, String res, String bg, boolean fav, boolean small) throws Exception {
        Bitmap logo = null;
        if (web != null) logo = fromWeb(web);
        if (logo == null && res != null) logo = fromRes(Integer.parseInt(res));
        int accent = accentFor(name, logo);
        Bitmap out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        RectF box = new RectF(0, 0, SIZE, SIZE);
        float r = SIZE * 0.18f;
        if (logo == null) {
            // Nessun logo: iniziali della radio su sfumatura colorata (sempre la stessa per la stessa radio).
            p.setShader(new LinearGradient(0, 0, SIZE, SIZE, accent, mix(accent, 0xFF000000, 0.65f), Shader.TileMode.CLAMP));
            c.drawRoundRect(box, r, r, p);
            p.setShader(null);
            drawRings(c, accent);
            p.setColor(0xFFFFFFFF);
            p.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            p.setTextAlign(Paint.Align.CENTER);
            String ini = initials(name);
            p.setTextSize(SIZE * (small ? (ini.length() <= 2 ? 0.36f : 0.26f) : (ini.length() <= 2 ? 0.24f : 0.18f)));
            p.setShadowLayer(SIZE / 32f, 0, SIZE / 96f, 0x88000000);
            Paint.FontMetrics fm = p.getFontMetrics();
            c.drawText(ini, SIZE / 2f, SIZE * (small ? 0.5f : 0.36f) - (fm.ascent + fm.descent) / 2f, p);
            p.clearShadowLayer();
        } else {
            // Logo su cartolina: lo sfondo scelto (scurito) oppure una sfumatura scura, con alone del colore del logo.
            Bitmap wall = bg != null ? wallpaper(bg, SIZE) : null;
            if (wall != null) {
                p.setShader(new BitmapShader(wall, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
                c.drawRoundRect(box, r, r, p);
                p.setShader(null);
                p.setColor(0x80000000);
                c.drawRoundRect(box, r, r, p);
                wall.recycle();
            } else {
                p.setShader(new LinearGradient(0, 0, 0, SIZE, 0xFF1E1530, 0xFF0B0812, Shader.TileMode.CLAMP));
                c.drawRoundRect(box, r, r, p);
            }
            p.setShader(new RadialGradient(SIZE / 2f, SIZE / 2f, SIZE * 0.6f,
                    (accent & 0x00FFFFFF) | 0x88000000, accent & 0x00FFFFFF, Shader.TileMode.CLAMP));
            c.drawRoundRect(box, r, r, p);
            p.setShader(null);
            drawRings(c, accent);
            // Logo più piccolo in alto: sotto, al centro, il nome della radio.
            float max = SIZE * (small ? 0.72f : 0.44f);
            float s = Math.min(max / logo.getWidth(), max / logo.getHeight());
            float dw = logo.getWidth() * s, dh = logo.getHeight() * s, lcy = SIZE * (small ? 0.5f : 0.36f);
            RectF dst = new RectF((SIZE - dw) / 2f, lcy - dh / 2f, (SIZE + dw) / 2f, lcy + dh / 2f);
            // Ombra sotto il logo, poi il logo con gli angoli arrotondati.
            Paint sh = new Paint(Paint.ANTI_ALIAS_FLAG);
            sh.setColor(0x99000000);
            sh.setMaskFilter(new BlurMaskFilter(SIZE / 28f, BlurMaskFilter.Blur.NORMAL));
            float lr = Math.min(dw, dh) * 0.14f;
            c.drawRoundRect(new RectF(dst.left, dst.top + SIZE / 48f, dst.right, dst.bottom + SIZE / 48f), lr, lr, sh);
            Paint lp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            BitmapShader bs = new BitmapShader(logo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            Matrix m = new Matrix();
            m.setScale(s, s);
            m.postTranslate(dst.left, dst.top);
            bs.setLocalMatrix(m);
            lp.setShader(bs);
            c.drawRoundRect(dst, lr, lr, lp);
        }
        if (!small) drawLabel(c, (fav ? "⭐ " : "") + name, SIZE * 0.78f, SIZE * 0.13f);
        // Riflesso e bordo.
        p.setShader(new LinearGradient(0, 0, 0, SIZE * 0.45f, 0x30FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
        c.drawRoundRect(new RectF(0, 0, SIZE, SIZE * 0.45f), r, r, p);
        p.setShader(null);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(SIZE / 128f);
        p.setColor((accent & 0x00FFFFFF) | 0x66000000);
        c.drawRoundRect(new RectF(1, 1, SIZE - 1, SIZE - 1), r, r, p);
        if (logo != null) logo.recycle();
        return out;
    }

    /** Onde sonore leggere che partono dal centro (come uno speaker), per dare movimento allo sfondo. */
    private static void drawRings(Canvas c, int accent) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(SIZE / 160f);
        for (int i = 1; i <= 4; i++) {
            p.setColor((mix(accent, 0xFFFFFFFF, 0.5f) & 0x00FFFFFF) | ((40 - i * 7) << 24));
            c.drawCircle(SIZE / 2f, SIZE / 2f, SIZE * (0.36f + i * 0.09f), p);
        }
    }

    private Bitmap fromRes(int res) {
        Drawable d = getContext().getDrawable(res);
        if (d instanceof BitmapDrawable) return ((BitmapDrawable) d).getBitmap().copy(Bitmap.Config.ARGB_8888, false);
        int w = d.getIntrinsicWidth() > 0 ? d.getIntrinsicWidth() * 4 : SIZE, h = d.getIntrinsicHeight() > 0 ? d.getIntrinsicHeight() * 4 : SIZE;
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        d.setBounds(0, 0, w, h);
        d.draw(new Canvas(b));
        return b;
    }

    private static Bitmap fromWeb(String url) {
        try {
            HttpURLConnection c = AdtsPlayer.open(url, 8000, 8000, "RadioDisco/1.0", null);
            byte[] data;
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = in.read(buf)) > 0 && b.size() < 3 * 1024 * 1024) b.write(buf, 0, n);
                data = b.toByteArray();
            } finally {
                c.disconnect();
            }
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeByteArray(data, 0, data.length, o);
            int sample = 1;
            while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= SIZE) sample *= 2;
            o = new BitmapFactory.Options();
            o.inSampleSize = sample;
            Bitmap raw = BitmapFactory.decodeByteArray(data, 0, data.length, o);
            // Icone minuscole (16-32 px) sgranerebbero: meglio le iniziali.
            if (raw != null && Math.max(raw.getWidth(), raw.getHeight()) < 48) { raw.recycle(); return null; }
            return raw;
        } catch (Exception e) {
            return null;
        }
    }

    /** Colore della radio: quello medio del logo, se è abbastanza vivo; altrimenti uno fisso ricavato dal nome. */
    private static int accentFor(String name, Bitmap logo) {
        if (logo != null) {
            Bitmap tiny = Bitmap.createScaledBitmap(logo, 8, 8, true);
            long r = 0, g = 0, b = 0, n = 0;
            for (int y = 0; y < 8; y++) for (int x = 0; x < 8; x++) {
                int px = tiny.getPixel(x, y);
                if (Color.alpha(px) < 128) continue;
                float[] hsv = new float[3];
                Color.colorToHSV(px, hsv);
                if (hsv[1] < 0.25f || hsv[2] < 0.25f) continue; // salto bianchi, grigi e neri
                r += Color.red(px); g += Color.green(px); b += Color.blue(px); n++;
            }
            if (tiny != logo) tiny.recycle();
            if (n >= 4) {
                int col = Color.rgb((int) (r / n), (int) (g / n), (int) (b / n));
                float[] hsv = new float[3];
                Color.colorToHSV(col, hsv);
                hsv[1] = Math.max(hsv[1], 0.6f);
                hsv[2] = Math.max(hsv[2], 0.75f);
                return Color.HSVToColor(hsv);
            }
        }
        float hue = (Math.abs(name.toLowerCase().hashCode()) % 360);
        return Color.HSVToColor(new float[]{hue, 0.7f, 0.85f});
    }

    /** Iniziali: "Radio Deejay" -> "RD", "m2o" -> "M2O", "Virgin Radio Rock" -> "VRR". */
    private static String initials(String name) {
        String[] w = name.replaceAll("[^\\p{L}\\p{N} ]", " ").trim().split("\\s+");
        if (w.length == 1 || w[0].isEmpty()) return name.trim().length() <= 4 ? name.trim().toUpperCase()
                : name.trim().substring(0, Math.min(3, name.trim().length())).toUpperCase();
        StringBuilder sb = new StringBuilder();
        for (String s : w) {
            if (s.isEmpty()) continue;
            if (s.matches("\\d+")) sb.append(s); else sb.append(Character.toUpperCase(s.charAt(0)));
            if (sb.length() >= 3) break;
        }
        return sb.length() > 4 ? sb.substring(0, 4) : sb.toString();
    }

    private static int mix(int a, int b, float t) {
        return Color.argb(255, (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    @Override public String getType(Uri uri) { return "image/png"; }
    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
