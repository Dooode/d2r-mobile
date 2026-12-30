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
        } catch (IOException | OverlappingFileLockException e) { lock = null; }
        if (lock == null) close();
        return lock != null;
    }
    static synchronized void release() { close(); }

    private static void close() {
        try { if (file != null) file.close(); } catch (IOException ignored) { }   // closing the file frees the lock
        file = null; lock = null;
    }
}
