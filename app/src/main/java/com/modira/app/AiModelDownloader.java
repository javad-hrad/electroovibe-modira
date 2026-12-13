package com.modira.app;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Optional, resumable and SHA-256 verified LiteRT-LM model downloader. */
public final class AiModelDownloader {
    public interface Listener {
        void onProgress(int percent, long downloaded, long total);
        void onComplete(File model);
        void onError(String message);
    }

    public static final String MODEL_FILE = "modira-gemma3-1b-int4.litertlm";
    private static final String MODEL_URL = "https://huggingface.co/cuesetac/gemma-3-1b-it-litertlm/resolve/main/Gemma3-1B-IT_multi-prefill-seq_q4_ekv4096.litertlm?download=true";
    private static final long MODEL_SIZE = 584417280L;
    private static final String SHA256 = "1325ae366d31950f137c9c357b9fa89448b176d76998180c08ceaca78bba98be";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile File verifiedFile;
    private static volatile long verifiedModified = -1;

    private AiModelDownloader() {}

    public static File modelFile(Context context) {
        File dir = new File(context.getFilesDir(), "ai_models");
        return new File(dir, MODEL_FILE);
    }

    public static boolean isModelReady(Context context) {
        File file = modelFile(context);
        if (!file.isFile() || file.length() != MODEL_SIZE) return false;
        long modified = file.lastModified();
        if (file.equals(verifiedFile) && modified == verifiedModified) return true;
        boolean valid = SHA256.equalsIgnoreCase(sha256(file));
        if (valid) { verifiedFile = file; verifiedModified = modified; }
        return valid;
    }

    public static void download(Context context, Listener listener) {
        Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            File target = modelFile(app);
            File dir = target.getParentFile();
            if (!dir.exists() && !dir.mkdirs()) { error(listener, "ساخت پوشه مدل ناموفق بود."); return; }
            File part = new File(dir, MODEL_FILE + ".part");
            HttpURLConnection connection = null;
            try {
                long existing = part.exists() ? part.length() : 0L;
                URL url = new URL(MODEL_URL);
                connection = (HttpURLConnection) url.openConnection();
                connection.setConnectTimeout(20000);
                connection.setReadTimeout(60000);
                connection.setInstanceFollowRedirects(true);
                connection.setRequestProperty("User-Agent", "MODIRA-Android/2.4");
                if (existing > 0) connection.setRequestProperty("Range", "bytes=" + existing + "-");
                int code = connection.getResponseCode();
                boolean append = code == HttpURLConnection.HTTP_PARTIAL && existing > 0;
                if (code != HttpURLConnection.HTTP_OK && !append) throw new java.io.IOException("سرور مدل پاسخ نامعتبر داد: HTTP " + code);
                if (!append) existing = 0;
                long total = connection.getContentLengthLong();
                if (total <= 0) total = MODEL_SIZE - existing;
                try (InputStream in = connection.getInputStream(); FileOutputStream out = new FileOutputStream(part, append)) {
                    byte[] buffer = new byte[1024 * 1024];
                    long downloaded = existing;
                    int n; int last = -1;
                    while ((n = in.read(buffer)) != -1) {
                        out.write(buffer, 0, n); downloaded += n;
                        int percent = (int)Math.min(100, downloaded * 100L / MODEL_SIZE);
                        if (percent != last) { last = percent; progress(listener, percent, downloaded, MODEL_SIZE); }
                    }
                    out.getFD().sync();
                }
                if (part.length() != MODEL_SIZE) throw new java.io.IOException("حجم فایل کامل نیست. دانلود را دوباره ادامه دهید. دریافت‌شده: " + part.length());
                String hash = sha256(part);
                if (!SHA256.equalsIgnoreCase(hash)) { part.delete(); throw new java.io.IOException("اعتبارسنجی SHA-256 ناموفق بود؛ فایل مدل حذف شد."); }
                if (target.exists() && !target.delete()) throw new java.io.IOException("جایگزینی فایل مدل ممکن نشد.");
                if (!part.renameTo(target)) throw new java.io.IOException("ذخیره فایل مدل ناموفق بود.");
                verifiedFile = target; verifiedModified = target.lastModified();
                MAIN.post(() -> listener.onComplete(target));
            } catch (Exception ex) {
                error(listener, ex.getMessage() == null ? ex.toString() : ex.getMessage());
            } finally { if (connection != null) connection.disconnect(); }
        });
    }

    public static void deleteModel(Context context) {
        verifiedFile = null; verifiedModified = -1;
        File model = modelFile(context); if (model.exists()) model.delete();
        File part = new File(model.getParentFile(), MODEL_FILE + ".part"); if (part.exists()) part.delete();
    }

    private static String sha256(File file) {
        try (InputStream in = new FileInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[1024 * 1024]; int n;
            while ((n = in.read(buffer)) != -1) digest.update(buffer, 0, n);
            StringBuilder result = new StringBuilder();
            for (byte b : digest.digest()) result.append(String.format(java.util.Locale.US, "%02x", b & 0xff));
            return result.toString();
        } catch (Exception e) { return ""; }
    }
    private static void progress(Listener l, int p, long d, long t) { MAIN.post(() -> l.onProgress(p,d,t)); }
    private static void error(Listener l, String m) { MAIN.post(() -> l.onError(m)); }
}
