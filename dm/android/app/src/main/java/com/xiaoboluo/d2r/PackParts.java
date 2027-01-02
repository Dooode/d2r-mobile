package com.xiaoboluo.d2r;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

// The scripts and libraries that build the import pack on this device. They come in the app as assets/builder.zip (dm/android/python/app_parts.py) and
// are unpacked once for each version. The folder then looks like one of make_bundle.sh, so run.sh works in it as over adb.
// Plain Java without Android classes: dm/android/tests/PackJobTest.java
final class PackParts {
    private PackParts() {}
    // The programs themselves can't be here: Android starts only what is in the app's library folder. So these are links to there
    static final String[][] PROGRAMS = {{"shaders/dmsh_run", "libdmsh_run.so"}, {"python/python3", "libdmpython.so"}};

    interface Source { InputStream open() throws IOException; }

    // The folder for this version, ready to use. home = files/builder, id = BuildConfig.DM_BUILDER, libraries = the app's library folder
    static File ready(File home, String id, Source zip, File libraries) throws IOException {
        File parts = new File(home, id);
        if (!parts.isDirectory()) {
            File part = new File(home, id + ".part");
            delete(home);   // other versions, and one that wasn't finished
            try (InputStream in = zip.open()) { unpack(in, part); }
            if (!part.renameTo(parts)) throw new IOException("rename " + part);
        }
        for (String[] p : PROGRAMS) {   // every time: each update of the app moves its library folder
            File link = new File(parts, p[0]), program = new File(libraries, p[1]);
            if (!program.isFile()) throw new IOException("missing " + p[1]);
            Files.deleteIfExists(link.toPath()); Files.createSymbolicLink(link.toPath(), program.toPath());
        }
        return parts;
    }

    static void unpack(InputStream zip, File to) throws IOException {
        String inside = to.getCanonicalPath() + File.separator; byte[] buffer = new byte[1 << 16]; int files = 0;
        try (ZipInputStream z = new ZipInputStream(new BufferedInputStream(zip, 1 << 16))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; files++) {
                File f = new File(to, e.getName());
                if (e.isDirectory() || !f.getCanonicalPath().startsWith(inside)) throw new IOException("unexpected entry " + e.getName());
                if (!f.getParentFile().isDirectory() && !f.getParentFile().mkdirs()) throw new IOException("mkdir " + f.getParent());
                try (OutputStream out = new FileOutputStream(f)) { for (int n; (n = z.read(buffer)) > 0; ) out.write(buffer, 0, n); }
                if (!f.setReadOnly()) throw new IOException("read-only " + f);   // newer Android versions refuse libraries that could still be changed
            }
        }
        if (files == 0) throw new IOException("empty ZIP");
    }

    // Links are removed, never followed
    static void delete(File f) throws IOException {
        File[] list = Files.isDirectory(f.toPath(), LinkOption.NOFOLLOW_LINKS) ? f.listFiles() : null;
        if (list != null) for (File c : list) delete(c);
        Files.deleteIfExists(f.toPath());
    }
}
