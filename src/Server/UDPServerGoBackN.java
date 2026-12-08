package Server;


import java.net.*;
import java.nio.charset.StandardCharsets;

public class UDPServerGoBackN {

    public static void main(String[] args) throws Exception {
       DatagramSocket serverSocket = null;
        try{

            serverSocket = new DatagramSocket(9876);
            //für test -> Pong wird absichtlich verloren
            final boolean SIMULATE_PONG_LOSS = true;

            System.out.println("Server gestartet...");

            byte[] receiveData = new byte[1024];

            // Nächste erwartete Sequenznummer
            int expectedSequence = 1;

            while (true) {

                DatagramPacket receivePacket = new DatagramPacket(receiveData, receiveData.length);

                serverSocket.receive(receivePacket);

                // Empfangene Nachricht lesen, Wandelt nur die tatsächlich empfangenen Bytes um.
                String message = new String(receivePacket.getData(),receivePacket.getOffset(),receivePacket.getLength(),StandardCharsets.UTF_8);
                //-> getData() liefert das gesamte Byte-Array, getLength() gibt an, wie viele Bytes tatsächlich empfangen wurden, und getOffset() gibt die Startposition an.

                System.out.println("Empfangen: " + message);

                // Nachricht zerlegen
                String[] parts = message.split(";");
                try{
                    if (parts.length == 3 && parts[0].equals("PING")) {

                        // Sequenznummer und Versuch übernehmen
                        int sequence = Integer.parseInt(parts[1]);
                       // int attempt = Integer.parseInt(parts[2]);
//-----------ab hier anders-----------------------
                        if (sequence == expectedSequence) {

                            System.out.println("Neuer Ping: " + sequence);

                            // Nächste erwartete Sequenznummer
                            expectedSequence++;

                        } else {

                            System.out.println("Doppelter oder verspäteter Ping: " + sequence);
                        }

                        // Kumulative Bestätigung:
                        // Alle Nachrichten bis zu dieser Nummer sind angekommen.
                        int ack = expectedSequence - 1;

                        // Künstliche Verzögerung
                        Thread.sleep(200);

                        // Passende Pong-Nachricht erstellen mit der selben Sequenznummer
                        String response = "PONG;" + ack;
//-----------bis hier anders-----------------------
                        byte[] sendData = response.getBytes(StandardCharsets.UTF_8);

                        // Antwort an den Absender schicken
                        DatagramPacket sendPacket = new DatagramPacket(sendData, sendData.length, receivePacket.getAddress(), receivePacket.getPort());

                        serverSocket.send(sendPacket);

                        System.out.println("Gesendet: " + response);
                    } else{
                        System.out.println("Ungültige Nachricht");
                    }

                
                }catch(NumberFormatException e){
                System.out.println("Ungültige Nachricht");
                }
            }
        }catch(Exception e ){
            System.out.println("Serverfehler: "+e.getMessage());
        } finally{
            if(serverSocket !=null){
                serverSocket.close();
                System.out.println("Server-Socket ist geschlossen");
            }
        }
    }
}

