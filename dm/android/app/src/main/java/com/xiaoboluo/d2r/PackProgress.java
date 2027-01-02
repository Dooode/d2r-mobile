package com.xiaoboluo.d2r;

// How far a build is, from the lines d2rm_android.py prints for the app: "@step <name>", "@part <done> <total>". Test: PackJobTest.java
final class PackProgress {
    // The steps, how long each took on the AYN Thor in seconds, and which of the three steps on the screen it belongs to
    private static final String[] STEPS = {"program", "pictures", "overlay", "unpack", "translate", "pack", "finish"};
    private static final int[] SECONDS = {50, 21, 95, 1, 213, 50, 5}, SHOWN = {1, 2, 2, 3, 3, 3, 3};
    private static final double ALL = 435, TRUST = 20;   // the seconds of the Thor count like this many seconds measured here

    private int step = -1; private boolean parts; private double inStep, firstPart;     // inStep: 0 to 1
    private long began, resting, restSince = -1; private double measured, weight;   // measured: seconds of work seen here, weight: what they were on the Thor

    synchronized void line(String s, long now) {
        String[] w = s.split(" ");
        if (w[0].equals("@step") && w.length == 2) {
            for (int i = 0; i < STEPS.length; i++) if (STEPS[i].equals(w[1]) && i != step) { end(now); step = i; inStep = firstPart = 0; parts = false; began = now; resting = 0; if (restSince >= 0) restSince = now; }
        } else if (w[0].equals("@part") && w.length == 3 && step >= 0) {
            try {
                double n = Math.min(1, Double.parseDouble(w[1]) / Math.max(1, Double.parseDouble(w[2])));
                if (!parts) { parts = true; firstPart = n; }   // a build that goes on starts in the middle
                inStep = Math.max(inStep, n);
            } catch (NumberFormatException e) { /* not a line of ours */ }
        } else if (s.equals("@paused")) { if (restSince < 0) restSince = now; }
        else if (s.equals("@running")) { if (restSince >= 0) { resting += now - restSince; restSince = -1; } }
    }
    private void end(long now) {
        double took = (now - began) / 1000.0;
        if (step >= 0 && took > 1) { measured += took; weight += SECONDS[step] * (1 - firstPart); }   // shorter: it was finished before
    }

    synchronized int shown() { return step < 0 ? 1 : SHOWN[step]; }
    synchronized double fraction(long now) {
        double done = 0;
        for (int i = 0; i < step; i++) done += SECONDS[i];
        return step < 0 ? 0 : Math.min(1, (done + SECONDS[step] * within(now)) / ALL);
    }
    // A step without parts is guessed from its time, and never reaches its end by itself
    private double within(long now) {
        if (parts) return inStep;
        double t = (now - began - resting - (restSince >= 0 ? now - restSince : 0)) / 1000.0 / (SECONDS[step] * slow(0, 0));
        return t < .7 ? t : .7 + .25 * (1 - Math.exp(-(t - .7) / .25));
    }
    // How much slower than the Thor this device is, pauses included
    private double slow(double more, double moreWeight) { return (measured + more + TRUST) / (weight + moreWeight + TRUST); }
    synchronized int secondsLeft(long now) {
        double here = step < 0 ? 0 : (now - began) / 1000.0, w = step < 0 ? 0 : SECONDS[step] * (parts ? inStep - firstPart : within(now));
        return (int) Math.ceil((1 - fraction(now)) * ALL * (parts ? slow(here, w) : slow(0, 0)));
    }
}
