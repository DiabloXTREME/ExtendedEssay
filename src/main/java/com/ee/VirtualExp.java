package com.ee;

import java.io.IOException;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.UnknownHostException;

/**
 * Same request-handling shape as {@link ThreadTest} (accept a socket, read
 * the request, respond, crash on an injected failure) but backed by virtual
 * threads instead of platform threads. Deliberately has no equivalent of
 * {@link ThreadTest}'s MAX_THREADS cap/queue fallback: unlike platform
 * threads, virtual threads are cheap enough that the JVM is expected to
 * schedule far more of them without exhausting OS resources - that
 * difference is exactly what this test is measuring against ThreadTest.
 */
public class VirtualExp extends Test {
    private int threadCount = 0;

    public VirtualExp(Main.typeOfTest type, int numberOfTests) throws UnknownHostException {
        super("VirtualThread", type, numberOfTests);
    }

    @Override
    public void runTest(int minutes) throws IOException {
        ServerSocket server = new ServerSocket(getPort());
        long startTime = System.nanoTime();
        while (System.nanoTime() - startTime < minutes * 60_000_000_000L) {
            Socket socket = server.accept();
            handleSocketConnection(socket);
        }
    }

    private void handleSocketConnection(Socket socket) {
        Thread.ofVirtual().start(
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
                        // the virtual thread dying afterwards is the point being measured.
                        try {
                            OutputStream out = socket.getOutputStream();
                            String response =
                                    "HTTP/1.1 200 OK\r\n" +
                                            "Content-Type: text/plain\r\n" +
                                            "Content-Length: 2\r\n" +
                                            "Connection: close\r\n" +
                                            "\r\n" +
                                            "OK";
                            out.write(response.getBytes());
                            out.flush();
                            socket.close();
                        } catch (Exception ignore) {
                        }
                    }
                    if (failure) {
                        throw new SimulatedFailureException("Injected failure: crashing virtual thread " + Thread.currentThread());
                    }
                }
        );
        threadCount++;
    }

    @Override
    public void idle() {
        System.out.println("Idle");
    }

    @Override
    public void runWarmup() {
        for (int i = 0; i < 100; i++) {
            Thread.ofVirtual().start(
                    () -> {
                        try {
                            Thread.sleep(10);
                        } catch (InterruptedException e) {
                            throw new RuntimeException(e);
                        }
                    }
            );
        }
    }

    /**
     * Runs this experiment as a standalone process: {@code java -cp <classpath> com.ee.VirtualExp <TYPE> <minutes>}.
     * Launched by {@link Benchmarker} pinned to specific cores via {@code taskset}.
     */
    public static void main(String[] args) throws Exception {
        Main.typeOfTest type = Main.typeOfTest.valueOf(args[0]);
        int minutes = Integer.parseInt(args[1]);

        VirtualExp exp = new VirtualExp(type, 1);
        long warmupStart = System.nanoTime();
        while (System.nanoTime() - warmupStart < exp.getWarmupSeconds() * 1_000_000_000L) {
            exp.runWarmup();
        }
        exp.runTest(minutes);
    }
}
