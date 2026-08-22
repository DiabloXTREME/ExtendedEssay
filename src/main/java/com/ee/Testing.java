package com.ee;

import java.util.ArrayList;

import com.ee.DataPoint;

public class Testing {
    public static void CSVTest() {
        ArrayList<DataPoint> testPayload = new ArrayList<DataPoint>();
        for (int i = 0; i < 10000; i++) {
            testPayload.add(
                    new DataPoint(Math.random() * 100 * i)
            );
        }
        for (int i = 0; i < 10000; i++) {
            testPayload.add(
                    new DataPoint((int)(Math.random() * 100 * i))
            );
        }
        for (int i = 0; i < 10000; i++) {
            testPayload.add(
                    new DataPoint((long)(Math.random() * 100 * i))
            );
        }
        ActorTest test = new ActorTest(Main.typeOfTest.CPU, 100);
        DataHandler.writeData(test.toStringArray(), testPayload);

    }
    public static void main(String[] args){
        CSVTest();
    }
}
