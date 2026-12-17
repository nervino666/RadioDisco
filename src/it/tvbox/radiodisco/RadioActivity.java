package it.tvbox.radiodisco;

import android.Manifest;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Point;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.GridView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Pagina Radio: radio nazionali (anche anni 80/90/2000 e mix) e radio della Sardegna,
 * lettore in streaming, volume/muto, effetti a tempo di musica (VU meter, fuoco, onde) e luci strobo.
 */
public class RadioActivity extends Activity implements RadioPlayer.Listener {

    private static final int TEXT_DIM = 0xFFB0BEC5;

    /**
     * Loghi disegnati nell'app, abbinati per nome alle radio di Radio Browser (nessun indirizzo qui:
     * tutte le radio e i loro indirizzi arrivano da Radio Browser). Le radio senza logo qui usano quello del loro sito.
     */
    static final Object[][] LOGHI = {
            {"Rai Radio 1", R.drawable.radio_rai1},
            {"Rai Radio 2", R.drawable.radio_rai2},
            {"Rai Radio 3", R.drawable.radio_rai3},
            {"RTL 102.5", R.drawable.radio_rtl},
            {"Radio Deejay", R.drawable.radio_deejay},
            {"Radio 105", R.drawable.radio_r105},
            {"Virgin Radio", R.drawable.radio_virgin},
            {"RDS", R.drawable.radio_rds},
            {"Radio Italia", R.drawable.radio_radioitalia},
            {"Radio Kiss Kiss", R.drawable.radio_kisskiss},
            {"R101", R.drawable.radio_r101},
            {"Radio Monte Carlo", R.drawable.radio_rmc},
            {"Radio Capital", R.drawable.radio_capital},
            {"m2o", R.drawable.radio_m2o},
            {"Radio 24", R.drawable.radio_radio24},
            {"Radio Freccia", R.drawable.radio_freccia},
            {"Radio Sportiva", R.drawable.radio_sportiva},
            {"Radio Esercito", R.drawable.radio_esercito},
            {"Radio Subasio", R.drawable.radio_subasio},
            {"Radio Norba", R.drawable.radio_norba},
            {"Radio Zeta", R.drawable.radio_zeta},
            {"Giornale Radio", R.drawable.radio_giornaleradio},
            {"Radio Cuore", R.drawable.radio_cuore},
            {"Radio Crik Crok", R.drawable.radio_crikcrok},
            {"Radio Onda Verde", R.drawable.radio_ondaverde},
            {"R101 Anni 80", R.drawable.radio_r101_80},
            {"Radio Monte Carlo 80", R.drawable.radio_rmc_80},
            {"Deejay Anni 80", R.drawable.radio_deejay_80},
            {"Radio 80", R.drawable.radio_radio80},
            {"Italia Anni 80", R.drawable.radio_italia80},
            {"Radio 80 Forever Young", R.drawable.radio_g_r80forever},
            {"70/80 Non Stop", R.drawable.radio_g_7080nonstop},
            {"Solo Anni 80", R.drawable.radio_g_soloanni80},
            {"Radio Mitology", R.drawable.radio_g_mitology},
            {"Ritmo 80", R.drawable.radio_g_ritmo80},
            {"R101 Anni 90", R.drawable.radio_r101_90},
            {"Radio Monte Carlo 90", R.drawable.radio_rmc_90},
            {"Italia Anni 90", R.drawable.radio_italia90},
            {"Radio Time 90", R.drawable.radio_g_time90},
            {"Forever 90", R.drawable.radio_g_forever90},
            {"R101 Anni 2000", R.drawable.radio_r101_00},
            {"Italia Anni 2000", R.drawable.radio_italia00},
            {"Radio Cecchetto", R.drawable.radio_g_cecchetto},
            {"Radio Megamix", R.drawable.radio_g_megamix},
            {"Mix 70·80·90", R.drawable.radio_mix708090},
            {"Megamix Anni 80", R.drawable.radio_megamix80},
            {"Dance Mix Anni 90", R.drawable.radio_dance90},
            {"Dance Mix Anni 2000", R.drawable.radio_dance00},
            {"Radio 70 80 90 Marche", R.drawable.radio_g_708090marche},
            {"70 80 90 Dance Marche", R.drawable.radio_g_708090dance},
            {"Kiss Kiss Latina", R.drawable.radio_g_kklatina},
            {"Deejay Gasolina", R.drawable.radio_g_gasolina},
            {"Radio Mambo", R.drawable.radio_g_mambo},
            {"Radio WoW Latin", R.drawable.radio_g_wowlatin},
            {"Chocolate FM", R.drawable.radio_g_chocolate},
            {"Latina Reggaeton", R.drawable.radio_g_reggaeton},
            {"Cuban Flow Radio", R.drawable.radio_g_cubanflow},
            {"Top Salsa Radio", R.drawable.radio_g_topsalsa},
            {"Tropicana Bogotá", R.drawable.radio_g_tropicana},
            {"Loca FM Urban", R.drawable.radio_g_locaurban},
            {"Vibra FM", R.drawable.radio_g_vibra},
            {"Onda Latina Radio", R.drawable.radio_g_ondalatina},
            {"Radio Studio Più", R.drawable.radio_g_studiopiu},
            {"Radio Ibiza", R.drawable.radio_g_ibiza},
            {"Italia Dance Music", R.drawable.radio_g_italiadance},
            {"Radio 105 Miami", R.drawable.radio_r105},
            {"Radio Dance Music", R.drawable.radio_g_dancemusic},
            {"One Dance", R.drawable.radio_g_onedance},
            {"Italo Sound Radio", R.drawable.radio_g_italosound},
            {"EuroDance 90", R.drawable.radio_g_eurodance90},
            {"Studio Più Dance Station", R.drawable.radio_g_studiopiu},
            {"Radio WoW", R.drawable.radio_g_wow},
            {"DeeGay Pop & Dance", R.drawable.radio_g_deegay},
            {"Discoradio", R.drawable.radio_g_discoradio},
            {"RTL 102.5 Disco", R.drawable.radio_rtl},
            {"Radio One Dance", R.drawable.radio_g_radioonedance},
            {"Radio Italia Network", R.drawable.radio_g_rin},
            {"DJ Osso Radio", R.drawable.radio_g_djosso},
            {"Matty Live Radio", R.drawable.radio_g_matty},
            {"Radio Armisa", R.drawable.radio_g_armisa},
            {"Kiss Kiss Italia", R.drawable.radio_g_kkitalia},
            {"Kiss Kiss Napoli", R.drawable.radio_kisskiss},
            {"RMC Italia", R.drawable.radio_rmc},
            {"R101 Made in Italy", R.drawable.radio_r101},
            {"Radio Italianissima", R.drawable.radio_g_italianissima},
            {"Radio Sorriso", R.drawable.radio_g_sorriso},
            {"Capital FM London", R.drawable.radio_g_capital},
            {"SWR3", R.drawable.radio_g_swr3},
            {"SomaFM PopTron", R.drawable.radio_g_poptron},
            {"LatteMiele", R.drawable.radio_g_lattemiele},
            {"Radio Marte", R.drawable.radio_g_marte},
            {"RTR 99 Canale Pooh", R.drawable.radio_g_pooh},
            {"Radio Piterpan", R.drawable.radio_g_piterpan},
            {"Radio Birikina", R.drawable.radio_g_birikina},
            {"Music Star Vasco", R.drawable.radio_virgin},
            {"RTL 102.5 Best", R.drawable.radio_rtl},
            {"Radio Marte 2", R.drawable.radio_g_marte},
            {"Techno.FM", R.drawable.radio_g_technofm},
            {"1.FM Deep Techno", R.drawable.radio_g_1fmdeeptech},
            {"Intense Radio", R.drawable.radio_g_intense},
            {"Italian Dance Network", R.drawable.radio_g_italiandance},
            {"Radio Leila", R.drawable.radio_g_leila},
            {"TechnoBase.FM", R.drawable.radio_g_technobase},
            {"ClubTime.FM", R.drawable.radio_g_clubtime},
            {"Sunshine Live Techno", R.drawable.radio_g_sunshinetechno},
            {"FluxFM Clubsandwich", R.drawable.radio_g_fluxclub},
            {"Radio FG Underground", R.drawable.radio_g_fgunder},
            {"181.FM Techno Club", R.drawable.radio_g_181techno},
            {"Radio Record Techno", R.drawable.radio_g_recordtechno},
            {"bigFM Techno", R.drawable.radio_g_bigfmtechno},
            {"Rocket Radio 1", R.drawable.radio_g_rocket},
            {"Radio Romeo & Juliet", R.drawable.radio_g_romeojuliet},
            {"105 InDaKlubb", R.drawable.radio_r105},
            {"DeeGay Club", R.drawable.radio_g_deegay},
            {"Art Of Music", R.drawable.radio_g_artofmusic},
            {"Radio Party Groove", R.drawable.radio_g_partygroove},
            {"Ibiza Global Radio", R.drawable.radio_g_ibizaglobal},
            {"Los 40 Dance", R.drawable.radio_g_los40dance},
            {"1.FM Deep House", R.drawable.radio_g_1fmdeephouse},
            {"NEU Radio", R.drawable.radio_g_neu},
            {"DumDUM Radio", R.drawable.radio_g_dumdum},
            {"Company Global House", R.drawable.radio_g_companyhouse},
            {"Deejay Time", R.drawable.radio_deejay},
            {"RMC VIP Lounge", R.drawable.radio_rmc},
            {"MC2", R.drawable.radio_g_mc2},
            {"MC2 Buddha Bar", R.drawable.radio_g_mc2},
            {"RTL 102.5 Lounge", R.drawable.radio_rtl},
            {"Virgin Rock Hits", R.drawable.radio_virgin},
            {"Virgin Rock Party", R.drawable.radio_virgin},
            {"Virgin Rockstar Queen", R.drawable.radio_virgin},
            {"Virgin Rockstar Guns N' Roses", R.drawable.radio_virgin},
            {"Radio Caroline", R.drawable.radio_g_caroline},
            {"Radio Paradise Rock", R.drawable.radio_g_paradise},
            {"SomaFM Left Coast 70s", R.drawable.radio_g_leftcoast70},
            {"Virgin Classic Rock", R.drawable.radio_virgin},
            {"Virgin Rock '70", R.drawable.radio_virgin},
            {"Virgin Rock '80", R.drawable.radio_virgin},
            {"Virgin Rock '90", R.drawable.radio_virgin},
            {"Virgin Rock Alternative", R.drawable.radio_virgin},
            {"Music Star Pink Floyd", R.drawable.radio_virgin},
            {"RMC Romantic Rock", R.drawable.radio_rmc},
            {"181.FM The Rock!", R.drawable.radio_g_181rock},
            {"Hard Rock Heaven", R.drawable.radio_g_hrheaven},
            {"ROKS Hard'n'Heavy", R.drawable.radio_g_roks},
            {"Megarock Radio", R.drawable.radio_g_megarock},
            {"Guns N' Roses Radio", R.drawable.radio_g_gnr},
            {"RdMix Classic Rock", R.drawable.radio_g_rdmix},
            {"Virgin Rockstar AC/DC", R.drawable.radio_virgin},
            {"Virgin Rockstar Aerosmith", R.drawable.radio_virgin},
            {"Virgin Hard Rock", R.drawable.radio_virgin},
            {"Virgin Rockstar Rolling Stones", R.drawable.radio_virgin},
            {"Big R 80s Metal", R.drawable.radio_g_bigr80metal},
            {"La Grosse Radio Métal", R.drawable.radio_g_grossemetal},
            {"1.FM High Voltage", R.drawable.radio_g_highvoltage},
            {"181.FM 80s Hairband", R.drawable.radio_g_181hairband},
            {"Metal Rock Radio", R.drawable.radio_g_metalrock},
            {"Radio Furgoncino", R.drawable.radio_g_furgoncino},
            {".977 Country", R.drawable.radio_g_977country},
            {"181.FM Kickin' Country", R.drawable.radio_g_181kickin},
            {"181.FM 90's Country", R.drawable.radio_g_18190scountry},
            {"Country 108", R.drawable.radio_g_country108},
            {"Radio Country Live", R.drawable.radio_g_countrylive},
            {"2000 FM Country", R.drawable.radio_g_2000fmcountry},
            {"Radio Padova Country", R.drawable.radio_g_padovacountry},
            {"Country Power Station", R.drawable.radio_g_countrypower},
            {"Radio Rouge Country", R.drawable.radio_g_rougecountry},
            {"RMC Disco Funk", R.drawable.radio_rmc},
            {"Funky Radio", R.drawable.radio_g_funkyradio},
            {"Disco Funk Modern Soul", R.drawable.radio_g_discofunk},
            {"Radio Meuh", R.drawable.radio_g_meuh},
            {"Disco Funk BR", R.drawable.radio_g_discofunkbr},
            {"Radio Capital Funky Town", R.drawable.radio_capital},
            {"Radio 80 Afro", R.drawable.radio_radio80},
            {"Funky Disco Radio", R.drawable.radio_g_funkydisco},
            {"Funky Corner Radio", R.drawable.radio_g_funkycorner},
            {"RTL 102.5 Groove", R.drawable.radio_rtl},
            {"Radiolina", R.drawable.radio_sd_radiolina},
            {"Radio Sintony", R.drawable.radio_sd_sintony},
            {"Radio Super Sound", R.drawable.radio_sd_supersound},
            {"Radio X Cagliari", R.drawable.radio_sd_radiox},
            {"Radio Nuoro Centrale", R.drawable.radio_sd_rnc},
            {"Radio Barbagia", R.drawable.radio_sd_barbagia},
            {"Radio del Golfo", R.drawable.radio_sd_delgolfo},
            {"Radio Olbia", R.drawable.radio_sd_olbia},
            {"Radio Golfo degli Angeli", R.drawable.radio_sd_golfoangeli},
            {"Radio Master", R.drawable.radio_sd_master},
            {"Radio Studio 2000", R.drawable.radio_sd_studio2000},
            {"Radio Onda Sarda", R.drawable.radio_sd_ondasarda},
            {"Radio Mela", R.drawable.radio_sd_mela},
            {"Radio Arcobaleno", R.drawable.radio_sd_arcobaleno},
            {"Radio Sant'Elena", R.drawable.radio_sd_santelena},
            {"Double D Radio", R.drawable.radio_sd_doubled},
            {"Radio 105 Network", R.drawable.radio_r105},
            {"R101 FM", R.drawable.radio_r101},
            {"RTL 102.5 FM", R.drawable.radio_rtl},
            {"Radio Monte Carlo RMC", R.drawable.radio_rmc},
    };
    /** Brani trovati su chiavetta / micro SD (si aggiorna quando si apre la scheda o si inserisce una memoria). */
    static Object[][] FILES = new Object[0][];
    /** Cartelle con musica, cartella aperta (null = elenco delle cartelle) e i suoi brani. */
    static Object[][] FOLDERS = new Object[0][];
    static String openFolder;
    static Object[][] folderTracks = new Object[0][];
    private static final Object[] UP = {"⬅  Tutte le cartelle", "", R.drawable.ic_folder, "up"};
    private static boolean scanning;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private TextView tabFiles, prevButton, nextButton;
    private boolean filesTab;
    private boolean favTab;   // scheda Preferiti aperta
    private TextView tabFav;
    private boolean searchTab; // risultati della ricerca per nome
    private String searchQuery = "";
    private TextView tabSearch;
    private TextView exitButton; // Esci (sul cellulare va in fondo alla riga delle icone, dopo ⚙)
    private LinearLayout timeRow;
    private TextView timeNow, timeTotal, trackTitle;
    private VuMeterView vu; // VU meter a destra del nome della radio in onda
    private ImageView nowCover;
    private LinearLayout barRow; // tempo, barra, durata (solo per i brani, non per le radio)
    private String coverFor; // brano di cui è mostrata la copertina

    /** Schede di radio e nome salvato nelle preferenze (stesso ordine). */
    static Object[][][] radioTabs() {
        Object[][][] t = RadioOnline.current();
        if (t != null) return t;
        if (emptyTabs == null) emptyTabs = new Object[GENRE_NAMES.length][0][];
        return emptyTabs;
    }
    private static Object[][][] emptyTabs;
    /**
     * Generi ricavati dalle etichette più usate dalle radio italiane su Radio Browser (countrycode IT).
     * Stesso ordine di RadioOnline.QUERY (cosa chiedere a Radio Browser per ognuno).
     */
    private static final String[] TAB_KEYS = {"nazionali", "regioni", "italiana", "pop", "dance", "house", "rock",
            "anni6070", "anni80", "anni90", "anni2000", "oldies", "jazz", "funk", "lounge", "hiphop", "latino",
            "classica", "notizie", "rocknroll"};
    /** Tutte le schede radio (stesso ordine di radioTabs) si scelgono dal pulsante "Generi". */
    static final String[] GENRE_NAMES = {"Nazionali", "Regioni", "Musica italiana", "Pop e Hit", "Dance",
            "House ed Elettronica", "Rock", "Anni 60 e 70", "Anni 80", "Anni 90", "Anni 2000", "Oldies e Classici",
            "Jazz, Soul e Blues", "Funk e R&B", "Lounge e Chill", "Hip Hop e Rap", "Latino e World", "Classica",
            "Notizie e Sport", "Rock'n'Roll"};
    private TextView tabGenre;
    private android.widget.SeekBar seek;
    private LinearLayout controlsRow;
    private final Runnable hideVolText = () -> {
        if (RadioActivity.this.volText != null) RadioActivity.this.volText.setVisibility(View.INVISIBLE);
    };
    private long seekTouched; // ultimo spostamento fatto con il telecomando

