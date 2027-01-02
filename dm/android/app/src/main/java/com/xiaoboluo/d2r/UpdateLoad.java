package com.xiaoboluo.d2r;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

// The only code of this app that goes online, dm/android/tests/test_network.py looks after that. It gets two files of a release from GitHub: update.json and the
// new APK. It sends nothing but the request itself, without the name of the device that Android would put into it.
// Plain Java without Android classes: dm/android/tests/UpdateJobTest.java, with a server on the computer
final class UpdateLoad {
    static final String APK = "D2RMobile-android.apk", LIST = "update.json";
    private static final int CONNECT = 10_000, READ = 20_000, HOPS = 5;

    interface Follow { void loaded(long bytes); }
    static final class Wrong extends IOException { private static final long serialVersionUID = 1; Wrong(String s) { super(s); } }   // the file, not the connection

    private final String base; private volatile boolean stop; private volatile HttpURLConnection open;
    // base = "https://github.com/<owner>/<repository>/releases/". Only a test version has another one (build.gradle)
    UpdateLoad(String base) { this.base = base; }

    // It starts at GitHub, and goes where GitHub sends it, only with encryption: GitHub has moved its files from one host to another before, and then this version still
    // has to find the next one. What arrives is checked anyway (UpdateInfo.wrong). A test may use a server on the same device
    static boolean allowed(URL u, String base, boolean sent) {
        if (u.getUserInfo() != null) return false;
        if (base.startsWith("http://127.0.0.1:")) return u.toString().startsWith(base);
        return u.getProtocol().equals("https") && (u.getPort() == -1 || u.getPort() == 443) && !u.getHost().isEmpty() && (sent || u.toString().startsWith(base) && u.getHost().equals("github.com"));
    }
    // GitHub answers with the address of the file, so follow it, and look at every address
    private HttpURLConnection open(String address, long from) throws IOException {
        URL u = new URL(address);
        for (int i = 0; i <= HOPS; i++) {
            if (!allowed(u, base, i > 0)) throw new IOException("not there: " + u.getProtocol() + "://" + u.getHost());
            HttpURLConnection c = open = (HttpURLConnection) u.openConnection(); if (stop) throw new IOException("stopped");
            c.setInstanceFollowRedirects(false); c.setConnectTimeout(CONNECT); c.setReadTimeout(READ); c.setUseCaches(false);
            c.setRequestProperty("User-Agent", "D2RMobile"); c.setRequestProperty("Accept-Encoding", "identity"); if (from > 0) c.setRequestProperty("Range", "bytes=" + from + "-");
            int code = c.getResponseCode(); if (code / 100 != 3) return c;
            String to = c.getHeaderField("Location"); c.disconnect(); if (to == null) throw new IOException("HTTP " + code);
            u = new URL(u, to);
        }
        throw new IOException("sent from one address to the next");
    }

    // update.json of the newest release. Throws when there is none
    String newest() throws IOException {
        HttpURLConnection c = open(base + "latest/download/" + LIST, 0);
        try (InputStream in = answer(c)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream(); byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) { out.write(b, 0, n); if (out.size() > UpdateInfo.MAX) throw new Wrong("update.json is too long"); }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally { c.disconnect(); }
    }
    private static InputStream answer(HttpURLConnection c) throws IOException { int code = c.getResponseCode(); if (code != 200 && code != 206) throw new IOException("HTTP " + code); return c.getInputStream(); }

    // The APK, into a file that may already hold its beginning. It ends with the whole file, or throws and leaves what is there for the next time
    void apk(UpdateInfo i, File to, Follow follow) throws IOException {
        long have = to.length(); if (have > i.size) { empty(to); have = 0; }
        follow.loaded(have); if (have == i.size) return;
        HttpURLConnection c = open(base + "download/v" + i.version + "/" + APK, have);
        try {
            if (c.getResponseCode() == 416) { empty(to); throw new Wrong("the server has another file"); }
            try (InputStream in = answer(c)) {
                // 200 = the server begins at the start again
                if (c.getResponseCode() == 206 ? !String.valueOf(c.getHeaderField("Content-Range")).startsWith("bytes " + have + "-") : have > 0) { if (c.getResponseCode() == 206) throw new IOException("another part than asked for"); empty(to); have = 0; }
                try (FileOutputStream out = new FileOutputStream(to, true)) {
                    byte[] b = new byte[64 << 10];
                    for (int n; (n = in.read(b)) > 0; ) {
                        if (stop) throw new IOException("stopped");
                        if (have + n > i.size) { empty(to); throw new Wrong("longer than it should be"); }
                        out.write(b, 0, n); follow.loaded(have += n);
                    }
                    out.getFD().sync();
                }
            }
            if (have < i.size) throw new IOException("ended after " + have + " of " + i.size);
        } finally { c.disconnect(); }
    }
    private static void empty(File f) throws IOException { if (f.exists() && !f.delete()) throw new IOException("delete " + f); }

    // From another thread. Closing the connection ends a read that waits
    void stop() { stop = true; HttpURLConnection c = open; if (c != null) new Thread(c::disconnect, "dm-update-stop").start(); }
}
