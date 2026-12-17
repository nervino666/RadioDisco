package it.tvbox.radiodisco;

import android.media.AudioManager;
import android.media.MediaPlayer;

/**
 * Lettore radio unico per tutto il launcher: continua a suonare anche tornando alla Home,
 * finché non si preme Stop (o si sceglie un'altra stazione).
 * Le radio in AAC+ "grezzo" usano AdtsPlayer, perché il lettore di Android 7 non le apre.
 */
final class RadioPlayer {

    static final int IDLE = 0, CONNECTING = 1, PLAYING = 2, ERROR = 3, PAUSED = 4;

    interface Listener { void onRadioState(); }

    private static final RadioPlayer INSTANCE = new RadioPlayer();
    static RadioPlayer get() { return INSTANCE; }

    private MediaPlayer mp;
    private AdtsPlayer adts;
    private int adtsSession;
    private int state = IDLE;
    private String station;   // nome della stazione in onda (o che si sta collegando)
    private Listener listener;
    private boolean muted;

    private RadioPlayer() { }

    boolean isMuted() { return muted; }

    /** Vero se è in corso la riproduzione di uno streaming AAC live (AdtsPlayer). */
    boolean isAacStream() { return adts != null; }

    /** Muto della sola radio (non tocca il volume di sistema, che su alcuni box chiede il "Non disturbare"). */
    void setMuted(boolean m) {
        muted = m;
        applyVolume();
        if (adts != null) adts.setVolume(m ? 0f : gain);
    }

    /**
     * Volume della sola radio (0..1). Serve sul box TV: lì l'audio esce dall'HDMI e il volume di Android resta
     * sempre al massimo (lo regola il televisore), quindi i pulsanti 🔉 🔊 dell'app regolano questo.
     */
    private float gain = 1f;
    float gain() { return gain; }
    void setGain(float g) {
        gain = Math.max(0f, Math.min(1f, g));
        lastVol = -1;
        applyVolume();
        if (adts != null) adts.setVolume(muted ? 0f : gain);
    }

    // ---------------------------------------------------------------- opzioni dei brani da chiavetta / SD

    /** A fine cartella: ricomincia la stessa, passa alla cartella successiva, oppure si ferma. */
    static final int END_REPEAT = 0, END_NEXT_FOLDER = 1, END_STOP = 2;

    /** Dà i brani della cartella che viene dopo quella in riproduzione (null se non ce ne sono). */
    interface FolderProvider { Object[][] after(Object[][] current); }

    private int fadeMs;            // dissolvenza a inizio e fine brano (0 = niente)
    private boolean shuffle;       // ordine casuale dei brani
    private int endMode = END_REPEAT;
    private FolderProvider folders;
    private int[] order;           // ordine di riproduzione (indici di playlist)
    private int orderPos;
    private final java.util.Random rnd = new java.util.Random();
    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    private float lastVol = -1;

    void setFadeSeconds(int s) { fadeMs = Math.max(0, s) * 1000; lastVol = -1; applyVolume(); }
    void setEndMode(int m) { endMode = m; }
    void setFolderProvider(FolderProvider p) { folders = p; }

    void setShuffle(boolean s) {
        if (shuffle == s) return;
        shuffle = s;
        if (playlist != null) buildOrder(plIndex);
    }

    /** Ordine dei brani: normale, oppure mescolato con il brano attuale per primo. */
    private void buildOrder(int first) {
        int n = playlist.length;
        order = new int[n];
        for (int i = 0; i < n; i++) order[i] = i;
        if (shuffle) {
            for (int i = n - 1; i > 0; i--) { int j = rnd.nextInt(i + 1); int x = order[i]; order[i] = order[j]; order[j] = x; }
            for (int i = 0; i < n; i++) if (order[i] == first) { order[i] = order[0]; order[0] = first; break; }
            orderPos = 0;
        } else {
            orderPos = first;
        }
    }

    /** Volume con la dissolvenza: sale nei primi secondi del brano e scende negli ultimi. */
    private void applyVolume() {
        float v = muted ? 0f : 1f;
        if (v > 0 && fadeMs > 0 && currentFile() != null && state == PLAYING && mp != null) {
            try {
                int pos = mp.getCurrentPosition(), dur = mp.getDuration();
                float in = Math.min(1f, pos / (float) fadeMs);
                float out = dur > fadeMs * 2 ? Math.min(1f, (dur - pos) / (float) fadeMs) : 1f;
                v = Math.max(0f, Math.min(in, out));
            } catch (RuntimeException ignored) { }
        }
        v *= gain;
        if (Math.abs(v - lastVol) < 0.01f) return;
        lastVol = v;
        try { if (mp != null) mp.setVolume(v, v); } catch (RuntimeException ignored) { }
    }

    private final Runnable fadeTick = new Runnable() {
        @Override public void run() {
            applyVolume();
            if (mp != null && currentFile() != null) handler.postDelayed(this, 100);
        }
    };

    int state() { return state; }
    String station() { return station; }
    void setListener(Listener l) { listener = l; }

