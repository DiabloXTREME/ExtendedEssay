package com.ee;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Drives a full benchmark sweep against whichever {@link Test} (ThreadTest /
 * VirtualTest / ActorTest) it's given: starts that test's server, then for
 * every (requests-per-second magnitude, failure percentage) combination
 * from {@link Benchmarker}, runs {@code mpstat} and {@code wrk2}
 * (with {@code scripts/failure.lua} for fault injection) concurrently, and
 * records (CPU usage %, p99 latency ms) as one {@link DataPoint}. The full
 * sweep is written to CSV via {@link DataHandler}.
 *
 * Requires the {@code mpstat} (sysstat) and {@code wrk2} binaries to be on
 * PATH.
 */
public class MonitorRunner {

    private static final int[] RATES_PER_SECOND = {10, 100, 1_000, 10_000, 100_000};
    private static final int SAMPLE_DURATION_SECONDS = 30;
    private static final int WRK_THREADS = 4;
    private static final int WRK_CONNECTIONS = 100;

    private final Benchmarker benchmarker;
    private final String targetUrl;
    private final String luaScriptPath;

    public MonitorRunner(Benchmarker benchmarker, String targetUrl, String luaScriptPath) {
        this.benchmarker = benchmarker;
        this.targetUrl = targetUrl;
        this.luaScriptPath = luaScriptPath;
    }

    /** Starts {@code test}'s server in the background, sweeps every configured load/failure combination, then writes the CSV. */
    public void run(Test test) throws InterruptedException, IOException {
        int totalSamples = benchmarker.getMagnitude() * benchmarker.getFailure_slices();
        int serverMinutes = (totalSamples * SAMPLE_DURATION_SECONDS) / 60 + 2; // + buffer for startup/teardown

        Thread server = new Thread(() -> {
            try {
                test.runTest(serverMinutes);
            } catch (IOException e) {
                System.err.println("Server under test stopped: " + e.getMessage());
            }
        }, "server-under-test");
        server.setDaemon(true);
        server.start();
        Thread.sleep(1000); // let the server bind before hammering it

        ArrayList<DataPoint> dataPoints = new ArrayList<>();
        for (int rate : java.util.Arrays.copyOf(RATES_PER_SECOND, benchmarker.getMagnitude())) {
            for (int slice = 1; slice <= benchmarker.getFailure_slices(); slice++) {
                int failurePercent = slice * 10; // 10%, 20%, ..., up to failure_slices*10%
                dataPoints.add(sample(rate, failurePercent));
            }
        }

        DataHandler.writeData(test, dataPoints);
    }

    /** Runs mpstat and wrk2 concurrently for one (rate, failure%) combination and returns (cpuUsage%, p99LatencyMs). */
    private DataPoint sample(int rate, int failurePercent) throws InterruptedException, IOException {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            ProcessBuilder mpstatBuilder = new ProcessBuilder(
                    "mpstat", "-P", "ALL", "1", String.valueOf(SAMPLE_DURATION_SECONDS));
            mpstatBuilder.redirectErrorStream(true);
            Process mpstat = mpstatBuilder.start();

            ProcessBuilder wrkBuilder = new ProcessBuilder(
                    "wrk2", "-t" + WRK_THREADS, "-c" + WRK_CONNECTIONS,
                    "-d" + SAMPLE_DURATION_SECONDS + "s", "-R" + rate, "-L",
                    "-s", luaScriptPath, targetUrl);
            wrkBuilder.environment().put("FAILURE_PERCENT", String.valueOf(failurePercent));
            wrkBuilder.redirectErrorStream(true);
            Process wrk = wrkBuilder.start();

            // Drain both streams concurrently so neither process blocks on a full pipe
            // while we're waiting on the other one.
            Future<String> mpstatOutput = pool.submit(() -> readAll(mpstat.getInputStream()));
            Future<String> wrkOutput = pool.submit(() -> readAll(wrk.getInputStream()));

            mpstat.waitFor();
            wrk.waitFor();

            double cpuUsage = parseMpstatCpuUsage(mpstatOutput.get());
            double latencyMs = parseWrkP99LatencyMs(wrkOutput.get());
            System.out.printf("rate=%d req/s failure=%d%% -> cpu=%.2f%% p99=%.2fms%n",
                    rate, failurePercent, cpuUsage, latencyMs);
            return new DataPoint(cpuUsage, latencyMs);
        } catch (ExecutionException e) {
            throw new RuntimeException(e.getCause());
        } finally {
            pool.shutdown();
        }
    }

    private static String readAll(InputStream in) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int read;
        while ((read = in.read(chunk)) != -1) {
            buffer.write(chunk, 0, read);
        }
        return buffer.toString(StandardCharsets.UTF_8);
    }

    // mpstat -P ALL's final summary line looks like:
    //   Average:     all   12.34    0.00    3.21    0.00    0.00    0.10    0.00    0.00    0.00   84.35
    // where the last column is %idle.
    private static double parseMpstatCpuUsage(String mpstatOutput) {
        double idle = 0;
        for (String line : mpstatOutput.split("\n")) {
            if (line.startsWith("Average:") && line.contains(" all ")) {
                String[] parts = line.trim().split("\\s+");
                idle = Double.parseDouble(parts[parts.length - 1]);
            }
        }
        return 100.0 - idle;
    }

    // wrk2 -L prints a full percentile histogram; we take the 99th percentile line, e.g. " 99.000%    1.23ms".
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

    public static void main(String[] args) throws InterruptedException, IOException {
        Main.typeOfTest type = Main.typeOfTest.LATENCY;
        Test test = switch (args.length > 0 ? args[0] : "thread") {
            case "virtual" -> new VirtualTest(type, 1);
            case "actor" -> new ActorTest(type, 1);
            default -> new ThreadTest(type, 1);
        };
        String luaScript = args.length > 1 ? args[1] : "scripts/failure.lua";
        MonitorRunner runner = new MonitorRunner(new Benchmarker(), "http://127.0.0.1:" + test.getPort() + "/", luaScript);
        runner.run(test);
    }
}
