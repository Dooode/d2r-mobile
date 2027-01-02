package com.xiaoboluo.d2r;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;

// Only one process may work on the saves: the game, from its start until its process ends, or the launch screens during an export or import.
// The system frees the lock of a process that ends, however it ends. Test: GameLockTest.java
final class GameLock {
    private GameLock() {}
    private static RandomAccessFile file; private static FileLock lock;

    // true = this process has it (now or already), false = the other one has
    static synchronized boolean take(File files) {
        if (lock != null) return true;
        try {
            file = new RandomAccessFile(new File(files, "game.lock"), "rw");
            lock = file.getChannel().tryLock();
            if (lock != null) file.setLength(0);
        } catch (IOException | OverlappingFileLockException e) { lock = null; }
        if (lock == null) close();
        return lock != null;
    }
    static synchronized void release() { close(); }

    // The game has ended or failed, and its process goes away in a moment. That can take seconds: Android destroys a closed screen only when the next one has settled
    static synchronized void ending() { try { if (lock != null) { file.seek(0); file.write(1); } } catch (IOException ignored) { } }
    // Only true for another process that said so and is still there. The length and not the content: opening and closing the file would free a lock of our own
    static synchronized boolean otherEnds(File files) {
        if (lock != null) return false;
        if (take(files)) { release(); return false; }
        return new File(files, "game.lock").length() > 0;
    }

    private static void close() {
        try { if (file != null) file.close(); } catch (IOException ignored) { }   // closing the file frees the lock
        file = null; lock = null;
    }
}
