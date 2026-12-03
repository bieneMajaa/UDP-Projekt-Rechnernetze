package Server;


import java.net.*;
import java.nio.charset.StandardCharsets;

public class UDPServer {

    public static void main(String[] args) throws Exception {

        DatagramSocket serverSocket = new DatagramSocket(9876);

        System.out.println("Server gestartet...");

        byte[] receiveData = new byte[1024];

        while (true) {

            DatagramPacket receivePacket = new DatagramPacket(receiveData, receiveData.length);

            serverSocket.receive(receivePacket);

            // Empfangene Nachricht lesen, Wandelt nur die tatsächlich empfangenen Bytes um.
            String message = new String(receivePacket.getData(),receivePacket.getOffset(),receivePacket.getLength(),StandardCharsets.UTF_8);
            //-> getData() liefert das gesamte Byte-Array, getLength() gibt an, wie viele Bytes tatsächlich empfangen wurden, und getOffset() gibt die Startposition an.

            System.out.println("Empfangen: " + message);

            // Nachricht zerlegen
            String[] parts = message.split(";");

            if (parts.length == 3 && parts[0].equals("PING")) {

                // Sequenznummer und Versuch übernehmen
                String sequence = parts[1];
                String attempt = parts[2];

                // Passende Pong-Nachricht erstellen
                String response = "PONG;" + sequence + ";" + attempt;

                byte[] sendData = response.getBytes(StandardCharsets.UTF_8);

                // Antwort an den Absender schicken
                DatagramPacket sendPacket = new DatagramPacket(sendData, sendData.length, receivePacket.getAddress(), receivePacket.getPort());

                serverSocket.send(sendPacket);

                System.out.println("Gesendet: " + response);
            }

            // Bei ungültigen Nachrichten passiert nichts.
        }
    }
}

