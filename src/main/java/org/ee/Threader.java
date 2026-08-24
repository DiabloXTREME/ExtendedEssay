package org.ee;

import java.io.IOException;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Arrays;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadPoolExecutor;

public class Threader {
    private static ThreadPoolExecutor threadPool;
    private static long startTime;
    private static long minutes;
    private static long warmup;

    static void main(String[] args) throws IOException {
        ServerSocket server = new ServerSocket(1234);
        threadPool = (ThreadPoolExecutor) Executors.newCachedThreadPool(); // Basically the Thread Pool can grow unrestricted
        startTime = System.nanoTime();
        minutes = (long) 5 * 60 * 1_000_000_000; // Five minutes in nanoseconds
        warmup = (long) 60 * 1_000_000_000; // One minute in nanoseconds
        // Warmup
        while (System.nanoTime() - startTime < warmup) {
            threadPool.execute(() -> {
                System.out.println("Warmup");
            });
        }
        while (System.nanoTime() - startTime < minutes) {
            Socket socket = server.accept();
            threadPool.execute(() -> {
                try {
                    process(socket);
                } catch (InterruptedException | IOException e) { // IntelliJ demands that I add this
                    throw new RuntimeException(e);
                } catch (ArithmeticException e) {
                    throw new RuntimeException("Fail Condition");
                }
            });
        }
    }

    public static void process(Socket s) throws InterruptedException, IOException {
        if (Arrays.toString(s.getInputStream().readAllBytes()).contains("fail"))
            throw new ArithmeticException();
        Thread.sleep(5);
        OutputStream out = s.getOutputStream();
        String output = """
                HTTP/1.1 200 OK\r
                Content-Type: text/plain\r
                Content-Length: 2\r
                Connection: close\r
                \r
                OK"""; // Standard HTTP response
        out.write(output.getBytes());
        out.flush();
        s.close();
    }
}
