package com.test;

import javax.xml.crypto.Data;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.nio.charset.StandardCharsets;

public class UDPTestServer {
    public static void main(String[] args) throws IOException{
        DatagramSocket ds = new DatagramSocket(1234);
        byte[] receive = new byte[65535]; // Received data (not sure why it is 65535?)

        DatagramPacket DpRecieve = null;
        while(true){
            // DatagramPacket that takes in the data
            DpRecieve = new DatagramPacket(receive, receive.length);

            // Recieve the data
            ds.receive(DpRecieve);

            System.out.println("Client: " + stringBuilder(receive));

            if(stringBuilder(receive).toString().equals("leave")){
                System.out.println("Terminated");
                break;
            } else if (stringBuilder(receive).toString().equals("affirm")){
                System.out.println("hola");
                ds.send(new DatagramPacket("data".getBytes(StandardCharsets.UTF_8), "data".length(), DpRecieve.getAddress(), DpRecieve.getPort()));
            }
            receive = new byte[65525];
        }
    }

    public static StringBuilder stringBuilder (byte[] data){
        if (data == null)
            return null;
        StringBuilder string = new StringBuilder();
        int i = 0;
        while (data[i] != 0){
            string.append((char) data[i]); // Converts to char and adds to the string
            i++;
        }
        return string;
    }
}
