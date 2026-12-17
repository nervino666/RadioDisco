package it.tvbox.radiodisco;

import android.content.Context;
import android.media.AudioManager;
import android.media.MediaDescription;
import android.media.MediaMetadata;
import android.media.browse.MediaBrowser;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.media.MediaBrowserService;

import java.util.ArrayList;
import java.util.List;

/**
 * Radio Disco in Android Auto: l'auto chiede l'elenco (generi → radio) e comanda il lettore
 * (avvia, stop, radio precedente/successiva). Suona con lo stesso RadioPlayer della pagina radio.
 * Id: "root", "g:<genere>", "s:<genere>:<radio>".
 */
public class RadioAutoService extends MediaBrowserService implements RadioPlayer.Listener {

    private static final String ROOT = "root";
    private static final String FAV = "fav";
    private static final String EQ = "eq";
    private AudioEq eq;  // stesso equalizzatore (e stesse impostazioni) della pagina radio
    private android.content.SharedPreferences prefs;
    // Stile della grafica in Android Auto: generi e radio a riquadri (griglia) con le immagini.
    private static final String STYLE_SUPPORTED = "android.media.browse.CONTENT_STYLE_SUPPORTED";
    private static final String STYLE_BROWSABLE = "android.media.browse.CONTENT_STYLE_BROWSABLE_HINT";
    private static final String STYLE_PLAYABLE = "android.media.browse.CONTENT_STYLE_PLAYABLE_HINT";
    private static final int STYLE_GRID = 2;
    private static final int STYLE_LIST = 1;
    private static final int STYLE_SMALL_GRID = 4; // griglia a riquadri piccoli
    private final RadioPlayer player = RadioPlayer.get();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private MediaSession session;
    private AudioManager am;
    private int genre = -1, index = -1;   // radio scelta dall'auto
    private boolean duckMuted;
    private long lastSwitch;   // quando l'auto ha cambiato radio (avanti / indietro / scelta)
    private int skipDir;       // direzione dell'ultimo avanti/indietro (0 = radio scelta a mano)
    private int skipTries;     // radio saltate di fila perché non rispondevano            // muta solo per un avviso del navigatore

