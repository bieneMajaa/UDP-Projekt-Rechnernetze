package Server;


import java.net.*;
import java.nio.charset.StandardCharsets;

public class UDPServer {

    public static void main(String[] args) throws Exception {
       DatagramSocket serverSocket = null;
        try{

            serverSocket = new DatagramSocket(9876);
            //für test -> Pong wird absichtlich verloren
            final boolean SIMULATE_PONG_LOSS = true;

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
                try{
                    if (parts.length == 3 && parts[0].equals("PING")) {

                        // Sequenznummer und Versuch übernehmen
                        int sequence = Integer.parseInt(parts[1]);
                        int attempt = Integer.parseInt(parts[2]);

                        // Nur positive Werte erlauben.
                        if (sequence <= 0 || attempt <= 0) {

                            System.out.println("Ungültige Zahlenwerte!");
                            continue;
                        }

                        // Test: PONG-Nachrichten absichtlich verwerfen. -> Konstante auf true setzen 
                        // jedes zweite Pingw wird ignoriert
                        if (SIMULATE_PONG_LOSS && sequence % 2 == 0) {

                            System.out.println("PONG wird verworfen!");
                            continue;
                        }

                        // Passende Pong-Nachricht erstellen
                        String response = "PONG;" + sequence + ";" + attempt;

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

