package it.tvbox.radiodisco;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioManager;
import android.net.wifi.WifiManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;

/**
 * Cellulare, "Musica a schermo spento": tiene viva la radio quando si spegne lo schermo o si torna alla Home.
 * È un servizio in primo piano con la notifica "In onda" (tasto Stop) e tiene acceso il processore e il Wi-Fi
 * finché la radio suona; quando la radio si ferma, si chiude da solo.
 */
public class PlaybackService extends Service implements RadioPlayer.Listener {

    private static final String CHANNEL = "radio";
    private static final String STOP = "it.tvbox.radiodisco.STOP";
    private static final int ID = 1;
    static boolean running;

    private final RadioPlayer player = RadioPlayer.get();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private PowerManager.WakeLock cpu;
    private WifiManager.WifiLock wifi;
    private AudioManager audioManager;
    private String shown;
    private boolean hasAudioFocus = false;

    private final AudioManager.OnAudioFocusChangeListener focusListener = focus -> {
        boolean isAac = player.isAacStream();
        switch (focus) {
            case AudioManager.AUDIOFOCUS_LOSS:
                // Permanent loss - stop playback
                // For AAC live streams, stop() will be followed by reload on gain;
                // for local files, stop() is sufficient.
                player.stop();
                break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:
                // Temporary loss (e.g., phone call, voice message)
                // For AAC live streams: stop() so it can be reloaded on focus regain.
                // For local files: pause() and resume() when focus returns.
                if (isAac) {
                    player.stop();
                } else if (player.state() == RadioPlayer.PLAYING) {
                    player.pause();
                }
                break;
            case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:
                // Temporary loss but can duck (lower volume) - mute/duck
                if (!player.isMuted()) {
                    player.setMuted(true);
                }
                break;
            case AudioManager.AUDIOFOCUS_GAIN:
                // Focus regained - handle resume/reload
                if (isAac) {
                    // For AAC live streams: stop() was called on focus loss.
                    // The stream will be reloaded when the UI restarts playback.
                    // Just ensure muted state is correct.
                } else if (player.isPaused()) {
                    player.resume();
                } else if (!player.isMuted()) {
                    player.setMuted(false);
                }
                break;
        }
    };

    /** Avvia il servizio (dalla pagina radio, mentre è in primo piano). */
    static void start(Context c) {
        if (running) return;
        Intent i = new Intent(c, PlaybackService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
        } catch (RuntimeException ignored) { }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        running = true;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Radio in onda", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        }
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        cpu = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RadioDisco:radio");
        cpu.setReferenceCounted(false);
        cpu.acquire();
        WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
        if (wm != null) {
            wifi = wm.createWifiLock(Build.VERSION.SDK_INT >= 29 ? WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                    : WifiManager.WIFI_MODE_FULL_HIGH_PERF, "RadioDisco:radio");
            wifi.setReferenceCounted(false);
            wifi.acquire();
        }
        player.addWatcher(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Notification n = notification();
        if (Build.VERSION.SDK_INT >= 29) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        else startForeground(ID, n);
        if (intent != null && STOP.equals(intent.getAction())) {
            player.stop(); // dalla notifica: ferma la radio (il servizio si chiude da solo)
            return START_NOT_STICKY;
        }

        // Request audio focus
        audioManager = (AudioManager) getSystemService(AUDIO_SERVICE);
        int result = audioManager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
        if (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            hasAudioFocus = true;
        }

        onRadioState();
        return START_NOT_STICKY;
    }

    private Notification notification() {
        String name = player.station();
        shown = name;
        PendingIntent open = PendingIntent.getActivity(this, 0,
                new Intent(this, RadioActivity.class).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop = PendingIntent.getService(this, 1,
                new Intent(this, PlaybackService.class).setAction(STOP),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(this, CHANNEL) : new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_radio)
                .setContentTitle(name != null ? name : "Radio Disco")
                .setContentText(player.state() == RadioPlayer.CONNECTING ? "Mi collego…" : "In onda")
                .setContentIntent(open)
                .setOngoing(true)
                .setShowWhen(false)
                .addAction(new Notification.Action.Builder(null, "■  Stop", stop).build());
        return b.build();
    }

    @Override
    public void onRadioState() {
        if (Looper.myLooper() != Looper.getMainLooper()) { ui.post(this::onRadioState); return; }
        int st = player.state();
        if (st == RadioPlayer.IDLE || st == RadioPlayer.ERROR || player.station() == null) { stopSelf(); return; }
        // Aggiorno la notifica quando cambia la radio o lo stato.
        ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(ID, notification());
    }

    @Override
    public void onDestroy() {
        running = false;
        player.removeWatcher(this);
        if (cpu != null && cpu.isHeld()) cpu.release();
        if (wifi != null && wifi.isHeld()) wifi.release();
        // Abandon audio focus
        if (hasAudioFocus && audioManager != null) {
            audioManager.abandonAudioFocus(focusListener);
            hasAudioFocus = false;
        }
        if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
