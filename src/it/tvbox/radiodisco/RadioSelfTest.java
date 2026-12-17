package it.tvbox.radiodisco;

import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

/**
 * Prova automatica di tutte le radio (solo per manutenzione):
 * per ognuna prova a collegarsi col lettore di Android e scrive nel log "RADIOTEST" se parte o no.
 * Si avvia con: am start -n it.tvbox.litelauncher/.RadioActivity --ez selftest true
 */
final class RadioSelfTest {

    private static final String TAG = "RADIOTEST";
    private static final long TIMEOUT_MS = 15000;

    private final Handler h = new Handler(Looper.getMainLooper());
    private final Object[][] all;
    private int index = -1;
    private MediaPlayer mp;
    private AdtsPlayer adts;
    private long started;
    private boolean done;
    private int ok, fail;

    RadioSelfTest(Object[][]... lists) {
        int n = 0;
        for (Object[][] l : lists) n += l.length;
        all = new Object[n][];
        int i = 0;
        for (Object[][] l : lists) for (Object[] s : l) all[i++] = s;
    }

    void start() {
        Log.i(TAG, "INIZIO " + all.length + " radio");
        next();
    }

    private void next() {
        release();
        index++;
        if (index >= all.length) {
            Log.i(TAG, "FINE ok=" + ok + " errori=" + fail);
            return;
        }
        final Object[] s = all[index];
        final int my = index;
        done = false;
        started = System.currentTimeMillis();
        if (RadioPlayer.isAac(s)) {
            final AdtsPlayer ap = new AdtsPlayer((String) s[1], new AdtsPlayer.Listener() {
                @Override public void onStarted(int session) {
                    h.postDelayed(() -> { if (my == index && !done) result(s, true, "lettore AAC"); }, 3000);
                }
                @Override public void onFailed(String why) { if (my == index && !done) result(s, false, why); }
            });
            adts = ap;
            ap.start();
            h.postDelayed(() -> { if (my == index && !done) result(s, false, "timeout 15 s"); }, TIMEOUT_MS);
            return;
        }
        final MediaPlayer p = new MediaPlayer();
        mp = p;
        p.setAudioStreamType(AudioManager.STREAM_MUSIC);
        p.setVolume(0f, 0f); // prova in silenzio
        p.setOnPreparedListener(x -> {
            if (my != index || done) return;
            x.start();
            // Aspetto 3 s per essere sicuro che suoni davvero.
            h.postDelayed(() -> {
                if (my != index || done) return;
                boolean playing;
                try { playing = x.isPlaying(); } catch (IllegalStateException e) { playing = false; }
                result(s, playing, playing ? "" : "si ferma subito");
            }, 3000);
        });
        p.setOnErrorListener((x, what, extra) -> {
            if (my == index && !done) result(s, false, "errore " + what + "/" + extra);
            return true;
        });
        try {
            p.setDataSource((String) s[1]);
            p.prepareAsync();
        } catch (Exception e) {
            result(s, false, "eccezione " + e);
            return;
        }
        h.postDelayed(() -> { if (my == index && !done) result(s, false, "timeout 15 s"); }, TIMEOUT_MS);
    }

    private void result(Object[] s, boolean good, String why) {
        done = true;
        if (good) ok++; else fail++;
        Log.i(TAG, (good ? "OK    " : "ERRORE") + " | " + s[0] + " | "
                + (System.currentTimeMillis() - started) + " ms | " + why + " | " + s[1]);
        h.post(this::next);
    }

    private void release() {
        if (adts != null) { adts.stop(); adts = null; }
        if (mp != null) {
            try { mp.release(); } catch (RuntimeException ignored) { }
            mp = null;
        }
    }
}
