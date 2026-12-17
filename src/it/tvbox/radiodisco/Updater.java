package it.tvbox.radiodisco;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * Aggiornamenti dell'app da GitHub: legge l'ultima versione pubblicata (Releases), e se è più nuova
 * chiede se aggiornare, scarica l'APK e lo fa installare ad Android (l'utente conferma l'installazione).
 * L'APK nuovo deve essere firmato con la stessa chiave (RadioDisco.keystore), altrimenti Android lo rifiuta.
 */
final class Updater {

    /** Repository pubblico con le versioni dell'APK (proprietario/nome). */
    static final String REPO = "nervino666/RadioDisco";
    static final String ACTION_STATUS = "it.tvbox.radiodisco.INSTALL_STATUS";
    private static final long DAY = 24L * 60 * 60 * 1000;
    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static boolean busy;

    private Updater() { }

    /** All'avvio: al massimo una volta al giorno, in silenzio se non c'è niente di nuovo. */
    static void checkDaily(Activity a, SharedPreferences prefs) {
        // Quante volte è stato scaricato l'APK da GitHub (al massimo ogni 6 ore): dato pubblico di GitHub,
        // l'app non manda niente di suo.
        if (System.currentTimeMillis() - prefs.getLong("dl_t", 0) > DAY / 4) refreshDownloads(prefs, null);
        if (System.currentTimeMillis() - prefs.getLong("app_upd_t", 0) < DAY) return;
        prefs.edit().putLong("app_upd_t", System.currentTimeMillis()).apply();
        check(a, false);
    }

    /** Download totali di tutte le versioni su GitHub (-1 se non ancora letti). */
    static int downloads(SharedPreferences prefs) { return prefs.getInt("dl_count", -1); }

    /** Rilegge da GitHub la somma dei download di tutte le versioni; done (sul thread principale) se cambia. */
    static void refreshDownloads(final SharedPreferences prefs, final Runnable done) {
        new Thread(() -> {
            try {
                int tot = 0;
                for (int page = 1; page <= 5; page++) {
                    JSONArray rel = new JSONArray(new String(get("https://api.github.com/repos/" + REPO
                            + "/releases?per_page=100&page=" + page), "UTF-8"));
                    for (int i = 0; i < rel.length(); i++) {
                        JSONArray as = rel.getJSONObject(i).optJSONArray("assets");
                        if (as != null) for (int k = 0; k < as.length(); k++) tot += as.getJSONObject(k).optInt("download_count", 0);
                    }
                    if (rel.length() < 100) break;
                }
                final int n = tot;
                UI.post(() -> {
                    prefs.edit().putInt("dl_count", n).putLong("dl_t", System.currentTimeMillis()).apply();
                    if (done != null) done.run();
                });
            } catch (Exception ignored) { }
        }, "radio-downloads").start();
    }

    /** Controlla adesso; manual = dalle Impostazioni (dice anche "hai già l'ultima versione"). */
    static void check(final Activity a, final boolean manual) {
        if (busy) return;
        busy = true;
        if (manual) toast(a, "Controllo gli aggiornamenti…");
        new Thread(() -> {
            String tag = null, apk = null, notes = "";
            try {
                JSONObject o = new JSONObject(new String(get("https://api.github.com/repos/" + REPO + "/releases/latest"), "UTF-8"));
                tag = o.optString("tag_name", "").replaceFirst("^[vV]", "");
                notes = o.optString("body", "");
                JSONArray as = o.optJSONArray("assets");
                if (as != null) for (int i = 0; i < as.length(); i++) {
                    JSONObject x = as.getJSONObject(i);
                    if (x.optString("name", "").toLowerCase().endsWith(".apk")) { apk = x.optString("browser_download_url"); break; }
                }
            } catch (Exception ignored) { }
            final String t = tag, url = apk, body = notes;
            UI.post(() -> {
                busy = false;
                if (a.isFinishing() || a.isDestroyed()) return;
                if (t == null || url == null) { if (manual) toast(a, "Non riesco a controllare gli aggiornamenti: riprova più tardi"); return; }
                String mine = version(a);
                if (compare(t, mine) <= 0) { if (manual) toast(a, "Hai già l'ultima versione (" + mine + ")"); return; }
                ask(a, t, url, body);
            });
        }, "radio-update-check").start();
    }

