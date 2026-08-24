package com.ee;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.LocalDateTime;

/**
 * The {@code Test} abstract class is meant to make it much easier to process the various test types, so that in the
 * unfortunate event of a change being needed to an IV or DV, changing that one class doesn't break the entire processing
 * pipeline (hopefully). <br>
 *
 * @implNote {@link #name} is the name of the test (Actor, Threads, Virtual Threads). <br><br><br>
 * {@link #type} is the type of the test (CPU Usage, Latency, Failure Rate). <br><br><br>
 * {@link #testDate} is the date & time ({@code LocalDateTime}) at which the test was done. <br><br><br>
 * {@link #warmup} is the amount of time for which the program runs to warmup (before data collection). <br><br><br>
 * {@link #cooldown} is the amount of time for which the program idles in between increments. <br><br><br>
 * {@link #warmupOngoing} is the boolean which determines whether the warmup needs to be done or not. <br><br><br>
 * {@link #cooldownOn} is the boolean which determines whether the cooldown is currently going on (stop requests). <br><br><br>
 * {@link #status} is the enum which is used to determine the state of the Test (they are pretty obvious). <br><br><br>
 * {@link #time1} and {@link #time2} are values used to maintain time tracking. <br><br><br>
 */

public abstract class Test {
    private final String name;
    private final LocalDateTime testDate;
    private final int warmup, cooldown, numberOfTests;
    private boolean warmupOngoing, cooldownOn, dataSaved;
    private long time1, time2;
    private Main.state status;
    private Main.typeOfTest type;
    private int port;
    private InetAddress ip;


    public Test(String name, Main.typeOfTest type, int numberOfTests) throws UnknownHostException {
        this.name = name;
        this.type = type;
        this.numberOfTests = numberOfTests;
        this.testDate = LocalDateTime.now();
        this.warmup = 10;
        this.cooldown = 3;
        this.warmupOngoing = true;
        this.cooldownOn = false;
        this.dataSaved = false;
        this.port = 1234;
        this.ip = InetAddress.getLocalHost();

    }

    public Main.typeOfTest getType() {
        return type;
    }

    public int getPort() {
        return port;
    }

    public int getWarmupSeconds() {
        return warmup;
    }

    public String getName() {
        return name;
    }

    public void run() {
        status = Main.state.WARMUP;
        conditionalTimer(warmupOngoing, warmup, this::runWarmup);
        status = Main.state.RUNNING;
        for (int i = 1; i < numberOfTests + 1; i++) {
            try {
                runTest(5);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
            idleLoop();
        }
        status = Main.state.FINISHING;

    }

    public abstract void runTest(int minutes) throws IOException;

    public abstract void idle();

    public abstract void runWarmup();

    private void conditionalTimer(boolean condition, int duration, Runnable func) {
        // Runnable is a special Object which takes in a function, and then lets it be run. Interesting.
        time1 = System.nanoTime();
        while (condition) {
            func.run();
            if ((System.nanoTime() - time1) >= duration*1_000_000_000L) { // Duration: Seconds -> Nanoseconds
                condition = false;
            }
        }
    }

    private void idleLoop() {
        status = Main.state.COOLDOWN;
        conditionalTimer(cooldownOn, cooldown, this::idle);
        status = Main.state.RUNNING;
    }

    @Override
    public String toString() {
        return name + "|" + type + "\n" + testDate + "\n" ;
    }

    public String[] toStringArray(){
        return new String[] {name, type.toString(), Integer.toString(testDate.getDayOfMonth()) + "-"+Integer.toString(testDate.getHour()) + "-"+Integer.toString(testDate.getMinute())};
    }

    public boolean isWarmupOngoing() {
        return warmupOngoing;
    }

    public boolean isCooldownOn() {
        return cooldownOn;
    }

    public boolean isDataSaved() {
        return dataSaved;
    }

    public void setDataSaved(boolean dataSaved) {
        this.dataSaved = dataSaved;
    }
}
