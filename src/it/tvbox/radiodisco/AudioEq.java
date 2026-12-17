package it.tvbox.radiodisco;

import android.content.SharedPreferences;
import android.media.audiofx.Equalizer;

/**
 * Equalizzatore a 5 bande (60 Hz, 230 Hz, 910 Hz, 3,6 kHz, 14 kHz, da -12 a +12 dB) con preset.
 * Le bande sono sempre queste cinque: quando la musica suona le riporto sulle bande vere del box,
 * qualunque siano, interpolando. Ogni brano/radio ha la sua sessione audio, quindi attach() va
 * richiamato a ogni partenza.
 */
final class AudioEq {

    static final int[] FREQS = {60, 230, 910, 3600, 14000};
    static final String[] FREQ_NAMES = {"60 Hz", "230 Hz", "910 Hz", "3,6 kHz", "14 kHz"};
    static final int MAX_DB = 12;

    static final String[] PRESETS = {"Piatto", "Disco", "Dance", "Techno", "Bassi potenziati",
            "Voce", "Rock", "Pop", "Personale"};
    static final int CUSTOM = 8;
    private static final int[][] GAINS = {
            {0, 0, 0, 0, 0},
            {5, 2, -1, 2, 4},
            {6, 3, 0, 2, 3},
            {7, 4, -2, 1, 3},
            {9, 5, 0, 0, 0},
            {-2, 0, 4, 3, 0},
            {4, 2, -2, 2, 4},
            {-1, 2, 4, 2, -1},
    };

    private final SharedPreferences prefs;
    private Equalizer eq;
    private int session;
    private boolean failed;

    AudioEq(SharedPreferences p) { prefs = p; }

    boolean isOn() { return prefs.getBoolean("eq_on", false); }
    int preset() { return Math.max(0, Math.min(CUSTOM, prefs.getInt("eq_preset", 0))); }
    /** True se il box ha rifiutato l'equalizzatore (succede su pochi modelli). */
    boolean unavailable() { return failed; }

    /** Guadagni (dB) di un preset qualsiasi; per "Personale" quelli salvati. */
    static int[] gainsOf(SharedPreferences prefs, int preset) {
        int p = Math.max(0, Math.min(CUSTOM, preset));
        if (p != CUSTOM) return GAINS[p].clone();
        int[] g = new int[FREQS.length];
        String[] s = prefs.getString("eq_custom", "0,0,0,0,0").split(",");
        for (int i = 0; i < g.length && i < s.length; i++) {
            try { g[i] = Math.max(-MAX_DB, Math.min(MAX_DB, Integer.parseInt(s[i].trim()))); }
            catch (NumberFormatException ignored) { }
        }
        return g;
    }

    /** Guadagni attuali in dB, uno per banda. */
    int[] gains() {
        int p = preset();
        if (p != CUSTOM) return GAINS[p].clone();
        int[] g = new int[FREQS.length];
        String[] s = prefs.getString("eq_custom", "0,0,0,0,0").split(",");
        for (int i = 0; i < g.length && i < s.length; i++) {
            try { g[i] = Math.max(-MAX_DB, Math.min(MAX_DB, Integer.parseInt(s[i].trim()))); }
            catch (NumberFormatException ignored) { }
        }
        return g;
    }

    void setOn(boolean on) { prefs.edit().putBoolean("eq_on", on).apply(); apply(); }

    void setPreset(int p) { prefs.edit().putInt("eq_preset", p).putBoolean("eq_on", true).apply(); apply(); }

    /** Sposta un cursore: da lì in poi l'equalizzazione diventa "Personale". */
    void setGain(int band, int db) {
        int[] g = gains();
        g[band] = Math.max(-MAX_DB, Math.min(MAX_DB, db));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < g.length; i++) { if (i > 0) sb.append(','); sb.append(g[i]); }
        prefs.edit().putString("eq_custom", sb.toString()).putInt("eq_preset", CUSTOM)
                .putBoolean("eq_on", true).apply();
        apply();
    }

    /** Collega l'equalizzatore alla musica che sta suonando (0 = niente musica). */
    void attach(int audioSession) {
        if (audioSession == 0 || audioSession == session) return;
        release();
        session = audioSession;
        try {
            eq = new Equalizer(0, audioSession);
            failed = false;
        } catch (Throwable t) {
            eq = null;
            failed = true;
            return;
        }
        apply();
    }

    void release() {
        if (eq != null) { try { eq.release(); } catch (Throwable ignored) { } }
        eq = null;
        session = 0;
    }

    private void apply() {
        Equalizer e = eq;
        if (e == null) return;
        try {
            boolean on = isOn();
            if (on) {
                int[] g = gains();
                short[] range = e.getBandLevelRange();
                short n = e.getNumberOfBands();
                for (short b = 0; b < n; b++) {
                    float hz = e.getCenterFreq(b) / 1000f;
                    int mb = Math.round(gainAt(g, hz) * 100f);
                    e.setBandLevel(b, (short) Math.max(range[0], Math.min(range[1], mb)));
                }
            }
            e.setEnabled(on);
        } catch (Throwable t) {
            failed = true;
        }
    }

    /** Guadagno (dB) a una frequenza qualsiasi, interpolando le 5 bande su scala logaritmica. */
    static float gainAt(int[] g, float hz) {
        if (hz <= FREQS[0]) return g[0];
        int last = FREQS.length - 1;
        if (hz >= FREQS[last]) return g[last];
        double x = Math.log(hz);
        for (int i = 0; i < last; i++) {
            if (hz <= FREQS[i + 1]) {
                double a = Math.log(FREQS[i]), b = Math.log(FREQS[i + 1]);
                double t = (x - a) / (b - a);
                return (float) (g[i] + (g[i + 1] - g[i]) * t);
            }
        }
        return g[last];
    }
}
