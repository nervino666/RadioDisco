package it.tvbox.radiodisco;

import android.content.Context;
import android.os.Environment;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Cerca i brani musicali su chiavetta USB, micro SD e nelle cartelle Musica/Download interne.
 * Ogni brano è nello stesso formato delle radio: {titolo, percorso, icona, "file", cartella}.
 */
final class MusicFiles {

    private static final String[] EXT = {".mp3", ".m4a", ".aac", ".ogg", ".flac", ".wav"};
    private static final int MAX_FILES = 3000, MAX_DEPTH = 8;

    private MusicFiles() { }

    /** Radici delle memorie esterne trovate nell'ultima ricerca (per il nome "Chiavetta / SD"). */
    private static final java.util.Set<String> EXT_ROOTS =
            java.util.Collections.synchronizedSet(new java.util.HashSet<>());

    /** Percorsi dove i box TV (Amlogic, Rockchip, Allwinner…) montano chiavette e SD fuori da /storage. */
    private static final String[] EXTRA_MOUNTS = {
            "/mnt/usb_storage", "/mnt/usbhost", "/mnt/usbhost0", "/mnt/usbhost1", "/mnt/usb",
            "/mnt/external_sd", "/mnt/extsd", "/mnt/sdcard/external_sd", "/mnt/sdcard/usb_storage",
            "/storage/external_storage", "/storage/usb_storage", "/storage/sdcard1", "/storage/extSdCard",
            "/mnt/media_rw"};

    /** Cartelle da esplorare: ogni memoria esterna (chiavette, micro SD), più Musica e Download interni. */
    static List<File> roots(Context ctx) {
        List<File> r = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        File in = Environment.getExternalStorageDirectory();
        seen.add(canon(in));
        EXT_ROOTS.clear();
        // 1) Volumi dichiarati dal sistema (il modo giusto, funziona anche quando /storage non si legge).
        if (ctx != null) {
            try {
                android.os.storage.StorageManager sm =
                        (android.os.storage.StorageManager) ctx.getSystemService(Context.STORAGE_SERVICE);
                for (android.os.storage.StorageVolume v : sm.getStorageVolumes()) {
                    if (v.isPrimary()) continue;
                    if (!Environment.MEDIA_MOUNTED.equals(v.getState())
                            && !Environment.MEDIA_MOUNTED_READ_ONLY.equals(v.getState())) continue;
                    addRoot(r, seen, volumeDir(v));
                }
            } catch (Throwable ignored) { }
        }
        // 2) Tutto quello che è montato in /storage (es. /storage/BF87-F9E6).
        File[] vols = new File("/storage").listFiles();
        if (vols != null) {
            for (File v : vols) {
                String n = v.getName();
                if (n.equals("self") || n.equals("emulated")) continue;
                addRoot(r, seen, v);
            }
        }
        // 3) Punti di montaggio dei box TV più vecchi (con le eventuali sotto-cartelle sda1, sdb1…).
        for (String m : EXTRA_MOUNTS) {
            File f = new File(m);
            if (!f.isDirectory()) continue;
            File[] subs = f.listFiles();
            boolean parts = false;
            if (subs != null) for (File s : subs) {
                String n = s.getName(), low = n.toLowerCase(Locale.ROOT);
                if (s.isDirectory() && (low.matches("sd[a-z]\\d*") || n.matches("[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}")
                        || low.startsWith("udisk") || low.startsWith("usb"))) {
                    if (sameVolume(r, n)) continue;
                    addRoot(r, seen, s);
                    parts = true;
                }
            }
            if (!parts && !m.equals("/mnt/media_rw") && !sameVolume(r, f.getName())) addRoot(r, seen, f);
        }
        r.add(new File(in, Environment.DIRECTORY_MUSIC));
        r.add(new File(in, Environment.DIRECTORY_DOWNLOADS));
        return r;
    }

    private static void addRoot(List<File> r, java.util.Set<String> seen, File f) {
        if (f == null || !f.isDirectory() || !f.canRead()) return;
        if (!seen.add(canon(f))) return;
        r.add(f);
        EXT_ROOTS.add(f.getPath());
    }

    /** La stessa SD si vede sia in /storage/ABCD-1234 sia in /mnt/media_rw/ABCD-1234: la conto una volta. */
    private static boolean sameVolume(List<File> r, String name) {
        for (File f : r) if (f.getName().equals(name)) return true;
        return false;
    }

    private static String canon(File f) {
        try { return f.getCanonicalPath(); } catch (Throwable t) { return f.getAbsolutePath(); }
    }

    private static File volumeDir(android.os.storage.StorageVolume v) {
        if (android.os.Build.VERSION.SDK_INT >= 30) return v.getDirectory();
        try { // prima di Android 11 il percorso è nascosto: getPathFile() / getPath()
            return (File) v.getClass().getMethod("getPathFile").invoke(v);
        } catch (Throwable t) {
            try { return new File((String) v.getClass().getMethod("getPath").invoke(v)); }
            catch (Throwable t2) { return null; }
        }
    }

