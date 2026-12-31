package com.xiaoboluo.d2r;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

// Two processes, as on the device. The second one is this test started again
public final class GameLockTest {
    private static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    private static Process other(File dir, String mode) throws IOException {
        return new ProcessBuilder(System.getProperty("java.home") + "/bin/java", "-cp", System.getProperty("java.class.path"), GameLockTest.class.getName(), dir.getPath(), mode).redirectErrorStream(true).start();
    }
    public static void main(String[] a) throws Exception {
        if (a.length == 2) { System.out.println(GameLock.take(new File(a[0]))); System.out.flush(); if (a[1].equals("ends")) { GameLock.ending(); System.out.println("said"); System.out.flush(); } if (!a[1].equals("try")) Thread.sleep(60_000); return; }
        File dir = Files.createTempDirectory("dm-lock").toFile();
        Process game = other(dir, "stay");
        check(new java.io.BufferedReader(new java.io.InputStreamReader(game.getInputStream())).readLine().equals("true"), "the game takes it");
        check(!GameLock.take(dir) && !GameLock.take(dir), "refused while the game runs");
        check(!GameLock.otherEnds(dir), "a running game isn't ending: the start screen goes to it");
        game.destroyForcibly().waitFor();
        check(GameLock.take(dir) && GameLock.take(dir), "free again after the game was ended by force; taking it twice is fine");
        check(new String(other(dir, "try").getInputStream().readAllBytes()).trim().equals("false"), "the game is refused during an import");
        check(!GameLock.otherEnds(dir), "our own lock is nobody else's end");
        check(new String(other(dir, "try").getInputStream().readAllBytes()).trim().equals("false"), "and asking doesn't give it away");
        GameLock.release();

        Process ends = other(dir, "ends"); java.io.BufferedReader said = new java.io.BufferedReader(new java.io.InputStreamReader(ends.getInputStream()));
        check(said.readLine().equals("true") && said.readLine().equals("said"), "a game that has ended");
        check(GameLock.otherEnds(dir) && GameLock.otherEnds(dir) && !GameLock.take(dir), "its process is still there: wait, don't open it");
        ends.destroyForcibly().waitFor();
        check(!GameLock.otherEnds(dir), "gone");
        Process next = other(dir, "stay");
        check(new java.io.BufferedReader(new java.io.InputStreamReader(next.getInputStream())).readLine().equals("true") && !GameLock.otherEnds(dir), "the next game isn't ending");
        next.destroyForcibly().waitFor();
        check(new String(other(dir, "try").getInputStream().readAllBytes()).trim().equals("true"), "and can start afterwards");
        new File(dir, "game.lock").delete(); dir.delete();
        System.out.println("GameLockTest OK");
    }
}