    private final BroadcastReceiver mountReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            // Chiavetta o micro SD inserita/tolta: ricerco i brani (dopo un attimo, il tempo di montarla).
            if (filesTab) ui.postDelayed(RadioActivity.this::scanFiles, 1500);
        }
    };

    /** Aggiorna la barra del tempo due volte al secondo. */
    private final Runnable timeTick = new Runnable() {
        @Override public void run() {
            updateTime();
            ensureSpin();
            ui.postDelayed(this, 500);
        }
    };
    private final RadioPlayer player = RadioPlayer.get();
    private final MusicAnalyzer analyzer = new MusicAnalyzer();
    private SharedPreferences prefs;
    private AudioEq eq;
    private TextView eqButton;
    private AudioManager audioManager;
    private boolean hasAudioFocus = false;
    private boolean duckMuted = false;

    private final AudioManager.OnAudioFocusChangeListener focusListener = focus -> {
        switch (focus) {
            case AudioManager.AUDIOFOCUS_LOSS:
                // Permanent loss - stop playback
                player.stop();
                abandonFocus();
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

    /** Riprende l'ultima stazione radio ascoltata (usata dal focus listener). */
    private void onPlaySafe() {
        requestFocus();
        if (RadioOnline.lastStation() != null) {
            player.play(RadioOnline.lastStation());
        }
    }

    /** Abbandona il focus audio. */
    private void abandonFocus() {
        if (audioManager != null) audioManager.abandonAudioFocus(focusListener);
        hasAudioFocus = false;
    }

    /** Richiede il focus audio per il box TV (se non è un cellulare). */
    private void requestFocus() {
        if (!isPhone()) {
            if (audioManager == null) audioManager = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (audioManager != null) {
                int result = audioManager.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
                hasAudioFocus = (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED);
            }
        }
    }

    private Object[][] list = new Object[0][];
    private int lastGenre = -1; // ultimo genere mostrato
    private int shownBg = -1;    // sfondo disegnato adesso (se cambia, ad esempio dall'auto, ridisegno la pagina)
    private long shownSeed;
    private TextView titleView;  // "Radio Disco" in alto, seguito dal numero di radio dell'elenco aperto

    /** Dopo il titolo: quante radio ci sono nell'elenco aperto (genere o preferiti). */
    private void updateTitleCount() {
        if (titleView == null) return;
        if (filesTab) { titleView.setText("Radio Disco"); return; }
        // Genere e preferiti: "18 di 510 radio" = radio aperte su radio diverse di tutti i generi insieme
        // (corto, così il titolo non va a capo).
        int tot = RadioOnline.totalStations();
        // Tre forme, dalla più lunga: se il titolo andrebbe a capo (es. quando compare ■ mentre suona una
        // radio e lo spazio si stringe) passo alla successiva.
        final String[] forms = searchTab
                ? new String[]{"“" + searchQuery + "”: " + list.length + " radio", list.length + " radio"}
                : tot > 0 ? new String[]{list.length + " di " + tot + " radio", list.length + "/" + tot, String.valueOf(list.length)}
                : new String[]{list.length + " radio", String.valueOf(list.length)};
        setTitleForm(forms, 0);
    }

    private void setTitleForm(final String[] forms, final int i) {
        // Scelgo la forma MISURANDO prima quanto è larga, senza scriverla: prima la scrivevo, vedevo se andava a
        // capo e poi la accorciavo, e quel passaggio per due righe faceva saltare su e giù la pagina (sul TV
        // succedeva a ogni aggiornamento delle radio).
        int room = titleView.getWidth() - titleView.getPaddingLeft() - titleView.getPaddingRight();
        int k = i;
        android.text.SpannableString t = titleText(forms[k]);
        if (room > 0)
            while (k + 1 < forms.length && android.text.Layout.getDesiredWidth(t, titleView.getPaint()) > room)
                t = titleText(forms[++k]);
        if (!TextUtils.equals(titleView.getText(), t)) titleView.setText(t);
    }

    private android.text.SpannableString titleText(String count) {
        android.text.SpannableString t = new android.text.SpannableString("Radio Disco  ·  " + count);
        int a = "Radio Disco".length();
        t.setSpan(new android.text.style.RelativeSizeSpan(0.55f), a, t.length(), 0);
        t.setSpan(new android.text.style.ForegroundColorSpan(TEXT_DIM), a, t.length(), 0);
        return t;
    }

    /** Quando cambia lo spazio del titolo (compare o sparisce ■), riscrivo il conteggio nella forma che ci sta. */
    private void watchTitleWidth(TextView title) {
        title.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol) v.post(this::updateTitleCount);
        });
    }
    private int accent;
    private GridView grid;
    private TextView statusText, stopButton;
    private TextView muteButton, volText, settingsButton;
    private MusicFxView fx;
    private StrobeView strobe;
    private View topTabs; // riga dei comandi in alto a destra (solo su TV, null sui telefoni)
    private BaseAdapter adapter;
    private boolean fxShown;
    private LinearLayout fxRow;            // casse + barra degli effetti
    private SpeakerView speakerL, speakerR;
    private Bitmap bg;

    private final BroadcastReceiver volReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { updateVolume(); flashVolume(); }
    };

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("radio", MODE_PRIVATE);
        eq = new AudioEq(prefs);
        RadioOnline.tabs(this, TAB_KEYS.length); // radio di Radio Browser già scaricate (si aggiornano da sole)
        String tab = prefs.getString("radio_tab", "");
        if ("sardegna".equals(tab)) tab = "regioni"; // 2.00: la Sardegna ora è una regione del genere Regioni
        list = radioTabs()[0];
        for (int k = 0; k < TAB_KEYS.length; k++) if (TAB_KEYS[k].equals(tab)) list = radioTabs()[k];
        filesTab = "musica".equals(tab);
        favTab = "preferiti".equals(tab);
        if (favTab) list = RadioOnline.favorites();
        // Se sta suonando qualcosa, apro la scheda (e la cartella) dove si trova.
        String playing = player.currentFile();
        if (playing != null) {
            filesTab = true;
            openFolder = new java.io.File(playing).getParent();
            folderTracks = MusicFiles.tracksIn(FILES, openFolder);
        } else {
            for (Object[][] l : radioTabs()) if (find(l, player.station())) { list = l; filesTab = false; favTab = false; break; }
        }
        if (filesTab) list = filesView();
        int style = bgStyle();
        shownBg = style;
        shownSeed = prefs.getLong("bg_seed", 1);
        accent = Wallpapers.ACCENTS[style];
        applyPlayerPrefs();
        // Sul cellulare la pagina segue la rotazione (sul TV resta orizzontale come nel manifest).
        if (isPhone()) setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_USER);
        setContentView(buildUi());
        lastPortrait = getResources().getConfiguration().orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT;
        loadBackground(style, prefs.getLong("bg_seed", 1));
        ensureVisualizerPermission();
        registerReceiver(volReceiver, new IntentFilter("android.media.VOLUME_CHANGED_ACTION"));
        IntentFilter mf = new IntentFilter();
        mf.addAction(Intent.ACTION_MEDIA_MOUNTED);
        mf.addAction(Intent.ACTION_MEDIA_UNMOUNTED);
        mf.addAction(Intent.ACTION_MEDIA_REMOVED);
        mf.addAction(Intent.ACTION_MEDIA_EJECT);
        mf.addDataScheme("file");
        registerReceiver(mountReceiver, mf);
        // Il permesso per la musica lo chiedo solo se si apre la scheda (qui niente, se manca).
        if (filesTab && !player.hasPlaylist() && hasStoragePermission()) scanFiles();
        if (getIntent().getBooleanExtra("selftest", false)) new RadioSelfTest(radioTabs()).start();
        String only = getIntent().getStringExtra("selftesttabs"); // --es selftesttabs hardrock,metal (con am start -S)
        if (only != null) {
            java.util.List<Object[][]> sel = new java.util.ArrayList<>();
            for (String key : only.split(","))
                for (int k = 0; k < TAB_KEYS.length; k++) if (TAB_KEYS[k].equals(key.trim())) sel.add(radioTabs()[k]);
            new RadioSelfTest(sel.toArray(new Object[0][][])).start();
        }
        applyTestExtras(getIntent());
        if (!filesTab) loadGenre(getIntent().getBooleanExtra("onlinenow", false));
        // Aggiornamento generale automatico (tutti i generi), secondo il tempo scelto nelle impostazioni.
        RadioOnline.refreshAll(false, this::onlineUpdated, null);
        // Nuova versione dell'app su GitHub? (al massimo una volta al giorno)
        ui.postDelayed(() -> { if (!isDestroyed()) Updater.checkDaily(this, prefs); }, 8000);
    }

    /** Arrivate le radio online di un genere: se è quello aperto, aggiorno l'elenco senza spostare il cursore. */
    private void onlineUpdated(int g) {
        if (isDestroyed()) return;
        if (filesTab || genreIndex() != g) { updateTitleCount(); return; } // il totale di tutti i generi cambia

        boolean grew = list.length != radioTabs()[g].length;
        list = radioTabs()[g];
        adapter.notifyDataSetChanged();
        updateTitleCount();
        onRadioState();
        if (grew) RadioOnline.checkGenre(g, this::onlineUpdated); // controllo anche le radio appena arrivate
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (Updater.onStatus(this, intent)) return;
        applyTestExtras(intent);
    }

    /** Solo per le prove: --ei fx N mostra l'effetto N, --ez strobe true accende lo strobo (non vengono salvati). */
    private void applyTestExtras(Intent i) {
        int testFx = i.getIntExtra("fx", -1);
        if (testFx >= 0 && testFx < MusicFxView.NAMES.length) fx.setMode(testFx);
        if (i.hasExtra("strobe")) strobe.setStrobe(i.getBooleanExtra("strobe", false));
        if (i.getBooleanExtra("edittext", false)) editCustomText();
        String tabX = i.getStringExtra("tab"); // --es tab musica|nazionali|sardegna|latino|dance|pop
        if ("musica".equals(tabX)) { showFiles(); scanFiles(); }
        else if ("preferiti".equals(tabX)) showFavorites();
        else for (int k = 0; k < TAB_KEYS.length; k++) if (TAB_KEYS[k].equals(tabX)) showList(radioTabs()[k]);
        int pf = i.getIntExtra("playfile", -1); // --ei playfile N (brano N della chiavetta/SD)
        if (pf >= 0 && pf < FILES.length) {
            openFolder = (String) FILES[pf][5];
            folderTracks = MusicFiles.tracksIn(FILES, openFolder);
            showFiles();
            player.playList(folderTracks, java.util.Arrays.asList(folderTracks).indexOf(FILES[pf]));
        }
        int sk = i.getIntExtra("seek", -1); // --ei seek SECONDI
        if (sk >= 0) player.seekTo(sk * 1000);
        String play = i.getStringExtra("play"); // --es play "Nome radio"
        if (play != null) {
            for (Object[][] l : radioTabs())
                for (Object[] s : l) if (play.equals(s[0])) { player.play(s); return; }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Sfondo cambiato da Android Auto mentre la pagina era in pausa: la ridisegno con quello nuovo.
        if (shownBg >= 0 && (bgStyle() != shownBg || prefs.getLong("bg_seed", 1) != shownSeed)) { recreate(); return; }
        player.setListener(this);
        onRadioState();
        applyAppVolume(); // box TV: volume della radio salvato
        updateVolume();
        updateTitleCount();
        focusContent();
        ui.removeCallbacks(timeTick);
        ui.post(timeTick);
        // TV: richiedo il focus audio per la radio se non l'ho già
        if (!hasAudioFocus) requestFocus();
    }

    /** Fuoco sulla griglia; se è vuota (nessun brano) sulla scheda aperta, non sul primo pulsante. */
    private void focusContent() {
        if (list.length > 0) grid.requestFocus();
        else (filesTab ? tabFiles : tabGenre).requestFocus();
    }

    @Override
    protected void onPause() {
        ui.removeCallbacks(timeTick);
        player.setListener(null);
        analyzer.stop();
        fxShown = false;
        super.onPause();
    }

    /**
     * Cellulare con "Musica a schermo spento: no": bloccando il telefono (o andando alla Home) la radio si ferma.
     * Con "sì" continua (servizio in primo piano). Non la fermo se la sta usando Android Auto o se la pagina
     * si sta solo ricreando.
     */
    @Override
    protected void onStop() {
        super.onStop();
        if (isPhone() && !backgroundOn() && !RadioAutoService.inUse && !isChangingConfigurations()
                && player.state() != RadioPlayer.IDLE) {
            player.stop();
        }
    }

    @Override
    protected void onDestroy() {
        try { unregisterReceiver(volReceiver); } catch (RuntimeException ignored) { }
        try { unregisterReceiver(mountReceiver); } catch (RuntimeException ignored) { }
        if (bg != null) bg.recycle();
        // TV: abbandono il focus audio quando l'Activity viene distrutta
        if (!isPhone()) abandonFocus();
        // App chiusa (Indietro, Esci, tolta dalle app recenti): la musica si ferma subito.
        // Se invece Android ricrea solo la pagina (rotazione, cambio schermo) continua a suonare.
        if (isFinishing()) player.stop();
        eq.release();
        super.onDestroy();
    }

    /** Stesso sfondo scelto nel launcher. */
    private void loadBackground(final int style, final long seed) {
        Point size = new Point();
        getWindowManager().getDefaultDisplay().getRealSize(size);
        // TV: sempre orizzontale. Cellulare: nel verso in cui è tenuto (si ridisegna quando lo si ruota).
        final int w = isPhone() ? size.x : Math.max(size.x, size.y), h = isPhone() ? size.y : Math.min(size.x, size.y);
        final String custom = getFilesDir() + "/sfondo_personale.jpg";
        new Thread(() -> {
            Bitmap b;
            try {
                b = null;
                // Sfondo personale: lo ricompongo dalla foto originale alla misura (e nel verso) di adesso,
                // così resta sempre in proporzione anche girando il cellulare.
                java.io.File orig = new java.io.File(originalBgPath());
                if (style == Wallpapers.CUSTOM && orig.isFile()) {
                    Bitmap src = android.graphics.BitmapFactory.decodeFile(orig.getPath());
                    if (src != null) { b = Wallpapers.composeCustom(src, w, h, savedCrop()); src.recycle(); }
                }
                if (b == null) b = Wallpapers.render(style, w, h, seed, custom);
            } catch (Throwable t) { b = null; }
            final Bitmap res = b;
            ui.post(() -> {
                if (isDestroyed()) { if (res != null) res.recycle(); return; }
                if (res != null) {
                    bg = res;
                    getWindow().setBackgroundDrawable(new BitmapDrawable(getResources(), res));
                }
            });
        }, "radio-bg").start();
    }

    private boolean lastPortrait;

    @Override
    public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        // Cellulare ruotato: ridisegno lo sfondo per il nuovo verso.
        boolean portrait = c.orientation == android.content.res.Configuration.ORIENTATION_PORTRAIT;
        fitFxToOrientation();
        if (isPhone() && portrait != lastPortrait) {
            lastPortrait = portrait;
            Bitmap old = bg;
            loadBackground(bgStyle(), prefs.getLong("bg_seed", 1));
            if (old != null) ui.postDelayed(() -> { if (old != bg) old.recycle(); }, 3000);
        }
    }

    /**
     * Cellulare in orizzontale: lo schermo è basso e casse + effetti toglievano tutto lo spazio alle radio.
     * Lì li nascondo; in verticale (e sul TV) tornano.
     */
    private void fitFxToOrientation() {
        if (fxRow == null || grid == null) return;
        boolean land = isPhone() && getResources().getConfiguration().orientation
                == android.content.res.Configuration.ORIENTATION_LANDSCAPE;
        // Cellulare in orizzontale:
        //  - radio in onda: solo la radio che suona, le casse e gli effetti (a tutto schermo), niente stazioni;
        //  - nessuna radio: solo le stazioni (casse ed effetti non servono).
        // In verticale e sul TV: tutto come sempre.
        boolean playerOnly = land && fxShown;
        int fxVis = land && !fxShown ? View.GONE : View.VISIBLE;
        int gridVis = playerOnly ? View.GONE : View.VISIBLE;
        if (fxRow.getVisibility() != fxVis) fxRow.setVisibility(fxVis);
        if (grid.getVisibility() != gridVis) grid.setVisibility(gridVis);
        if (isPhone() && fxRow.getLayoutParams() instanceof LinearLayout.LayoutParams) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) fxRow.getLayoutParams();
            int h = playerOnly ? 0 : dp(96);
            float w = playerOnly ? 1f : 0f;
            if (lp.height != h || lp.weight != w) {
                lp.height = h;
                lp.weight = w;
                fxRow.setLayoutParams(lp);
            }
        }
    }

    /** Gli effetti "veri" hanno bisogno del permesso microfono (Android lo chiede per leggere l'audio). */
    private void ensureVisualizerPermission() {
        // Android chiede il permesso "microfono" solo per leggere l'audio della radio (il microfono non
        // viene usato). Se lo si nega, gli effetti usano l'animazione simulata.
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) return;
        if (prefs.getBoolean("asked_audio", false)) return; // chiesto una volta sola
        prefs.edit().putBoolean("asked_audio", true).apply();
        requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        boolean ok = res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED;
        if (code == 3) {
            // Immagini per lo sfondo personale.
            if (ok) pickPersonalImage();
            else android.widget.Toast.makeText(this, "Senza il permesso non posso leggere le immagini",
                    android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        if (code == 2) {
            // Memoria (chiavetta / micro SD): con il permesso cerco i brani.
            if (ok) scanFiles();
            else android.widget.Toast.makeText(this, "Senza il permesso non posso leggere la musica su chiavetta e SD",
                    android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        // Codice 1, audio: con il permesso appena concesso ricollego gli effetti alla musica.
        analyzer.stop();
        onRadioState();
    }

    // ---------------------------------------------------------------- UI

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        boolean small = getResources().getConfiguration().screenWidthDp < 900;
        root.setPadding(dp(small ? 16 : 48), dp(small ? 12 : 24), dp(small ? 16 : 48), 0);

        // Riga 1: titolo e stato, schede, Home.
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        titleView = title;
        watchTitleWidth(title);
        title.setText("Radio Disco");
        title.setTextColor(0xFFFFFFFF);
        textSize(title, 32);
        title.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        statusText = new TextView(this);
        textSize(statusText, 15);
        statusText.setSingleLine(true);
        // Se la scritta è più lunga dello spazio scorre (come un'insegna), invece di finire con "…".
        statusText.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        statusText.setMarqueeRepeatLimit(-1);
        statusText.setHorizontallyScrolling(true);
        statusText.setSelected(true);
        titles.addView(title);
        titles.addView(statusText);
        top.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        // Un'unica riga di comandi a sola icona, a destra del titolo:
        // Stop (solo mentre suona), ⏮ ⏭ (solo brani), Muto, Volume −, Volume +, livello del volume,
        // Effetto, Strobo, Generi, Chiavetta / SD, poi Esci.
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setGravity(Gravity.CENTER_VERTICAL);
        stopButton = iconButton("■", "Stop", v -> player.stop());
        ((LinearLayout.LayoutParams) stopButton.getLayoutParams()).leftMargin = 0;
        ((LinearLayout.LayoutParams) stopButton.getLayoutParams()).rightMargin = dp(10);
        tabs.addView(stopButton);
        prevButton = iconButton("⏮", "Brano precedente", v -> player.previous());
        ((LinearLayout.LayoutParams) prevButton.getLayoutParams()).leftMargin = 0;
        tabs.addView(prevButton);
        nextButton = iconButton("⏭", "Brano successivo", v -> player.next());
        ((LinearLayout.LayoutParams) nextButton.getLayoutParams()).rightMargin = dp(10);
        tabs.addView(nextButton);
        muteButton = iconButton("🔇", "Muto", v -> adjust(AudioManager.ADJUST_TOGGLE_MUTE));
        ((LinearLayout.LayoutParams) muteButton.getLayoutParams()).leftMargin = 0;
        tabs.addView(muteButton);
        tabs.addView(iconButton("🔉", "Volume meno", v -> adjust(AudioManager.ADJUST_LOWER)));
        tabs.addView(iconButton("🔊", "Volume più", v -> adjust(AudioManager.ADJUST_RAISE)));
        volText = new TextView(this);
        volText.setVisibility(View.INVISIBLE); // compare solo quando si cambia il volume
        volText.setTextColor(TEXT_DIM);
        textSize(volText, 14);
        volText.setPadding(dp(10), 0, dp(4), 0);
        // Larghezza fissa: è lo stacco (sempre uguale) tra i comandi del volume e gli altri pulsanti.
        volText.setGravity(Gravity.CENTER);
        volText.setSingleLine(true);
        tabs.addView(volText, new LinearLayout.LayoutParams(dp(110), ViewGroup.LayoutParams.WRAP_CONTENT));
        // Impostazioni: effetto, strobo, sfondo, dissolvenza, ordine casuale, fine cartella.
        settingsButton = iconButton("⚙", "Impostazioni", v -> openSettings()); // va in fondo, dopo la chiavetta
        // Equalizzatore (mixer): preset e cursori delle bande.
        eqButton = drawableButton(R.drawable.ic_mixer, "Equalizzatore", v -> openEqualizer());
        updateEqButton();
        tabGenre = iconButton("🎶", "Generi", v -> chooseGenre());
        tabs.addView(tabGenre);
        // Preferiti: le radio salvate tenendo premuto OK (o il dito) su una radio.
        tabFav = iconButton("⭐", "Preferiti", v -> showFavorites());
        tabs.addView(tabFav);
        // Ricerca: si scrive il nome della radio (tra quelle scaricate e su Radio Browser).
        tabSearch = iconButton("🔍", "Cerca una radio", v -> openSearch());
        tabs.addView(tabSearch);
        tabs.addView(eqButton); // equalizzatore dopo i preferiti
        // Spento: apre la chiavetta. Acceso (scheda già aperta): chiede se espellerla in sicurezza.
        tabFiles = drawableButton(R.drawable.ic_usb, "Chiavetta / SD", v -> {
            if (filesTab && FILES.length > 0) safeEject(); // con la lista vuota invece ricerco i brani
            else { showFiles(); scanFiles(); }
        });
        tabs.addView(tabFiles);
        tabs.addView(settingsButton);
        controlsRow = tabs;
        TextView exit = makeButton("✕  Esci", v -> { player.stop(); finish(); });
        exitButton = exit;
        if (small) {
            // Telefono: in alto titolo ed Esci, sotto i comandi in una riga che scorre di lato.
            top.addView(exit);
            root.addView(top);
            android.widget.HorizontalScrollView tabsScroll = new android.widget.HorizontalScrollView(this);
            tabsScroll.setHorizontalScrollBarEnabled(false);
            tabsScroll.setPadding(0, dp(8), 0, 0);
            tabsScroll.addView(tabs);
            root.addView(tabsScroll);
        } else {
            tabs.addView(exit);
            top.addView(tabs);
            topTabs = tabs;
            root.addView(top);
        }

        // Riga 3 (solo con un brano da chiavetta/SD): tempo trascorso, barra, durata.
        // Con il telecomando: freccia giù fino alla barra, poi ◀ ▶ spostano di 10 secondi.
        // Sopra: titolo del brano; sotto: tempo, barra, durata.
        // A sinistra la copertina (dal tag del brano, se c'è); a destra titolo e, sotto, tempo/barra/durata.
        timeRow = new LinearLayout(this);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        timeRow.setGravity(Gravity.CENTER_VERTICAL);
        timeRow.setPadding(0, dp(12), 0, 0);
        nowCover = new ImageView(this);
        nowCover.setScaleType(ImageView.ScaleType.CENTER_CROP);
        roundCorners(nowCover, dp(10));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(76), dp(76));
        clp.rightMargin = dp(16);
        timeRow.addView(nowCover, clp);
        nowCover.setVisibility(View.GONE);
        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        timeRow.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        trackTitle = new TextView(this);
        trackTitle.setTextColor(accent);
        textSize(trackTitle, 20);
        trackTitle.setSingleLine(true);
        trackTitle.setEllipsize(TextUtils.TruncateAt.MARQUEE); // se è lungo scorre
        trackTitle.setMarqueeRepeatLimit(-1);
        trackTitle.setSelected(true);
        // Nome della radio con il VU meter subito a destra.
        LinearLayout titleLine = new LinearLayout(this);
        titleLine.setOrientation(LinearLayout.HORIZONTAL);
        titleLine.setGravity(Gravity.CENTER_VERTICAL);
        trackTitle.setMaxWidth(dp(isPhone() ? 190 : 620));
        titleLine.addView(trackTitle, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        vu = new VuMeterView(this, analyzer);
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(dp(isPhone() ? 96 : 150), dp(isPhone() ? 18 : 22));
        vlp.leftMargin = dp(16);
        titleLine.addView(vu, vlp);
        info.addView(titleLine);
        barRow = new LinearLayout(this);
        barRow.setOrientation(LinearLayout.HORIZONTAL);
        barRow.setGravity(Gravity.CENTER_VERTICAL);
        info.addView(barRow);
        timeNow = new TextView(this);
        timeNow.setTextColor(0xFFFFFFFF);
        textSize(timeNow, 15);
        timeNow.setMinWidth(dp(56));
        barRow.addView(timeNow);
        seek = new android.widget.SeekBar(this);
        seek.setId(View.generateViewId());
        seek.setFocusable(true);
        seek.setKeyProgressIncrement(10); // 10 secondi per pressione
        seek.setPadding(dp(18), dp(10), dp(18), dp(10));
        seek.setProgressTintList(ColorStateList.valueOf(accent));
        seek.setThumbTintList(ColorStateList.valueOf(0xFFFFFFFF));
        seek.setProgressBackgroundTintList(ColorStateList.valueOf(0x55FFFFFF));
        StateListDrawable sb = new StateListDrawable();
        GradientDrawable sf = new GradientDrawable();
        sf.setColor((accent & 0x00FFFFFF) | 0x30000000);
        sf.setStroke(dp(2), accent);
        sf.setCornerRadius(dp(22));
        sb.addState(new int[]{android.R.attr.state_focused}, sf);
        sb.addState(new int[]{}, new android.graphics.drawable.ColorDrawable(0));
        seek.setBackground(sb);
        seek.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar b, int p, boolean fromUser) {
                if (!fromUser) return;
                seekTouched = System.currentTimeMillis();
                player.seekTo(p * 1000);
                timeNow.setText(clock(p * 1000));
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar b) { }
            @Override public void onStopTrackingTouch(android.widget.SeekBar b) { }
        });
        barRow.addView(seek, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        timeTotal = new TextView(this);
        timeTotal.setTextColor(TEXT_DIM);
        textSize(timeTotal, 15);
        timeTotal.setMinWidth(dp(56));
        timeTotal.setGravity(Gravity.END);
        barRow.addView(timeTotal);
        timeRow.setVisibility(View.GONE);
        root.addView(timeRow);

        grid = new GridView(this);
        grid.setNumColumns(GridView.AUTO_FIT);
        grid.setColumnWidth(dp(small ? 170 : 200));
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setHorizontalSpacing(dp(14));
        grid.setVerticalSpacing(dp(14));
        grid.setPadding(dp(6), dp(14), dp(6), dp(10));
        grid.setClipToPadding(false);
        grid.setSelector(focusRing());
        grid.setDrawSelectorOnTop(true);
        grid.setVerticalScrollBarEnabled(false);
        adapter = new StationAdapter();
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p, v, pos, id) -> {
            Object[] s = list[pos];
            String type = s.length > 3 ? (String) s[3] : null;
            if ("up".equals(type)) { closeFolder(); return; }
            if ("folder".equals(type)) {
                openFolder = (String) s[1];
                folderTracks = MusicFiles.tracksIn(FILES, openFolder);
                showFiles();
                return;
            }
            // Di nuovo OK sulla stazione (o sul brano) in onda = ferma.
            if (isOnAir(s) && player.state() != RadioPlayer.ERROR) player.stop();
            else {
                requestFocus();
                if ("file".equals(type)) player.playList(folderTracks, pos - 1); // pos 0 = "Tutte le cartelle"
                else player.play(s);
            }
            // Genere da cui è partita la radio: sfogliando gli altri, dopo 20 s senza scelte si torna qui.
            // Da dove è partita: genere (e regione), Preferiti o risultati di una ricerca.
            playGenre = filesTab ? -1 : genreIndex();
            playRegion = RadioOnline.selectedRegion();
            playFrom = filesTab ? "" : favTab ? "fav" : searchTab ? "search" : "g";
            playQuery = searchQuery;
            prefs.edit().putInt("play_genre", playGenre).putInt("play_region", playRegion)
                    .putString("play_from", playFrom).putString("play_query", playQuery).apply();
            cancelGenreReturn();
        });
        grid.setOnItemLongClickListener((p, v, pos, id) -> toggleFavorite(pos));
        grid.setOnFocusChangeListener((v, has) -> {
            grid.getSelector().setAlpha(has ? 255 : 0);
            // Telecomando: rientrando nella griglia il cursore va subito sulla radio in onda.
            // (post: GridView sceglie da sé il riquadro più vicino subito dopo questo ascoltatore)
            if (has && !isPhone()) grid.post(this::focusOnAir);
        });
        root.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        fx = new MusicFxView(this, analyzer);
        fx.setAccent(accent);
        fx.setCustomText(prefs.getString("radio_text", "RADIO DISCO"));
        fx.setMode(Math.max(0, Math.min(MusicFxView.NAMES.length - 1, prefs.getInt("radio_fx", MusicFxView.VU))));
        // In basso: cassa sinistra, barra degli effetti (più stretta), cassa destra.
        fxRow = new LinearLayout(this);
        fxRow.setOrientation(LinearLayout.HORIZONTAL);
        speakerL = new SpeakerView(this, analyzer);
        speakerR = new SpeakerView(this, analyzer);
        speakerL.setAccent(accent);
        speakerR.setAccent(accent);
        applySpeakerPrefs();
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(dp(112), ViewGroup.LayoutParams.MATCH_PARENT);
        slp.rightMargin = dp(24);
        fxRow.addView(speakerL, slp);
        fxRow.addView(fx, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        LinearLayout.LayoutParams srp = new LinearLayout.LayoutParams(dp(112), ViewGroup.LayoutParams.MATCH_PARENT);
        srp.leftMargin = dp(24);
        fxRow.addView(speakerR, srp);
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(150));
        flp.bottomMargin = dp(14);
        root.addView(fxRow, flp);
        fxRow.setTranslationY(dp(170)); // nascosto sotto il bordo finché la radio non suona

        // La palla dello strobo scende dietro la pagina (barra, caselle); luci e lampi stanno sopra a tutto.
        FrameLayout frame = new FrameLayout(this);
        StrobeView ball = new StrobeView(this, analyzer);
        ball.setPart(StrobeView.BALL_ONLY);
        ball.setStringHiddenBehind(controlsRow); // il filo esce da dietro la riga dei pulsanti
        frame.addView(ball, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        frame.addView(root, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        strobe = new StrobeView(this, analyzer);
        strobe.setPart(StrobeView.NO_BALL);
        strobe.setTwin(ball);
        strobe.setSensitivityPct(strobeSensPct());
        frame.addView(strobe, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        strobe.setStrobe(prefs.getBoolean("radio_strobe", false));

        if (isPhone()) frame = phoneLayout();
        updateTabs();
        updateFxLabels();
        return frame;
    }

    private TextView makeButton(String text, View.OnClickListener onClick) {
        TextView b = new TextView(this);
        b.setText(text);
        textSize(b, 14);
        b.setTextColor(new ColorStateList(new int[][]{{android.R.attr.state_focused}, {}},
                new int[]{0xFF0B1118, 0xFFFFFFFF}));
        if (isPhone()) {
            // Sul cellulare i pulsanti sono quasi pieni: sopra lo sfondo si leggono meglio.
            StateListDrawable s = new StateListDrawable();
            s.addState(new int[]{android.R.attr.state_pressed}, pill(0xFF4FC3F7));
            s.addState(new int[]{android.R.attr.state_focused}, pill(0xFFFFFFFF));
            s.addState(new int[]{}, pill(IDLE_PHONE));
            b.setBackground(s);
        } else {
            b.setBackgroundResource(R.drawable.btn_bg);
        }
        b.setPadding(dp(16), dp(8), dp(16), dp(8));
        b.setFocusable(true);
        b.setClickable(true);
        b.setOnClickListener(onClick);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(10);
        b.setLayoutParams(lp);
        return b;
    }

    /** Pulsante con la sola icona (il nome resta per l'accessibilità). */
    private TextView iconButton(String icon, String name, View.OnClickListener onClick) {
        TextView b = makeButton(icon, onClick);
        textSize(b, 17);
        b.setContentDescription(name);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(14), dp(6), dp(14), dp(6));
        b.setMinWidth(dp(56));
        return b;
    }

    /** Pulsante con un'icona disegnata (vettoriale), colorata come il testo degli altri pulsanti. */
    private TextView drawableButton(int res, String name, View.OnClickListener onClick) {
        TextView b = iconButton("", name, onClick);
        android.graphics.drawable.Drawable d = getDrawable(res).mutate();
        int s = dp(22);
        d.setBounds(0, 0, s, s);
        b.setCompoundDrawables(d, null, null, null);
        b.setCompoundDrawableTintList(b.getTextColors());
        b.setMinWidth(0);
        b.setPadding(dp(17), dp(6), dp(17), dp(6));
        return b;
    }

    private StateListDrawable focusRing() {
        StateListDrawable s = new StateListDrawable();
        GradientDrawable g = new GradientDrawable();
        g.setColor((accent & 0x00FFFFFF) | 0x30000000);
        g.setStroke(dp(3), accent);
        g.setCornerRadius(dp(12));
        s.addState(new int[]{}, g);
        return s;
    }

    /** Pulsante "acceso": sfondo del colore di evidenziazione (bianco quando è selezionato). */
    private void setActive(TextView b, boolean active) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, pill(0xFFFFFFFF));
        boolean phone = isPhone();
        if (phone) s.addState(new int[]{android.R.attr.state_pressed}, pill(0xFF4FC3F7));
        s.addState(new int[]{}, pill(active ? (accent & 0x00FFFFFF) | (phone ? 0xEE000000 : 0x88000000)
                : phone ? IDLE_PHONE : 0x26FFFFFF));
        b.setBackground(s);
    }

    /** Fondo dei pulsanti sul cellulare: grigio-blu scuro quasi pieno. */
    private static final int IDLE_PHONE = 0xE6323E4C;

    private GradientDrawable pill(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(22));
        if (color == IDLE_PHONE) g.setStroke(Math.max(1, dp(1)), 0x33FFFFFF);
        return g;
    }

    // ---------------------------------------------------------------- schede

    private static boolean find(Object[][] l, String name) {
        if (name == null) return false;
        for (Object[] s : l) if (name.equals(s[0])) return true;
        return false;
    }

    private void showList(Object[][] l) {
        list = l;
        filesTab = false;
        favTab = false;
        searchTab = false;
        String key = "nazionali";
        for (int k = 0; k < TAB_KEYS.length; k++) if (radioTabs()[k] == l) key = TAB_KEYS[k];
        prefs.edit().putString("radio_tab", key).apply();
        refreshList();
        loadGenre(false);
    }

    /** Scarica (se serve) le radio del genere aperto da Radio Browser e controlla quali non vanno. */
    private void loadGenre(boolean force) {
        int g = genreIndex();
        if (g < 0) return;
        if (list.length == 0)
            android.widget.Toast.makeText(this, "Scarico le radio " + genreLabel(g) + " da Radio Browser…",
                    android.widget.Toast.LENGTH_SHORT).show();
        RadioOnline.refresh(g, force, this::onlineUpdated);
        RadioOnline.checkGenre(g, this::onlineUpdated);
    }

    /** Scheda Chiavetta / SD: elenco delle cartelle, oppure i brani della cartella aperta. */
    /** Scheda Preferiti: le radio salvate (gli indirizzi si aggiornano da Radio Browser). */
    private void showFavorites() {
        favTab = true;
        searchTab = false;
        filesTab = false;
        list = RadioOnline.favorites();
        prefs.edit().putString("radio_tab", "preferiti").apply();
        refreshList();
        if (list.length == 0)
            android.widget.Toast.makeText(this, "Nessun preferito: tieni premuto OK su una radio per aggiungerla ⭐",
                    android.widget.Toast.LENGTH_LONG).show();
        RadioOnline.refreshFavorites(() -> {
            if (favTab && !isDestroyed()) { list = RadioOnline.favorites(); adapter.notifyDataSetChanged(); }
        });
        armGenreReturn();
    }

    /** Finestra di ricerca: si scrive il nome (o parte del nome) della radio. */
    private void openSearch() {
        final android.widget.EditText in = new android.widget.EditText(this);
        in.setSingleLine(true);
        in.setHint("Nome della radio (es. Deejay, 105, Kiss…)");
        in.setText(searchQuery);
        in.setSelectAllOnFocus(true);
        in.setTextColor(0xFFFFFFFF);
        in.setHintTextColor(TEXT_DIM);
        textSize(in, 18);
        in.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(24), dp(8), dp(24), 0);
        box.addView(in, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final android.app.AlertDialog d = new android.app.AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setCustomTitle(smallTitle("🔍  Cerca una radio"))
                .setView(box)
                .setPositiveButton("Cerca", (dlg, w) -> showSearch(in.getText().toString()))
                .setNegativeButton("Annulla", null)
                .create();
        in.setOnEditorActionListener((v, action, e) -> {
            if (action == android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
                    || (e != null && e.getKeyCode() == android.view.KeyEvent.KEYCODE_ENTER && e.getAction() == android.view.KeyEvent.ACTION_DOWN)) {
                d.dismiss();
                showSearch(in.getText().toString());
                return true;
            }
            return false;
        });
        if (d.getWindow() != null) d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        d.show();
        styleChoiceDialog(d, 0, 560);
        in.requestFocus();
    }

    /** Risultati: subito quelli tra le radio già scaricate, poi si aggiungono quelli di Radio Browser. */
    private void showSearch(String q) {
        q = q.trim();
        if (q.isEmpty()) return;
        searchQuery = q;
        searchTab = true;
        favTab = false;
        filesTab = false;
        final String asked = q;
        RadioOnline.search(q, (query, rows, online) -> {
            if (isDestroyed() || !searchTab || !asked.equals(searchQuery)) return;
            list = rows;
            if (!online) {
                refreshList();
                android.widget.Toast.makeText(this, "Cerco “" + asked + "” anche su Radio Browser…",
                        android.widget.Toast.LENGTH_SHORT).show();
            } else {
                adapter.notifyDataSetChanged();
                updateTitleCount();
                onRadioState();
                if (rows.length == 0) android.widget.Toast.makeText(this, "Nessuna radio trovata per “" + asked + "”",
                        android.widget.Toast.LENGTH_LONG).show();
                else if (!grid.hasFocus()) grid.requestFocus();
            }
        });
        armGenreReturn();
    }

    /** Tieni premuto su una radio: la aggiunge ai preferiti (o la toglie, se c'è già). */
    private boolean toggleFavorite(int pos) {
        if (pos < 0 || pos >= list.length) return false;
        Object[] s = list[pos];
        if (s.length > 3 && ("file".equals(s[3]) || "folder".equals(s[3]) || "up".equals(s[3]))) return false;
        boolean on = RadioOnline.toggleFavorite(s);
        android.widget.Toast.makeText(this, (on ? "⭐ Aggiunta ai preferiti: " : "Tolta dai preferiti: ") + s[0],
                android.widget.Toast.LENGTH_SHORT).show();
        if (favTab) list = RadioOnline.favorites();
        adapter.notifyDataSetChanged();
        updateTitleCount();
        return true;
    }

    private void showFiles() {
        favTab = false;
        searchTab = false;
        filesTab = true;
        list = filesView();
        prefs.edit().putString("radio_tab", "musica").apply();
        refreshList();
        // Nella cartella con il brano in onda, mi posiziono su di lui.
        String cur = player.currentFile();
        if (cur != null) for (int k = 0; k < list.length; k++) if (cur.equals(list[k][1])) { grid.setSelection(k); break; }
        armGenreReturn(); // chiavetta aperta mentre suona una radio: fra 10 s si torna alla radio
    }

    private void refreshList() {
        updateTabs();
        updateTitleCount();
        adapter.notifyDataSetChanged();
        grid.setSelection(0);
        onRadioState();
        if (list.length == 0 && grid.hasFocus()) focusContent(); // griglia vuota: non lascio il fuoco nel nulla
    }

    private static Object[][] filesView() {
        if (openFolder == null) return FOLDERS;
        Object[][] v = new Object[folderTracks.length + 1][];
        v[0] = UP;
        System.arraycopy(folderTracks, 0, v, 1, folderTracks.length);
        return v;
    }

    private void closeFolder() {
        String was = openFolder;
        openFolder = null;
        showFiles();
        // Torno con il cursore sulla cartella da cui sono uscito.
        for (int k = 0; k < list.length; k++) if (list[k][1].equals(was)) { grid.setSelection(k); break; }
    }

    @Override
    public void onBackPressed() {
        // Telecomando: con il cursore sulle radio, Indietro salta subito ai pulsanti in alto
        // (con tante radio non serve scorrerle tutte). Un secondo Indietro, dai pulsanti, chiude come prima.
        if (!isPhone() && grid != null && grid.hasFocus() && !(filesTab && openFolder != null)) { jumpToTop(); return; }
        // Indietro dentro una cartella = torna all'elenco delle cartelle.
        if (filesTab && openFolder != null) closeFolder();
        // Musica a schermo spento: Indietro mette l'app da parte e la radio continua (Esci la ferma).
        else if (backgroundOn() && player.state() != RadioPlayer.IDLE) moveTaskToBack(true);
        else super.onBackPressed();
    }

    /** Cursore sul pulsante della scheda aperta nella barra in alto (Generi, Preferiti, Cerca o Chiavetta). */
    private void jumpToTop() {
        View target = filesTab ? tabFiles : favTab ? tabFav : searchTab ? tabSearch : tabGenre;
        if (target != null) target.requestFocus();
    }

    /** Posizione nella griglia della radio (o brano) in onda, -1 se non è in questa pagina. */
    private int onAirPosition() {
        if (list == null || player.state() == RadioPlayer.IDLE) return -1;
        for (int k = 0; k < list.length; k++) if (isOnAir(list[k])) return k;
        return -1;
    }

    /** Cursore sulla radio in onda (se è nella pagina aperta). */
    private void focusOnAir() {
        int pos = onAirPosition();
        if (grid == null || pos < 0) return;
        if (!grid.hasFocus()) grid.requestFocus();
        if (grid.getSelectedItemPosition() != pos) grid.setSelection(pos);
    }

    private void updateTabs() {
        int g = filesTab ? -1 : genreIndex();
        setActive(tabGenre, g >= 0);
        tabGenre.setContentDescription("Generi" + (g >= 0 ? ": " + genreLabel(g) : ""));
        setActive(tabFiles, filesTab);
        setActive(tabFav, favTab);
        setActive(tabSearch, searchTab);
        // Cellulare: il pulsante dei generi mostra il nome del genere aperto.
    }

    /** Genere mostrato ora (0 = Nazionali …), oppure -1 se è aperta la scheda dei brani. */
    private int genreIndex() {
        Object[][][] tabs = radioTabs();
        if (filesTab || favTab || searchTab) return -1;
        for (int k = 0; k < tabs.length; k++) if (list == tabs[k]) return lastGenre = k;
        // L'elenco è stato appena riscaricato da Radio Browser: è ancora il genere di prima.
        return lastGenre;
    }

    // ------------------------------------------- ritorno al genere della radio in onda

    private int playGenre = -1;          // genere da cui è stata scelta la radio in onda (-1 = nessuno)
    private int playRegion = -1;         // e, se era Regioni, quale regione
    private String playFrom;             // "g" genere, "fav" Preferiti, "search" ricerca, "" chiavetta; null = non letto
    private String playQuery = "";       // la ricerca da cui è partita
    private boolean genreReturnArmed;    // conto alla rovescia attivo
    /** Dopo quanto (senza toccare niente) si torna alla radio in onda. */
    private static final long GENRE_RETURN_MS = 10000;
    /** Finestra aperta ora (Generi, Impostazioni, Equalizzatore, Cerca…): al ritorno la chiudo. */
    private android.app.Dialog openDialog;
    /** Il manuale non si chiude da solo: si sta leggendo. */
    private android.app.Dialog manualDialog;

    /** True se si sta già guardando il genere (e la regione) da cui è partita la radio in onda. */
    private boolean atPlayGenre(int g) {
        return g == playGenre && (g != RadioOnline.REGION_GENRE || playRegion < 0
                || playRegion == RadioOnline.selectedRegion());
    }

    /** True se la pagina aperta è quella da cui è partita la radio in onda. */
    private boolean atPlayOrigin() {
        if (playFrom == null || playFrom.isEmpty()) return true;
        if ("fav".equals(playFrom)) return favTab;
        if ("search".equals(playFrom)) return searchTab && TextUtils.equals(searchQuery, playQuery);
        return !favTab && !searchTab && !filesTab && atPlayGenre(genreIndex());
    }

    /** Una finestra dei pulsanti in alto è aperta (non il manuale)? */
    private boolean popupOpen() {
        return openDialog != null && openDialog.isShowing() && openDialog != manualDialog;
    }

    private final Runnable genreReturn = () -> {
        genreReturnArmed = false;
        if (player.state() == RadioPlayer.IDLE || player.currentFile() != null) return;
        // Chiudo la finestra lasciata aperta e torno alla pagina della radio in onda.
        if (popupOpen()) try { openDialog.dismiss(); } catch (RuntimeException ignored) { }
        if (!atPlayOrigin()) {
            if ("fav".equals(playFrom)) showFavorites();
            else if ("search".equals(playFrom)) showSearch(playQuery);
            else if (playGenre >= 0 && playGenre < radioTabs().length) {
                if (playGenre == RadioOnline.REGION_GENRE && playRegion >= 0) RadioOnline.selectRegion(playRegion);
                showList(radioTabs()[playGenre]);
            }
        }
        if (!isPhone()) focusOnAir();
        else { int p = onAirPosition(); if (p >= 0) grid.setSelection(p); }
    };

    /**
     * Mentre suona una radio, qualunque pulsante in alto (Generi, Preferiti, Cerca, Equalizzatore, Chiavetta,
     * Impostazioni…): se per 10 s non si tocca niente, si chiude la finestra e si torna alla radio in onda.
     */
    private void armGenreReturn() {
        if (grid == null) return;
        grid.removeCallbacks(genreReturn);
        genreReturnArmed = false;
        if (playFrom == null) {
            playGenre = prefs.getInt("play_genre", -1);
            playRegion = prefs.getInt("play_region", -1);
            playFrom = prefs.getString("play_from", playGenre >= 0 ? "g" : "");
            playQuery = prefs.getString("play_query", "");
        }
        if (player.state() == RadioPlayer.IDLE || player.currentFile() != null) return;
        if (atPlayOrigin() && !popupOpen()) return;
        genreReturnArmed = true;
        grid.postDelayed(genreReturn, GENRE_RETURN_MS);
    }

    private void cancelGenreReturn() {
        if (grid != null) grid.removeCallbacks(genreReturn);
        genreReturnArmed = false;
    }

    /** Ogni tasto o tocco mentre si sfoglia fa ripartire i 20 secondi. */
    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        if (genreReturnArmed && e.getAction() == android.view.MotionEvent.ACTION_DOWN) armGenreReturn();
        return super.dispatchTouchEvent(e);
    }

    /** Elenco dei generi: scegliendone uno si aprono le sue radio. */
    private void chooseGenre() {
        // Generi in ordine alfabetico (gli indici interni restano quelli di GENRE_NAMES).
        final int[] order = genreOrder();
        String[] names = new String[order.length];
        int cur = -1, open = genreIndex();
        for (int k = 0; k < order.length; k++) {
            // Ogni genere con la sua icona (le stesse dei riquadri di Android Auto).
            names[k] = LogoProvider.GENRE_ICONS[order[k]] + "  " + GENRE_NAMES[order[k]];
            if (order[k] == open) cur = k;
        }
        android.app.AlertDialog d = new android.app.AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setCustomTitle(smallTitle("Generi"))
                .setSingleChoiceItems(compactChoices(names, TOP_GENRES), cur, (dlg, pos) -> {
                    int which = order[pos];
                    dlg.dismiss();
                    // Regioni: prima si sceglie la regione.
                    if (which == RadioOnline.REGION_GENRE) { ui.postDelayed(this::chooseRegion, 300); return; }
                    showList(radioTabs()[which]);
                    grid.requestFocus();
                    armGenreReturn();
                })
                .setNegativeButton("Chiudi", null)
                .create();
        d.show();
        styleChoiceDialog(d, GENRE_NAMES.length, 290, true);
    }

    /** Generi sempre in cima ed evidenziati: 0 = Nazionali, 1 = Regioni. */
    static final int TOP_GENRES = 2;

    /** Indici dei generi messi in ordine alfabetico per nome (anche per Android Auto). */
    static int[] genreOrder() {
        final java.text.Collator c = java.text.Collator.getInstance(java.util.Locale.ITALIAN);
        c.setStrength(java.text.Collator.PRIMARY);
        Integer[] o = new Integer[GENRE_NAMES.length];
        for (int k = 0; k < o.length; k++) o[k] = k;
        // In cima, sempre: Nazionali e Regioni (TOP_GENRES); poi gli altri in ordine alfabetico, con i numeri
        // a 4 cifre nel confronto: "Anni 60 e 70" < "Anni 80" < "Anni 90" < "Anni 2000".
        java.util.Arrays.sort(o, (a, b) -> a < TOP_GENRES || b < TOP_GENRES ? Integer.compare(a, b)
                : c.compare(numKey(GENRE_NAMES[a]), numKey(GENRE_NAMES[b])));
        int[] out = new int[o.length];
        for (int k = 0; k < o.length; k++) out[k] = o[k];
        return out;
    }

    private static String numKey(String s) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\d+").matcher(s);
        StringBuffer b = new StringBuffer();
        while (m.find()) m.appendReplacement(b, String.format(java.util.Locale.ROOT, "%04d", Integer.parseInt(m.group())));
        m.appendTail(b);
        return b.toString();
    }

    /** Nome del genere da mostrare: per Regioni anche la regione (es. "Regioni · Sardegna"). */
    String genreLabel(int g) {
        if (g == RadioOnline.REGION_GENRE) return "Regioni · " + RadioOnline.REGION_NAMES[RadioOnline.selectedRegion()];
        return g >= 0 && g < GENRE_NAMES.length ? GENRE_NAMES[g] : "";
    }

    /** Elenco delle 20 regioni con quante radio ha ognuna; scegliendone una si aprono le sue radio. */
    private void chooseRegion() {
        if (isDestroyed()) return;
        int[] n = RadioOnline.regionCounts();
        int total = 0;
        for (int x : n) total += x;
        if (total == 0) {
            // Prima volta: scarico tutte le radio italiane e poi mostro le regioni.
            android.widget.Toast.makeText(this, "Scarico le radio delle regioni da Radio Browser…",
                    android.widget.Toast.LENGTH_LONG).show();
            RadioOnline.refresh(RadioOnline.REGION_GENRE, true, g -> {
                onlineUpdated(g);
                int got = 0;
                for (int x : RadioOnline.regionCounts()) got += x;
                if (got > 0 && !isDestroyed()) chooseRegion(); // solo se sono arrivate (niente giri a vuoto)
            });
            return;
        }
        String[] items = new String[n.length];
        final int[] icons = new int[n.length];
        for (int r = 0; r < n.length; r++) {
            icons[r] = RadioOnline.regionIconRes(r); // icona disegnata (Sardegna: Mamuthones) o emoji nel testo
            items[r] = (icons[r] != 0 ? "" : RadioOnline.REGION_ICONS[r] + "  ") + RadioOnline.REGION_NAMES[r] + "  (" + n[r] + ")";
        }
        int cur = genreIndex() == RadioOnline.REGION_GENRE ? RadioOnline.selectedRegion() : -1;
        android.app.AlertDialog d = new android.app.AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setCustomTitle(smallTitle("Regioni"))
                .setSingleChoiceItems(compactChoices(items, 0, icons), cur, (dlg, which) -> {
                    dlg.dismiss();
                    RadioOnline.selectRegion(which);
                    showList(radioTabs()[RadioOnline.REGION_GENRE]);
                    grid.requestFocus();
                    armGenreReturn();
                })
                .setNegativeButton("Chiudi", null)
                .create();
        d.show();
        styleChoiceDialog(d, items.length, 310, true);
    }

    /** Voci di un elenco a scelta più basse e con il testo in scala con lo schermo. */
    private android.widget.ListAdapter compactChoices(String[] items) { return compactChoices(items, 0); }

    /** Colore a metà strada tra c e il bianco (leggibile sul fondo scuro delle finestre). */
    private static int lighten(int c) {
        int r = (((c >> 16) & 0xFF) + 255) / 2, g = (((c >> 8) & 0xFF) + 255) / 2, b = ((c & 0xFF) + 255) / 2;
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /** top = quante voci in cima sono evidenziate (in grassetto, colore di evidenziazione e fondo leggero). */
    private android.widget.ListAdapter compactChoices(String[] items, final int top) { return compactChoices(items, top, null); }

    /** icons[pos] = icona disegnata da mettere prima del testo (0 = nessuna, l'emoji è già nel testo). */
    private android.widget.ListAdapter compactChoices(String[] items, final int top, final int[] icons) {
        return new android.widget.ArrayAdapter<String>(this, android.R.layout.simple_list_item_single_choice, items) {
            @Override public View getView(int pos, View convert, ViewGroup parent) {
                TextView v = (TextView) super.getView(pos, convert, parent);
                int res = icons != null && pos < icons.length ? icons[pos] : 0;
                android.graphics.drawable.Drawable ic = null;
                if (res != 0) {
                    ic = getDrawable(res);
                    // Grande come un'emoji del testo a fianco.
                    int s = (int) (v.getTextSize() * 1.25f);
                    ic.setBounds(0, 0, s, s);
                }
                v.setCompoundDrawablesRelative(ic, null, null, null);
                v.setCompoundDrawablePadding(dp(8));
                boolean hi = pos < top;
                v.setTypeface(null, hi ? Typeface.BOLD : Typeface.NORMAL);
                v.setTextColor(hi ? lighten(accent) : 0xFFFFFFFF);
                v.setBackgroundColor(hi ? (accent & 0x00FFFFFF) | 0x33000000 : 0);
                textSize(v, 15);
                v.setMinHeight(0);
                v.setMinimumHeight(0);
                // L'altezza della voce è fissata dal layout di sistema (48dp): la abbasso.
                ViewGroup.LayoutParams lp = v.getLayoutParams();
                if (lp == null) lp = new android.widget.AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(38));
                lp.height = dp(38);
                v.setLayoutParams(lp);
                v.setPadding(dp(18), 0, dp(12), 0);
                return v;
            }
        };
    }

    /** Finestra stretta in alto a destra, un po' trasparente, alta al massimo l'85% dello schermo. */
    private void styleChoiceDialog(android.app.AlertDialog d, int items, int widthDp) {
        styleChoiceDialog(d, items, widthDp, true); // tutti i popup al centro, con la grafica dell'equalizzatore
    }

    /** center = finestra al centro dello schermo anche sul TV (Generi e Regioni). */
    private void styleChoiceDialog(android.app.AlertDialog d, int items, int widthDp, boolean center) {
        android.view.Window win = d.getWindow();
        if (win == null) return;
        int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.85f);
        int need = dp(38) * items + dp(150); // voci + titolo + pulsante Chiudi
        int maxW = getResources().getDisplayMetrics().widthPixels - dp(24); // sul cellulare non esce dallo schermo
        win.setLayout(Math.min(dp(widthDp), maxW), need > maxH ? maxH : ViewGroup.LayoutParams.WRAP_CONTENT);
        win.setGravity(isPhone() || center ? Gravity.CENTER : Gravity.TOP | Gravity.END);
        // Pulsante "Chiudi" in proporzione con le voci (quello di sistema è enorme sui TV).
        android.widget.Button close = d.getButton(android.content.DialogInterface.BUTTON_NEGATIVE);
        if (close != null) {
            textSize(close, 14);
            close.setMinHeight(0);
            close.setMinimumHeight(0);
            close.setMinWidth(0);
            close.setMinimumWidth(0);
            close.setPadding(dp(18), dp(6), dp(18), dp(6));
        }
        android.view.WindowManager.LayoutParams lp = win.getAttributes();
        lp.alpha = isPhone() ? 0.97f : 0.88f; // sul TV si intravede la pagina sotto; sul telefono quasi pieno, si legge meglio
        lp.dimAmount = 0.25f; // sfondo appena scurito
        if (center) {
            // Stessa grafica del popup dell'equalizzatore: fondo sfumato, angoli tondi, bordo del colore scelto.
            win.setBackgroundDrawable(popupBackground());
            lp.alpha = 1f;
            lp.dimAmount = 0.5f;
        }
        win.setAttributes(lp);
        // Ritorno alla radio in onda: la finestra conta come "pulsante in alto"; tasti e tocchi dentro la finestra
        // fanno ripartire i 10 secondi.
        openDialog = d;
        if (!(win.getCallback() instanceof InputWatcher))
            win.setCallback(new InputWatcher(win.getCallback(), () -> { if (genreReturnArmed) armGenreReturn(); }));
        armGenreReturn();
    }

    /** Indirizzo del manuale d'uso su GitHub. */
    static final String MANUAL_URL = "https://github.com/nervino666/RadioDisco/blob/main/MANUALE.md";

    /**
     * Manuale d'uso dentro l'app (pagina GitHub in una finestra grande): funziona anche sui box TV senza
     * browser. Col telecomando ▲ ▼ scorrono la pagina; Indietro chiude.
     */
    private void openManual() {
        final android.webkit.WebView web;
        try { web = new android.webkit.WebView(this); }
        catch (Throwable t) { // WebView mancante o disattivata sul dispositivo: provo il browser
            try { startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(MANUAL_URL))); }
            catch (Exception e) {
                android.widget.Toast.makeText(this, "Manuale: " + MANUAL_URL, android.widget.Toast.LENGTH_LONG).show();
            }
            return;
        }
        web.setBackgroundColor(0xFF11161C); // stesso colore della pagina, niente lampo bianco
        web.getSettings().setTextZoom(100); // le dimensioni le decide la pagina (impaginata per questa finestra)
        web.setWebViewClient(new android.webkit.WebViewClient()); // i link restano nella finestra
        // Manuale impaginato per l'app (res/raw/manuale.html, fatto da MANUALE.md): si legge anche senza
        // internet; solo le schermate arrivano da GitHub.
        String html;
        try (java.io.InputStream in = getResources().openRawResource(R.raw.manuale)) {
            java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            html = b.toString("UTF-8");
        } catch (Exception e) {
            html = null;
        }
        if (html != null) web.loadDataWithBaseURL(MANUAL_URL, html, "text/html", "UTF-8", null);
        else web.loadUrl(MANUAL_URL);
        android.app.AlertDialog d = new android.app.AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setCustomTitle(smallTitle("📖  Manuale d'uso"))
                .setView(web)
                .setNegativeButton("Chiudi", null)
                .create();
        d.setOnKeyListener((dlg, code, e) -> {
            // Indietro: prima torna alla pagina precedente del manuale, poi chiude.
            if (code == android.view.KeyEvent.KEYCODE_BACK && e.getAction() == android.view.KeyEvent.ACTION_UP && web.canGoBack()) {
                web.goBack();
                return true;
            }
            return false;
        });
        d.setOnDismissListener(x -> web.destroy());
        d.show();
        manualDialog = d; // il manuale non si chiude da solo
        styleChoiceDialog(d, 0, 900);
        if (d.getWindow() != null) {
            android.util.DisplayMetrics m = getResources().getDisplayMetrics();
            d.getWindow().setLayout((int) (m.widthPixels * (isPhone() ? 0.96f : 0.8f)), (int) (m.heightPixels * 0.9f));
        }
        web.requestFocus();
    }

    /** Fondo dei popup (equalizzatore, Generi, Regioni): sfumato, semitrasparente, con bordo sottile colorato. */
    private GradientDrawable popupBackground() {
        GradientDrawable fondo = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xEE1C232B, 0xCC151A20, 0x99101418});
        fondo.setCornerRadius(dp(16));
        fondo.setStroke(Math.max(1, dp(1)), (accent & 0x00FFFFFF) | 0x55000000);
        return fondo;
    }

    // ---------------------------------------------------------------- copertine

    private static void roundCorners(View v, final int radius) {
        v.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View view, android.graphics.Outline o) {
                o.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
            }
        });
        v.setClipToOutline(true);
    }

    /** Copertina del brano in onda accanto al titolo (nascosta se il brano non ne ha). */
    private void showNowCover(final String path) {
        if (path == null || path.equals(coverFor)) return;
        coverFor = path;
        nowCover.setVisibility(View.GONE);
        CoverCache.load(path, (p, b) -> {
            if (!p.equals(coverFor) || isDestroyed()) return;
            if (b != null) {
                nowCover.setScaleType(ImageView.ScaleType.CENTER_CROP);
                nowCover.setImageBitmap(b);
            }
            nowCover.setVisibility(b != null ? View.VISIBLE : View.GONE);
        });
    }

    /** Logo della stazione in onda nella riga sotto i comandi. */
    private void showStationLogo(String station) {
        String key = "radio:" + station;
        if (key.equals(coverFor)) return;
        coverFor = key;
        java.util.List<Object[][]> where = new java.util.ArrayList<>(java.util.Arrays.asList(radioTabs()));
        where.add(RadioOnline.favorites());
        for (Object[][] l : where) for (Object[] s : l) if (station.equals(s[0])) {
            nowCover.setScaleType(ImageView.ScaleType.FIT_CENTER); // il logo intero, non ritagliato
            nowCover.setImageResource((Integer) s[2]);
            if (RadioOnline.isOnline(s)) {
                Bitmap b = RadioOnline.logo((String) s[4]);
                if (b != null) nowCover.setImageBitmap(b);
                else RadioOnline.loadLogo(this, (String) s[4], (u, bm) -> { if (key.equals(coverFor)) nowCover.setImageBitmap(bm); });
            }
            nowCover.setVisibility(View.VISIBLE);
            return;
        }
        nowCover.setVisibility(View.GONE);
    }

    /** True se questa voce (radio, brano o cartella del brano) è quella in onda. */
    private boolean isOnAir(Object[] s) {
        if (player.state() == RadioPlayer.IDLE) return false;
        String type = s.length > 3 ? (String) s[3] : null;
        String cur = player.currentFile();
        if ("file".equals(type)) return s[1].equals(cur);
        if ("folder".equals(type)) return cur != null && s[1].equals(new java.io.File(cur).getParent());
        if ("up".equals(type)) return false;
        return cur == null && s[0].equals(player.station());
    }

    // ---------------------------------------------------------------- tempo del brano

    private static String clock(int ms) {
        int t = Math.max(0, ms / 1000);
        return t >= 3600 ? String.format(java.util.Locale.ROOT, "%d:%02d:%02d", t / 3600, t / 60 % 60, t % 60)
                : String.format(java.util.Locale.ROOT, "%d:%02d", t / 60, t % 60);
    }

    private void updateTime() {
        int d = player.durationMs();
        int st = player.state();
        boolean file = d > 0;
        // Con una radio in onda la riga mostra logo e nome della stazione, senza la barra del tempo.
        boolean radio = !file && player.currentFile() == null && player.station() != null
                && (st == RadioPlayer.PLAYING || st == RadioPlayer.CONNECTING);
        boolean show = file || radio;
        if (show != (timeRow.getVisibility() == View.VISIBLE)) timeRow.setVisibility(show ? View.VISIBLE : View.GONE);
        if (file != (barRow.getVisibility() == View.VISIBLE)) {
            if (!file && seek.hasFocus()) focusContent();
            barRow.setVisibility(file ? View.VISIBLE : View.GONE);
            // Con il telecomando: dall'elenco "su" e dai pulsanti "giù" portano sempre alla barra.
            int target = file ? seek.getId() : View.NO_ID;
            grid.setNextFocusUpId(target);
            for (int k = 0; k < controlsRow.getChildCount(); k++) controlsRow.getChildAt(k).setNextFocusDownId(target);
        }
        if (!file) return;
        int p = player.positionMs();
        timeTotal.setText(clock(d));
        // Subito dopo uno spostamento lascio la barra dove l'ha messa il telecomando.
        if (System.currentTimeMillis() - seekTouched < 1200) return;
        timeNow.setText(clock(p));
        if (seek.getMax() != d / 1000) {
            seek.setMax(d / 1000);
            seek.setKeyProgressIncrement(10); // setMax lo ricalcola (1/20 del brano): rimetto 10 secondi
        }
        seek.setProgress(p / 1000);
    }

    /** Tasti multimediali del telecomando: avanti/indietro veloce di 10 s, brano successivo/precedente. */
    @Override
    public boolean dispatchKeyEvent(android.view.KeyEvent e) {
        // Tasti del volume: li gestisco io, così compare solo "Vol xx%" e non la barra di Android.
        int k = e.getKeyCode();
        if (genreReturnArmed && e.getAction() == android.view.KeyEvent.ACTION_DOWN) armGenreReturn();
        // Canale + / Pagina su: salta ai pulsanti in alto. Menu: apre le Impostazioni.
        if (k == android.view.KeyEvent.KEYCODE_CHANNEL_UP || k == android.view.KeyEvent.KEYCODE_PAGE_UP
                || k == android.view.KeyEvent.KEYCODE_MOVE_HOME) {
            if (e.getAction() == android.view.KeyEvent.ACTION_DOWN && grid != null && grid.hasFocus()) jumpToTop();
            return true;
        }
        // Canale − / Pagina giù: cursore sulla radio in onda (o, se non è in questa pagina, sulla griglia).
        if (k == android.view.KeyEvent.KEYCODE_CHANNEL_DOWN || k == android.view.KeyEvent.KEYCODE_PAGE_DOWN) {
            if (e.getAction() == android.view.KeyEvent.ACTION_DOWN && grid != null && !isPhone()) {
                if (onAirPosition() >= 0) focusOnAir();
                else if (!grid.hasFocus() && grid.getCount() > 0) grid.requestFocus();
            }
            return true;
        }
        if (k == android.view.KeyEvent.KEYCODE_MENU) {
            if (e.getAction() == android.view.KeyEvent.ACTION_UP) openSettings();
            return true;
        }
        // Box TV: i tasti volume del telecomando restano al sistema (regolano il televisore, come nelle altre
        // app); il volume della radio si regola con 🔉 🔊 dell'app.
        if (!isPhone() && (k == android.view.KeyEvent.KEYCODE_VOLUME_UP || k == android.view.KeyEvent.KEYCODE_VOLUME_DOWN
                || k == android.view.KeyEvent.KEYCODE_VOLUME_MUTE)) return super.dispatchKeyEvent(e);
        if (k == android.view.KeyEvent.KEYCODE_VOLUME_UP || k == android.view.KeyEvent.KEYCODE_VOLUME_DOWN
                || k == android.view.KeyEvent.KEYCODE_VOLUME_MUTE) {
            if (e.getAction() == android.view.KeyEvent.ACTION_DOWN) {
                adjust(k == android.view.KeyEvent.KEYCODE_VOLUME_UP ? AudioManager.ADJUST_RAISE
                        : k == android.view.KeyEvent.KEYCODE_VOLUME_DOWN ? AudioManager.ADJUST_LOWER
                        : AudioManager.ADJUST_TOGGLE_MUTE);
            }
            return true;
        }
        if (e.getAction() == android.view.KeyEvent.ACTION_DOWN && player.currentFile() != null) {
            switch (e.getKeyCode()) {
                case android.view.KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                    player.seekBy(10000); seekTouched = 0; updateTime(); return true;
                case android.view.KeyEvent.KEYCODE_MEDIA_REWIND:
                    player.seekBy(-10000); seekTouched = 0; updateTime(); return true;
                case android.view.KeyEvent.KEYCODE_MEDIA_NEXT:
                    player.next(); return true;
                case android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS:
                    player.previous(); return true;
            }
        }
        return super.dispatchKeyEvent(e);
    }

    // ---------------------------------------------------------------- chiavetta / micro SD

    /** Permesso per leggere la musica: READ_MEDIA_AUDIO da Android 13, prima READ_EXTERNAL_STORAGE. */
    private static String storagePermission() {
        return android.os.Build.VERSION.SDK_INT >= 33
                ? "android.permission.READ_MEDIA_AUDIO" : Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    private boolean hasStoragePermission() {
        return checkSelfPermission(storagePermission()) == PackageManager.PERMISSION_GRANTED;
    }

    /** Cerca i brani in background; mentre suona un brano non cambio l'elenco sotto al lettore. */
    private void scanFiles() {
        if (scanning || player.hasPlaylist()) return;
        if (!hasStoragePermission()) {
            requestPermissions(new String[]{storagePermission()}, 2); // la risposta arriva in onRequestPermissionsResult
            return;
        }
        scanning = true;
        onRadioState();
        new Thread(() -> {
            Object[][] found;
            try { found = MusicFiles.scan(getApplicationContext()); } catch (Throwable t) { found = new Object[0][]; }
            final Object[][] res = found;
            final Object[][] dirs = MusicFiles.folders(res);
            ui.post(() -> {
                scanning = false;
                FILES = res;
                FOLDERS = dirs;
                if (openFolder != null) {
                    folderTracks = MusicFiles.tracksIn(FILES, openFolder);
                    if (folderTracks.length == 0) openFolder = null; // la memoria è stata tolta
                }
                if (filesTab) list = filesView();
                if (!isDestroyed()) {
                    adapter.notifyDataSetChanged();
                    onRadioState();
                    // Brani appena trovati: porto il fuoco sull'elenco se era sulla scheda.
                    if (filesTab && list.length > 0 && tabFiles.isFocused()) grid.requestFocus();
                }
            });
        }, "music-scan").start();
    }

    // ---------------------------------------------------------------- volume

    /** La scritta del volume compare solo quando lo si cambia, e sparisce dopo 3 secondi. */
    private void flashVolume() {
        volText.setVisibility(View.VISIBLE);
        ui.removeCallbacks(hideVolText);
        ui.postDelayed(hideVolText, 3000);
    }

    /** Box TV: volume della radio in % (0..100), regolato dai pulsanti 🔉 🔊 dell'app. */
    private int appVolPct() { return Math.max(0, Math.min(100, prefs.getInt("app_vol_pct", 100))); }

    /** Volume percepito più naturale: a metà corsa il suono è circa a metà (curva quadratica). */
    private void applyAppVolume() {
        float p = isPhone() ? 1f : appVolPct() / 100f;
        player.setGain(p * p);
    }

    private void adjust(int direction) {
        flashVolume();
        if (direction == AudioManager.ADJUST_TOGGLE_MUTE) {
            player.setMuted(!player.isMuted());
            updateVolume();
            return;
        }
        if (!isPhone()) {
            // Box TV: il volume di Android resta fisso (lo regola il televisore via HDMI), quindi regolo quello
            // della radio, a passi del 10%.
            int pct = appVolPct() + (direction == AudioManager.ADJUST_RAISE ? 10 : -10);
            prefs.edit().putInt("app_vol_pct", Math.max(0, Math.min(100, pct))).apply();
            applyAppVolume();
            updateVolume();
            return;
        }
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        if (am == null) return;
        try {
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0); // senza la barra di Android
        } catch (SecurityException e) {
            // Su questo box portare il volume a zero chiede il permesso "Non disturbare": resto al minimo.
            android.widget.Toast.makeText(this, "Volume al minimo (usa Muto per silenziare la radio)",
                    android.widget.Toast.LENGTH_SHORT).show();
        }
        updateVolume();
    }

    private void updateVolume() {
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        if (am == null) return;
        boolean muted = player.isMuted() || am.isStreamMute(AudioManager.STREAM_MUSIC);
        int v = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        if (!isPhone()) { v = appVolPct(); max = 100; } // box TV: volume della radio
        // Percentuale a due cifre al massimo: a tutto volume scrive MAX.
        int pct = max > 0 ? Math.round(v * 100f / max) : 0;
        volText.setText(muted ? "Radio muta" : v >= max ? "Vol MAX" : "Vol " + Math.min(99, pct) + "%");
        volText.setTextColor(muted ? 0xFFE57373 : TEXT_DIM);
        muteButton.setText(muted ? "🔈" : "🔇");
        muteButton.setContentDescription(muted ? "Togli muto" : "Muto");
        setActive(muteButton, muted);
    }

    // ---------------------------------------------------------------- effetti

    /** Elenco degli effetti: scegliendone uno si vede subito sotto la finestra. */
    private void nextEffect() {
        int cur = Math.max(0, Math.min(MusicFxView.NAMES.length - 1, prefs.getInt("radio_fx", MusicFxView.VU)));
        android.app.AlertDialog d = new android.app.AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setCustomTitle(smallTitle("Effetto a tempo di musica"))
                .setSingleChoiceItems(compactChoices(MusicFxView.NAMES), cur, (dlg, which) -> {
                    prefs.edit().putInt("radio_fx", which).apply();
                    fx.setMode(which);
                    updateFxLabels();
                    dlg.dismiss();
                    if (which == MusicFxView.CUSTOM_TEXT) editCustomText();
                })
                .setNegativeButton("Chiudi", null)
                .create();
        d.show();
        // Finestra stretta in alto a destra, così l'effetto in basso resta visibile.
        styleChoiceDialog(d, MusicFxView.NAMES.length, 300);
    }

    /** Finestra per scrivere il testo dell'effetto "Scritta personalizzata" (si riapre scegliendolo di nuovo). */
    private void editCustomText() {
        final android.widget.EditText input = new android.widget.EditText(this);
        input.setSingleLine(true);
        input.setText(prefs.getString("radio_text", "RADIO DISCO"));
        input.selectAll();
        textSize(input, 22);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(24), dp(8), dp(24), 0);
        box.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        final android.app.AlertDialog d = new android.app.AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Scrivi la tua scritta")
                .setMessage("Ballerà a tempo di musica (massimo 40 caratteri; se è lunga scorre).")
                .setView(box)
                .setPositiveButton("OK", (dlg, w) -> saveCustomText(input.getText().toString()))
                .setNegativeButton("Annulla", null)
                .create();
        input.setOnEditorActionListener((v, actionId, ev) -> {
            saveCustomText(input.getText().toString());
            d.dismiss();
            return true;
        });
        if (d.getWindow() != null) {
            d.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
        d.show();
        if (d.getWindow() != null) d.getWindow().setGravity(Gravity.TOP);
        input.requestFocus();
    }

    private void saveCustomText(String s) {
        String t = s == null ? "" : s.trim();
        if (t.isEmpty()) t = "RADIO DISCO";
        prefs.edit().putString("radio_text", t).apply();
        fx.setCustomText(t);
    }

    private void toggleStrobe() {
        boolean on = !prefs.getBoolean("radio_strobe", false);
        prefs.edit().putBoolean("radio_strobe", on).apply();
        strobe.setStrobe(on);
        updateFxLabels();
    }

    private void updateFxLabels() {
        // Effetto e strobo ora stanno nelle Impostazioni: il pulsante ⚙ si colora con lo strobo acceso.
        setActive(settingsButton, prefs.getBoolean("radio_strobe", false));
    }

    // ---------------------------------------------------------------- impostazioni

    /** Modelli di sfondo offerti (in ordine), poi "Immagine personale…". */
    // Solo sfondi disco (in ordine di epoca) più il classico sfumato; niente circuiti/microchip/binario.
    static final int[] BG_TEMPLATES = {Wallpapers.PSYCHO60, Wallpapers.DISCO70, Wallpapers.FLOOR70,
            Wallpapers.NEON_GRID, Wallpapers.LASER90, Wallpapers.CLUB2000, Wallpapers.MIRROR, Wallpapers.VINYL,
            Wallpapers.STAGE, Wallpapers.CLASSIC, Wallpapers.SPACE,
            // Anche quelli "tecnologici" del launcher: circuiti, microchip, codice binario.
            Wallpapers.PCB_GREEN, Wallpapers.CIRCUIT_BLUE, Wallpapers.CIRCUIT_NEON, Wallpapers.CIRCUIT_AMBER,
            Wallpapers.MICROCHIP, Wallpapers.BINARY, Wallpapers.BLACK};
    private static final int[] FADE_SECONDS = {0, 2, 3, 5, 8, 10};
    private static final String[] END_NAMES = {"Ricomincia la cartella", "Passa alla cartella successiva", "Fermati"};

    private String customBgPath() { return getFilesDir() + "/sfondo_personale.jpg"; }
    /** Foto scelta, raddrizzata e ridotta (max 2560 px): da qui si ricompone lo sfondo a ogni misura. */
    private String originalBgPath() { return getFilesDir() + "/sfondo_originale.jpg"; }

    /** Parte della foto scelta col dito sul cellulare (null = automatica). */
    private RectF savedCrop() {
        String v = prefs.getString("bg_crop", null);
        if (v == null) return null;
        try {
            String[] p = v.split(",");
            return new RectF(Float.parseFloat(p[0]), Float.parseFloat(p[1]), Float.parseFloat(p[2]), Float.parseFloat(p[3]));
        } catch (RuntimeException e) { return null; }
    }

    /** Sfondo scelto (griglia neon se non è mai stato cambiato o se l'immagine personale non c'è più). */
    private int bgStyle() {
        int s = prefs.getInt("radio_bg", Wallpapers.NEON_GRID);
        if (s < 0 || s >= Wallpapers.NAMES.length) s = Wallpapers.NEON_GRID;
        if (s == Wallpapers.CUSTOM && !new java.io.File(customBgPath()).isFile()) s = Wallpapers.NEON_GRID;
        return s;
    }

    /** Dissolvenza, ordine casuale e fine cartella vanno al lettore (che è unico per tutta l'app). */
    private void applyPlayerPrefs() {
        player.setFadeSeconds(prefs.getInt("fade_s", 0));
        player.setShuffle(prefs.getBoolean("shuffle", false));
        player.setEndMode(prefs.getInt("end_mode", RadioPlayer.END_NEXT_FOLDER));
        player.setFolderProvider(RadioActivity::nextFolderTracks);
    }

    /** Brani della cartella che segue quella in riproduzione (null se c'è una sola cartella). */
    private static Object[][] nextFolderTracks(Object[][] current) {
        if (current == null || current.length == 0 || FOLDERS.length < 2) return null;
        String path = (String) current[0][5];
        for (int i = 0; i < FOLDERS.length; i++) {
            if (path.equals(FOLDERS[i][1])) {
                return MusicFiles.tracksIn(FILES, (String) FOLDERS[(i + 1) % FOLDERS.length][1]);
            }
        }
        return null;
    }

    /** Versione dell'app (quella scritta in build.ps1). */
    private String appVersion() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (Exception e) { return "?"; }
    }

    /** Pannello ⚙: ogni voce mostra il valore attuale; scegliendola si cambia. */
    // ---------------------------------------------------------------- equalizzatore

    /** Icona del mixer colorata quando l'equalizzatore è acceso, bianca quando è spento. */
    private void updateEqButton() {
        if (eqButton == null) return;
        int idle = eq.isOn() ? accent : 0xFFFFFFFF;
        eqButton.setCompoundDrawableTintList(new ColorStateList(
                new int[][]{{android.R.attr.state_focused}, {}}, new int[]{0xFF0B1118, idle}));
        eqButton.setContentDescription("Equalizzatore " + (eq.isOn() ? AudioEq.PRESETS[eq.preset()] : "spento"));
    }

    private void openEqualizer() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(4), dp(18), dp(4));

        // Pulsanti in colonna a sinistra dei cursori: col telecomando ▲ ▼ servono ai cursori,
        // quindi ai pulsanti si arriva con ◀ dal primo cursore (e si torna con ▶).
        // Sul cellulare (col dito) i pulsanti stanno invece in riga sopra i cursori.
        final boolean phone = isPhone();
        LinearLayout main = new LinearLayout(this);
        main.setOrientation(phone ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(phone ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        final EqView faders = new EqView(this, dp(78) / 100f);
        final TextView onOff = makeButton("", null);
        final TextView preset = makeButton("", null);
        final Runnable refresh = () -> {
            boolean on = eq.isOn();
            onOff.setText(on ? "●  Acceso" : "○  Spento");
            preset.setText("Preset  ▾\n" + AudioEq.PRESETS[eq.preset()]);
            faders.setGains(eq.gains());
            faders.setActive(on);
            updateEqButton();
        };
        onOff.setOnClickListener(v -> { eq.setOn(!eq.isOn()); refresh.run(); });
        preset.setOnClickListener(v -> {
            android.app.AlertDialog pd = new android.app.AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                    .setCustomTitle(smallTitle("Preset equalizzatore"))
                    .setSingleChoiceItems(compactChoices(AudioEq.PRESETS), eq.preset(), (dlg, which) -> {
                        dlg.dismiss();
                        eq.setPreset(which);
                        refresh.run();
                    })
                    .setNegativeButton("Chiudi", null)
                    .create();
            pd.show();
            styleChoiceDialog(pd, AudioEq.PRESETS.length, 280);
        });
        TextView reset = makeButton("↺  Azzera", v -> { eq.setPreset(0); refresh.run(); });
        TextView[] btns = {onOff, preset, reset};
        for (int i = 0; i < btns.length; i++) {
            LinearLayout.LayoutParams blp = phone
                    ? new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    : new LinearLayout.LayoutParams(dp(140), ViewGroup.LayoutParams.WRAP_CONTENT);
            if (phone) blp.leftMargin = i == 0 ? 0 : dp(6);
            else blp.topMargin = i == 0 ? dp(4) : dp(8);
            textSize(btns[i], 13);
            btns[i].setPadding(dp(12), dp(5), dp(12), dp(5));
            btns[i].setLayoutParams(blp);
            btns[i].setId(View.generateViewId());
            col.addView(btns[i]);
        }
        main.addView(col);

        faders.setId(View.generateViewId());
        faders.setAccent(accent);
        faders.setListener((band, db) -> { eq.setGain(band, db); refresh.run(); });
        faders.setNextFocusLeftId(onOff.getId());
        for (TextView b : btns) b.setNextFocusRightId(faders.getId());
        LinearLayout.LayoutParams flp = phone
                ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(200))
                : new LinearLayout.LayoutParams(0, dp(175), 1f);
        if (phone) flp.topMargin = dp(12); else flp.leftMargin = dp(12);
        main.addView(faders, flp);
        box.addView(main);

        TextView hint = new TextView(this);
        hint.setTextColor(TEXT_DIM);
        textSize(hint, 11);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(6), 0, 0);
        hint.setText(eq.unavailable() ? "Questo box non permette di cambiare l'equalizzazione"
                : phone ? "Trascina i cursori su e giù"
                : "◀ ▶ banda  ·  ▲ ▼ livello  ·  ◀ dal primo cursore: pulsanti");
        box.addView(hint);
        refresh.run();

        android.app.AlertDialog d = new android.app.AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setCustomTitle(eqTitle())
                .setView(box)
                .setNegativeButton("Chiudi", null)
                .create();
        d.show();
        styleChoiceDialog(d, 0, 520);
        if (d.getWindow() != null) {
            d.getWindow().setGravity(Gravity.CENTER); // al centro della pagina
            if (phone) d.getWindow().setLayout(getResources().getDisplayMetrics().widthPixels - dp(16),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            // Fondo sfumato e semitrasparente (scritte e cursori restano nitidi); la pagina dietro
            // si scurisce un po' di più così i nomi delle radio non disturbano.
            d.getWindow().setBackgroundDrawable(popupBackground());
            android.view.WindowManager.LayoutParams wl = d.getWindow().getAttributes();
            wl.alpha = 1f;
            wl.dimAmount = 0.5f;
            d.getWindow().setAttributes(wl);
        }
        faders.requestFocus();
    }

    /** Titolo piccolo (quello di sistema è enorme sui TV). */
    private TextView eqTitle() { return smallTitle("Equalizzatore"); }

    /** Titolo piccolo come quello dell'equalizzatore (usato anche da Generi e Regioni). */
    private TextView smallTitle(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(0xFFFFFFFF);
        textSize(t, 17);
        t.setPadding(dp(18), dp(12), dp(18), dp(2));
        return t;
    }

    /** Cellulare: la radio continua a schermo spento / dalla Home (servizio in primo piano con notifica). */
    private boolean backgroundOn() {
        return isPhone() && prefs.getBoolean("bg_play", false);
    }

    private void toggleBackground() {
        boolean on = !prefs.getBoolean("bg_play", false);
        prefs.edit().putBoolean("bg_play", on).apply();
        if (!on) {
            // Spento: tolgo il servizio (e la sua notifica); da ora bloccando il telefono la radio si ferma.
            try { stopService(new Intent(this, PlaybackService.class)); } catch (RuntimeException ignored) { }
            return;
        }
        // Serve il permesso per la notifica "In onda" (Android 13+) e niente risparmio batteria per l'app.
        if (android.os.Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 77);
        android.os.PowerManager pm = (android.os.PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName())) {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        android.net.Uri.parse("package:" + getPackageName())));
            } catch (RuntimeException ignored) { }
        }
        int st = player.state();
        if (st == RadioPlayer.PLAYING || st == RadioPlayer.CONNECTING) PlaybackService.start(this);
    }

    private void openSettings() {
        int m = Math.max(0, Math.min(MusicFxView.NAMES.length - 1, prefs.getInt("radio_fx", MusicFxView.VU)));
        boolean strobeOn = prefs.getBoolean("radio_strobe", false);
        int fade = prefs.getInt("fade_s", 0);
        String[] all = {
                "✨  Effetto: " + MusicFxView.NAMES[m],
                "⚡  Strobo: " + (strobeOn ? "acceso" : "spento"),
                "🎚  Sensibilità strobo: " + strobeSensPct() + "%",
                "🔊  Tipo di casse: " + SpeakerView.TYPES[prefs.getInt("spk_type", SpeakerView.STUDIO)],
                "〰  Movimento dei coni: " + conePct() + "%",
                "🖼  Sfondo: " + Wallpapers.NAMES[bgStyle()],
                "🌗  Dissolvenza brani: " + (fade == 0 ? "no" : fade + " secondi"),
                "🔀  Ordine casuale: " + (prefs.getBoolean("shuffle", false) ? "sì" : "no"),
                "📂  A fine cartella: " + END_NAMES[prefs.getInt("end_mode", RadioPlayer.END_NEXT_FOLDER)],
                "🔄  Aggiorna adesso tutte le radio",
                "⏱  Aggiornamento automatico: " + RadioOnline.UPDATE_NAMES[Math.max(0, Math.min(
                        RadioOnline.UPDATE_NAMES.length - 1, prefs.getInt("upd_idx", RadioOnline.UPDATE_DEFAULT)))],
                isPhone() ? "🌙  Musica a schermo spento: " + (backgroundOn() ? "sì" : "no") : null,
                "📖  Manuale d'uso",
                "📊  Download da GitHub: " + (Updater.downloads(prefs) < 0 ? "…" : String.valueOf(Updater.downloads(prefs))),
                "🆙  Controlla aggiornamenti dell'app",
                "👤  Autore: Nervino666",
                "📜  Licenza: Apache 2.0",
        };
        final String[] items = java.util.Arrays.stream(all).filter(java.util.Objects::nonNull).toArray(String[]::new);
        android.app.AlertDialog d = new android.app.AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setCustomTitle(smallTitle("Impostazioni  ·  v" + appVersion()))
                .setAdapter(compactItems(items), (dlg, which) -> {
                    if (items[which].startsWith("🌙")) { toggleBackground(); openSettings(); return; }
                    if (items[which].startsWith("🆙")) { Updater.check(this, true); return; }
                    if (items[which].startsWith("📖")) { openManual(); return; }
                    if (items[which].startsWith("📊")) {
                        // Solo informazione: la rileggo subito da GitHub e dico il numero aggiornato.
                        Updater.refreshDownloads(prefs, () -> {
                            if (!isDestroyed()) android.widget.Toast.makeText(this, "Radio Disco è stata scaricata "
                                    + Updater.downloads(prefs) + " volte da GitHub", android.widget.Toast.LENGTH_LONG).show();
                        });
                        openSettings();
                        return;
                    }
                    switch (which) {
                        case 0: nextEffect(); break;
                        case 1: toggleStrobe(); openSettings(); break;
                        case 2:
                            chooseSlider("Sensibilità strobo", "strobe_sens_pct", strobeSensPct(),
                                    "Più a destra = lampo a ogni battito; più a sinistra = solo i bassi forti",
                                    v -> strobe.setSensitivityPct(v));
                            break;
                        case 3:
                            chooseOption("Tipo di casse", SpeakerView.TYPES, "spk_type", SpeakerView.STUDIO,
                                    v -> applySpeakerPrefs());
                            break;
                        case 4:
                            chooseSlider("Movimento dei coni", "spk_strength_pct", conePct(),
                                    "Quanto si muovono i coni e tremano le casse con la musica",
                                    v -> applySpeakerPrefs());
                            break;
                        case 5: chooseBackground(); break;
                        case 6: chooseFade(); break;
                        case 7:
                            boolean s = !prefs.getBoolean("shuffle", false);
                            prefs.edit().putBoolean("shuffle", s).apply();
                            player.setShuffle(s);
                            openSettings();
                            break;
                        case 8: chooseEndMode(); break;
                        case 9: {
                            // Tutti i generi (e i preferiti) da Radio Browser, adesso.
                            android.widget.Toast.makeText(this, "Aggiorno tutte le radio da Radio Browser…",
                                    android.widget.Toast.LENGTH_SHORT).show();
                            RadioOnline.refreshAll(true, this::onlineUpdated, got -> {
                                if (isDestroyed()) return;
                                android.widget.Toast.makeText(this, got == 0
                                        ? "Radio Browser non risponde: riprova più tardi"
                                        : "Radio aggiornate: " + RadioOnline.totalStations() + " radio in " + got + " generi",
                                        android.widget.Toast.LENGTH_LONG).show();
                                if (favTab) { list = RadioOnline.favorites(); adapter.notifyDataSetChanged(); updateTitleCount(); }
                            });
                            break;
                        }
                        case 10:
                            chooseOption("Aggiornamento automatico", RadioOnline.UPDATE_NAMES, "upd_idx",
                                    RadioOnline.UPDATE_DEFAULT, v -> RadioOnline.refreshAll(false, this::onlineUpdated, null));
                            break;
                        default: openSettings(); break; // autore e licenza: solo informazioni
                    }
                })
                .setNegativeButton("Chiudi", null)
                .create();
        d.show();
        styleChoiceDialog(d, items.length, 380);
    }

    private android.widget.ListAdapter compactItems(String[] items) {
        return new android.widget.ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, items) {
            @Override public View getView(int pos, View convert, ViewGroup parent) {
                TextView v = (TextView) super.getView(pos, convert, parent);
                textSize(v, 15);
                v.setMinHeight(0);
                v.setMinimumHeight(0);
                ViewGroup.LayoutParams lp = v.getLayoutParams();
                if (lp == null) lp = new android.widget.AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40));
                lp.height = dp(40);
                v.setLayoutParams(lp);
                v.setPadding(dp(18), 0, dp(12), 0);
                v.setSingleLine(true);
                v.setEllipsize(TextUtils.TruncateAt.END);
                return v;
            }
        };
    }

    /**
     * Espulsione sicura: un'app normale non può smontare la memoria da sola (serve un permesso di sistema),
     * quindi chiedo conferma, fermo il brano e chiudo i file, poi apro la pagina "Memoria" di Android
     * dove si preme "Espelli". Su alcuni box questo apre le impostazioni generali.
     */
    private void safeEject() {
        new android.app.AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Espellere la chiavetta / SD?")
                .setMessage("Fermo la musica e chiudo i file della chiavetta / micro SD. "
                        + "Quando compare il messaggio di conferma puoi toglierla.")
                .setPositiveButton("Espelli", (dlg, w) -> {
                    if (player.currentFile() != null) player.stop();
                    FILES = new Object[0][];
                    FOLDERS = new Object[0][];
                    openFolder = null;
                    folderTracks = new Object[0][];
                    if (filesTab) { list = filesView(); refreshList(); onRadioState(); }
                    // Niente pagina Memoria: sui box con root smonto davvero le memorie esterne,
                    // altrimenti basta aver chiuso i file (l'app legge soltanto, non scrive).
                    new Thread(() -> {
                        boolean unmounted = false;
                        try {
                            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c",
                                    "for v in $(sm list-volumes public | grep ' mounted' | cut -d' ' -f1); do sm unmount $v; done"});
                            unmounted = p.waitFor() == 0;
                        } catch (Throwable ignored) { }
                        final boolean done = unmounted;
                        ui.post(() -> android.widget.Toast.makeText(this, done
                                        ? "Chiavetta / SD espulsa: puoi toglierla"
                                        : "Musica fermata e file chiusi: puoi togliere la chiavetta / SD",
                                android.widget.Toast.LENGTH_LONG).show());
                    }, "radio-eject").start();
                })
                .setNegativeButton("Annulla", null)
                .show();
    }

    /** Scelta generica tra più valori salvati in un'impostazione (indice); poi torna al pannello ⚙. */
    private void chooseOption(String title, String[] names, final String key, int def,
                              final java.util.function.IntConsumer apply) {
        int cur = Math.max(0, Math.min(names.length - 1, prefs.getInt(key, def)));
        android.app.AlertDialog d = new android.app.AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setCustomTitle(smallTitle(title))
                .setSingleChoiceItems(compactChoices(names), cur, (dlg, which) -> {
                    dlg.dismiss();
                    prefs.edit().putInt(key, which).apply();
                    apply.accept(which);
                    openSettings();
                })
                .setNegativeButton("Chiudi", null)
                .create();
        d.show();
        styleChoiceDialog(d, names.length, 320);
    }

    /** Modello delle casse e quanto si muovono i coni. */
    private void applySpeakerPrefs() {
        int t = prefs.getInt("spk_type", SpeakerView.STUDIO);
        float st = SpeakerView.strengthFromPct(conePct());
        for (SpeakerView v : new SpeakerView[]{speakerL, speakerR}) {
            if (v == null) continue;
            v.setType(t);
            v.setStrength(st);
        }
    }

    /** Sensibilità strobo 0..100 (dalla 1.65); prima era una scelta Bassa/Media/Alta, che riporto qui. */
    private int strobeSensPct() {
        return prefs.contains("strobe_sens_pct") ? prefs.getInt("strobe_sens_pct", 100)
                : StrobeView.pctFromLevel(prefs.getInt("strobe_sens", 2));
    }

    /** Movimento dei coni 0..100 (dalla 1.65); prima era Leggero…Massimo, che riporto qui. */
    private int conePct() {
        return prefs.contains("spk_strength_pct") ? prefs.getInt("spk_strength_pct", 29)
                : SpeakerView.pctFromLevel(prefs.getInt("spk_strength", 1));
    }

    /**
     * Cursore da 0 a 100 %: col telecomando ◀ ▶ (5 % a pressione), col dito si trascina. Il valore si vede e
     * si applica subito mentre lo si sposta; "Fatto" lo salva, "Annulla" rimette quello di prima.
     */
    private void chooseSlider(String title, final String key, final int cur, String hint,
                              final java.util.function.IntConsumer apply) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(24), dp(8), dp(24), dp(4));
        final TextView value = new TextView(this);
        value.setTextColor(accent);
        textSize(value, 26);
        value.setGravity(Gravity.CENTER);
        value.setText(cur + "%");
        box.addView(value);
        final android.widget.SeekBar bar = new android.widget.SeekBar(this);
        bar.setMax(100);
        bar.setProgress(cur);
        bar.setKeyProgressIncrement(5);
        bar.setFocusable(true);
        bar.setPadding(dp(18), dp(14), dp(18), dp(14));
        bar.setProgressTintList(ColorStateList.valueOf(accent));
        bar.setThumbTintList(ColorStateList.valueOf(0xFFFFFFFF));
        bar.setProgressBackgroundTintList(ColorStateList.valueOf(0x55FFFFFF));
        StateListDrawable sb = new StateListDrawable();
        GradientDrawable sf = new GradientDrawable();
        sf.setColor((accent & 0x00FFFFFF) | 0x30000000);
        sf.setStroke(dp(2), accent);
        sf.setCornerRadius(dp(22));
        sb.addState(new int[]{android.R.attr.state_focused}, sf);
        sb.addState(new int[]{}, new android.graphics.drawable.ColorDrawable(0));
        bar.setBackground(sb);
        box.addView(bar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView h = new TextView(this);
        h.setText(hint + (isPhone() ? "" : "\n◀ ▶ per cambiare, OK per confermare"));
        h.setTextColor(TEXT_DIM);
        textSize(h, 13);
        h.setGravity(Gravity.CENTER);
        h.setPadding(0, dp(6), 0, 0);
        box.addView(h);
        bar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar b, int p, boolean fromUser) {
                value.setText(p + "%");
                prefs.edit().putInt(key, p).apply();
                apply.accept(p);
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar b) { }
            @Override public void onStopTrackingTouch(android.widget.SeekBar b) { }
        });
        final boolean[] done = {false};
        final android.app.AlertDialog d = new android.app.AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setCustomTitle(smallTitle(title))
                .setView(box)
                .setPositiveButton("OK", (dlg, w) -> done[0] = true)
                .setNegativeButton("Annulla", null)
                .create();
        // OK del telecomando sul cursore = Fatto.
        bar.setOnKeyListener((v, code, e) -> {
            if (e.getAction() == android.view.KeyEvent.ACTION_UP && (code == android.view.KeyEvent.KEYCODE_DPAD_CENTER
                    || code == android.view.KeyEvent.KEYCODE_ENTER)) { done[0] = true; d.dismiss(); return true; }
            return false;
        });
        d.setOnDismissListener(x -> {
            if (!done[0]) { prefs.edit().putInt(key, cur).apply(); apply.accept(cur); } // Annulla / Indietro
            openSettings();
        });
        d.show();
        styleChoiceDialog(d, 0, 520);
        // OK e Annulla uguali: stessa forma, misura e colori (bianco quando sono selezionati).
        for (int which : new int[]{android.content.DialogInterface.BUTTON_POSITIVE, android.content.DialogInterface.BUTTON_NEGATIVE}) {
            android.widget.Button b = d.getButton(which);
            if (b == null) continue;
            StateListDrawable bg = new StateListDrawable();
            bg.addState(new int[]{android.R.attr.state_focused}, pill(0xFFFFFFFF));
            bg.addState(new int[]{android.R.attr.state_pressed}, pill(0xFF4FC3F7));
            bg.addState(new int[]{}, pill(isPhone() ? IDLE_PHONE : 0x26FFFFFF));
            b.setBackground(bg);
            b.setStateListAnimator(null);
            b.setAllCaps(false);
            b.setTextColor(new ColorStateList(new int[][]{{android.R.attr.state_focused}, {}}, new int[]{0xFF0B1118, 0xFFFFFFFF}));
            textSize(b, 15);
            b.setMinWidth(dp(120));
            b.setMinimumWidth(dp(120));
            b.setPadding(dp(20), dp(8), dp(20), dp(8));
            ViewGroup.LayoutParams lp = b.getLayoutParams();
            if (lp instanceof ViewGroup.MarginLayoutParams) {
                ((ViewGroup.MarginLayoutParams) lp).leftMargin = dp(8);
                ((ViewGroup.MarginLayoutParams) lp).rightMargin = dp(8);
                lp.height = dp(44);
                b.setLayoutParams(lp);
            }
        }
        bar.requestFocus();
    }

    private void chooseFade() {
        String[] names = new String[FADE_SECONDS.length];
        int cur = 0;
        for (int i = 0; i < names.length; i++) {
            names[i] = FADE_SECONDS[i] == 0 ? "Nessuna dissolvenza" : FADE_SECONDS[i] + " secondi";
            if (FADE_SECONDS[i] == prefs.getInt("fade_s", 0)) cur = i;
        }
        android.app.AlertDialog d = new android.app.AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setCustomTitle(smallTitle("Dissolvenza tra i brani"))
                .setSingleChoiceItems(compactChoices(names), cur, (dlg, which) -> {
                    dlg.dismiss();
                    prefs.edit().putInt("fade_s", FADE_SECONDS[which]).apply();
                    player.setFadeSeconds(FADE_SECONDS[which]);
                    openSettings();
                })
                .setNegativeButton("Chiudi", null)
                .create();
        d.show();
        styleChoiceDialog(d, names.length, 300);
    }

    private void chooseEndMode() {
        int cur = prefs.getInt("end_mode", RadioPlayer.END_NEXT_FOLDER);
        android.app.AlertDialog d = new android.app.AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setCustomTitle(smallTitle("Finita la cartella"))
                .setSingleChoiceItems(compactChoices(END_NAMES), cur, (dlg, which) -> {
                    dlg.dismiss();
                    prefs.edit().putInt("end_mode", which).apply();
                    player.setEndMode(which);
                    openSettings();
                })
                .setNegativeButton("Chiudi", null)
                .create();
        d.show();
        styleChoiceDialog(d, END_NAMES.length, 340);
    }

    /** Modelli disco per epoca, oppure un'immagine personale presa da chiavetta / SD. */
    private void chooseBackground() {
        String[] names = new String[BG_TEMPLATES.length + 1];
        int cur = -1, style = bgStyle();
        for (int i = 0; i < BG_TEMPLATES.length; i++) {
            names[i] = Wallpapers.NAMES[BG_TEMPLATES[i]];
            if (BG_TEMPLATES[i] == style) cur = i;
        }
        names[BG_TEMPLATES.length] = "📷  Immagine personale…";
        if (style == Wallpapers.CUSTOM) cur = BG_TEMPLATES.length;
        android.app.AlertDialog d = new android.app.AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setCustomTitle(smallTitle("Sfondo"))
                .setSingleChoiceItems(compactChoices(names), cur, (dlg, which) -> {
                    dlg.dismiss();
                    if (which == BG_TEMPLATES.length) { pickPersonalImage(); return; }
                    setBackgroundStyle(BG_TEMPLATES[which]);
                })
                .setNegativeButton("Chiudi", null)
                .create();
        d.show();
        styleChoiceDialog(d, names.length, 320);
    }

    /** Salva lo sfondo e ricostruisce la pagina (cambia anche il colore di evidenziazione); la musica continua. */
    private void setBackgroundStyle(int style) {
        prefs.edit().putInt("radio_bg", style).putLong("bg_seed", System.currentTimeMillis()).apply();
        recreate();
    }

    private static String imagePermission() {
        return android.os.Build.VERSION.SDK_INT >= 33
                ? "android.permission.READ_MEDIA_IMAGES" : Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    /** Elenco delle immagini trovate su chiavetta, micro SD e memoria interna. */
    private void pickPersonalImage() {
        if (checkSelfPermission(imagePermission()) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{imagePermission()}, 3); // poi riprova da onRequestPermissionsResult
            return;
        }
        android.widget.Toast.makeText(this, "Cerco le immagini…", android.widget.Toast.LENGTH_SHORT).show();
        final Context app = getApplicationContext();
        new Thread(() -> {
            java.util.List<java.io.File> imgs;
            try { imgs = MusicFiles.images(app); } catch (Throwable t) { imgs = new java.util.ArrayList<>(); }
            final java.util.List<java.io.File> res = imgs;
            ui.post(() -> { if (!isDestroyed()) showImageList(res); });
        }, "radio-img").start();
    }

    /** Immagini trovate, come miniature (niente nomi di file): si sceglie guardando la foto. */
    private void showImageList(final java.util.List<java.io.File> imgs) {
        if (imgs.isEmpty()) {
            android.widget.Toast.makeText(this, "Nessuna immagine trovata: metti una foto JPG o PNG su chiavetta o micro SD",
                    android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        final int cell = dp(isPhone() ? 104 : 150);
        final android.util.LruCache<String, Bitmap> thumbs = new android.util.LruCache<String, Bitmap>(12 * 1024 * 1024) {
            @Override protected int sizeOf(String k, Bitmap v) { return v.getByteCount(); }
        };
        final java.util.concurrent.ExecutorService exec = java.util.concurrent.Executors.newFixedThreadPool(2);
        final GridView g = new GridView(this);
        g.setColumnWidth(cell);
        g.setNumColumns(GridView.AUTO_FIT);
        g.setStretchMode(GridView.STRETCH_SPACING_UNIFORM);
        g.setHorizontalSpacing(dp(8));
        g.setVerticalSpacing(dp(8));
        g.setPadding(dp(12), dp(8), dp(12), dp(8));
        g.setClipToPadding(false);
        g.setSelector(focusRing());
        g.setDrawSelectorOnTop(true);
        g.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return imgs.size(); }
            @Override public Object getItem(int i) { return imgs.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View convert, ViewGroup parent) {
                ImageView iv = convert instanceof ImageView ? (ImageView) convert : new ImageView(RadioActivity.this);
                iv.setLayoutParams(new AbsListView.LayoutParams(cell, cell));
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setPadding(dp(3), dp(3), dp(3), dp(3));
                roundCorners(iv, dp(8));
                final String path = imgs.get(i).getPath();
                iv.setContentDescription(imgs.get(i).getName());
                iv.setTag(path);
                Bitmap b = thumbs.get(path);
                if (b != null) { iv.setImageBitmap(b); return iv; }
                iv.setImageDrawable(new android.graphics.drawable.ColorDrawable(0x33FFFFFF));
                exec.execute(() -> {
                    Bitmap t = null;
                    try { t = Wallpapers.decode(path, cell * 2); } catch (Throwable ignored) { }
                    final Bitmap done = t;
                    ui.post(() -> {
                        if (done == null) return;
                        thumbs.put(path, done);
                        if (path.equals(iv.getTag())) iv.setImageBitmap(done);
                    });
                });
                return iv;
            }
        });
        final android.app.AlertDialog d = new android.app.AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setCustomTitle(smallTitle("Scegli l'immagine"))
                .setView(g)
                .setNegativeButton("Chiudi", null)
                .create();
        g.setOnItemClickListener((p, v, pos, id) -> { d.dismiss(); usePersonalImage(imgs.get(pos).getPath()); });
        d.setOnDismissListener(x -> exec.shutdownNow());
        d.show();
        styleChoiceDialog(d, 0, isPhone() ? 420 : 760);
        android.view.Window win = d.getWindow();
        if (win != null) {
            Point size = new Point();
            getWindowManager().getDefaultDisplay().getSize(size);
            win.setLayout(win.getAttributes().width, (int) (size.y * (isPhone() ? 0.8f : 0.85f)));
            android.view.WindowManager.LayoutParams lp = win.getAttributes();
            lp.alpha = 1f; // pieno: le foto si vedono senza l'elenco delle radio che traspare
            win.setAttributes(lp);
        }
        g.requestFocus();
    }

    /** Sul cellulare si inquadra la foto (zoom e spostamento) prima di usarla; sul TV si usa subito. */
    private void usePersonalImage(final String path) {
        if (!isPhone()) { savePersonalImage(path, null); return; }
        android.widget.Toast.makeText(this, "Apro l'immagine…", android.widget.Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            Bitmap b = null;
            try { b = Wallpapers.decode(path, 2048); } catch (Throwable ignored) { }
            final Bitmap done = b;
            ui.post(() -> {
                if (isDestroyed()) return;
                if (done == null) {
                    android.widget.Toast.makeText(this, "Non riesco ad aprire questa immagine", android.widget.Toast.LENGTH_LONG).show();
                    return;
                }
                showCropper(path, done);
            });
        }, "radio-img").start();
    }

    /** Anteprima a tutto schermo: due dita per ingrandire, un dito per spostare, poi "Usa come sfondo". */
    private void showCropper(final String path, final Bitmap bmp) {
        final android.app.Dialog d = new android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout f = new FrameLayout(this);
        final ImageCropView crop = new ImageCropView(this, bmp);
        f.addView(crop, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        TextView hint = new TextView(this);
        hint.setText("Allarga con due dita e trascina per scegliere la parte da usare");
        hint.setTextColor(0xFFFFFFFF);
        textSize(hint, 14);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(16), dp(10), dp(16), dp(10));
        hint.setBackgroundColor(0x99000000);
        f.addView(hint, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER);
        bar.setPadding(dp(12), dp(12), dp(12), dp(20));
        bar.setBackgroundColor(0x99000000);
        TextView cancel = makeButton("Annulla", v -> d.dismiss());
        TextView ok = makeButton("✓  Usa come sfondo", v -> { RectF r = crop.crop(); d.dismiss(); savePersonalImage(path, r); });
        setActive(ok, true);
        bar.addView(cancel);
        bar.addView(ok);
        f.addView(bar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM));
        d.setContentView(f);
        d.setOnDismissListener(x -> bmp.recycle());
        d.show();
    }

    /** Ritaglia l'immagine alla misura dello schermo (crop = parte scelta, null = centrata) e la salva come sfondo. */
    private void savePersonalImage(final String path, final RectF crop) {
        Point size = new Point();
        getWindowManager().getDefaultDisplay().getRealSize(size);
        // TV: sempre orizzontale. Cellulare: nel verso in cui è tenuto (si ridisegna quando lo si ruota).
        final int w = isPhone() ? size.x : Math.max(size.x, size.y), h = isPhone() ? size.y : Math.min(size.x, size.y);
        final String out = customBgPath(), orig = originalBgPath();
        new Thread(() -> {
            boolean ok = false;
            int small = 0;
            try {
                Bitmap src = Wallpapers.decode(path, 2560);
                if (src != null) {
                    // Foto molto più piccola dello schermo: si vedrà sgranata (avviso).
                    if (Math.max(src.getWidth(), src.getHeight()) < Math.max(w, h) * 0.6f) small = Math.max(src.getWidth(), src.getHeight());
                    try (java.io.FileOutputStream fo = new java.io.FileOutputStream(orig)) {
                        src.compress(Bitmap.CompressFormat.JPEG, 92, fo);
                    }
                    Bitmap b = Wallpapers.composeCustom(src, w, h, crop);
                    src.recycle();
                    try (java.io.FileOutputStream fo = new java.io.FileOutputStream(out)) {
                        ok = b.compress(Bitmap.CompressFormat.JPEG, 90, fo);
                    }
                    b.recycle();
                }
            } catch (Throwable ignored) { }
            final boolean done = ok;
            final int px = small;
            ui.post(() -> {
                if (isDestroyed()) return;
                if (done) {
                    prefs.edit().putString("bg_crop", crop == null ? null
                            : crop.left + "," + crop.top + "," + crop.right + "," + crop.bottom).apply();
                    if (px > 0) android.widget.Toast.makeText(this, "Questa immagine è piccola (" + px
                            + " px): sullo schermo si vede poco definita. Meglio una foto più grande.",
                            android.widget.Toast.LENGTH_LONG).show();
                }
                if (done) setBackgroundStyle(Wallpapers.CUSTOM);
                else android.widget.Toast.makeText(this, "Non riesco ad aprire questa immagine", android.widget.Toast.LENGTH_LONG).show();
            });
        }, "radio-img").start();
    }
    // ---------------------------------------------------------------- stato del lettore

    /** Scritta sotto "Radio Disco": la cambio solo se è diversa, così lo scorrimento non riparte ogni volta. */
    private void setStatus(CharSequence s) {
        if (!TextUtils.equals(statusText.getText(), s)) statusText.setText(s);
        if (!statusText.isSelected()) statusText.setSelected(true); // lo scorrimento parte solo se è "selezionata"
    }

    @Override
    public void onRadioState() {
        // Cellulare con "Musica a schermo spento": la radio continua anche a schermo nero o dalla Home.
        int pst = player.state();
        if (backgroundOn() && (pst == RadioPlayer.PLAYING || pst == RadioPlayer.CONNECTING))
            PlaybackService.start(this);
        int st = player.state();
        String name = player.station();
        switch (st) {
            case RadioPlayer.CONNECTING:
                setStatus("Collegamento a " + name + "…");
                statusText.setTextColor(TEXT_DIM);
                break;
            case RadioPlayer.PLAYING:
                setStatus("▶  In onda: " + name);
                statusText.setTextColor(accent);
                break;
            case RadioPlayer.ERROR:
                setStatus("Impossibile ascoltare " + (name != null ? name : "la radio")
                        + ": prova un'altra stazione");
                statusText.setTextColor(0xFFE57373);
                break;
            default:
                if (filesTab) {
                    // Scritte corte: dove sei, senza consigli lunghi (2.11).
                    setStatus(scanning ? "Cerco la musica…"
                            : FILES.length == 0 ? "Nessun brano: inserisci una chiavetta o una micro SD"
                            : openFolder == null ? "💾  " + FOLDERS.length + " cartelle"
                            : "📂  " + new java.io.File(openFolder).getName() + "  ·  " + folderTracks.length + " brani");
                } else {
                    // Solo dove sei: genere (con la sua icona), Preferiti o Ricerca.
                    int g = genreIndex();
                    setStatus(favTab ? "⭐  Preferiti"
                            : searchTab ? "🔍  Ricerca: “" + searchQuery + "”"
                            : g >= 0 ? LogoProvider.GENRE_ICONS[g] + "  " + genreLabel(g) : "");
                }
                statusText.setTextColor(TEXT_DIM);
        }
        if (st == RadioPlayer.PLAYING && player.currentFile() != null) {
            // Il titolo sta sopra la barra del tempo; qui solo la cartella.
            String dir = new java.io.File(player.currentFile()).getParentFile().getName();
            setStatus("▶  Chiavetta / SD  ·  " + dir);
            if (!name.equals(trackTitle.getText().toString())) trackTitle.setText(name);
            showNowCover(player.currentFile());
        } else if (player.currentFile() == null && name != null
                && (st == RadioPlayer.PLAYING || st == RadioPlayer.CONNECTING)) {
            // Radio: logo e nome della stazione accanto, al posto della copertina del brano.
            if (!name.equals(trackTitle.getText().toString())) trackTitle.setText(name);
            showStationLogo(name);
        }
        // Finita una cartella il lettore può passare da solo alla successiva: la seguo anche qui.
        if (player.currentFile() != null && filesTab && openFolder != null && player.playlist() != null) {
            String par = new java.io.File(player.currentFile()).getParent();
            if (par != null && !par.equals(openFolder)) {
                openFolder = par;
                folderTracks = player.playlist();
                list = filesView();
                refreshList();
            }
        }
        updateTime();
        stopButton.setVisibility(st == RadioPlayer.PLAYING || st == RadioPlayer.CONNECTING ? View.VISIBLE : View.GONE);
        int skip = player.hasPlaylist() ? View.VISIBLE : View.GONE;
        prevButton.setVisibility(skip);
        nextButton.setVisibility(skip);
        adapter.notifyDataSetChanged();

        // Effetti: salgono dal basso quando la musica parte, riscendono quando si ferma.
        boolean show = st == RadioPlayer.PLAYING;
        // Schermo sempre acceso mentre suona (luci e strobo non si spengono).
        if (show) getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (show) analyzer.start(player.audioSession()); else analyzer.stop();
        if (show) eq.attach(player.audioSession());
        fx.kick();
        speakerL.kick();
        speakerR.kick();
        strobe.kick();
        if (vu != null) vu.kick();
        if (show != fxShown) {
            fxShown = show;
            fxRow.animate().translationY(show ? 0 : dp(170)).setDuration(show ? 700 : 400).start();
            fitFxToOrientation(); // cellulare in orizzontale: radio in onda = solo radio, casse ed effetti
        }
    }

    // ---------------------------------------------------------------- elenco stazioni

    // ---------------------------------------------------------------- disco che gira

    private ImageView spinIcon;
    private android.animation.ObjectAnimator spinAnim;

    /** Copertina tonda con il foro centrale, che ruota come un disco sul piatto (un giro ogni 4 secondi). */
    private void startSpin(ImageView icon) {
        if (icon == spinIcon && spinAnim != null && spinAnim.isRunning()) return;
        stopSpin();
        spinIcon = icon;
        icon.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline o) {
                o.setOval(0, 0, v.getWidth(), v.getHeight());
            }
        });
        icon.setClipToOutline(true);
        icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        icon.setForeground(new VinylOverlay());
        spinAnim = android.animation.ObjectAnimator.ofFloat(icon, View.ROTATION, icon.getRotation(), icon.getRotation() + 360f);
        spinAnim.setDuration(4000);
        spinAnim.setInterpolator(new android.view.animation.LinearInterpolator());
        spinAnim.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        spinAnim.start();
    }

    /**
     * Tiene il disco che gira sul riquadro VISIBILE della radio in onda. Serve perché, quando si chiude una
     * finestra (es. Impostazioni), l'elenco si rimisura con un riquadro "di prova" fuori schermo e la rotazione
     * finiva lì. Chiamata ogni mezzo secondo.
     */
    private final Runnable spinCheck = this::ensureSpin;

    private void ensureSpin() {
        if (grid == null || list == null) return;
        boolean playing = player.state() == RadioPlayer.PLAYING;
        ImageView want = null;
        int first = grid.getFirstVisiblePosition();
        for (int i = 0; i < grid.getChildCount(); i++) {
            int pos = first + i;
            if (pos < 0 || pos >= list.length) continue;
            if (playing && isOnAir(list[pos])) {
                Object tag = grid.getChildAt(i).getTag();
                if (tag instanceof Object[] && ((Object[]) tag)[0] instanceof ImageView) want = (ImageView) ((Object[]) tag)[0];
                break;
            }
        }
        if (want != null) startSpin(want);
        else if (spinIcon != null && !spinIcon.isAttachedToWindow()) stopSpin();
    }

    private void stopSpin() {
        if (spinAnim != null) spinAnim.cancel();
        spinAnim = null;
        if (spinIcon != null) {
            spinIcon.setRotation(0);
            spinIcon.setForeground(null);
            spinIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            roundCorners(spinIcon, dp(8));
        }
        spinIcon = null;
    }

    /** Solchi e foro centrale disegnati sopra la copertina, così sembra un vinile. */
    private final class VinylOverlay extends android.graphics.drawable.Drawable {
        private final android.graphics.Paint pt = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        @Override public void draw(android.graphics.Canvas c) {
            android.graphics.Rect b = getBounds();
            float cx = b.exactCenterX(), cy = b.exactCenterY(), r = Math.min(b.width(), b.height()) / 2f;
            pt.setStyle(android.graphics.Paint.Style.STROKE);
            pt.setStrokeWidth(Math.max(1f, r * 0.03f));
            pt.setColor(0x40000000);
            for (float k = 0.55f; k < 0.98f; k += 0.12f) c.drawCircle(cx, cy, r * k, pt);
            pt.setColor(0x99000000);
            pt.setStrokeWidth(Math.max(1.5f, r * 0.06f));
            c.drawCircle(cx, cy, r * 0.97f, pt);
            pt.setStyle(android.graphics.Paint.Style.FILL);
            pt.setColor(0xFFE0E0E0); // etichetta centrale
            c.drawCircle(cx, cy, r * 0.16f, pt);
            pt.setColor(0xFF101010); // foro
            c.drawCircle(cx, cy, r * 0.05f, pt);
            pt.setColor(0x55FFFFFF); // riflesso fisso
            c.drawCircle(cx - r * 0.35f, cy - r * 0.35f, r * 0.12f, pt);
        }
        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }

    private final class StationAdapter extends BaseAdapter {
        @Override public int getCount() { return list.length; }
        @Override public Object getItem(int p) { return list[p]; }
        @Override public long getItemId(int p) { return p; }

        @Override
        public View getView(int pos, View convert, ViewGroup parent) {
            LinearLayout tile;
            ImageView icon;
            TextView name, sub;
            if (convert == null) {
                tile = new LinearLayout(RadioActivity.this);
                tile.setOrientation(LinearLayout.HORIZONTAL);
                tile.setGravity(Gravity.CENTER_VERTICAL);
                boolean ph = isPhone(); // sul cellulare riquadri più piccoli
                tile.setPadding(dp(ph ? 8 : 10), dp(ph ? 5 : 8), dp(ph ? 8 : 10), dp(ph ? 5 : 8));
                tile.setLayoutParams(new AbsListView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(ph ? 54 : 72)));
                icon = new ImageView(RadioActivity.this);
                icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                roundCorners(icon, dp(8));
                tile.addView(icon, new LinearLayout.LayoutParams(dp(ph ? 40 : 52), dp(ph ? 40 : 52)));
                // Nome su una riga sola: se è lungo scorre; sotto (solo per le cartelle) il numero di brani.
                LinearLayout col = new LinearLayout(RadioActivity.this);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setPadding(dp(12), 0, 0, 0);
                name = new TextView(RadioActivity.this);
                textSize(name, ph ? 13 : 15);
                name.setSingleLine(true);
                name.setEllipsize(TextUtils.TruncateAt.MARQUEE);
                name.setMarqueeRepeatLimit(-1);
                name.setSelected(true); // scorre anche senza il fuoco
                col.addView(name);
                sub = new TextView(RadioActivity.this);
                textSize(sub, ph ? 11 : 13);
                sub.setTextColor(TEXT_DIM);
                sub.setSingleLine(true);
                col.addView(sub);
                tile.addView(col, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                tile.setTag(new Object[]{icon, name, sub});
            } else {
                tile = (LinearLayout) convert;
                Object[] t = (Object[]) tile.getTag();
                icon = (ImageView) t[0];
                name = (TextView) t[1];
                sub = (TextView) t[2];
            }
            Object[] s = list[pos];
            icon.setImageResource((Integer) s[2]);
            icon.setTag(null);
            boolean online = RadioOnline.isOnline(s);
            if (online) {
                // Radio presa online: logo scaricato dal suo sito (finché non arriva, l'icona della radio).
                final String logo = (String) s[4];
                final ImageView iv = icon;
                iv.setTag(logo);
                Bitmap b = RadioOnline.logo(logo);
                if (b != null) iv.setImageBitmap(b);
                else RadioOnline.loadLogo(RadioActivity.this, logo, (u, bm) -> { if (u.equals(iv.getTag())) iv.setImageBitmap(bm); });
            }
            String coverPath = null;
            if (s.length > 3 && "file".equals(s[3])) coverPath = (String) s[1];
            else if (s.length > 3 && "folder".equals(s[3])) {
                // Cartella: copertina del primo brano (spesso è l'album intero).
                for (Object[] f : FILES) if (s[1].equals(f[5])) { coverPath = (String) f[1]; break; }
            }
            if (coverPath != null) {
                // Miniatura della copertina dal tag del brano (se c'è), caricata in background.
                final String path = coverPath;
                final ImageView iv = icon;
                iv.setTag(path);
                Bitmap cover = CoverCache.get(path);
                if (cover != null) iv.setImageBitmap(cover);
                else if (!CoverCache.hasNone(path)) CoverCache.load(path, (p, b) -> {
                    if (b != null && p.equals(iv.getTag())) iv.setImageBitmap(b);
                });
            }
            boolean onAir = isOnAir(s);
            // La copertina del brano (o il logo della radio) in onda diventa un disco che gira.
            // La rotazione la decide solo ensureSpin() guardando il riquadro VISIBILE: qui non la avvio,
            // perché Android usa anche riquadri fuori schermo (es. il primo, per misurare l'elenco).
            if (onAir && player.state() == RadioPlayer.PLAYING) grid.removeCallbacks(spinCheck);
            if (onAir && player.state() == RadioPlayer.PLAYING) grid.post(spinCheck);
            else if (icon == spinIcon) stopSpin();
            String label = (String) s[0];
            if (!(s.length > 3 && ("file".equals(s[3]) || "folder".equals(s[3]) || "up".equals(s[3])))
                    && RadioOnline.isFavorite(label)) label = "⭐ " + label;
            String text = onAir && player.state() == RadioPlayer.PLAYING ? "♪ " + label : label;
            // Riscrivo il testo solo se cambia, così lo scorrimento non riparte da capo a ogni aggiornamento.
            if (!text.contentEquals(name.getText())) name.setText(text);
            boolean folder = s.length > 4 && "folder".equals(s[3]);
            // Radio che non risponde (e senza indirizzo nuovo): mappamondo rosso e "offline".
            boolean offline = !folder && !(s.length > 3 && "file".equals(s[3])) && RadioOnline.isOffline((String) s[0]);
            // Ogni radio dice se funziona: "🌐 online", oppure mappamondo rosso e "offline".
            boolean station = !folder && !(s.length > 3 && ("file".equals(s[3]) || "up".equals(s[3])));
            sub.setVisibility(folder || station ? View.VISIBLE : View.GONE);
            sub.setTextColor(offline ? 0xFFE57373 : TEXT_DIM);
            sub.setCompoundDrawablePadding(dp(4));
            sub.setCompoundDrawablesRelativeWithIntrinsicBounds(offline ? R.drawable.ic_globe_off : 0, 0, 0, 0);
            if (folder) sub.setText(s[4] + (((Integer) s[4]) == 1 ? " brano" : " brani"));
            else if (offline) sub.setText("offline");
            else if (station) sub.setText("🌐 online");
            name.setTextColor(onAir ? accent : 0xFFFFFFFF);
            GradientDrawable g = new GradientDrawable();
            g.setColor(onAir ? (accent & 0x00FFFFFF) | 0x33000000 : 0xCC0A0F16);
            g.setStroke(onAir ? dp(2) : 1, onAir ? accent : 0x33FFFFFF);
            g.setCornerRadius(dp(12));
            tile.setBackground(g);
            return tile;
        }
    }

    /** Misure in dp moltiplicate per la scala dello schermo (vedi uiScale). */
    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v * uiScale(),
                getResources().getDisplayMetrics()));
    }

    /** Dimensione del testo in sp, anche questa in scala con lo schermo. */
    private void textSize(TextView t, float sp) {
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp * uiScale());
    }

    private float uiScaleValue;

    /**
     * Grafica proporzionata alla risoluzione: la disposizione è pensata per uno schermo largo
     * DESIGN_WIDTH_DP (così la riga dei comandi ci sta tutta). Su schermi più stretti in dp (es. un TV
     * 4K o un 65" con densità alta) tutto si rimpicciolisce, su quelli più larghi si ingrandisce.
     * Sui telefoni resta 1 (lì le righe scorrono di lato e il testo non deve diventare minuscolo).
     */
    private float uiScale() {
        if (uiScaleValue > 0) return uiScaleValue;
        android.content.res.Configuration c = getResources().getConfiguration();
        float s = 1f;
        if (c.screenWidthDp >= 900 && !isPhone()) {
            s = Math.min(c.screenWidthDp / DESIGN_WIDTH_DP, c.screenHeightDp / DESIGN_HEIGHT_DP);
            s = Math.max(0.7f, Math.min(1.8f, s));
        }
        uiScaleValue = s;
        return s;
    }


    // ---------------------------------------------------------------- interfaccia cellulare

    private Boolean phoneUi;

    /**
     * True sul cellulare: schermo touch, non è un TV e lo schermo è stretto (meno di 600dp sul lato corto).
     * Su TV e box resta l'interfaccia da telecomando. Per le prove: extra "phoneui" = true.
     */
    private boolean isPhone() {
        if (phoneUi != null) return phoneUi;
        android.content.res.Configuration c = getResources().getConfiguration();
        PackageManager pm = getPackageManager();
        boolean tv = (c.uiMode & android.content.res.Configuration.UI_MODE_TYPE_MASK)
                == android.content.res.Configuration.UI_MODE_TYPE_TELEVISION
                || pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK);
        boolean touch = pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN);
        boolean forced = getIntent() != null && getIntent().getBooleanExtra("phoneui", false);
        phoneUi = forced || (!tv && touch && c.smallestScreenWidthDp < 600);
        return phoneUi;
    }

    private static void detach(View v) {
        if (v != null && v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
    }

    /**
     * Pagina per il cellulare, con gli stessi pezzi di quella del TV ma disposti per il dito:
     * in alto titolo, equalizzatore e impostazioni; sotto il pulsante dei generi (menu) e Chiavetta / SD;
     * poi il brano in corso, l'elenco delle radio, i comandi grandi e in fondo casse ed effetti.
     * Niente palla dello strobo (sul telefono coprirebbe l'elenco): restano solo i lampi.
     */
    private FrameLayout phoneLayout() {
        for (View v : new View[]{statusText, stopButton, prevButton, nextButton, muteButton, volText,
                settingsButton, eqButton, tabFiles, tabFav, tabSearch, exitButton, tabGenre, timeRow, grid, fxRow, strobe}) detach(v);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(14), dp(10), dp(14), 0);

        // Titolo e stato, a destra equalizzatore e impostazioni.
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        titleView = title;
        watchTitleWidth(title);
        title.setText("Radio Disco");
        title.setTextColor(0xFFFFFFFF);
        textSize(title, 24);
        title.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        titles.addView(title);
        textSize(statusText, 13);
        titles.addView(statusText);
        head.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(head);

        // Sotto il titolo una riga di pulsanti a sola icona, larghi uguali e alla stessa distanza:
        // Generi (solo le note: il genere aperto si legge sopra, accanto al titolo), Preferiti,
        // Equalizzatore, Chiavetta / SD, Impostazioni.
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(10), 0, dp(2));
        // Esci in fondo, dopo le impostazioni, a sola icona (il primo simbolo della sua scritta, es. "✕").
        exitButton.setText(exitButton.getText().toString().trim().split("\\s+")[0]);
        exitButton.setContentDescription("Esci");
        textSize(exitButton, 17);
        TextView[] icons = {tabGenre, tabFav, tabSearch, eqButton, tabFiles, settingsButton, exitButton};
        for (int i = 0; i < icons.length; i++) {
            TextView b = icons[i];
            b.setMinWidth(0);
            b.setGravity(Gravity.CENTER);
            b.setPadding(dp(8), dp(8), dp(8), dp(8));
            // Icone disegnate (mixer, chiavetta): sopra il testo vuoto, così stanno al centro del pulsante.
            android.graphics.drawable.Drawable ic = b.getCompoundDrawables()[0];
            if (ic != null) {
                b.setCompoundDrawables(null, ic, null, null);
                b.setPadding(0, (dp(48) - ic.getBounds().height()) / 2, 0, 0);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1f);
            if (i > 0) lp.leftMargin = dp(8);
            row.addView(b, lp);
        }        root.addView(row);
        root.addView(timeRow);
        grid.setColumnWidth(dp(240)); // in verticale una o due colonne, in orizzontale tre o quattro
        grid.setHorizontalSpacing(dp(8));
        grid.setVerticalSpacing(dp(8));
        root.addView(grid, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Comandi grandi, centrati: ⏮ ■ ⏭ · muto, volume −, volume +.
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER);
        bar.setPadding(0, dp(6), 0, dp(6));
        TextView down = iconButton("🔉", "Volume meno", v -> adjust(AudioManager.ADJUST_LOWER));
        TextView up = iconButton("🔊", "Volume più", v -> adjust(AudioManager.ADJUST_RAISE));
        for (TextView b : new TextView[]{prevButton, stopButton, nextButton, muteButton, down, up}) {
            textSize(b, 19);
            b.setMinWidth(dp(52));
            b.setPadding(dp(10), dp(8), dp(10), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = dp(4);
            lp.rightMargin = dp(4);
            bar.addView(b, lp);
            // La percentuale del volume sta al centro, tra Muto e Volume −; larghezza fissa così i
            // pulsanti non si spostano quando compare.
            if (b == muteButton) {
                volText.setPadding(0, 0, 0, 0);
                bar.addView(volText, new LinearLayout.LayoutParams(dp(86), ViewGroup.LayoutParams.WRAP_CONTENT));
            }
        }
        root.addView(bar);

        // Casse più piccole ai lati della barra degli effetti.
        for (View s : new View[]{speakerL, speakerR}) {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) s.getLayoutParams();
            lp.width = dp(60);
            if (s == speakerL) lp.rightMargin = dp(10); else lp.leftMargin = dp(10);
            s.setLayoutParams(lp);
        }
        LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(96));
        flp.bottomMargin = dp(10);
        root.addView(fxRow, flp);
        fitFxToOrientation(); // in orizzontale niente casse ed effetti: spazio alle radio

        FrameLayout frame = new FrameLayout(this);
        frame.addView(root, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        frame.addView(strobe, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        return frame;
    }
    private static final float DESIGN_WIDTH_DP = 1200f, DESIGN_HEIGHT_DP = 640f;
}
