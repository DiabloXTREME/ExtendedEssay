package com.ee;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;

public class DataHandler {
    public static void writeData(Test test, ArrayList<DataPoint> dict){
        // Thank god for the internet and letting me find a pretty easy way to write to files in Java, out of the nearly
        // 20 million of them.
        String[] header = test.toStringArray();
        Path file = Path.of("D:\\EEData\\"+header[2]+".csv");
        try {
            Files.writeString(file, header[0]+","+header[1]+","+header[2]+"\n", StandardOpenOption.CREATE_NEW);
            for (DataPoint dataPoint : dict) {
                Files.writeString(file, dataPoint.xToString() + "," + dataPoint.yToString() + "\n", StandardOpenOption.APPEND);
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