    private static void ask(final Activity a, final String ver, final String url, String notes) {
        String msg = "È disponibile Radio Disco " + ver + " (ora hai la " + version(a) + ").";
        if (notes != null && !notes.trim().isEmpty()) msg += "\n\nNovità:\n" + notes.trim();
        new AlertDialog.Builder(a, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle("Nuova versione")
                .setMessage(msg)
                // Piccola attesa: col telecomando l'OK che chiude questa finestra non deve "premere" anche la prossima.
                .setPositiveButton("Aggiorna", (d, w) -> UI.postDelayed(() -> {
                    if (!a.isFinishing() && !a.isDestroyed()) start(a, url);
                }, 500))
                .setNegativeButton("Più tardi", null)
                .show();
    }

    /** Serve il permesso "Installa app sconosciute" per Radio Disco: se manca, apro la pagina dove si attiva. */
    private static void start(final Activity a, final String url) {
        if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(a, android.R.style.Theme_Material_Dialog_Alert)
                    .setTitle("Permesso necessario")
                    .setMessage("Per aggiornarsi da sola Radio Disco deve poter installare app.\n\n"
                            + "Nella pagina che si apre attiva \"Consenti da questa fonte\", poi torna qui e "
                            + "scegli di nuovo ⚙ → Controlla aggiornamenti.")
                    .setPositiveButton("Apri", (d, w) -> {
                        try {
                            a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + a.getPackageName())));
                        } catch (Exception e) {
                            try { a.startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS)); } catch (Exception ignored) { }
                        }
                        a.getSharedPreferences("radio", Activity.MODE_PRIVATE).edit().remove("app_upd_t").apply();
                    })
                    .setNegativeButton("Annulla", null)
                    .show();
            return;
        }
        toast(a, "Scarico l'aggiornamento…");
        new Thread(() -> {
            File f = new File(a.getCacheDir(), "update.apk");
            boolean ok = false;
            try {
                HttpURLConnection c = open(url);
                try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(f)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                } finally { c.disconnect(); }
                install(a, f);
                ok = true;
            } catch (Exception ignored) { }
            if (!ok) UI.post(() -> toast(a, "Aggiornamento non riuscito: controlla la connessione e riprova"));
        }, "radio-update-download").start();
    }

    /** Passa l'APK ad Android: la conferma arriva come Intent all'attività (ACTION_STATUS). */
    private static void install(Activity a, File apk) throws Exception {
        PackageInstaller pi = a.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(a.getPackageName());
        int id = pi.createSession(p);
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (InputStream in = new FileInputStream(apk); OutputStream out = s.openWrite("radiodisco.apk", 0, apk.length())) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                s.fsync(out);
            }
            Intent i = new Intent(a, RadioActivity.class).setAction(ACTION_STATUS);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            s.commit(PendingIntent.getActivity(a, 7, i, flags).getIntentSender());
        }
    }

    /** Risposta di Android all'installazione: chiede conferma all'utente o segnala l'errore. */
    static boolean onStatus(Activity a, Intent i) {
        if (i == null || !ACTION_STATUS.equals(i.getAction())) return false;
        int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) try { a.startActivity(confirm); } catch (Exception ignored) { }
        } else if (st != PackageInstaller.STATUS_SUCCESS) {
            String m = i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            toast(a, "Aggiornamento non installato" + (m != null ? ": " + m : ""));
        }
        return true;
    }

    /** Confronta "1.95" con "1.100" numero per numero. */
    static int compare(String x, String y) {
        String[] a = x.split("\\."), b = y.split("\\.");
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int p = i < a.length ? num(a[i]) : 0, q = i < b.length ? num(b[i]) : 0;
            if (p != q) return Integer.compare(p, q);
        }
        return 0;
    }

    private static int num(String s) {
        try { return Integer.parseInt(s.replaceAll("[^0-9]", "")); } catch (Exception e) { return 0; }
    }

    private static String version(Activity a) {
        try { return a.getPackageManager().getPackageInfo(a.getPackageName(), 0).versionName; }
        catch (Exception e) { return "0"; }
    }

    private static HttpURLConnection open(String u) throws Exception {
        // GitHub manda l'APK con dei reindirizzamenti (anche verso un altro dominio): li seguo io.
        for (int hop = 0; hop < 6; hop++) {
            HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent", "RadioDisco");
            c.setRequestProperty("Accept", u.contains("api.github.com") ? "application/vnd.github+json" : "*/*");
            int code = c.getResponseCode();
            if (code >= 300 && code < 400) {
                String loc = c.getHeaderField("Location");
                c.disconnect();
                if (loc == null) throw new Exception("redirect");
                u = new URL(new URL(u), loc).toString();
                continue;
            }
            if (code != 200) { c.disconnect(); throw new Exception("HTTP " + code); }
            return c;
        }
        throw new Exception("troppi reindirizzamenti");
    }

    private static byte[] get(String u) throws Exception {
        HttpURLConnection c = open(u);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            return b.toByteArray();
        } finally { c.disconnect(); }
    }

    private static void toast(Activity a, String s) { Toast.makeText(a, s, Toast.LENGTH_LONG).show(); }
}
