package it.tvbox.radiodisco;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Tutte le radio arrivano dall'elenco pubblico Radio Browser: per ogni genere le radio italiane più votate
 * che funzionano. Nell'app non c'è nessun indirizzo scritto a mano. Gli elenchi restano salvati e si
 * riscaricano una volta al giorno quando si apre il genere: così ogni radio ha sempre l'indirizzo che
 * Radio Browser ha per quella stessa radio (non si cercano mai "radio con lo stesso nome").
 * Voce: {nome, indirizzo, logo disegnato, "web" oppure "aac", indirizzo del logo sul sito, id Radio Browser}.
 */
final class RadioOnline {

    interface Listener { void onUpdated(int genre); }

    /** Cosa chiedere a Radio Browser per ogni genere (stesso ordine dei generi): "tag:x" o "state:x". */
    private static final String[] QUERY = {
            "",
            "regions", // Regioni: tutte le radio italiane, divise per regione (vedi REGION_KEYS)
            "tags:italian pop|musica italiana|italian|italian music|classic italian pop",
            "tags:pop|hits|top 40|top40|top hits",
            "tags:dance|disco|italo disco",
            "tags:house|electronic|electronica|techno",
            "tags:rock|classic rock|pop rock|alternative rock|indie rock|hard rock|alternative",
            "tags:60s|70s|70's",
            "tags:80s|80's",
            "tags:90s",
            "tags:2000s|00s",
            "tags:oldies|classic hits",
            "tags:jazz|soul|smooth jazz|blues",
            "tags:funk|funky|r&b",
            "tags:lounge|chillout|ambient|easy listening",
            "tags:hiphop|hip hop|rap",
            "tags:latin|world music|reggae",
            "tags:classical",
            // Anche le etichette composte usate dalle radio italiane (es. Radio 24 ha "news talk").
            "tags:news|talk|sport|sports news|news talk|local news|sports|information|informazione|politics"
                    + "|talk & speech|news talk music|political talk|calcio|talk radio|sports talk|soccer news"
                    + "|world news|international news|live sports",
            // Rock'n'Roll: in Italia su Radio Browser sono pochissime, quindi prendo quelle di tutto il mondo.
            "worldtags:rock n roll|rock and roll|rock'n'roll|rock & roll|rocknroll|rockabilly|50s|doo wop"};
    /**
     * Radio spostate a mano in un genere (id Radio Browser → genere), perché su Radio Browser non hanno la
     * regione o le etichette giuste. Compaiono solo in quel genere e vengono tolte da tutti gli altri.
     */
    private static final String[][] MOVED = {
            {"03274531-3ede-4780-8466-bd023684a581", "1", "Sardegna"}, // Radio Sintony (Cagliari) → Regioni, Sardegna
    };

    private static int movedTo(String uuid) {
        for (String[] m : MOVED) if (m[0].equals(uuid)) return Integer.parseInt(m[1]);
        return -1;
    }

    // ---------------------------------------------------------------- regioni

    /** Genere "Regioni": mostra le radio della regione scelta. */
    static final int REGION_GENRE = 1;
    static final String[] REGION_NAMES = {"Abruzzo", "Basilicata", "Calabria", "Campania", "Emilia-Romagna",
            "Friuli-Venezia Giulia", "Lazio", "Liguria", "Lombardia", "Marche", "Molise", "Piemonte", "Puglia",
            "Sardegna", "Sicilia", "Toscana", "Trentino-Alto Adige", "Umbria", "Valle d'Aosta", "Veneto"};
    /**
     * Icona di ogni regione (stesso ordine di REGION_NAMES), da qualcosa di tipico: orso marsicano, Sassi di
     * Matera, peperoncino, pizza, parmigiano, vino del Collio, Colosseo, ancora, Milano, mare Adriatico,
     * grano, cioccolato di Torino, ulivi, isola, Etna, vino toscano, mele, colomba di Assisi, monti, gondola.
     */
    static final String[] REGION_ICONS = {"🐻", "🏘️", "🌶️", "🍕", "🧀", "🍇", "🏛️", "⚓", "🏙️", "🌊", "🌾", "🍫",
            "🫒", "🎭", "🌋", "🍷", "🍎", "🕊️", "🏔️", "🛶"};

