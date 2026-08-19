package com.ee;

public class Benchmarker {
    private final int magnitude, failure_slices;

    public Benchmarker(){
        magnitude = 5; // Order of magnitudes of the Requests per Second (n = 5: 10; 100; 1,000; 10,000; 100,000)
        failure_slices = 9; // Percentages of failures (maximum 90%, minimum 10%) tested (n = 3: 30%, 60%, 90%)

    }

    public int getMagnitude() {
        return magnitude;
    }

    public int getFailure_slices() {
        return failure_slices;
    }
}
