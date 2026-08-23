package com.ee;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.UnknownHostException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

public class ThreadTest extends Test{
    private BlockingQueue<Socket> queue = new LinkedBlockingQueue<>(); // A BlockingQueue is basically a Queue but it can, when .put() is used, block a thread until there is a response
    private final int MAX_THREADS = 1_000_000;
    private int threadCount = 0;
    public ThreadTest(Main.typeOfTest type, int numberOfTests) throws UnknownHostException {
        super("Thread", type, numberOfTests);
    }

    @Override
    public void runTest() throws IOException {
        ServerSocket server = new ServerSocket(8080);
        Socket socket  = server.accept();
        try{
            Thread thread = new Thread(
                    ()->{
                        try{
                            Thread.sleep(5);
                        } catch (InterruptedException e) {
                            throw new RuntimeException(e);
                        } finally {
                            try{
                                socket.close();
                            } catch (Exception ignore){

                            }
                            useQueue();
                        }
                    }
            );
            thread.start();
        }
        catch (Throwable E){
            queue.add(socket);
        }

    }

    private void useQueue() {
        Socket socket = queue.poll(); // Get the socke to do
        if (socket == null)
            return;
        try{
            Thread thread = new Thread(
                    () -> {

                    }
                    );
        } catch (Throwable e){
            queue.add(socket);
        }
    }


    @Override
    public void idle() {

    }


    @Override
    public void runWarmup() {

    }
}