    /** Icona disegnata (al posto dell'emoji) per le regioni senza un'emoji adatta: Sardegna = maschera dei Mamuthones. */
    static int regionIconRes(int r) {
        return r == 13 ? R.drawable.ic_mamuthones : 0;
    }
    /**
     * Parole che indicano la regione (nome della regione in italiano e inglese, capoluoghi e città), cercate
     * nella "regione" scritta su Radio Browser e, se lì non c'è, nel nome della radio.
     * Friuli prima del Veneto, così "Friuli Venezia Giulia" non finisce in Veneto per "Venezia".
     */
    private static final String[][] REGION_KEYS = {
            {"abruzzo", "pescara", "chieti", "teramo", "aquila", "avezzano", "lanciano", "vasto"},
            {"basilicata", "potenza", "matera", "lucania"},
            {"calabria", "cosenza", "catanzaro", "reggio calabria", "crotone", "vibo valentia", "lamezia"},
            {"campania", "napoli", "naples", "salerno", "caserta", "avellino", "benevento", "nola", "pozzuoli",
                    "torre del greco", "irpinia", "sannio", "ischia", "sorrento", "amalfi"},
            {"emilia", "romagna", "bologna", "bolog", "modena", "parma", "reggio emilia", "ferrara", "ravenna", "rimini",
                    "forli", "cesena", "piacenza", "carpi", "soliera", "imola", "riccione"},
            {"friuli", "venezia giulia", "fvg", "trieste", "udine", "pordenone", "gorizia"},
            {"lazio", "roma", "rome", "latina", "frosinone", "viterbo", "rieti", "nettuno", "ostia", "fiumicino",
                    "civitavecchia", "ciociaria"},
            {"liguria", "genova", "genoa", "savona", "la spezia", "spezia", "imperia", "sanremo"},
            {"lombardia", "lombardy", "milano", "milan", "bergamo", "brescia", "como", "varese", "monza", "pavia",
                    "cremona", "mantova", "lecco", "lodi", "sondrio", "cantu", "erba", "busto arsizio", "legnano", "brianza"},
            {"marche", "ancona", "pesaro", "urbino", "macerata", "ascoli", "fermo", "senigallia"},
            {"molise", "campobasso", "isernia", "termoli"},
            {"piemonte", "piedmont", "torino", "turin", "novara", "alessandria", "asti", "cuneo", "biella", "vercelli",
                    "verbania"},
            {"puglia", "apulia", "bari", "lecce", "salento", "brindisi", "taranto", "foggia", "barletta", "andria",
                    "trani", "gargano"},
            {"sardegna", "sardinia", "cagliari", "sassari", "nuoro", "oristano", "olbia", "alghero", "gallura",
                    "barbagia", "ogliastra", "carbonia", "iglesias", "quartu"},
            {"sicilia", "sicily", "palermo", "catania", "messina", "siracusa", "syracuse", "trapani", "agrigento",
                    "ragusa", "caltanissetta", "enna", "marsala", "gela"},
            {"toscana", "tuscany", "firenze", "florence", "pisa", "livorno", "siena", "arezzo", "lucca", "prato",
                    "pistoia", "grosseto", "massa", "carrara", "viareggio", "versilia"},
            {"trentino", "alto adige", "sudtirol", "suedtirol", "south tyrol", "tirol", "bolzano", "bozen", "trento",
                    "merano", "bressanone"},
            {"umbria", "perugia", "terni", "foligno", "assisi", "spoleto"},
            {"valle d aosta", "aosta", "vallee d aoste"},
            {"veneto", "venezia", "venice", "verona", "padova", "padua", "vicenza", "treviso", "rovigo", "belluno",
                    "mestre", "jesolo", "albignasego", "bassano"}};
    /** Sigle delle province, solo quando la "regione" su Radio Browser è proprio una sigla (es. "MI", "FI"). */
    private static final String[] PROVINCE_CODES = {
            "AQ CH PE TE", "MT PZ", "CS CZ KR RC VV", "AV BN CE NA SA", "BO FC FE MO PC PR RA RE RN",
            "GO PN TS UD", "FR LT RI RM VT", "GE IM SP SV", "BG BS CO CR LC LO MN MI MB PV SO VA", "AN AP FM MC PU",
            "CB IS", "AL AT BI CN NO TO VB VC", "BA BT BR FG LE TA", "CA NU OR SS SU CI VS OG OT",
            "AG CL CT EN ME PA RG SR TP", "AR FI GR LI LU MS PI PO PT SI", "BZ TN", "PG TR", "AO",
            "BL PD RO TV VE VR VI"};
    /** Parole troppo comuni per cercarle nel NOME della radio (vanno bene solo nella regione indicata). */
    private static final Set<String> NAME_SKIP = new HashSet<>(java.util.Arrays.asList(
            "erba", "fermo", "massa", "enna", "gela", "lodi", "asti", "como", "vasto", "trani", "nola", "prato",
            "tirol", "ostia", "latina", "potenza", "bolog", "marche"));

    /** Regione (indice di REGION_NAMES) dalla regione scritta su Radio Browser o dal nome; -1 se non si capisce. */
    static int regionOf(String state, String name) {
        String st = state == null ? "" : state.trim();
        if (st.length() == 2 || (st.length() > 2 && st.matches(".*\\([A-Za-z]{2}\\).*"))) {
            String code = st.length() == 2 ? st.toUpperCase() : st.replaceAll(".*\\(([A-Za-z]{2})\\).*", "$1").toUpperCase();
            for (int r = 0; r < PROVINCE_CODES.length; r++)
                if ((" " + PROVINCE_CODES[r] + " ").contains(" " + code + " ")) {
                    int byWord = match(st, false);
                    return byWord >= 0 ? byWord : r;
                }
        }
        int r = match(st, false);
        return r >= 0 ? r : match(name, true);
    }