    /** True se la stazione va suonata con il lettore AAC (4° campo "aac" nell'elenco). */
    static boolean isAac(Object[] s) {
        return s.length > 3 && "aac".equals(s[3]);
    }

    /** Id della sessione audio, per collegare gli effetti alla musica (0 se non suona). */
    int audioSession() {
        if (state != PLAYING) return 0;
        if (adts != null) return adtsSession;
        return mp != null ? mp.getAudioSessionId() : 0;
    }

    // Brani da chiavetta / micro SD: elenco in riproduzione e brano corrente.
    private Object[][] playlist;
    private int plIndex, plErrors;

    /** True se sta suonando (o collegando) un brano dall'elenco dei file, non una radio. */
    boolean hasPlaylist() { return playlist != null && state != IDLE; }

    /** Suona i file dell'elenco a partire da index; a fine brano passa al successivo (e ricomincia). */
    void playList(Object[][] list, int index) {
        playlist = list;
        plIndex = index;
        plErrors = 0;
        buildOrder(index);
        start((String) list[index][0], (String) list[index][1], false);
    }

    /** Percorso del brano in riproduzione (null se suona una radio o niente). */
    String currentFile() {
        return playlist != null && state != IDLE ? (String) playlist[plIndex][1] : null;
    }

    /** Posizione e durata del brano in ms (0 se suona una radio o niente). */
    int positionMs() {
        if (currentFile() == null || state != PLAYING || mp == null) return 0;
        try { return mp.getCurrentPosition(); } catch (RuntimeException e) { return 0; }
    }

    int durationMs() {
        if (currentFile() == null || state != PLAYING || mp == null) return 0;
        try { return Math.max(0, mp.getDuration()); } catch (RuntimeException e) { return 0; }
    }

    /** Sposta il brano a ms (solo per i file: le dirette non si possono spostare). */
    void seekTo(int ms) {
        int d = durationMs();
        if (d <= 0) return;
        try { mp.seekTo(Math.max(0, Math.min(d - 500, ms))); } catch (RuntimeException ignored) { }
    }

    void seekBy(int deltaMs) { seekTo(positionMs() + deltaMs); }

    void next() { step(1, false); }
    void previous() { step(-1, false); }

    /** Brano successivo/precedente nell'ordine (normale o casuale); auto = fine brano da sola. */
    private void step(int d, boolean auto) {
        if (playlist == null || playlist.length == 0) return;
        if (order == null || order.length != playlist.length) buildOrder(plIndex);
        int n = order.length;
        int p = orderPos + d;
        if (p >= n && auto) {
            // Finita la cartella: ricomincio, passo alla successiva oppure mi fermo.
            if (endMode == END_STOP) { stop(); return; }
            if (endMode == END_NEXT_FOLDER && folders != null) {
                Object[][] nxt = folders.after(playlist);
                if (nxt != null && nxt.length > 0) {
                    playlist = nxt;
                    buildOrder(shuffle ? rnd.nextInt(nxt.length) : 0);
                    plIndex = order[orderPos];
                    start((String) playlist[plIndex][0], (String) playlist[plIndex][1], false);
                    return;
                }
            }
            if (shuffle) { buildOrder(order[n - 1]); p = 1 % n; } // nuovo giro mescolato
        }
        orderPos = ((p % n) + n) % n;
        plIndex = order[orderPos];
        start((String) playlist[plIndex][0], (String) playlist[plIndex][1], false);
    }

    /** Elenco dei brani in riproduzione (può cambiare da solo passando alla cartella successiva). */
    Object[][] playlist() { return playlist; }

    /** Fine brano o errore: con un elenco di file va avanti (saltando i file rovinati), con una radio è un errore. */
    private void ended(boolean error) {
        if (playlist != null) {
            if (error && ++plErrors >= playlist.length) { fail(); return; }
            if (!error) plErrors = 0;
            step(1, true);
        } else {
            fail();
        }
    }

    void play(Object[] s) {
        lastRow = s;
        RadioOnline.rememberLast(s); // ultima radio: Android Auto la riprende al prossimo avvio
        play((String) s[0], (String) s[1], isAac(s));
    }

    /** Voce (riga dell'elenco) dell'ultima radio avviata, anche da un'altra pagina o dall'auto. */
    private volatile Object[] lastRow;
    Object[] lastRow() { return lastRow; }

    void play(String name, String url, boolean aac) {
        playlist = null;
        start(name, url, aac);
    }

    // ---------------------------------------------------------------- riparazione delle radio che non partono

    /** Cerca un indirizzo nuovo per una radio che non parte; cb(null, false) se non lo trova. */
    interface Repair { void find(String name, String badUrl, RepairResult cb); }
    interface RepairResult { void done(String url, boolean aac); }

    private static final int CONNECT_MS = 20000; // una radio che non parte entro 20 s è considerata guasta
    private Repair repair;
    private final java.util.Set<String> repairTried = new java.util.HashSet<>();
    private String url;  // indirizzo della radio in onda
    private boolean aac; // true se la radio in onda è in formato AAC (ADTS)
    private int gen;     // cambia a ogni avvio/stop, per ignorare risposte arrivate tardi

