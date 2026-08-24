package com.test;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.UnknownHostException;

public class testertester {
    void main(String[] args) throws InterruptedException {
        long time1 = System.nanoTime();
        Thread ts = new Thread(()->{
            try {
                wait(10000);
            } catch (InterruptedException e) {
                throw new RuntimeException(e);
            }
        });
        while (System.nanoTime() - time1 > 100_000_000) {

            Thread t = new Thread(
                    () -> {
                        try (Socket socket = new Socket("localhost", 8080)) {
                            OutputStream out = socket.getOutputStream();
                            InputStream in = socket.getInputStream();
                            String request =
                                    "GET / HTTP/1.1\r\n" +
                                            "Host: localhost\r\n" +
                                            "Connection: close\r\n" +
                                            "\r\n";

                            out.write(request.getBytes());
                            out.flush();

                            // Read HTTP response
                            byte[] buffer = new byte[1024];
                            int bytesRead;

                            while ((bytesRead = in.read(buffer)) != -1) {
                                String response = new String(buffer, 0, bytesRead);
                                System.out.print(response);
                            }

                            socket.close();

                        } catch (IOException e) {
                            throw new RuntimeException(e);
                        }
                    }
            );
        }
    }
}
