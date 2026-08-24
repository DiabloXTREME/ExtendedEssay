package com.ee;

import java.io.IOException;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.UnknownHostException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

public class ThreadExp extends Test {
    private BlockingQueue<Socket> queue = new LinkedBlockingQueue<>(); // A BlockingQueue is basically a Queue but it can, when .put() is used, block a thread until there is a response
    private final int MAX_THREADS = 1_000_000;
    private int threadCount = 0;

    public ThreadExp(Main.typeOfTest type, int numberOfTests) throws UnknownHostException {
        super("Thread", type, numberOfTests);
    }

    @Override
    public void runTest(int minutes) throws IOException {
        ServerSocket server = new ServerSocket(getPort());
        long startTime = System.nanoTime();
        while(System.nanoTime() - startTime < minutes * 60_000_000_000L) {
            Socket socket = server.accept();
            try {
                if (threadCount <= MAX_THREADS) {
                    handleSocketConnection(socket);
                } else {
                    queue.add(socket);
                    useQueue();
                }
            } catch (Throwable E) {
                queue.add(socket);
            }
        }
    }

    private void useQueue() {
        if (threadCount > MAX_THREADS)
            return;
        Socket socket = queue.poll(); // Get the socket to do
        if (socket == null)
            return;
        try {
            handleSocketConnection(socket);
        } catch (Throwable e) {
            queue.add(socket);
        }
    }

    private void handleSocketConnection(Socket socket) {
        Thread thread = new Thread(
                () -> {
                    boolean failure = false;
                    try {
                        String request = RequestUtil.readRequest(socket);
                        failure = RequestUtil.isFailureRequest(request);
                        Thread.sleep(5);
                    } catch (InterruptedException | IOException e) {
                        throw new RuntimeException(e);
                    } finally {
                        // Respond before crashing so wrk2 still sees a completed request -
                        // the OS thread dying afterwards is the point being measured.
                        try {
                            OutputStream out = socket.getOutputStream(); // Basically what is used to send back a response
                            String response =
                                    "HTTP/1.1 200 OK\r\n" +
                                            "Content-Type: text/plain\r\n" +
                                            "Content-Length: 2\r\n" +
                                            "Connection: close\r\n" +
                                            "\r\n" +
                                            "OK"; // Standard HTTP response
                            out.write(response.getBytes());
                            out.flush(); // Basic precautionary step
                            socket.close();
                        } catch (Exception ignore) {
                        }
                    }
                    if (failure) {
                        throw new SimulatedFailureException("Injected failure: crashing thread " + Thread.currentThread().getName());
                    }
                }
        );
        thread.start();
        threadCount++;
    }


    @Override
    public void idle() {
        System.out.println("Idle");
    }


    @Override
    public void runWarmup() {
        for(int i = 0; i < 100; i++){
            Thread thread = new Thread(
                    () ->{
                        try {
                            Thread.sleep(10);
                        } catch (InterruptedException e) {
                            throw new RuntimeException(e);
                        }
                    }
            );
            thread.start();
        }
    }

    /**
     * Runs this experiment as a standalone process: {@code java -cp <classpath> com.ee.ThreadExp <TYPE> <minutes>}.
     * Launched by {@link Benchmarker} pinned to specific cores via {@code taskset}.
     */
    public static void main(String[] args) throws Exception {
        Main.typeOfTest type = Main.typeOfTest.valueOf(args[0]);
        int minutes = Integer.parseInt(args[1]);

        ThreadExp exp = new ThreadExp(type, 1);
        long warmupStart = System.nanoTime();
        while (System.nanoTime() - warmupStart < exp.getWarmupSeconds() * 1_000_000_000L) {
            exp.runWarmup();
        }
        exp.runTest(minutes);
    }
}
