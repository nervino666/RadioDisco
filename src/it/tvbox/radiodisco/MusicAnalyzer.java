package it.tvbox.radiodisco;

import android.media.audiofx.Visualizer;

import java.util.Random;

/**
 * Analizza la musica della radio: livelli per banda di frequenza (bassi a sinistra, acuti a destra)
 * e rilevamento del battito. Usa il Visualizer di Android; se il box non lo permette,
 * genera un'animazione simulata a ritmo, così gli effetti non restano mai fermi.
 * Tutti gli effetti (VU meter, fuoco, onde, strobo) leggono da qui.
 */
final class MusicAnalyzer {

    static final int BANDS = 32;

    final float[] target = new float[BANDS];   // livello misurato (0..1)
    final float[] level = new float[BANDS];    // livello mostrato: sale veloce, scende morbido
    final float[] peak = new float[BANDS];
    private final float[] peakHold = new float[BANDS];

    float time;        // secondi trascorsi (per le animazioni)
    float bass;        // energia dei bassi (0..1)
    float energy;      // energia totale (0..1)
    int beats;         // aumenta di 1 a ogni battito

    private final Random rnd = new Random();
    private Visualizer visualizer;
    private boolean running, simulated;
    private long startedAt, lastData, lastTick;
    private float avgBass, sinceBeat, simBeat;

    boolean isRunning() { return running; }

    void start(int audioSession) {
        stop();
        running = true;
        simulated = false;
        realWave = false;
        startedAt = System.currentTimeMillis();
        lastData = 0;
        try {
            Visualizer v = new Visualizer(audioSession);
            v.setEnabled(false);
            int[] range = Visualizer.getCaptureSizeRange();
            v.setCaptureSize(Math.min(1024, range[1]));
            v.setDataCaptureListener(new Visualizer.OnDataCaptureListener() {
                @Override public void onWaveFormDataCapture(Visualizer vis, byte[] w, int rate) { onWave(w); }
                @Override public void onFftDataCapture(Visualizer vis, byte[] fft, int rate) { onFft(fft); }
            }, Math.min(Visualizer.getMaxCaptureRate(), 20000), true, true);
            v.setEnabled(true);
            visualizer = v;
        } catch (Throwable t) {
            simulated = true; // permesso mancante o effetto non disponibile
        }
    }

    void stop() {
        running = false;
        if (visualizer != null) {
            try { visualizer.setEnabled(false); visualizer.release(); } catch (Throwable ignored) { }
            visualizer = null;
        }
    }

    /** Forma d'onda (per l'oscilloscopio): 256 campioni da -1 a 1. */
    final float[] wave = new float[256];
    private boolean realWave;

    private void onWave(byte[] w) {
        if (w == null || w.length == 0) return;
        realWave = true;
        for (int i = 0; i < wave.length; i++) {
            int v = w[i * w.length / wave.length] & 0xFF;
            wave[i] = (v - 128) / 128f;
        }
    }

    /** Spettro (FFT) → BANDS livelli, con bande più larghe verso gli acuti (scala logaritmica). */
    private void onFft(byte[] fft) {
        int n = fft.length / 2;
        if (n < 8) return;
        boolean any = false;
        int maxBin = n * 3 / 4;
        for (int b = 0; b < BANDS; b++) {
            int from = (int) Math.max(1, Math.pow(maxBin, (double) b / BANDS));
            int to = (int) Math.max(from + 1, Math.pow(maxBin, (double) (b + 1) / BANDS));
            float sum = 0;
            int cnt = 0;
            for (int k = from; k < to && k < n; k++) {
                sum += (float) Math.hypot(fft[2 * k], fft[2 * k + 1]);
                cnt++;
            }
            float mag = cnt > 0 ? sum / cnt : 0;
            if (mag > 0.5f) any = true;
            float v = (20f * (float) Math.log10(mag + 1) - 6f) / 34f;
            v *= 0.85f + 0.5f * b / BANDS; // gli acuti hanno meno energia: li aiuto
            target[b] = Math.max(0f, Math.min(1f, v));
        }
        if (any) lastData = System.currentTimeMillis();
    }

    /** Aggiorna livelli, picchi e battito. Si può chiamare da più effetti nello stesso fotogramma. */
    void tick() {
        long now = System.nanoTime();
        if (now - lastTick < 8_000_000L) return;
        float dt = lastTick == 0 ? 0.016f : Math.min(0.05f, (now - lastTick) / 1e9f);
        lastTick = now;

        if (running && !simulated && lastData == 0 && System.currentTimeMillis() - startedAt > 2500) simulated = true;
        boolean simHit = false;
        if (running && simulated) simHit = simulate(dt);
        time += dt;
        if (!realWave || simulated || !running) {
            // Onda sintetica costruita dai livelli (anche per far "spegnere" l'oscilloscopio dopo lo Stop).
            for (int i = 0; i < wave.length; i++) {
                float x = i / (float) wave.length;
                wave[i] = (float) (level[1] * 0.6f * Math.sin(x * 6.283f * 2 + time * 3)
                        + level[8] * 0.35f * Math.sin(x * 6.283f * 9 - time * 5)
                        + level[20] * 0.2f * Math.sin(x * 6.283f * 23 + time * 7));
            }
        }
        if (!running) for (int b = 0; b < BANDS; b++) target[b] = 0;

        float sum = 0;
        for (int b = 0; b < BANDS; b++) {
            if (target[b] > level[b]) level[b] += (target[b] - level[b]) * Math.min(1f, dt * 28f);
            else level[b] = Math.max(target[b], level[b] - dt * 1.4f);
            if (level[b] >= peak[b]) { peak[b] = level[b]; peakHold[b] = 0.35f; }
            else if (peakHold[b] > 0) peakHold[b] -= dt;
            else peak[b] = Math.max(0, peak[b] - dt * 0.7f);
            sum += level[b];
        }
        energy = sum / BANDS;

        // Battito: i bassi superano di colpo la loro media recente.
        float b0 = 0;
        for (int b = 0; b < 6; b++) b0 += target[b];
        b0 /= 6;
        bass = b0;
        avgBass += (b0 - avgBass) * (1f - (float) Math.exp(-dt * 2.5f));
        sinceBeat += dt;
        // Soglie basse: lo strobo scatta anche sui colpi più leggeri (più sensibile).
        boolean hit = simulated ? simHit : (b0 > avgBass * 1.08f + 0.02f && b0 > 0.2f);
        if (running && hit && sinceBeat > 0.2f) {
            beats++;
            sinceBeat = 0;
        }
    }

    private boolean simulate(float dt) {
        simBeat -= dt;
        boolean hit = simBeat <= 0;
        if (hit) simBeat = 0.42f + rnd.nextFloat() * 0.16f;
        for (int b = 0; b < BANDS; b++) {
            float bassW = 1f - (float) b / BANDS;
            float t = 0.25f + 0.35f * bassW + (rnd.nextFloat() - 0.5f) * 0.35f;
            if (hit) t += 0.35f * bassW + 0.1f;
            target[b] = Math.max(0.05f, Math.min(1f, t * 0.9f));
        }
        return hit;
    }

    /** True se qualcosa si muove ancora (serve per far scendere le barre dopo lo Stop). */
    boolean active() {
        if (running) return true;
        for (int b = 0; b < BANDS; b++) if (level[b] > 0.001f || peak[b] > 0.001f) return true;
        return false;
    }
}