    private final AudioManager.OnAudioFocusChangeListener focus = change -> {
        switch (change) {
            case AudioManager.AUDIOFOCUS_LOSS:
                // Permanent loss - stop playback
                // Subito dopo un cambio di radio l'auto a volte toglie l'audio per un attimo: non fermo tutto.
                if (System.currentTimeMillis() - lastSwitch < 4000) return;
                player.stop();
                break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
                // Temporary loss (e.g., phone call, voice message, navigation) - pause playback
                if (player.state() == RadioPlayer.PLAYING) {
                    duckMuted = true;
                    player.pause();
                }
                break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                // Temporary loss but can duck (lower volume) - mute/duck
                if (!player.isMuted()) {
                    duckMuted = true;
                    player.setMuted(true);
                }
                break;
            case AudioManager.AUDIOFOCUS_GAIN:
                // Focus regained - resume if was paused, unmute if ducked
                if (duckMuted) {
                    duckMuted = false;
                    if (player.isPaused()) {
                        // Was paused due to transient loss - resume playback
                        player.resume();
                    } else {
                        // Was just ducked - unmute
                        player.setMuted(false);
                    }
                }
                break;
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
        prefs = getSharedPreferences("radio", MODE_PRIVATE);
        eq = new AudioEq(prefs);
        LogoProvider.readBackground(prefs);
        RadioOnline.tabs(this, RadioActivity.GENRE_NAMES.length);
        // Elenco e posizione dell'ultima radio scelta in auto: ⏮ ⏭ e "Play" ripartono da lì dopo un riavvio.
        genre = prefs.getInt("aa_genre", -1);
        index = prefs.getInt("aa_index", -1);
        // Preferiti cambiati (in auto o sul telefono): aggiorno subito le pagine e la ⭐.
        RadioOnline.favListener = () -> {
            notifyChildrenChanged(ROOT);
            notifyChildrenChanged("t:fav");
            notifyChildrenChanged("set:fav");
            notifyChildrenChanged("g:" + RadioActivity.radioTabs().length);
            onRadioState();
        };
        // In auto le radio arrivano tutte da Radio Browser: scarico i generi che mancano o sono vecchi.
        for (int g = 0; g < RadioActivity.GENRE_NAMES.length; g++)
            RadioOnline.refresh(g, false, x -> {
                notifyChildrenChanged("t:genres");
                notifyChildrenChanged("g:" + x);
                if (x == 0) notifyChildrenChanged("t:top");
            });
        session = new MediaSession(this, "RadioDisco");
        session.setCallback(new MediaSession.Callback() {
            @Override public void onPlayFromMediaId(String id, Bundle extras) {
                String[] p = id.split(":");
                if ("cmd".equals(p[0])) { command(p); return; } // voci della scheda Impostazioni
                if (p.length == 2 && "q".equals(p[0])) {
                    // Radio scelta dai risultati della ricerca.
                    try {
                        Object[] row = searchRows[Integer.parseInt(p[1])];
                        genre = -1;
                        prefs.edit().putInt("aa_genre", -1).apply(); // al riavvio: riparto dall'ultima radio
                        if (am != null) am.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
                        player.play(row);
                    } catch (RuntimeException ignored) { }
                    return;
                }
                skipDir = 0; // radio scelta a mano: se non risponde non ne provo altre
                if (p.length == 3 && "s".equals(p[0])) {
                    try { playAt(Integer.parseInt(p[1]), Integer.parseInt(p[2])); }
                    catch (NumberFormatException ignored) { }
                }
            }
            @Override public void onPlayFromSearch(String query, Bundle extras) { playSearch(query); }
            @Override public void onPlay() { onPlaySafe(); }
            @Override public void onPause() { player.stop(); }
            @Override public void onStop() { player.stop(); }
            @Override public void onSkipToNext() { skip(1); }
            @Override public void onSkipToPrevious() { skip(-1); }
            @Override public void onCustomAction(String action, Bundle extras) {
                // EQ sullo schermo dell'auto: passa al preset successivo (Spento → Piatto → Disco → …).
                if (EQ.equals(action)) {
                    if (!eq.isOn()) eq.setPreset(0);
                    else if (eq.preset() >= AudioEq.CUSTOM - 1) eq.setOn(false);
                    else eq.setPreset(eq.preset() + 1);
                    notifyChildrenChanged("set:eq");
                    notifyChildrenChanged("t:set");
                    onRadioState();
                    return;
                }
                // ⭐ sullo schermo dell'auto: aggiunge o toglie la radio in onda dai preferiti.
                if (!FAV.equals(action)) return;
                Object[] s = currentRow();
                if (s == null) return;
                RadioOnline.toggleFavorite(s);
                notifyChildrenChanged(ROOT);
                notifyChildrenChanged("g:" + RadioActivity.radioTabs().length);
                notifyChildrenChanged("t:fav");
                notifyChildrenChanged("set:fav");
                onRadioState();
            }
        });
        session.setActive(true);
        setSessionToken(session.getSessionToken());
        player.addWatcher(this);
        onRadioState();
    }

    /** True mentre Android Auto usa Radio Disco (la pagina sul telefono allora non ferma la radio). */
    static volatile boolean inUse;

    @Override
    public void onDestroy() {
        inUse = false;
        RadioOnline.favListener = null;
        player.removeWatcher(this);
        eq.release();
        if (am != null) am.abandonAudioFocus(focus);
        session.release();
        super.onDestroy();
    }

    @Override
    public BrowserRoot onGetRoot(String clientPackageName, int clientUid, Bundle rootHints) {
        // Collegato ad Android Auto (o al simulatore): la radio non si ferma quando si blocca il telefono.
        if (clientPackageName != null && clientPackageName.startsWith("com.google.android.projection")) inUse = true;
        Bundle style = new Bundle();
        style.putBoolean(STYLE_SUPPORTED, true);
        style.putInt(STYLE_BROWSABLE, STYLE_GRID);
        style.putInt(STYLE_PLAYABLE, STYLE_GRID);
        return new BrowserRoot(ROOT, style);
    }

    /** Icona semplice (bianca) per le schede in alto di Android Auto. */
    private Uri tabIcon(int res) {
        return Uri.parse("android.resource://" + getPackageName() + "/" + res);
    }

    @Override
    public void onLoadChildren(String parentId, Result<List<MediaBrowser.MediaItem>> result) {
        List<MediaBrowser.MediaItem> items = new ArrayList<>();
        if (parentId.startsWith("cmd:")) {
            // Comando delle Impostazioni (preset, sfondo, togli preferito…): lo eseguo e mostro di nuovo la pagina
            // da cui è partito, aggiornata. Sono "cartelle" e non brani, così Android Auto non dà errore.
            String[] p = parentId.split(":", 3);
            command(p);
            String back = "eq".equals(p[1]) ? "set:eq" : "bg".equals(p[1]) ? "set:bg" : "img".equals(p[1]) ? "set:img"
                    : "unfav".equals(p[1]) ? "set:fav" : "t:set";
            build(back, items);
        } else {
            build(parentId, items);
        }
        result.sendResult(items);
    }

    private void build(String parentId, List<MediaBrowser.MediaItem> items) {
        Object[][][] tabs = RadioActivity.radioTabs();
        if (ROOT.equals(parentId)) {
            // Al massimo 4 schede in alto: Android Auto non ne mostra di più.
            items.add(tab("t:fav", "Preferiti", R.drawable.ic_star_off));
            items.add(tab("t:genres", "Generi", R.drawable.ic_tab_genres));
            items.add(tab("t:top", "Più ascoltate", R.drawable.ic_tab_top));
            items.add(tab("t:set", "Impostazioni", R.drawable.ic_tab_settings));
        } else if ("t:set".equals(parentId)) {
            String eqName = eq.isOn() ? AudioEq.PRESETS[eq.preset()] : "spento";
            items.add(listItem("set:eq", "Equalizzatore", "Ora: " + eqName,
                    LogoProvider.eqUri(prefs, eq.isOn() ? eq.preset() : -1), true, true));
            int bg = currentBg();
            items.add(listItem("set:bg", "Sfondo", "Ora: " + Wallpapers.NAMES[bg],
                    LogoProvider.wallUri(bg, prefs.getLong("bg_seed", 1)), true, true));
            int nf = RadioOnline.favorites().length;
            items.add(listItem("set:fav", "Gestisci preferiti", nf + " radio · tocca una radio per toglierla",
                    LogoProvider.genreUri(RadioActivity.radioTabs().length), true, true));
            items.add(listItem("cmd:update", "Aggiorna tutte le radio", "Riscarica i generi da Radio Browser",
                    R.drawable.ic_tab_top, true));
            items.addAll(infoItems());
        } else if ("set:info".equals(parentId)) {
            build("t:set", items); // solo informazione: toccandola si resta sulle Impostazioni
        } else if ("set:img".equals(parentId)) {
            // Foto del telefono: tocchi una foto e diventa lo sfondo (anche dell'app).
            String perm = android.os.Build.VERSION.SDK_INT >= 33 ? "android.permission.READ_MEDIA_IMAGES"
                    : android.Manifest.permission.READ_EXTERNAL_STORAGE;
            if (checkSelfPermission(perm) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                items.add(listItem("set:img", "Serve il permesso per le foto",
                        "Apri Radio Disco sul telefono: ⚙ → Sfondo → Immagine personale", R.drawable.ic_tab_settings, true));
            } else {
                List<java.io.File> imgs;
                try { imgs = MusicFiles.images(this); } catch (Throwable t) { imgs = new ArrayList<>(); }
                String cur = prefs.getString("bg_img", "");
                for (int i = 0; i < imgs.size() && i < 60; i++) {
                    String path = imgs.get(i).getPath();
                    items.add(tile("cmd:img:" + path, LogoProvider.imgUri(path, path.equals(cur) && currentBg() == Wallpapers.CUSTOM)));
                }
                if (items.isEmpty()) items.add(listItem("set:img", "Nessuna foto trovata", "Metti una foto sul telefono o sulla SD",
                        R.drawable.ic_tab_settings, true));
            }
        } else if ("set:eq".equals(parentId)) {
            // Preset a riquadri, ognuno con la sua icona (le barre del mixer a quell'altezza).
            items.add(tile("cmd:eq:-1", LogoProvider.eqUri(prefs, -1, !eq.isOn())));
            for (int i = 0; i < AudioEq.PRESETS.length; i++)
                items.add(tile("cmd:eq:" + i, LogoProvider.eqUri(prefs, i, eq.isOn() && eq.preset() == i)));
        } else if ("set:bg".equals(parentId)) {
            // Tutti gli sfondi a riquadri con l'anteprima; quello scelto vale anche per l'app sul telefono.
            int cur = currentBg();
            long seed = prefs.getLong("bg_seed", 1);
            List<Integer> styles = new ArrayList<>();
            for (int st : RadioActivity.BG_TEMPLATES) styles.add(st);
            if (new java.io.File(getFilesDir(), "sfondo_originale.jpg").isFile()) styles.add(Wallpapers.CUSTOM);
            for (int st : styles) {
                items.add(tile("cmd:bg:" + st, LogoProvider.wallUri(st, st == cur ? seed : 1,
                        (st == cur ? "✓ " : "") + Wallpapers.NAMES[st])));
            }
            // In fondo: scegliere una foto del telefono.
            Bundle ex = new Bundle();
            ex.putInt(STYLE_BROWSABLE, STYLE_GRID);
            ex.putInt(STYLE_PLAYABLE, STYLE_GRID);
            items.add(new MediaBrowser.MediaItem(new MediaDescription.Builder()
                    .setMediaId("set:img").setTitle(NO_TEXT).setExtras(ex)
                    .setIconUri(LogoProvider.wallUri(Wallpapers.BLACK, 1, "📷 Immagine personale")).build(),
                    MediaBrowser.MediaItem.FLAG_BROWSABLE));
        } else if ("set:fav".equals(parentId)) {
            Object[][] f = RadioOnline.favorites();
            for (int i = 0; i < f.length; i++) {
                // A riquadri come le altre radio: toccandone una la tolgo dai preferiti.
                items.add(tile("cmd:unfav:" + f[i][0], LogoProvider.stationUri(f[i])));
            }
        } else if ("t:genres".equals(parentId)) {
            for (int g : RadioActivity.genreOrder()) { // in ordine alfabetico, come nell'app
                if (g >= tabs.length) continue;
                items.add(new MediaBrowser.MediaItem(new MediaDescription.Builder()
                        .setMediaId("g:" + g)
                        .setTitle(NO_TEXT) // il nome è già dentro il riquadro
                        .setIconUri(LogoProvider.genreUri(g))
                        .build(), MediaBrowser.MediaItem.FLAG_BROWSABLE));
            }
        } else if ("t:fav".equals(parentId)) {
            addStations(items, tabs.length);
        } else if ("t:top".equals(parentId)) {
            addStations(items, 0);
        } else if (("g:" + RadioOnline.REGION_GENRE).equals(parentId)) {
            // Regioni: prima i riquadri delle regioni (con quante radio hanno), poi le radio di quella scelta.
            int[] n = RadioOnline.regionCounts();
            for (int r = 0; r < n.length; r++) {
                if (n[r] == 0) continue;
                items.add(new MediaBrowser.MediaItem(new MediaDescription.Builder()
                        .setMediaId("rg:" + r).setTitle(NO_TEXT)
                        .setIconUri(LogoProvider.regionUri(r, n[r])).build(), MediaBrowser.MediaItem.FLAG_BROWSABLE));
            }
        } else if (parentId.startsWith("rg:")) {
            try {
                RadioOnline.selectRegion(Integer.parseInt(parentId.substring(3)));
                addStations(items, RadioOnline.REGION_GENRE);
            } catch (RuntimeException ignored) { }
        } else if (parentId.startsWith("g:")) {
            try { addStations(items, Integer.parseInt(parentId.substring(2))); }
            catch (RuntimeException ignored) { }
        }
    }

    private MediaBrowser.MediaItem tab(String id, String title, int icon) {
        Bundle ex = new Bundle();
        if ("t:set".equals(id)) { // le impostazioni in elenco, non a riquadri
            ex.putInt(STYLE_BROWSABLE, 1);
            ex.putInt(STYLE_PLAYABLE, 1);
        }
        return new MediaBrowser.MediaItem(new MediaDescription.Builder()
                .setMediaId(id).setTitle(title).setIconUri(tabIcon(icon)).setExtras(ex).build(),
                MediaBrowser.MediaItem.FLAG_BROWSABLE);
    }

    /** Voce di elenco delle Impostazioni (cartella o comando). */
    private MediaBrowser.MediaItem listItem(String id, String title, String sub, int icon, boolean folder) {
        return listItem(id, title, sub, tabIcon(icon), folder, false);
    }

    /** grid = il contenuto della cartella va a riquadri (es. i preset dell'equalizzatore con le icone). */
    private MediaBrowser.MediaItem listItem(String id, String title, String sub, Uri icon, boolean folder, boolean grid) {
        Bundle ex = new Bundle();
        ex.putInt(STYLE_BROWSABLE, grid ? STYLE_GRID : 1);
        ex.putInt(STYLE_PLAYABLE, grid ? STYLE_GRID : 1);
        return new MediaBrowser.MediaItem(new MediaDescription.Builder()
                .setMediaId(id).setTitle(title).setSubtitle(sub).setIconUri(icon).setExtras(ex).build(),
                folder ? MediaBrowser.MediaItem.FLAG_BROWSABLE : MediaBrowser.MediaItem.FLAG_PLAYABLE);
    }

    /** Informazioni (come nelle impostazioni della pagina radio): autore, licenza e versione. */
    private List<MediaBrowser.MediaItem> infoItems() {
        String ver = "";
        try { ver = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception ignored) { }
        List<MediaBrowser.MediaItem> l = new ArrayList<>();
        // Una sola riga, niente sottomenu ripetuti.
        l.add(listItem("set:info", "Autore: Nervino666  ·  Licenza: Apache 2.0",
                "Radio Disco" + (ver.isEmpty() ? "" : " versione " + ver), R.drawable.ic_tab_genres, true));
        return l;
    }

    /** Titolo "vuoto" sotto i riquadri: il testo è disegnato dentro l'immagine. */
    private static final String NO_TEXT = " ";

    /** Riquadro di comando (preset, sfondo) senza scritta sotto. */
    private static MediaBrowser.MediaItem tile(String id, Uri icon) {
        return new MediaBrowser.MediaItem(new MediaDescription.Builder()
                .setMediaId(id).setTitle(NO_TEXT).setIconUri(icon).build(), MediaBrowser.MediaItem.FLAG_BROWSABLE);
    }

    private int currentBg() {
        int s = prefs.getInt("radio_bg", Wallpapers.NEON_GRID);
        return s >= 0 && s < Wallpapers.NAMES.length ? s : Wallpapers.NEON_GRID;
    }

    /** Foto scelta dall'auto: la preparo come "Immagine personale" (come fa la pagina radio) e la metto come sfondo. */
    private void usePhoto(final String path) {
        new Thread(() -> {
            try {
                android.graphics.Bitmap src = Wallpapers.decode(path, 2560);
                if (src == null) return;
                java.io.File orig = new java.io.File(getFilesDir(), "sfondo_originale.jpg");
                try (java.io.FileOutputStream os = new java.io.FileOutputStream(orig)) {
                    src.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, os);
                }
                android.graphics.Bitmap b = Wallpapers.composeCustom(src, 1080, 1920, null);
                src.recycle();
                try (java.io.FileOutputStream os = new java.io.FileOutputStream(new java.io.File(getFilesDir(), "sfondo_personale.jpg"))) {
                    b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, os);
                }
                b.recycle();
                ui.post(() -> {
                    prefs.edit().putInt("radio_bg", Wallpapers.CUSTOM).putLong("bg_seed", System.currentTimeMillis())
                            .putString("bg_img", path).remove("bg_crop").apply();
                    LogoProvider.readBackground(prefs);
                    for (String id : new String[]{"set:img", "set:bg", "t:set", "t:fav", "t:top"}) notifyChildrenChanged(id);
                    for (int g = 0; g < RadioActivity.GENRE_NAMES.length; g++) notifyChildrenChanged("g:" + g);
                });
            } catch (Throwable ignored) { }
        }, "aa-photo").start();
    }

    /** Comandi delle Impostazioni: non cambiano la radio in onda. */
    private void command(String[] p) {
        try {
            if (p.length == 3 && "eq".equals(p[1])) {
                int i = Integer.parseInt(p[2]);
                if (i < 0) eq.setOn(false); else eq.setPreset(i);
                notifyChildrenChanged("set:eq");
                notifyChildrenChanged("t:set");
            } else if (p.length == 3 && "unfav".equals(p[1])) {
                // Per nome, e solo se c'è ancora: ricaricare la pagina non la rimette tra i preferiti.
                for (Object[] r : RadioOnline.favorites()) if (p[2].equals(r[0])) { RadioOnline.toggleFavorite(r); break; }
                notifyChildrenChanged("set:fav");
                notifyChildrenChanged("t:fav");
                notifyChildrenChanged("t:set");
            } else if (p.length == 3 && "bg".equals(p[1])) {
                int st = Integer.parseInt(p[2]);
                if (st >= 0 && st < Wallpapers.NAMES.length && st != currentBg()) {
                    prefs.edit().putInt("radio_bg", st).putLong("bg_seed", System.currentTimeMillis()).apply();
                    LogoProvider.readBackground(prefs);
                    // Ridisegno tutto: anche i loghi delle radio hanno lo sfondo nuovo.
                    notifyChildrenChanged("set:bg");
                    notifyChildrenChanged("t:set");
                    notifyChildrenChanged("t:fav");
                    notifyChildrenChanged("t:top");
                    for (int g = 0; g < RadioActivity.GENRE_NAMES.length; g++) notifyChildrenChanged("g:" + g);
                }
            } else if (p.length == 3 && "img".equals(p[1])) {
                if (!(p[2].equals(prefs.getString("bg_img", "")) && currentBg() == Wallpapers.CUSTOM)) usePhoto(p[2]);
            } else if (p.length == 2 && "update".equals(p[1])) {
                RadioOnline.refreshAll(true, g -> {
                    notifyChildrenChanged("t:genres");
                    notifyChildrenChanged("g:" + g);
                    if (g == 0) notifyChildrenChanged("t:top");
                }, null);
            }
        } catch (RuntimeException ignored) { }
        onRadioState();
    }

    /** Radio dell'elenco g (genere, oppure Preferiti se g = numero dei generi), a riquadri con il logo. */
    private void addStations(List<MediaBrowser.MediaItem> items, int g) {
        Object[][] l = listOf(g);
        for (int i = 0; i < l.length; i++) items.add(stationItem("s:" + g + ":" + i, l[i], nameOf(g)));
    }

    private static MediaBrowser.MediaItem stationItem(String id, Object[] s, String sub) {
        return new MediaBrowser.MediaItem(new MediaDescription.Builder()
                .setMediaId(id)
                .setTitle(NO_TEXT) // nome (e ⭐) sono già dentro il riquadro
                .setIconUri(LogoProvider.stationUri(s))
                .build(), MediaBrowser.MediaItem.FLAG_PLAYABLE);
    }

    /** Ultimi risultati di ricerca (riservato: la ricerca a schermo richiede la libreria AndroidX). */
    private Object[][] searchRows = new Object[0][];

    /** Radio del genere g; g = numero dei generi vuol dire Preferiti. */
    private static Object[][] listOf(int g) {
        Object[][][] tabs = RadioActivity.radioTabs();
        if (g == tabs.length) return RadioOnline.favorites();
        return g >= 0 && g < tabs.length ? tabs[g] : new Object[0][];
    }

    private static String nameOf(int g) {
        if (g == RadioOnline.REGION_GENRE) return RadioOnline.REGION_NAMES[RadioOnline.selectedRegion()];
        return g >= 0 && g < RadioActivity.GENRE_NAMES.length ? RadioActivity.GENRE_NAMES[g] : "Preferiti";
    }

    private void playAt(int g, int i) {
        Object[][] l = listOf(g);
        if (l.length == 0) return;
        i = ((i % l.length) + l.length) % l.length;
        genre = g;
        index = i;
        prefs.edit().putInt("aa_genre", g).putInt("aa_index", i).apply();
        lastSwitch = System.currentTimeMillis();
        if (am != null) am.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        duckMuted = false;
        player.play(l[i]);
    }

    private void skip(int d) {
        skipDir = d;
        skipTries = 0;
        if (genre < 0) { playAt(0, 0); return; }
        playAt(genre, index + d);
    }

    /** "Ok Google, metti Radio Disco <nome>": cerca per nome di radio, poi per genere. */
    private void playSearch(String q) {
        Object[][][] tabs = RadioActivity.radioTabs();
        String s = q == null ? "" : q.trim().toLowerCase();
        if (s.isEmpty()) { onPlaySafe(); return; }
        for (int g = 0; g < tabs.length; g++)
            for (int i = 0; i < tabs[g].length; i++)
                if (((String) tabs[g][i][0]).toLowerCase().contains(s)) { playAt(g, i); return; }
        for (int g = 0; g < tabs.length; g++)
            if (RadioActivity.GENRE_NAMES[g].toLowerCase().contains(s)) { playAt(g, 0); return; }
        onPlaySafe();
    }

    /** Voce della radio in onda (scelta dall'auto, oppure cercata per nome tra generi e preferiti). */
    private Object[] currentRow() {
        String name = player.station();
        if (name == null) return null;
        if (genre >= 0) {
            Object[][] l = listOf(genre);
            if (index >= 0 && index < l.length && name.equals(l[index][0])) return l[index];
        }
        for (Object[] s : RadioOnline.favorites()) if (name.equals(s[0])) return s;
        for (Object[] s : searchRows) if (name.equals(s[0])) return s;
        for (Object[][] t : RadioActivity.radioTabs()) for (Object[] s : t) if (name.equals(s[0])) return s;
        // Radio avviata da un'altra pagina (telefono, ricerca, regione): la ⭐ deve funzionare lo stesso.
        Object[] last = player.lastRow();
        if (last == null) last = RadioOnline.lastStation();
        if (last != null && name.equals(last[0])) return last;
        return null;
    }

    /**
     * "Play" senza una radio scelta adesso: riparto dall'elenco e dalla posizione dell'ultima scelta in auto;
     * se non c'è, dall'ultima radio ascoltata (anche sul telefono); solo la prima volta dalla prima radio.
     */
    private void onPlaySafe() {
        Object[][] l = genre >= 0 ? listOf(genre) : new Object[0][];
        Object[] last = RadioOnline.lastStation();
        if (genre >= 0 && index >= 0 && index < l.length && (last == null || last[0].equals(l[index][0]))) {
            playAt(genre, index);
        } else if (last != null) {
            if (am != null) am.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
            lastSwitch = System.currentTimeMillis();
            player.play(last);
        } else if (genre >= 0) {
            playAt(genre, index);
        } else {
            playAt(0, 0);
        }
    }

    @Override
    public void onRadioState() {
        if (Looper.myLooper() != Looper.getMainLooper()) { ui.post(this::onRadioState); return; }
        if (session == null) return;
        int st = player.state();
        int s;
        switch (st) {
            case RadioPlayer.CONNECTING: s = PlaybackState.STATE_BUFFERING; break;
            case RadioPlayer.PLAYING: s = PlaybackState.STATE_PLAYING; break;
            case RadioPlayer.ERROR: s = PlaybackState.STATE_ERROR; break;
            default: s = PlaybackState.STATE_STOPPED;
        }
        PlaybackState.Builder b = new PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY | PlaybackState.ACTION_PLAY_FROM_MEDIA_ID
                        | PlaybackState.ACTION_PLAY_FROM_SEARCH | PlaybackState.ACTION_STOP
                        | PlaybackState.ACTION_PAUSE | PlaybackState.ACTION_PLAY_PAUSE
                        | PlaybackState.ACTION_SKIP_TO_NEXT | PlaybackState.ACTION_SKIP_TO_PREVIOUS)
                .setState(s, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f);
        if (st == RadioPlayer.ERROR && skipDir != 0 && genre >= 0 && skipTries < 5) {
            // Avanti/indietro su una radio che non risponde: passo subito a quella dopo invece di fermarmi.
            skipTries++;
            final int d = skipDir;
            ui.post(() -> playAt(genre, index + d));
            b.setState(d > 0 ? PlaybackState.STATE_SKIPPING_TO_NEXT : PlaybackState.STATE_SKIPPING_TO_PREVIOUS,
                    PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f);
        } else if (st == RadioPlayer.PLAYING) {
            skipTries = 0;
        }
        if (st == RadioPlayer.ERROR) b.setErrorMessage("Radio non raggiungibile");
        if (st == RadioPlayer.PLAYING) eq.attach(player.audioSession());
        // Pulsanti nella schermata della radio in onda: equalizzatore (preset successivo) e ⭐ preferito.
        b.addCustomAction(new PlaybackState.CustomAction.Builder(EQ,
                "Equalizzatore: " + (eq.isOn() ? AudioEq.PRESETS[eq.preset()] : "spento"), R.drawable.ic_mixer).build());
        Object[] row = currentRow();
        if (row != null) {
            boolean fav = RadioOnline.isFavorite((String) row[0]);
            b.addCustomAction(new PlaybackState.CustomAction.Builder(FAV,
                    fav ? "Togli dai preferiti" : "Aggiungi ai preferiti",
                    fav ? R.drawable.ic_star_on : R.drawable.ic_star_off).build());
        }
        session.setPlaybackState(b.build());
        String name = player.station();
        if (name == null) {
            // Niente in onda (es. appena acceso in auto): mostro l'ultima radio ascoltata, pronta per "Play".
            Object[] last = RadioOnline.lastStation();
            if (last != null) { name = (String) last[0]; row = last; }
        }
        if (name != null) {
            // Sotto il nome della radio: genere e preset dell'equalizzatore (vicino al tasto EQ).
            String sub = (genre >= 0 ? nameOf(genre) : "Radio Disco") + "  ·  🎚 "
                    + (eq.isOn() ? AudioEq.PRESETS[eq.preset()] : "EQ spento");
            String art = row != null ? LogoProvider.stationUri(row).toString() : LogoProvider.resUri(R.drawable.ic_radio).toString();
            session.setMetadata(new MediaMetadata.Builder()
                    .putString(MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI, art)
                    .putString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI, art)
                    .putString(MediaMetadata.METADATA_KEY_ART_URI, art)
                    .putString(MediaMetadata.METADATA_KEY_TITLE, name)
                    .putString(MediaMetadata.METADATA_KEY_ARTIST, sub)
                    .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, name)
                    .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, sub)
                    .putLong(MediaMetadata.METADATA_KEY_DURATION, -1)
                    .build());
        }
        if (st == RadioPlayer.IDLE && am != null) am.abandonAudioFocus(focus);
    }
}
