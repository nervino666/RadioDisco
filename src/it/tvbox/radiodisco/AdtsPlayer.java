package it.tvbox.radiodisco;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.media.MediaCodec;
import android.media.MediaFormat;
import android.os.Handler;
import android.os.Looper;

import java.io.BufferedInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;

/**
 * Lettore per le radio in AAC/AAC+ "grezzo" (ADTS), che il lettore standard di Android 7
 * non riesce ad aprire in streaming: scarica il flusso, lo decodifica con il decoder AAC del box
 * e lo manda all'uscita audio.
 */
final class AdtsPlayer {

    interface Listener {
        void onStarted(int audioSession);
        void onFailed(String why);
    }

    private static final int[] RATES = {96000, 88200, 64000, 48000, 44100, 32000, 24000, 22050,
            16000, 12000, 11025, 8000, 7350};

    private final String url;
    private final Listener listener;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile boolean stopped;
    private volatile HttpURLConnection conn;
    private Thread thread;
    private volatile float volume = 1f;
    private volatile AudioTrack current;

    void setVolume(float v) {
        volume = v;
        AudioTrack t = current;
        if (t != null) try { t.setVolume(v); } catch (RuntimeException ignored) { }
    }

    AdtsPlayer(String url, Listener listener) {
        this.url = url;
        this.listener = listener;
    }

    void start() {
        thread = new Thread(this::run, "adts-player");
        thread.start();
    }

    void stop() {
        stopped = true;
        // Zitto subito: senza questo l'audio già scaricato continuerebbe a suonare per qualche secondo.
        AudioTrack t = current;
        if (t != null) try { t.pause(); t.flush(); } catch (RuntimeException ignored) { }
        HttpURLConnection c = conn;
        if (c != null) new Thread(c::disconnect).start(); // sblocca la lettura dalla rete
        if (thread != null) thread.interrupt();
    }

    interface ConnSink { void set(HttpURLConnection c); }

    /**
     * Apre l'indirizzo seguendo i reindirizzamenti anche da http a https (e viceversa), che Java da solo
     * non segue: molte radio (es. xdevel) rispondono "302 → https://…". Al massimo 5 salti.
     */
    static HttpURLConnection open(String u, int connectMs, int readMs, String agent, ConnSink sink) throws java.io.IOException {
        for (int hop = 0; ; hop++) {
            HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
            if (sink != null) sink.set(c);
            c.setConnectTimeout(connectMs);
            c.setReadTimeout(readMs);
            c.setRequestProperty("User-Agent", agent);
            c.setInstanceFollowRedirects(true);
            int code = c.getResponseCode();
            String loc = c.getHeaderField("Location");
            if (code >= 300 && code < 400 && loc != null && hop < 5) {
                u = new URL(new URL(u), loc).toString();
                c.disconnect();
                continue;
            }
            return c;
        }
    }