    void setRepair(Repair r) { repair = r; }

    /** Esito di ogni radio (partita o guasta definitivamente), per segnarla "offline" nell'elenco. */
    interface Health { void result(String name, boolean ok); }
    private Health health;
    void setHealth(Health h) { health = h; }

    private void report(boolean ok) {
        if (health != null && playlist == null && station != null) health.result(station, ok);
    }

    /** Radio guasta: una volta sola per radio, chiedo un indirizzo nuovo e riprovo con quello. */
    private boolean tryRepair() {
        if (repair == null || playlist != null || station == null || url == null || !repairTried.add(station)) return false;
        final String name = station, bad = url;
        final int my = gen;
        state = CONNECTING;
        notifyListener();
        repair.find(name, bad, (u, aac) -> handler.post(() -> {
            if (my != gen) return; // nel frattempo è stata scelta un'altra radio o premuto Stop
            if (u == null) { state = ERROR; report(false); notifyListener(); }
            else start(name, u, aac);
        }));
        return true;
    }

    private void start(String name, String url, boolean aac) {
        release();
        station = name;
        this.url = url;
        this.aac = aac;
        state = CONNECTING;
        final int my = ++gen;
        if (playlist == null) handler.postDelayed(() -> {
            if (my == gen && state == CONNECTING) fail();
        }, CONNECT_MS);
        notifyListener();
        if (aac) {
            final AdtsPlayer p = new AdtsPlayer(url, new AdtsPlayer.Listener() {
                @Override public void onStarted(int session) {
                    adtsSession = session;
                    state = PLAYING;
                    report(true);
                    notifyListener();
                }
                @Override public void onFailed(String why) { fail(); }
            });
            adts = p;
            p.setVolume(muted ? 0f : gain);
            p.start();
            return;
        }
        final MediaPlayer p = new MediaPlayer();
        mp = p;
        p.setAudioStreamType(AudioManager.STREAM_MUSIC);
        if (fadeMs > 0 && playlist != null) p.setVolume(0f, 0f); // parte in silenzio, poi sale
        p.setOnPreparedListener(x -> {
            if (x != mp) return;
            x.start();
            state = PLAYING;
            lastVol = -1;
            applyVolume();
            handler.removeCallbacks(fadeTick);
            handler.post(fadeTick);
            report(true);
            notifyListener();
        });
        p.setOnErrorListener((x, what, extra) -> {
            if (x == mp) ended(true);
            return true;
        });
        // Una diretta non "finisce": se succede, il collegamento è caduto. Un file invece passa al successivo.
        p.setOnCompletionListener(x -> { if (x == mp) ended(false); });
        try {
            p.setDataSource(url);
            p.prepareAsync();
        } catch (Exception e) {
            final MediaPlayer bad = p;
            // Fuori dalla chiamata in corso, così un elenco di file rovinati non si richiama all'infinito.
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> { if (mp == bad) ended(true); });
        }
    }

    void stop() {
        playlist = null;
        release();
        station = null;
        gen++;
        state = IDLE;
        notifyListener();
    }

    /** Mette in pausa la riproduzione (file locale o streaming AAC) senza chiudere la connessione. */
    void pause() {
        if (state != PLAYING) return;
        if (mp != null) {
            try { mp.pause(); } catch (RuntimeException ignored) { }
        } else if (adts != null) {
            adts.setVolume(0f);
        }
        state = PAUSED;
        notifyListener();
    }

    /** Riprende la riproduzione da dove era stata messa in pausa. */
    void resume() {
        if (state != PAUSED) return;
        if (mp != null) {
            try { mp.start(); } catch (RuntimeException ignored) { }
        } else if (adts != null) {
            adts.setVolume(muted ? 0f : gain);
        }
        state = PLAYING;
        notifyListener();
    }

    /** True se si trova in stato di pausa (attesa per ripresa automatica). */
    boolean isPaused() { return state == PAUSED; }

    private void fail() {
        release();
        gen++;
        if (tryRepair()) return;
        state = ERROR;
        report(false);
        notifyListener();
    }

    private void release() {
        if (mp != null) {
            MediaPlayer old = mp;
            mp = null;
            try { old.release(); } catch (RuntimeException ignored) { }
        }
        if (adts != null) {
            AdtsPlayer old = adts;
            adts = null;
            old.stop();
        }
    }

    // Altri osservatori oltre alla pagina radio (Android Auto).
    private final java.util.List<Listener> watchers = new java.util.concurrent.CopyOnWriteArrayList<>();
    void addWatcher(Listener l) { if (!watchers.contains(l)) watchers.add(l); }
    void removeWatcher(Listener l) { watchers.remove(l); }

    private void notifyListener() {
        if (listener != null) listener.onRadioState();
        for (Listener w : watchers) w.onRadioState();
    }
}
