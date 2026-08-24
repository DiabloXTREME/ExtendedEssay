package com.ee;

import java.io.File;
import java.io.IOException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Orchestrates a full benchmark run for one concurrency model
 * ({@link ThreadExp} / {@link VirtualExp} / {@link ActorExp}) across three
 * experiment types:
 *
 * <ul>
 *   <li>CPU - sweeps request rate, records average CPU usage on cores 0,1</li>
 *   <li>LATENCY - sweeps request rate, records wrk2's reported p99 latency</li>
 *   <li>FAULT - fixed rate, sweeps the wrk2 failure-injection percentage
 *       (see {@code scripts/failure.lua}), records p99 latency</li>
 * </ul>
 *
 * The experiment's server is launched as its own JVM process pinned to
 * cores 0,1 via {@code taskset}, so its CPU usage can be isolated and
 * measured with {@code mpstat -P 0,1}. mpstat itself is pinned to cores 2,3
 * via {@code taskset} so its own overhead doesn't land on the cores being
 * measured. Each CPU sample discards mpstat's first 15 one-second readings
 * (a lead-in window) and averages the following 60, which line up with
 * wrk2's own 60-second run.
 *
 * Requires {@code taskset}, {@code mpstat} (sysstat) and {@code wrk2} on
 * PATH, at least 4 CPU cores, and {@code scripts/failure.lua} on disk.
 */
public class Benchmarker {

    private static final int[] RATES = {100, 1_000, 10_000, 100_000, 1_000_000};
    private static final int FAULT_RATE = 10_000;
    private static final int FAILURE_SLICES = 9; // 10%, 20%, ..., 90%

    private static final int WRK_THREADS = 4;
    private static final int WRK_CONNECTIONS = 100;
    private static final int WRK_DURATION_SECONDS = 60;
    private static final int MPSTAT_LEAD_SECONDS = 15;
    private static final int MPSTAT_SAMPLE_SECONDS = 60;
    private static final int COOLDOWN_SECONDS = 60;

    private static final String SERVER_CORES = "0,1";
    private static final String MPSTAT_CORES = "2,3";
    private static final String TARGET_URL = "http://127.0.0.1:1234/";
    private static final String LUA_SCRIPT = "scripts/failure.lua";

    private final File logDir = new File("EEData/logs");

    public Benchmarker() {
        logDir.mkdirs();
    }

    // ---- experiment types ---------------------------------------------

    /** Sweeps {@link #RATES}, recording (rate, average CPU usage % on cores 0,1) per step. */
    public void runCpuExperiment(String expClassName) throws IOException, InterruptedException {
        Test meta = createExpInstance(expClassName, Main.typeOfTest.CPU);
        Process server = launchServer(expClassName, Main.typeOfTest.CPU, minutesFor(RATES.length));
        try {
            ArrayList<DataPoint> points = new ArrayList<>();
            for (int i = 0; i < RATES.length; i++) {
                int rate = RATES[i];
                double cpuUsage = sampleCpuUsage(rate, 0);
                System.out.printf("[%s CPU] rate=%d req/s -> cpu=%.2f%%%n", expClassName, rate, cpuUsage);
                points.add(new DataPoint(rate, cpuUsage));
                cooldownUnlessLast(i, RATES.length);
            }
            DataHandler.writeData(meta, points);
        } finally {
            server.destroy();
        }
    }

    /** Sweeps {@link #RATES}, recording (rate, wrk2 p99 latency ms) per step. */
    public void runLatencyExperiment(String expClassName) throws IOException, InterruptedException {
        Test meta = createExpInstance(expClassName, Main.typeOfTest.LATENCY);
        Process server = launchServer(expClassName, Main.typeOfTest.LATENCY, minutesFor(RATES.length));
        try {
            ArrayList<DataPoint> points = new ArrayList<>();
            for (int i = 0; i < RATES.length; i++) {
                int rate = RATES[i];
                double latencyMs = runWrk(rate, 0);
                System.out.printf("[%s LATENCY] rate=%d req/s -> p99=%.2fms%n", expClassName, rate, latencyMs);
                points.add(new DataPoint(rate, latencyMs));
                cooldownUnlessLast(i, RATES.length);
            }
            DataHandler.writeData(meta, points);
        } finally {
            server.destroy();
        }
    }

