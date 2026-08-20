package com.ee;
import java.time.LocalDateTime;

/**
 The {@code Test} abstract class is meant to make it much easier to process the various test types, so that in the
 unfortunate event of a change being needed to an IV or DV, changing that one class doesn't break the entire processing
 pipeline (hopefully). <br>

 @implNote
 {@link #name} is the name of the test (Actor, Threads, Virtual Threads). <br><br><br>
 {@link #type} is the type of the test (CPU Usage, Latency, Failure Rate). <br><br><br>
 {@link #testDate} is the date & time ({@code LocalDateTime}) at which the test was done. <br><br><br>
 {@link #warmup} is the amount of time for which the program runs to warmup (before data collection). <br><br><br>
 {@link #cooldown} is the amount of time for which the program idles in between increments. <br><br><br>
 {@link #warmupOver} is the boolean which determines whether the warmup needs to be done or not. <br><br><br>
 {@link #cooldownOn} is the boolean which determines whether the cooldown is currently going on (stop requests). <br><br><br>
 {@link #status} is the enum which is used to determine the state of the Test (they are pretty obvious). <br><br><br>
 {@link #time1} and {@link #time2} are values used to maintain time tracking. <br><br><br>
  */

public abstract class Test {
    private final String name, type;
    private final LocalDateTime testDate;
    private final int warmup, cooldown;
    private boolean warmupOver, cooldownOn;
    private int time1, time2;
    private Main.state status;


    public Test(String name, String type) {
        this.name = name;
        this.type = type;
        this.testDate = LocalDateTime.now();
        this.warmup = 10;
        this.cooldown = 3;
        this.warmupOver = true;
        this.cooldownOn = false;
    }

    public String getType() {
        return type;
    }

    public String getName() {
        return name;
    }

    public void run(){
        time1 = LocalDateTime.MAX.getMinute();
        while ()
    }
    public abstract void runTest();

    @Override
    public String toString(){
        return type + " " + name + " " + testDate;
    }

    public boolean isWarmupOver() {
        return warmupOver;
    }

    public boolean isCooldownOn() {
        return cooldownOn;
    }

}
