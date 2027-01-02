package com.xiaoboluo.d2r;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.function.IntPredicate;

public final class DriversTest {
    private static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    private static final IntPredicate MEMORY = pid -> pid == 42, NEVER = pid -> false;
    private static File root; private static Drivers drivers;

    private static File zip(String name, String library, byte[] elf) throws Exception {
        DriverZipTest.dir = root;
        return DriverZipTest.zip(name, "meta.json", "{\"name\":\"" + name + "\",\"libraryName\":\"" + library + "\"}", library, elf);
    }
    private static void note(String name, String text) throws IOException { Files.write(new File(drivers.dir, name).toPath(), text.getBytes(StandardCharsets.UTF_8)); }
    private static boolean has(String name) { return new File(drivers.dir, name).exists(); }
    private static String refused(File zip, long page) throws IOException { try { drivers.add(zip, page); return null; } catch (Drivers.Refused e) { return e.getMessage(); } }

    public static void main(String[] a) throws Exception {
        root = Files.createTempDirectory("dm-drivers").toFile();
        drivers = new Drivers(new File(root, "files/drivers"), 33);
        check(drivers.chosen() == null && drivers.failure(NEVER) == null, "nothing is there: the device's own driver");
        check(!drivers.dir.exists(), "and looking creates nothing");

        String one = drivers.add(zip("One", "vulkan.one.so", DriverElfTest.elf(new DriverElfTest.P())), 4096);
        String two = drivers.add(zip("Two", "vulkan.two.so", DriverElfTest.elf(new DriverElfTest.P())), 4096);
        check(!one.equals(two) && drivers.chosen() == null, "adding doesn't choose");
        check(drivers.add(new File(root, "One"), 4096).equals(one), "the same ZIP again is the same driver");
        check(!new File(drivers.dir, one + "/vulkan.one.so").canWrite(), "the libraries are read-only");
        drivers.choose(one);
        Drivers.Driver d = drivers.chosen();
        check(d.library.equals("vulkan.one.so") && d.name.equals("One") && new File(d.dir, d.library).isFile() && drivers.failure(NEVER) == null, "chosen and free to load");

        // What the last start left behind
        note("trying", "41\n"); check(drivers.failure(MEMORY) != null && has("failed") && !has("trying"), "the game ended early: out");
        check(drivers.failure(MEMORY) != null, "and stays out");
        drivers.choose(one); check(drivers.failure(NEVER) == null && !has("failed"), "until it is chosen again");
        note("trying", "42\n"); check(drivers.failure(MEMORY) == null && !has("trying") && !has("failed"), "Android closed it for memory: not the driver's fault");
        note("trying", ""); check(drivers.failure(pid -> true) != null, "an empty note counts as a failure, and nobody is asked about process 0");
        drivers.choose(two); note("failed", "it lacks vkCmdDraw\n"); note("trying", "42\n");
        check(drivers.failure(MEMORY).equals("it lacks vkCmdDraw") && !has("trying"), "the reason that the game noted is kept");
        drivers.choose(null); check(drivers.chosen() == null && drivers.failure(NEVER) == null && !has("chosen"), "back to the device's own");

        // The list on the page
        check(drivers.all().size() == 2 && drivers.all().get(0).id().equals(one) && drivers.all().get(1).name.equals("Two"), "both, by name");
        check(drivers.all().get(0).about.equals(""), "a ZIP that says nothing about its version");
        DriverZipTest.dir = root;
        String full = drivers.add(DriverZipTest.zip("Full", "meta.json", "{\"name\":\"a full one\",\"libraryName\":\"vulkan.f.so\",\"driverVersion\":\"1.4\",\"author\":\"X\"}", "vulkan.f.so", DriverElfTest.elf(new DriverElfTest.P())), 4096);
        check(drivers.all().get(0).about.equals("1.4, X"), "version and author");
        drivers.choose(full); check(!drivers.failed(), "nothing failed"); note("failed", "x"); check(drivers.failed(), "failed, without judging the last start");
        drivers.remove(one); check(drivers.all().size() == 2 && drivers.chosen().id().equals(full) && drivers.failed(), "removing another one changes nothing for the chosen one");
        drivers.remove(full); check(drivers.all().size() == 1 && drivers.chosen() == null && !has("chosen") && !drivers.failed(), "removing the chosen one goes back to the device's own");
        drivers.remove("chosen"); drivers.remove("../drivers"); check(drivers.all().size() == 1, "only drivers can be removed");
        check(new File(drivers.dir, "0123.part").mkdirs(), "left by an app that was closed while it unpacked");
        check(drivers.add(new File(root, "One"), 4096).equals(one) && !has("0123.part"), "is cleared away by the next one");

        // Not usable
        DriverElfTest.P p = new DriverElfTest.P(); p.machine = 62;
        check("elf-arch".equals(refused(zip("Pc", "vulkan.pc.so", DriverElfTest.elf(p)), 4096)), "for another processor");
        p = new DriverElfTest.P(); p.align = 0x1000;
        check("elf-pagesize".equals(refused(zip("Small", "vulkan.small.so", DriverElfTest.elf(p)), 16384)), "for smaller memory pages");
        check("zip-broken".equals(refused(new File(drivers.dir, one + "/meta.json"), 4096)), "not a ZIP");
        check(drivers.dir.list().length == 2, "a refused ZIP leaves nothing behind");
        note("chosen", "../../save"); check(drivers.chosen() == null, "a name that isn't a driver's folder");
        drivers.choose(one); check(new File(drivers.dir, one + "/vulkan.one.so").delete() && drivers.chosen() == null, "its library is gone");
        PackParts.delete(root);
        System.out.println("DriversTest OK");
    }
}