    private static int match(String text, boolean isName) {
        if (text == null || text.isEmpty()) return -1;
        String t = " " + java.text.Normalizer.normalize(text.toLowerCase(), java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[^a-z0-9]+", " ").trim() + " ";
        for (int r = 0; r < REGION_KEYS.length; r++)
            for (String k : REGION_KEYS[r]) {
                if (isName && NAME_SKIP.contains(k)) continue;
                if (t.contains(" " + k + " ")) return r;
            }
        return -1;
    }

    private static Object[][][] regions;            // radio di ogni regione (A–Z)
    private static int region = -1;                 // regione scelta (indice di REGION_NAMES)

    /** Regione mostrata nel genere Regioni (all'inizio la Sardegna, che prima era un genere a sé). */
    static int selectedRegion() {
        if (region < 0) region = prefs == null ? 13 : prefs.getInt("region_idx", 13);
        return Math.max(0, Math.min(REGION_NAMES.length - 1, region));
    }

    /** Sceglie la regione: il genere Regioni (tabs[1]) diventa l'elenco delle sue radio. */
    static synchronized void selectRegion(int r) {
        region = Math.max(0, Math.min(REGION_NAMES.length - 1, r));
        if (prefs != null) prefs.edit().putInt("region_idx", region).apply();
        if (tabs != null && regions != null) tabs[REGION_GENRE] = regions[region];
    }

    /** Quante radio ha ogni regione (0 finché l'elenco non è scaricato). */
    static synchronized int[] regionCounts() {
        int[] n = new int[REGION_NAMES.length];
        if (regions != null) for (int r = 0; r < n.length; r++) n[r] = regions[r].length;
        return n;
    }

    /** Voci di un genere dall'elenco salvato: per Regioni divide per regione e dà quella scelta. */
    private static Object[][] rowsFor(int g, String json) {
        if (g != REGION_GENRE) return rows(json);
        List<List<Object[]>> by = new ArrayList<>();
        List<Set<String>> seen = new ArrayList<>();
        for (int r = 0; r < REGION_NAMES.length; r++) { by.add(new ArrayList<>()); seen.add(new HashSet<>()); }
        if (json != null) try {
            JSONArray a = new JSONArray(json);
            for (int i = 0; i < a.length(); i++) {
                JSONArray x = a.getJSONArray(i);
                int r = x.optInt(5, -1);
                if (r < 0 || r >= REGION_NAMES.length) continue;
                String name = x.getString(0), u = x.getString(1);
                if (!seen.get(r).add(key(name)) || !seen.get(r).add(url(u))) continue;
                Integer logo = logoFor(name);
                by.get(r).add(new Object[]{name, u, logo != null ? logo : R.drawable.ic_radio, x.getString(2),
                        logo != null ? "" : x.optString(3, ""), x.optString(4, "")});
            }
        } catch (Exception ignored) { }
        Object[][][] out = new Object[REGION_NAMES.length][][];
        for (int r = 0; r < out.length; r++) out[r] = byName(by.get(r).toArray(new Object[0][]));
        regions = out;
        return out[selectedRegion()];
    }

    private static final String[] SERVERS = {
            "https://de1.api.radio-browser.info", "https://fi1.api.radio-browser.info",
            "https://nl1.api.radio-browser.info", "http://de1.api.radio-browser.info"};
    private static final long DAY = 24L * 60 * 60 * 1000;

    /** Aggiornamento automatico (impostazioni): ogni quante ore riscaricare le radio; 0 = mai, solo a mano. */
    static final String[] UPDATE_NAMES = {"Ogni ora", "Ogni 6 ore", "Ogni 12 ore", "Ogni giorno", "Ogni 3 giorni",
            "Ogni settimana", "Mai (solo a mano)"};
    private static final int[] UPDATE_HOURS = {1, 6, 12, 24, 72, 168, 0};
    static final int UPDATE_DEFAULT = 3;

    /** Intervallo scelto in millisecondi (Mai = praticamente infinito). */
    static long interval() {
        int i = prefs == null ? UPDATE_DEFAULT : prefs.getInt("upd_idx", UPDATE_DEFAULT);
        int h = UPDATE_HOURS[Math.max(0, Math.min(UPDATE_HOURS.length - 1, i))];
        return h == 0 ? Long.MAX_VALUE / 2 : h * 3600000L;
    }

    /** Ogni quanto ricontrollare se una radio risponde (al massimo una volta al giorno, anche con "Mai"). */
    private static long checkInterval() { return Math.min(interval(), DAY); }

    /**
     * Aggiorna TUTTI i generi (e i preferiti) da Radio Browser, uno dopo l'altro in background.
     * Senza force lo fa solo se è passato l'intervallo scelto dall'ultimo aggiornamento generale.
     * done (sul thread principale) riceve quanti generi sono arrivati.
     */
    static void refreshAll(final boolean force, final Listener l, final java.util.function.IntConsumer done) {
        if (prefs == null) return;
        if (!force && System.currentTimeMillis() - prefs.getLong("all_t", 0) < interval()) return;
        synchronized (loading) { if (!loading.add(-1)) return; }
        NET.execute(() -> {
            int ok = 0;
            for (int g = 0; g < QUERY.length; g++) {
                final String json = download(g);
                if (json == null) continue;
                ok++;
                final int gg = g;
                UI.post(() -> {
                    prefs.edit().putString("online_" + gg, json).putLong("online_t_" + gg, System.currentTimeMillis()).apply();
                    synchronized (RadioOnline.class) { tabs[gg] = rowsFor(gg, json); }
                    syncFavorites(json);
                    if (l != null) l.onUpdated(gg);
                });
            }
            final int got = ok;
            UI.post(() -> {
                synchronized (loading) { loading.remove(-1); }
                if (got > 0) prefs.edit().putLong("all_t", System.currentTimeMillis()).apply();
                refreshFavorites(true, null);
                if (done != null) done.accept(got);
            });
        });
    }

    interface SearchResult { void found(String query, Object[][] rows, boolean online); }

    /**
     * Cerca una radio per nome: subito tra quelle già scaricate (generi e preferiti), poi su Radio Browser
     * (prima le italiane, poi le altre, le più votate). cb viene chiamato due volte: online=false e online=true.
     */
    static void search(final String query, final SearchResult cb) {
        final String q = query.trim();
        final String k = key(q);
        List<Object[]> local = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        List<Object[][]> where = new ArrayList<>();
        where.add(favorites());
        if (tabs != null) for (Object[][] t : tabs) where.add(t);
        if (regions != null) for (Object[][] t : regions) where.add(t);
        for (Object[][] t : where) for (Object[] r : t) {
            String n = key((String) r[0]);
            if (!k.isEmpty() && n.contains(k) && seen.add(n)) local.add(r);
        }
        final Object[][] first = local.toArray(new Object[0][]);
        cb.found(q, first, false);
        if (k.isEmpty()) return;
        NET.execute(() -> {
            JSONArray in = null;
            for (String server : SERVERS) {
                try {
                    in = new JSONArray(new String(get(server + "/json/stations/byname/"
                            + URLEncoder.encode(q, "UTF-8").replace("+", "%20")
                            + "?hidebroken=true&order=votes&reverse=true&limit=200", 15000), "UTF-8"));
                    break;
                } catch (Exception ignored) { }
            }
            JSONArray out = new JSONArray();
            if (in != null) {
                // Prima le radio italiane, poi le altre (già ordinate per voti).
                for (int pass = 0; pass < 2; pass++) {
                    for (int i = 0; i < in.length(); i++) {
                        JSONObject o = in.optJSONObject(i);
                        if (o == null) continue;
                        boolean it = "IT".equalsIgnoreCase(o.optString("countrycode", ""));
                        if ((pass == 0) != it) continue;
                        String name = o.optString("name", "").trim().replaceAll("\\s+", " ");
                        String u = o.optString("url_resolved", "").trim();
                        if (name.isEmpty() || !u.startsWith("http") || o.optInt("lastcheckok", 1) != 1) continue;
                        String low = u.toLowerCase();
                        if (low.endsWith(".pls") || low.endsWith(".m3u") || low.endsWith(".xspf") || low.endsWith(".asx")) continue;
                        boolean hls = o.optInt("hls", 0) == 1 || u.contains(".m3u8");
                        String kind = o.optString("codec", "").toUpperCase().startsWith("AAC") && !hls ? "aac" : "web";
                        out.put(new JSONArray().put(name).put(u).put(kind).put(o.optString("favicon", ""))
                                .put(o.optString("stationuuid", "")));
                    }
                }
            }
            final String json = in == null ? null : out.toString();
            UI.post(() -> {
                if (json == null) { cb.found(q, first, true); return; }
                List<Object[]> all = new ArrayList<>();
                Set<String> names = new HashSet<>();
                for (Object[] r : first) { all.add(r); names.add(key((String) r[0])); }
                for (Object[] r : rowsAll(json)) if (names.add(key((String) r[0]))) all.add(r);
                cb.found(q, all.toArray(new Object[0][]), true);
            });
        });
    }

    /** Quante radio diverse ci sono in tutti i generi. */
    static int totalStations() {
        Set<String> s = new HashSet<>();
        if (tabs != null) for (Object[][] t : tabs) for (Object[] r : t) s.add(key((String) r[0]));
        if (regions != null) for (Object[][] t : regions) for (Object[] r : t) s.add(key((String) r[0])); // tutte le regioni
        return s.size();
    }
    private static final int MAX = 60;  // radio al massimo per genere

    private static Object[][][] tabs;   // radio di ogni genere
    private static SharedPreferences prefs;
    private static Map<String, Integer> logos; // nome normalizzato → logo disegnato nell'app
    private static final Set<Integer> loading = new HashSet<>();
    private static final ExecutorService NET = Executors.newSingleThreadExecutor();
    private static final Handler UI = new Handler(Looper.getMainLooper());

    private RadioOnline() { }

    /** Prepara gli elenchi dei generi con le radio già scaricate (vuoti la prima volta). */
    static synchronized Object[][][] tabs(Context c, int genres) {
        if (tabs == null) {
            prefs = c.getApplicationContext().getSharedPreferences("radio", Context.MODE_PRIVATE);
            logos = new HashMap<>();
            for (Object[] l : RadioActivity.LOGHI) logos.put(key((String) l[0]), (Integer) l[1]);
            // Le versioni di prima potevano salvare indirizzi "di ricambio" presi per nome: li tolgo.
            SharedPreferences.Editor e = prefs.edit();
            for (String k : prefs.getAll().keySet()) if (k.startsWith("fix_")) e.remove(k);
            // Elenchi salvati prima della 1.54 senza l'id di Radio Browser: li faccio riscaricare.
            // 1.61: generi nuovi (da Radio Browser, countrycode IT): gli elenchi salvati con i generi vecchi
            // non valgono più.
            if (prefs.getInt("cache_ver", 0) < 3) {
                for (int g = 0; g < 40; g++) { e.remove("online_" + g); e.remove("online_t_" + g); }
                e.putInt("cache_ver", 3);
            }
            // 1.94: radio spostate a mano (MOVED): gli elenchi salvati restano, ma si riscaricano appena aperti.
            if (prefs.getInt("cache_ver", 0) < 4) {
                for (int g = 0; g < 40; g++) e.remove("online_t_" + g);
                e.remove("all_t");
                e.putInt("cache_ver", 4);
            }
            // 2.00: il genere 1 non è più "Sardegna" ma "Regioni" (elenco salvato in un altro formato).
            if (prefs.getInt("cache_ver", 0) < 5) {
                e.remove("online_1");
                e.remove("online_t_1");
                e.putInt("cache_ver", 5);
            }
            // 2.09: Notizie e Sport con più etichette: lo riscarico appena aperto (l'elenco salvato resta).
            if (prefs.getInt("cache_ver", 0) < 6) {
                e.remove("online_t_18");
                e.remove("all_t");
                e.putInt("cache_ver", 6);
            }
            e.apply();
            tabs = new Object[genres][][];
            for (int g = 0; g < genres; g++) tabs[g] = rowsFor(g, prefs.getString("online_" + g, null));
            RadioPlayer.get().setRepair(null);
            RadioPlayer.get().setHealth((name, ok) -> setOffline(name, !ok));
        }
        return tabs;
    }

    /** Elenchi pronti (null finché la pagina o Android Auto non li ha preparati). */
    static synchronized Object[][][] current() { return tabs; }

    /** True se la voce è una radio (presa da Radio Browser). */
    static boolean isOnline(Object[] s) {
        return s.length > 4 && ("web".equals(s[3]) || "aac".equals(s[3])) && s[4] instanceof String;
    }

    /** Riscarica le radio del genere se l'elenco ha più di un giorno (o subito con force). */
    static void refresh(final int g, final boolean force, final Listener l) {
        if (prefs == null || g < 0 || g >= QUERY.length) return;
        boolean empty = tabs[g].length == 0;
        if (!force && !empty && System.currentTimeMillis() - prefs.getLong("online_t_" + g, 0) < interval()) return;
        synchronized (loading) { if (!loading.add(g)) return; }
        NET.execute(() -> {
            String json = download(g);
            UI.post(() -> {
                synchronized (loading) { loading.remove(g); }
                if (json == null) return;
                prefs.edit().putString("online_" + g, json).putLong("online_t_" + g, System.currentTimeMillis()).apply();
                synchronized (RadioOnline.class) { tabs[g] = rowsFor(g, json); }
                syncFavorites(json);
                if (l != null) l.onUpdated(g);
            });
        });
    }

    /** Voci del genere dall'elenco salvato. */
    private static Object[][] rows(String json) {
        List<Object[]> out = new ArrayList<>();
        if (json != null) try {
            JSONArray a = new JSONArray(json);
            Set<String> seen = new HashSet<>();
            for (int i = 0; i < a.length() && out.size() < MAX; i++) {
                JSONArray r = a.getJSONArray(i);
                String name = r.getString(0), u = r.getString(1);
                if (!seen.add(key(name)) || !seen.add(url(u))) continue;
                Integer logo = logoFor(name);
                out.add(new Object[]{name, u, logo != null ? logo : R.drawable.ic_radio, r.getString(2),
                        logo != null ? "" : r.optString(3, ""), r.optString(4, "")});
            }
        } catch (Exception ignored) { }
        // Le 60 più votate, mostrate in ordine alfabetico.
        return byName(out.toArray(new Object[0][]));
    }

    /** Stazioni in ordine alfabetico (italiano, senza badare a maiuscole e accenti). */
    private static Object[][] byName(Object[][] rows) {
        final java.text.Collator c = java.text.Collator.getInstance(java.util.Locale.ITALIAN);
        c.setStrength(java.text.Collator.PRIMARY);
        java.util.Arrays.sort(rows, (x, y) -> c.compare(((String) x[0]).trim(), ((String) y[0]).trim()));
        return rows;
    }

    /** Logo disegnato nell'app per questa radio: stesso nome, oppure il nome più lungo con cui inizia. */
    private static Integer logoFor(String name) {
        String k = key(name);
        Integer exact = logos.get(k);
        if (exact != null) return exact;
        String best = null;
        for (String l : logos.keySet())
            if (l.length() >= 6 && k.startsWith(l) && (best == null || l.length() > best.length())) best = l;
        return best != null ? logos.get(best) : null;
    }

    private static String key(String name) { return name.toLowerCase().replaceAll("[^a-z0-9]", ""); }
    private static String url(String u) { return u.toLowerCase().replaceFirst("^https?://", "").replaceAll("/+$", ""); }

    /** Chiede a Radio Browser le radio italiane del genere; risposta compatta [[nome, url, web|aac, logo, id], …]. */
    private static String download(int g) {
        String q = QUERY[g];
        // Una ricerca per ogni etichetta (o regione); poi unisco, tolgo i doppioni e ordino per voti.
        List<String> paths = new ArrayList<>();
        String base = "/json/stations/search?countrycode=IT&hidebroken=true&order=votes&reverse=true&limit=100";
        try {
            if (q.startsWith("tags:")) {
                for (String t : q.substring(5).split("\\|"))
                    paths.add(base + "&tagExact=true&tag=" + URLEncoder.encode(t, "UTF-8").replace("+", "%20"));
            } else if (q.startsWith("worldtags:")) {
                // Come "tags:" ma da tutto il mondo (non solo radio italiane).
                for (String t : q.substring(10).split("\\|"))
                    paths.add(base.replace("countrycode=IT&", "") + "&tagExact=true&tag="
                            + URLEncoder.encode(t, "UTF-8").replace("+", "%20"));
            } else if (q.startsWith("state:")) {
                for (String t : q.substring(6).split("\\|"))
                    paths.add(base + "&state=" + URLEncoder.encode(t, "UTF-8").replace("+", "%20"));
            } else if ("regions".equals(q)) {
                // Tutte le radio italiane: poi le divido per regione.
                paths.add(base.replace("&limit=100", "&limit=100000"));
            } else {
                paths.add(base);
            }
            // Radio spostate a mano in questo genere.
            for (String[] m : MOVED) if (Integer.parseInt(m[1]) == g) paths.add("/json/stations/byuuid/" + m[0]);
        } catch (Exception e) { return null; }
        Map<String, JSONObject> all = new java.util.LinkedHashMap<>();
        boolean any = false;
        for (String p : paths) {
            for (String server : SERVERS) {
                try {
                    JSONArray in = new JSONArray(new String(get(server + p, 15000), "UTF-8"));
                    for (int i = 0; i < in.length(); i++) {
                        JSONObject o = in.getJSONObject(i);
                        String id = o.optString("stationuuid", o.optString("url_resolved", ""));
                        int to = movedTo(o.optString("stationuuid", ""));
                        if (to >= 0 && to != g) continue; // spostata in un altro genere
                        if (!all.containsKey(id)) all.put(id, o);
                    }
                    any = true;
                    break;
                } catch (Exception ignored) { }
            }
        }
        if (!any) return null;
        List<JSONObject> list = new ArrayList<>(all.values());
        java.util.Collections.sort(list, (x, y) -> Integer.compare(y.optInt("votes", 0), x.optInt("votes", 0)));
        JSONArray out = new JSONArray();
        Set<String> names = new HashSet<>();
        for (JSONObject o : list) {
            String name = o.optString("name", "").trim().replaceAll("\\s+", " ");
            String u = o.optString("url_resolved", "").trim();
            if (name.isEmpty() || !u.startsWith("http") || !names.add(key(name))) continue;
            if (o.optInt("lastcheckok", 1) != 1) continue;
            String codec = o.optString("codec", "").toUpperCase();
            boolean hls = o.optInt("hls", 0) == 1 || u.contains(".m3u8");
            String low = u.toLowerCase();
            if (low.endsWith(".pls") || low.endsWith(".m3u") || low.endsWith(".xspf") || low.endsWith(".asx")) continue;
            String kind = codec.startsWith("AAC") && !hls ? "aac" : "web";
            JSONArray row = new JSONArray().put(name).put(u).put(kind).put(o.optString("favicon", ""))
                    .put(o.optString("stationuuid", ""));
            if (g == REGION_GENRE) {
                // Regione: quella scritta su Radio Browser (o la città), altrimenti dal nome; spostate a mano prima.
                int r = regionOf(o.optString("state", ""), name);
                for (String[] m : MOVED)
                    if (m.length > 2 && m[0].equals(o.optString("stationuuid", "")))
                        r = java.util.Arrays.asList(REGION_NAMES).indexOf(m[2]);
                if (r < 0) continue; // regione sconosciuta: resta solo nei generi e nella ricerca
                row.put(r);
            }
            out.put(row);
        }
        return out.toString();
    }
    private static byte[] get(String u, int timeout) throws Exception {
        HttpURLConnection c = AdtsPlayer.open(u, timeout, timeout, "RadioDisco/1.0", null);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                b.write(buf, 0, n);
                if (b.size() > 4 * 1024 * 1024) break;
            }
            return b.toByteArray();
        } finally {
            c.disconnect();
        }
    }

    // ---------------------------------------------------------------- preferiti

    private static Object[][] favs;   // radio preferite (stesso formato delle voci dei generi)

    /** Radio preferite, nell'ordine in cui sono state aggiunte. */
    static synchronized Object[][] favorites() {
        if (favs == null) favs = prefs == null ? new Object[0][] : byName(rowsAll(prefs.getString("favs", null)));
        return favs;
    }

    static boolean isFavorite(String name) {
        if (name == null) return false;
        String k = key(name);
        for (Object[] f : favorites()) if (k.equals(key((String) f[0]))) return true;
        return false;
    }

    /** Aggiunge o toglie la radio dai preferiti; true se ora è tra i preferiti. */
    static synchronized boolean toggleFavorite(Object[] s) {
        JSONArray a = favJson(), out = new JSONArray();
        String k = key((String) s[0]);
        boolean removed = false;
        try {
            for (int i = 0; i < a.length(); i++) {
                JSONArray r = a.getJSONArray(i);
                if (k.equals(key(r.getString(0)))) removed = true; else out.put(r);
            }
        } catch (Exception ignored) { }
        if (!removed) {
            String logo = s.length > 4 && s[4] instanceof String ? (String) s[4] : "";
            String uuid = s.length > 5 && s[5] instanceof String ? (String) s[5] : "";
            String kind = s.length > 3 && "aac".equals(s[3]) ? "aac" : "web";
            out.put(new JSONArray().put(s[0]).put(s[1]).put(kind).put(logo).put(uuid));
        }
        saveFavs(out);
        return !removed;
    }

    /** Chi mostra i preferiti (Android Auto) viene avvisato quando cambiano, da qualunque parte. */
    static volatile Runnable favListener;

    /** Salva l'ultima radio avviata (per riprenderla al prossimo avvio, es. in auto). */
    static void rememberLast(Object[] s) {
        if (prefs == null || s == null || s.length < 2) return;
        try {
            String logo = s.length > 4 && s[4] instanceof String ? (String) s[4] : "";
            String uuid = s.length > 5 && s[5] instanceof String ? (String) s[5] : "";
            String kind = s.length > 3 && "aac".equals(s[3]) ? "aac" : "web";
            prefs.edit().putString("last_row", new JSONArray().put(s[0]).put(s[1]).put(kind).put(logo).put(uuid).toString())
                    .apply();
        } catch (Exception ignored) { }
    }

    /** Ultima radio avviata (null se non ce n'è). */
    static Object[] lastStation() {
        if (prefs == null) return null;
        Object[][] r = rowsAll("[" + prefs.getString("last_row", "") + "]");
        return r.length > 0 ? r[0] : null;
    }

    private static JSONArray favJson() {
        try { return new JSONArray(prefs.getString("favs", "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    private static void saveFavs(JSONArray a) {
        // Scritto subito su disco (commit): in auto il processo può essere chiuso appena si scollega il telefono.
        prefs.edit().putString("favs", a.toString()).commit();
        favs = byName(rowsAll(a.toString()));
        Runnable l = favListener;
        if (l != null) UI.post(l);
    }

    /** Come rows(), ma senza limite di numero. */
    private static Object[][] rowsAll(String json) {
        List<Object[]> out = new ArrayList<>();
        if (json != null) try {
            JSONArray a = new JSONArray(json);
            for (int i = 0; i < a.length(); i++) {
                JSONArray r = a.getJSONArray(i);
                String name = r.getString(0);
                Integer logo = logoFor(name);
                out.add(new Object[]{name, r.getString(1), logo != null ? logo : R.drawable.ic_radio, r.getString(2),
                        logo != null ? "" : r.optString(3, ""), r.optString(4, "")});
            }
        } catch (Exception ignored) { }
        return out.toArray(new Object[0][]);
    }

    /**
     * Tiene aggiornati gli indirizzi dei preferiti con quelli che Radio Browser dà per la STESSA radio
     * (stesso id di Radio Browser, mai "una radio con lo stesso nome").
     */
    private static synchronized void syncFavorites(String json) {
        try {
            JSONArray fresh = new JSONArray(json), a = favJson();
            boolean changed = false;
            for (int i = 0; i < a.length(); i++) {
                JSONArray f = a.getJSONArray(i);
                String id = f.optString(4, "");
                if (id.isEmpty()) continue;
                for (int j = 0; j < fresh.length(); j++) {
                    JSONArray r = fresh.getJSONArray(j);
                    if (!id.equals(r.optString(4, ""))) continue;
                    if (!r.getString(1).equals(f.getString(1)) || !r.getString(2).equals(f.getString(2))) {
                        f.put(1, r.getString(1)).put(2, r.getString(2)).put(3, r.optString(3, ""));
                        changed = true;
                    }
                    break;
                }
            }
            if (changed) saveFavs(a);
        } catch (Exception ignored) { }
    }

    /** Una volta al giorno chiede a Radio Browser gli indirizzi attuali dei preferiti (per id). */
    static void refreshFavorites(final Runnable done) { refreshFavorites(false, done); }

    static void refreshFavorites(final boolean force, final Runnable done) {
        if (prefs == null || (!force && System.currentTimeMillis() - prefs.getLong("favs_t", 0) < interval())) return;
        final StringBuilder ids = new StringBuilder();
        JSONArray a = favJson();
        for (int i = 0; i < a.length(); i++) {
            String id = a.optJSONArray(i) != null ? a.optJSONArray(i).optString(4, "") : "";
            if (!id.isEmpty()) ids.append(ids.length() > 0 ? "," : "").append(id);
        }
        if (ids.length() == 0) return;
        NET.execute(() -> {
            String json = null;
            for (String server : SERVERS) {
                try {
                    JSONArray in = new JSONArray(new String(get(server + "/json/stations/byuuid?uuids=" + ids, 15000), "UTF-8"));
                    JSONArray out = new JSONArray();
                    for (int i = 0; i < in.length(); i++) {
                        JSONObject o = in.getJSONObject(i);
                        String u = o.optString("url_resolved", "").trim();
                        if (!u.startsWith("http")) continue;
                        boolean hls = o.optInt("hls", 0) == 1 || u.contains(".m3u8");
                        String kind = o.optString("codec", "").toUpperCase().startsWith("AAC") && !hls ? "aac" : "web";
                        out.put(new JSONArray().put(o.optString("name", "")).put(u).put(kind)
                                .put(o.optString("favicon", "")).put(o.optString("stationuuid", "")));
                    }
                    json = out.toString();
                    break;
                } catch (Exception ignored) { }
            }
            final String res = json;
            UI.post(() -> {
                if (res == null) return;
                prefs.edit().putLong("favs_t", System.currentTimeMillis()).apply();
                syncFavorites(res);
                if (done != null) done.run();
            });
        });
    }

    // ---------------------------------------------------------------- radio offline (mappamondo rosso)

    private static final ExecutorService CHECK = Executors.newSingleThreadExecutor();
    private static final Set<Integer> checking = new HashSet<>();

    /** True se la radio è segnata offline (l'ultimo controllo o l'ultimo ascolto non è andato). */
    static boolean isOffline(String name) {
        return prefs != null && name != null && prefs.getLong("off_" + key(name), 0) > 0;
    }

    static void setOffline(String name, boolean off) {
        if (prefs == null || name == null) return;
        String k = "off_" + key(name);
        if (off) prefs.edit().putLong(k, System.currentTimeMillis()).putLong("chk_" + key(name), System.currentTimeMillis()).apply();
        else if (prefs.contains(k)) prefs.edit().remove(k).apply();
    }

    /**
     * Controllo delle radio di un genere (una volta al giorno per radio, in background): quelle che non
     * rispondono diventano offline, quelle che rispondono tornano normali. Nessun indirizzo viene cambiato.
     */
    static void checkGenre(final int g, final Listener l) {
        if (prefs == null || g < 0 || g >= tabs.length) return;
        synchronized (checking) { if (!checking.add(g)) return; }
        final Object[][] list = tabs[g].clone();
        CHECK.execute(() -> {
            try {
                for (Object[] s : list) {
                    final String name = (String) s[0], u = (String) s[1];
                    if (System.currentTimeMillis() - prefs.getLong("chk_" + key(name), 0) < checkInterval()) continue;
                    final boolean ok = answers(u);
                    UI.post(() -> {
                        prefs.edit().putLong("chk_" + key(name), System.currentTimeMillis()).apply();
                        boolean was = isOffline(name);
                        setOffline(name, !ok);
                        if (was != isOffline(name)) l.onUpdated(g);
                    });
                }
            } finally {
                UI.post(() -> { synchronized (checking) { checking.remove(g); } });
            }
        });
    }

    /** True se l'indirizzo risponde con dell'audio (o con una playlist HLS). */
    private static boolean answers(String u) {
        HttpURLConnection c = null;
        try {
            c = AdtsPlayer.open(u, 8000, 8000, "RadioDisco/1.0", null);
            if (c.getResponseCode() / 100 != 2) return false;
            String ct = String.valueOf(c.getContentType()).toLowerCase();
            InputStream in = c.getInputStream();
            byte[] buf = new byte[4096];
            int tot = 0, n;
            while (tot < buf.length && (n = in.read(buf, tot, buf.length - tot)) > 0) tot += n;
            return ct.contains("audio") || ct.contains("mpegurl") || ct.contains("ogg")
                    || new String(buf, 0, Math.min(tot, 7), "ISO-8859-1").startsWith("#EXTM3U")
                    || (ct.contains("octet") && tot >= 2000);
        } catch (Exception e) {
            return false;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    // ---------------------------------------------------------------- loghi delle radio online

    interface LogoCallback { void onLogo(String url, Bitmap b); }

    private static final LruCache<String, Bitmap> LOGOS = new LruCache<String, Bitmap>(6 * 1024 * 1024) {
        @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); }
    };
    private static final Set<String> NO_LOGO = new HashSet<>();
    private static final Set<String> LOGO_PENDING = new HashSet<>();
    private static final ExecutorService LOGO_NET = Executors.newFixedThreadPool(2);

    static Bitmap logo(String url) { return url == null || url.isEmpty() ? null : LOGOS.get(url); }

    /** Logo della radio online: dalla memoria, dal disco o scaricato (cb sul thread principale, solo se trovato). */
    static void loadLogo(Context c, final String url, final LogoCallback cb) {
        if (url == null || url.isEmpty() || !url.startsWith("http")) return;
        Bitmap b = LOGOS.get(url);
        if (b != null) { cb.onLogo(url, b); return; }
        synchronized (LOGO_PENDING) { if (NO_LOGO.contains(url) || !LOGO_PENDING.add(url)) return; }
        final File dir = new File(c.getCacheDir(), "logos");
        LOGO_NET.execute(() -> {
            Bitmap res = null;
            File f = new File(dir, Integer.toHexString(url.hashCode()) + ".png");
            try {
                if (f.exists()) res = BitmapFactory.decodeFile(f.getPath());
                if (res == null) {
                    byte[] data = get(url, 10000);
                    BitmapFactory.Options o = new BitmapFactory.Options();
                    o.inJustDecodeBounds = true;
                    BitmapFactory.decodeByteArray(data, 0, data.length, o);
                    int sample = 1;
                    while (Math.min(o.outWidth, o.outHeight) / (sample * 2) >= 128) sample *= 2;
                    o = new BitmapFactory.Options();
                    o.inSampleSize = sample;
                    Bitmap raw = BitmapFactory.decodeByteArray(data, 0, data.length, o);
                    if (raw != null) {
                        int side = Math.max(raw.getWidth(), raw.getHeight());
                        float s = Math.min(1f, 128f / side);
                        res = s < 1f ? Bitmap.createScaledBitmap(raw, Math.max(1, Math.round(raw.getWidth() * s)),
                                Math.max(1, Math.round(raw.getHeight() * s)), true) : raw;
                        dir.mkdirs();
                        try (FileOutputStream os = new FileOutputStream(f)) { res.compress(Bitmap.CompressFormat.PNG, 100, os); }
                    }
                }
            } catch (Throwable ignored) { }
            final Bitmap done = res;
            UI.post(() -> {
                synchronized (LOGO_PENDING) { LOGO_PENDING.remove(url); if (done == null) NO_LOGO.add(url); }
                if (done != null) { LOGOS.put(url, done); cb.onLogo(url, done); }
            });
        });
    }
}