    /** Brani che Android ha già catalogato (serve sui sistemi dove le cartelle non si possono elencare). */
    private static void fromMediaStore(Context ctx, List<File> found) {
        if (ctx == null) return;
        java.util.Set<String> have = new java.util.HashSet<>();
        for (File f : found) have.add(f.getPath());
        String[] cols = {android.provider.MediaStore.Audio.Media.DATA};
        try (android.database.Cursor c = ctx.getContentResolver().query(
                android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, cols,
                android.provider.MediaStore.Audio.Media.IS_MUSIC + " != 0", null, null)) {
            if (c == null) return;
            while (c.moveToNext() && found.size() < MAX_FILES) {
                String p = c.getString(0);
                if (p == null || !isMusic(p) || have.contains(p) || p.contains("/.")) continue;
                File f = new File(p);
                if (!f.isFile()) continue;
                have.add(p);
                found.add(f);
            }
        } catch (Throwable ignored) { }
    }

    static Object[][] scan(Context ctx) {
        List<File> found = new ArrayList<>();
        for (File root : roots(ctx)) walk(root, 0, found, EXT, MAX_FILES);
        fromMediaStore(ctx, found);
        File[] arr = found.toArray(new File[0]);
        Arrays.sort(arr, (a, b) -> a.getPath().compareToIgnoreCase(b.getPath()));
        Object[][] out = new Object[arr.length][];
        for (int i = 0; i < arr.length; i++) {
            File f = arr[i];
            String name = f.getName();
            int dot = name.lastIndexOf('.');
            if (dot > 0) name = name.substring(0, dot);
            name = name.replace('_', ' ');
            File parent = f.getParentFile();
            out[i] = new Object[]{name, f.getPath(), R.drawable.ic_music, "file",
                    parent != null ? parent.getName() : "", parent != null ? parent.getPath() : ""};
        }
        return out;
    }

    /** Cartelle che contengono brani: {nome, percorso, icona, "folder", numero di brani}. */
    static Object[][] folders(Object[][] files) {
        java.util.LinkedHashMap<String, Integer> count = new java.util.LinkedHashMap<>();
        for (Object[] s : files) {
            String p = (String) s[5];
            Integer c = count.get(p);
            count.put(p, c == null ? 1 : c + 1);
        }
        List<Object[]> out = new ArrayList<>();
        for (java.util.Map.Entry<String, Integer> e : count.entrySet()) {
            out.add(new Object[]{label(e.getKey()), e.getKey(), R.drawable.ic_folder, "folder", e.getValue()});
        }
        return out.toArray(new Object[0][]);
    }

    /** Nome da mostrare: la radice di una memoria esterna non ha un nome utile (es. BF87-F9E6). */
    private static String label(String path) {
        File f = new File(path);
        File parent = f.getParentFile();
        if (EXT_ROOTS.contains(path) || (parent != null && parent.getPath().equals("/storage")))
            return "Chiavetta / SD (principale)";
        String in = Environment.getExternalStorageDirectory().getPath();
        if (path.equals(in + "/" + Environment.DIRECTORY_MUSIC)) return "Musica (memoria interna)";
        if (path.equals(in + "/" + Environment.DIRECTORY_DOWNLOADS)) return "Download (memoria interna)";
        return f.getName().replace('_', ' ');
    }

    /** Brani di una cartella (nello stesso ordine). */
    static Object[][] tracksIn(Object[][] files, String folder) {
        List<Object[]> out = new ArrayList<>();
        for (Object[] s : files) if (folder.equals(s[5])) out.add(s);
        return out.toArray(new Object[0][]);
    }

    private static void walk(File dir, int depth, List<File> out, String[] exts, int max) {
        if (depth > MAX_DEPTH || out.size() >= max) return;
        File[] list = dir.listFiles();
        if (list == null) return;
        for (File f : list) {
            if (out.size() >= max) return;
            String n = f.getName();
            if (n.startsWith(".")) continue;
            if (f.isDirectory()) {
                // Cartelle di sistema: niente musica, solo tempo perso.
                if (n.equals("Android") || n.equals("LOST.DIR") || n.equals("System Volume Information")) continue;
                walk(f, depth + 1, out, exts, max);
            } else if (hasExt(n, exts)) {
                out.add(f);
            }
        }
    }

    private static boolean isMusic(String name) { return hasExt(name, EXT); }

    private static boolean hasExt(String name, String[] exts) {
        String n = name.toLowerCase(Locale.ROOT);
        for (String e : exts) if (n.endsWith(e)) return true;
        return false;
    }

    private static final String[] IMG_EXT = {".jpg", ".jpeg", ".png", ".webp"};

    /** Immagini per lo sfondo personale: chiavette, micro SD, Immagini, DCIM e Download interni. */
    static List<File> images(Context ctx) {
        List<File> found = new ArrayList<>();
        List<File> roots = roots(ctx);
        File in = Environment.getExternalStorageDirectory();
        roots.add(new File(in, Environment.DIRECTORY_PICTURES));
        roots.add(new File(in, Environment.DIRECTORY_DCIM));
        for (File root : roots) walk(root, 0, found, IMG_EXT, 600);
        java.util.Set<String> have = new java.util.HashSet<>();
        for (File f : found) have.add(f.getPath());
        if (ctx != null) {
            try (android.database.Cursor c = ctx.getContentResolver().query(
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    new String[]{android.provider.MediaStore.Images.Media.DATA}, null, null, null)) {
                while (c != null && c.moveToNext() && found.size() < 600) {
                    String p = c.getString(0);
                    if (p == null || have.contains(p) || !hasExt(p, IMG_EXT)) continue;
                    File f = new File(p);
                    if (f.isFile()) { have.add(p); found.add(f); }
                }
            } catch (Throwable ignored) { }
        }
        java.util.Collections.sort(found, (a, b) -> a.getPath().compareToIgnoreCase(b.getPath()));
        return found;
    }
}