    private void run() {
        MediaCodec codec = null;
        AudioTrack track = null;
        try {
            HttpURLConnection c = open(url, 10000, 15000, "LiteLauncher", x -> conn = x);
            InputStream in = new BufferedInputStream(c.getInputStream(), 32768);

            byte[] hdr = new byte[9];
            byte[] frame = new byte[8192];
            boolean started = false;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();

            while (!stopped) {
                // Cerca l'inizio di un frame ADTS (12 bit a 1).
                int b1 = in.read();
                if (b1 < 0) throw new EOFException();
                if (b1 != 0xFF) continue;
                int b2 = in.read();
                if (b2 < 0) throw new EOFException();
                if ((b2 & 0xF6) != 0xF0) continue;
                hdr[0] = (byte) b1;
                hdr[1] = (byte) b2;
                readFully(in, hdr, 2, 5);
                boolean crc = (b2 & 1) == 0;
                int profile = (hdr[2] & 0xFF) >> 6;
                int freqIdx = ((hdr[2] & 0xFF) >> 2) & 0x0F;
                int chans = ((hdr[2] & 0x01) << 2) | ((hdr[3] & 0xFF) >> 6);
                int len = ((hdr[3] & 0x03) << 11) | ((hdr[4] & 0xFF) << 3) | ((hdr[5] & 0xFF) >> 5);
                int headerLen = crc ? 9 : 7;
                if (crc) readFully(in, hdr, 7, 2);
                int payload = len - headerLen;
                if (freqIdx >= RATES.length || payload <= 0 || payload > frame.length) continue;
                readFully(in, frame, 0, payload);

                if (codec == null) {
                    // Configurazione del decoder dal primo frame (AudioSpecificConfig).
                    int objectType = profile + 1;
                    int ch = Math.max(1, chans);
                    MediaFormat f = MediaFormat.createAudioFormat("audio/mp4a-latm", RATES[freqIdx], ch);
                    byte[] asc = {(byte) ((objectType << 3) | (freqIdx >> 1)),
                            (byte) (((freqIdx & 1) << 7) | (ch << 3))};
                    f.setByteBuffer("csd-0", ByteBuffer.wrap(asc));
                    codec = MediaCodec.createDecoderByType("audio/mp4a-latm");
                    codec.configure(f, null, null, 0);
                    codec.start();
                }

                int inIdx = codec.dequeueInputBuffer(20000);
                if (inIdx >= 0) {
                    ByteBuffer buf = codec.getInputBuffer(inIdx);
                    buf.clear();
                    buf.put(frame, 0, payload);
                    codec.queueInputBuffer(inIdx, 0, payload, 0, 0);
                }

                // Svuota l'uscita del decoder verso l'audio.
                while (!stopped) {
                    int outIdx = codec.dequeueOutputBuffer(info, 0);
                    if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        MediaFormat of = codec.getOutputFormat();
                        int rate = of.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                        int outCh = of.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                        if (track != null) track.release();
                        track = newTrack(rate, outCh);
                        track.setVolume(volume);
                        current = track;
                        track.play();
                        if (!started) {
                            started = true;
                            final int session = track.getAudioSessionId();
                            ui.post(() -> { if (!stopped) listener.onStarted(session); });
                        }
                    } else if (outIdx >= 0) {
                        if (track == null) { // alcuni decoder non segnalano il formato: uso quello del flusso
                            int rate = codec.getOutputFormat().getInteger(MediaFormat.KEY_SAMPLE_RATE);
                            int outCh = codec.getOutputFormat().getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                            track = newTrack(rate, outCh);
                            track.setVolume(volume);
                            current = track;
                            track.play();
                            if (!started) {
                                started = true;
                                final int session = track.getAudioSessionId();
                                ui.post(() -> { if (!stopped) listener.onStarted(session); });
                            }
                        }
                        ByteBuffer out = codec.getOutputBuffer(outIdx);
                        if (info.size > 0 && out != null) {
                            byte[] pcm = new byte[info.size];
                            out.position(info.offset);
                            out.get(pcm, 0, info.size);
                            track.write(pcm, 0, pcm.length); // bloccante: regola il ritmo di lettura
                        }
                        codec.releaseOutputBuffer(outIdx, false);
                    } else {
                        break;
                    }
                }
            }
        } catch (Throwable t) {
            if (!stopped) {
                final String why = t.getClass().getSimpleName() + (t.getMessage() != null ? ": " + t.getMessage() : "");
                ui.post(() -> { if (!stopped) listener.onFailed(why); });
            }
        } finally {
            try { if (codec != null) { codec.stop(); codec.release(); } } catch (Throwable ignored) { }
            try { if (track != null) { track.pause(); track.flush(); track.release(); } } catch (Throwable ignored) { }
            HttpURLConnection c = conn;
            if (c != null) try { c.disconnect(); } catch (Throwable ignored) { }
        }
    }

    private static AudioTrack newTrack(int rate, int channels) {
        int mask = channels >= 2 ? AudioFormat.CHANNEL_OUT_STEREO : AudioFormat.CHANNEL_OUT_MONO;
        int min = AudioTrack.getMinBufferSize(rate, mask, AudioFormat.ENCODING_PCM_16BIT);
        return new AudioTrack(AudioManager.STREAM_MUSIC, rate, mask, AudioFormat.ENCODING_PCM_16BIT,
                Math.max(min * 4, rate), AudioTrack.MODE_STREAM);
    }

    private static void readFully(InputStream in, byte[] b, int off, int len) throws IOException {
        while (len > 0) {
            int n = in.read(b, off, len);
            if (n < 0) throw new EOFException();
            off += n;
            len -= n;
        }
    }
}
