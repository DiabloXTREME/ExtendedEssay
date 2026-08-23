package com.test;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

public class UDPTestClient {
    static int load = 0;
    static boolean loadTest;

    public static void main(String[] args) throws IOException {
        byte[] receive = new byte[65525];

        Scanner sc = new Scanner(System.in);

        DatagramSocket ds = new DatagramSocket(); // Creates the UDP socket connection

        InetAddress ip = InetAddress.getLocalHost(); // IP Address for localhost

        byte[] buffer = null; // Basically store the bytes that get sent with the packets
        DatagramPacket dataPacket = null;

        while (true) {
            int j = 0;
            while(loadTest){
                if (j == load){
                    loadTest = false;
                }
                StringBuilder test = new StringBuilder();
                for (int i = 0; i < 23; i++){
                    test.append((char) (i+41));
                }
                buffer = test.toString().getBytes();
                DatagramPacket data = new DatagramPacket(buffer, buffer.length, ip, 1234);
                ds.send(data);
                j++;
            }

            String input = sc.nextLine();

            // Turn the String into a byte[]
            buffer = input.getBytes();

            // Create the DatagramPacket (UDP Packet)
            DatagramPacket data = new DatagramPacket(buffer, buffer.length, ip, 1234); // Payload, Payload length, Destination IP, Destination Port

            // Send the packets
            ds.send(data);

            // break on "exit"
            if(input.equals("exit"))
                break;
            if(input.equals("LoadTest")){
                load = sc.nextInt();
                loadTest = true;
            }
            if(input.equals("affirm")){
                ds.send(new DatagramPacket("yes".getBytes(StandardCharsets.UTF_8), "yes".length(), ip, 1234));
            }
            dataPacket = new DatagramPacket(receive, receive.length);
            ds.receive(dataPacket);
            System.out.println("Server: " + UDPTestServer.stringBuilder(receive));

            receive = new byte[65525];
        }
    }

}