    /** Fixed rate ({@link #FAULT_RATE}), sweeps failure percentage 10%-90%, recording (failure %, wrk2 p99 latency ms) per step. */
    public void runFaultToleranceExperiment(String expClassName) throws IOException, InterruptedException {
        Test meta = createExpInstance(expClassName, Main.typeOfTest.FAULT);
        Process server = launchServer(expClassName, Main.typeOfTest.FAULT, minutesFor(FAILURE_SLICES));
        try {
            ArrayList<DataPoint> points = new ArrayList<>();
            for (int slice = 1; slice <= FAILURE_SLICES; slice++) {
                int failurePercent = slice * 10;
                double latencyMs = runWrk(FAULT_RATE, failurePercent);
                System.out.printf("[%s FAULT] rate=%d req/s failure=%d%% -> p99=%.2fms%n",
                        expClassName, FAULT_RATE, failurePercent, latencyMs);
                points.add(new DataPoint(failurePercent, latencyMs));
                cooldownUnlessLast(slice - 1, FAILURE_SLICES);
            }
            DataHandler.writeData(meta, points);
        } finally {
            server.destroy();
        }
    }

    private void cooldownUnlessLast(int index, int total) throws InterruptedException {
        if (index < total - 1) {
            Thread.sleep(COOLDOWN_SECONDS * 1000L);
        }
    }

    // ---- process orchestration -----------------------------------------

    /** Starts the experiment's server pinned to {@link #SERVER_CORES}, and waits out its warmup before returning. */
    private Process launchServer(String expClassName, Main.typeOfTest type, int minutes) throws IOException, InterruptedException {
        String classpath = System.getProperty("java.class.path");
        ProcessBuilder pb = new ProcessBuilder(
                "taskset", "-c", SERVER_CORES,
                "java", "-cp", classpath, "com.ee." + expClassName,
                type.name(), String.valueOf(minutes)
        );
        pb.redirectOutput(new File(logDir, expClassName + "-" + type + "-server.log"));
        pb.redirectErrorStream(true);
        Process process = pb.start();

        Test warmupRef = createExpInstance(expClassName, type);
        Thread.sleep((warmupRef.getWarmupSeconds() + 5) * 1000L); // + buffer for JVM startup and socket bind
        return process;
    }

    private int minutesFor(int steps) {
        int stepSeconds = Math.max(WRK_DURATION_SECONDS, MPSTAT_LEAD_SECONDS + MPSTAT_SAMPLE_SECONDS) + COOLDOWN_SECONDS;
        int totalSeconds = 15 // warmup + startup buffer
                + steps * stepSeconds
                + 30; // shutdown buffer
        return totalSeconds / 60 + 1;
    }

    /**
     * Runs mpstat (a {@link #MPSTAT_LEAD_SECONDS}s lead-in, then
     * {@link #MPSTAT_SAMPLE_SECONDS}s sampled alongside wrk2's run)
     * concurrently with wrk2 at the given rate/failure%, and returns the
     * average CPU usage % across cores 0,1 for the sampled window.
     */
    private double sampleCpuUsage(int rate, int failurePercent) throws IOException, InterruptedException {
        ProcessBuilder mpstatBuilder = new ProcessBuilder(
                "taskset", "-c", MPSTAT_CORES,
                "mpstat", "-P", SERVER_CORES, "1", String.valueOf(MPSTAT_LEAD_SECONDS + MPSTAT_SAMPLE_SECONDS)
        );
        mpstatBuilder.environment().put("LC_ALL", "C"); // stable, locale-independent output format
        mpstatBuilder.redirectErrorStream(true);
        Process mpstat = mpstatBuilder.start();

        // mpstat's lead-in window: let it stabilize before wrk2 starts generating load,
        // then wrk2's 60s run lines up with mpstat's remaining 60 sampled seconds.
        Thread.sleep(MPSTAT_LEAD_SECONDS * 1000L);
        runWrk(rate, failurePercent);

        String mpstatOutput = readAll(mpstat);
        return parseMpstatWindowedCpuUsage(mpstatOutput, MPSTAT_LEAD_SECONDS, MPSTAT_SAMPLE_SECONDS);
    }

