package net.kdt.pojavlaunch.mug.core;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Небольшой HTTP-клиент: запросы к API и скачивание файлов с проверкой SHA-1. */
public final class Http implements Fetcher {
    public static final String USER_AGENT = "MugLauncher/1.0 (Android)";
    private static final int TIMEOUT = 15000;

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestProperty("User-Agent", USER_AGENT);
        c.setConnectTimeout(TIMEOUT);
        c.setReadTimeout(TIMEOUT);
        return c;
    }

    @Override
    public String get(String url) throws IOException {
        return new String(getBytes(url, 8 * 1024 * 1024), "UTF-8");
    }

    public byte[] getBytes(String url, int limit) throws IOException {
        HttpURLConnection c = open(url);
        try {
            check(c);
            return readAll(c.getInputStream(), limit);
        } finally {
            c.disconnect();
        }
    }

    @Override
    public String post(String url, String json) throws IOException {
        HttpURLConnection c = open(url);
        try {
            c.setDoOutput(true);
            c.setRequestMethod("POST");
            c.setRequestProperty("Content-Type", "application/json");
            OutputStream os = c.getOutputStream();
            os.write(json.getBytes("UTF-8"));
            os.close();
            check(c);
            return new String(readAll(c.getInputStream(), 8 * 1024 * 1024), "UTF-8");
        } finally {
            c.disconnect();
        }
    }

    private static void check(HttpURLConnection c) throws IOException {
        int code = c.getResponseCode();
        if (code < 200 || code >= 300) {
            throw new IOException("HTTP " + code + " " + c.getURL().getHost());
        }
    }

    public static byte[] readAll(InputStream in, int limit) throws IOException {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
                if (out.size() > limit) throw new IOException("Слишком большой ответ");
            }
            return out.toByteArray();
        } finally {
            in.close();
        }
    }

    /** Качает во временный файл, сверяет SHA-1 и только потом переименовывает. */
    public void download(String url, File target, String sha1) throws IOException {
        File parent = target.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
            throw new IOException("Не удалось создать папку " + parent);
        }
        File part = new File(target.getPath() + ".part");
        HttpURLConnection c = open(url);
        try {
            check(c);
            InputStream in = c.getInputStream();
            FileOutputStream out = new FileOutputStream(part);
            try {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
            } finally {
                out.close();
                in.close();
            }
            if (sha1 != null && !sha1.equalsIgnoreCase(sha1(part))) {
                throw new IOException("Файл повреждён (не сошлась контрольная сумма): " + target.getName());
            }
            if (target.exists() && !target.delete()) throw new IOException("Не удалось заменить " + target.getName());
            if (!part.renameTo(target)) throw new IOException("Не удалось сохранить " + target.getName());
        } finally {
            if (part.exists()) part.delete();
            c.disconnect();
        }
    }

    public static String sha1(File file) throws IOException {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            FileInputStream in = new FileInputStream(file);
            try {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) != -1) md.update(buf, 0, n);
            } finally {
                in.close();
            }
            StringBuilder sb = new StringBuilder(40);
            for (byte b : md.digest()) {
                sb.append(Character.forDigit((b >> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
    }
}
