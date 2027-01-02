package com.xiaoboluo.d2r;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

// Graphics drivers that the player added from ZIP files, which one is chosen, and whether the game may load it. In files/drivers:
//   <start of the ZIP's SHA-256>/  a driver: its libraries and meta.json
//   chosen   the folder of the chosen driver. Without it the game uses the device's own
//   trying   a start has touched the chosen driver and hasn't shown enough frames yet: the process id. The game writes and removes it (vk_driver.c)
//   failed   why the chosen driver isn't used any more, until the player chooses again
// A driver that fails once is out: a crash, a frozen picture and a device that had to be switched off all leave `trying` behind.
// Plain Java without Android classes. Test: DriversTest.java
final class Drivers {
    // The ZIP is not a driver for this device. The message is a code of DriverZip or DriverElf
    static final class Refused extends IOException { Refused(String code) { super(code); } }

    static final class Driver {
        final File dir; final String library, name, about;   // about: version and author, as far as the ZIP says
        Driver(File dir, DriverZip.Meta m) { this.dir = dir; library = m.library; name = m.name; about = m.driverVersion + (m.driverVersion.isEmpty() || m.author.isEmpty() ? "" : ", ") + m.author; }
        String id() { return dir.getName(); }
    }

    static final int MOST = 4;   // as many as the page shows
    static final long MAX_ZIP = DriverZip.MAX_ZIP;

    final File dir; private final int sdk;
    Drivers(File dir, int sdk) { this.dir = dir; this.sdk = sdk; }

    // Checks the ZIP and unpacks it. Returns the driver's folder name, for choose(). `page` = size of the device's memory pages
    String add(File zip, long page) throws IOException {
        DriverZip.Meta meta = DriverZip.inspect(zip, sdk);
        if (meta.error != null) throw new Refused(meta.error);
        String id = sha256(zip).substring(0, 16);
        File to = new File(dir, id), part = new File(dir, id + ".part");
        if (to.isDirectory()) return id;
        File[] stopped = dir.listFiles((d, n) -> n.endsWith(".part")); if (stopped != null) for (File f : stopped) PackParts.delete(f);   // the app was closed while it unpacked
        if (!part.mkdirs()) throw new IOException("mkdir " + part);
        try {
            if (!DriverZip.extract(zip, part)) throw new Refused("zip-broken");
            for (String library : meta.libraries) {
                File f = new File(part, library);
                String error = DriverElf.check(f, page, library.equals(meta.library));
                if (error != null) throw new Refused(error);
                f.setReadOnly();
            }
            if (!part.renameTo(to)) throw new IOException("rename " + part);
        } finally { PackParts.delete(part); }
        return id;
    }

    // null = the device's own driver. Choosing the same one again gives it another chance
    void choose(String id) throws IOException {
        for (String note : new String[] {"chosen", "trying", "failed"}) Files.deleteIfExists(file(note).toPath());
        if (id != null) write("chosen", id);
    }

    // null = the device's own driver
    Driver chosen() throws IOException {
        if (!file("chosen").isFile()) return null;
        return at(text("chosen"));
    }
    private Driver at(String id) throws IOException {
        File d = file(id), json = new File(d, "meta.json");
        if (!id.matches("[0-9a-f]{16}") || !json.isFile()) return null;
        DriverZip.Meta meta = DriverZip.read(Files.readAllBytes(json.toPath()), sdk);
        return meta.error == null && new File(d, meta.library).isFile() ? new Driver(d, meta) : null;
    }
    // Every driver that was added, by name. An unusable folder is left out
    List<Driver> all() throws IOException {
        List<Driver> out = new ArrayList<>(); String[] names = dir.list();
        if (names != null) for (String id : names) { Driver d = at(id); if (d != null) out.add(d); }
        out.sort((a, b) -> a.name.equals(b.name) ? a.id().compareTo(b.id()) : a.name.compareToIgnoreCase(b.name));
        return out;
    }
    // Removing the chosen one goes back to the device's own
    void remove(String id) throws IOException {
        Driver d = at(id); if (d == null) return;
        if (file("chosen").isFile() && text("chosen").equals(id)) choose(null);
        PackParts.delete(d.dir);
    }
    // The chosen driver is out of use. Only reads, for while the game may be running: failure() also judges the last start
    boolean failed() { return file("failed").isFile(); }

    // Before the chosen driver is loaded, once in each process: null = go ahead, otherwise why not. `closedForMemory` says whether Android closed
    // the process with this id to free memory, which isn't the driver's fault
    String failure(IntPredicate closedForMemory) throws IOException {
        if (file("trying").isFile()) {
            int pid = 0;
            try { pid = Integer.parseInt(text("trying")); } catch (NumberFormatException e) { /* half written: count it as a failure */ }
            if (!file("failed").isFile() && !(pid > 0 && closedForMemory.test(pid))) write("failed", "the game ended before the driver had shown enough frames");
            Files.delete(file("trying").toPath());
        }
        return file("failed").isFile() ? text("failed") : null;
    }

    private File file(String name) { return new File(dir, name); }
    private String text(String name) throws IOException { return new String(Files.readAllBytes(file(name).toPath()), StandardCharsets.UTF_8).trim(); }
    private void write(String name, String text) throws IOException {
        File part = file(name + ".part");
        try (FileOutputStream o = new FileOutputStream(part)) { o.write((text + "\n").getBytes(StandardCharsets.UTF_8)); o.getFD().sync(); }
        if (!part.renameTo(file(name))) throw new IOException("rename " + part);
    }
    private static String sha256(File f) throws IOException {
        MessageDigest md;
        try { md = MessageDigest.getInstance("SHA-256"); } catch (NoSuchAlgorithmException e) { throw new IOException(e); }
        try (InputStream in = new FileInputStream(f)) { byte[] b = new byte[64 << 10]; for (int n; (n = in.read(b)) > 0; ) md.update(b, 0, n); }
        StringBuilder s = new StringBuilder();
        for (byte b : md.digest()) s.append(String.format("%02x", b));
        return s.toString();
    }
}