    /** Runs wrk2 for {@link #WRK_DURATION_SECONDS}s at the given rate/failure% and returns the reported p99 latency in ms. */
    private double runWrk(int rate, int failurePercent) throws IOException, InterruptedException {
        ProcessBuilder wrkBuilder = new ProcessBuilder(
                "wrk2", "-t" + WRK_THREADS, "-c" + WRK_CONNECTIONS,
                "-d" + WRK_DURATION_SECONDS + "s", "-R" + rate, "-L",
                "-s", LUA_SCRIPT, TARGET_URL
        );
        wrkBuilder.environment().put("FAILURE_PERCENT", String.valueOf(failurePercent));
        wrkBuilder.redirectErrorStream(true);
        Process wrk = wrkBuilder.start();
        String wrkOutput = readAll(wrk);
        return parseWrkP99LatencyMs(wrkOutput);
    }

    private Test createExpInstance(String expClassName, Main.typeOfTest type) throws UnknownHostException {
        return switch (expClassName) {
            case "ThreadExp" -> new ThreadExp(type, 1);
            case "VirtualExp" -> new VirtualExp(type, 1);
            case "ActorExp" -> new ActorExp(type, 1);
            default -> throw new IllegalArgumentException("Unknown experiment class: " + expClassName);
        };
    }

    private static String readAll(Process process) throws IOException, InterruptedException {
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        process.waitFor();
        return output;
    }

    // ---- output parsing -------------------------------------------------

    /**
     * mpstat -P 0,1 prints one line per core per second, e.g.:
     * <pre>
     * 21:34:05     0    5.00 ... 93.00
     * 21:34:05     1    4.50 ... 94.00
     * </pre>
     * always in ascending core order within a second, so a "0" line marks
     * the start of a new one-second sample. Keeps samples in
     * [discardSeconds, discardSeconds + keepSeconds) and averages (100 - idle)
     * across both cores over that window.
     */
    private static double parseMpstatWindowedCpuUsage(String mpstatOutput, int discardSeconds, int keepSeconds) {
        int secondIndex = -1;
        double idleSum = 0;
        int idleCount = 0;
        for (String line : mpstatOutput.split("\n")) {
            if (line.startsWith("Average:") || line.isBlank()) {
                continue;
            }
            String[] parts = line.trim().split("\\s+");
            if (parts.length < 3) {
                continue;
            }
            String cpuId = parts[1];
            if (!cpuId.equals("0") && !cpuId.equals("1")) {
                continue;
            }
            if (cpuId.equals("0")) {
                secondIndex++;
            }
            if (secondIndex < discardSeconds || secondIndex >= discardSeconds + keepSeconds) {
                continue;
            }
            double idle = Double.parseDouble(parts[parts.length - 1]);
            idleSum += idle;
            idleCount++;
        }
        if (idleCount == 0) {
            return -1;
        }
        return 100.0 - (idleSum / idleCount);
    }

    // wrk2 -L prints a full percentile histogram; take the 99th percentile line, e.g. " 99.000%    1.23ms".
    private static final Pattern P99_PATTERN = Pattern.compile("99\\.000%\\s+([\\d.]+)(us|ms|s)");

    private static double parseWrkP99LatencyMs(String wrkOutput) {
        Matcher matcher = P99_PATTERN.matcher(wrkOutput);
        if (!matcher.find()) {
            return -1;
        }
        double value = Double.parseDouble(matcher.group(1));
        return switch (matcher.group(2)) {
            case "us" -> value / 1000.0;
            case "s" -> value * 1000.0;
            default -> value;
        };
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        Benchmarker benchmarker = new Benchmarker();
        String[] experiments = {"ThreadExp", "VirtualExp", "ActorExp"};
        for (String exp : experiments) {
            benchmarker.runCpuExperiment(exp);
            benchmarker.runLatencyExperiment(exp);
            benchmarker.runFaultToleranceExperiment(exp);
        }
    }
}
