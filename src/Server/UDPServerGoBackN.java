package Server;


import java.net.*;
import java.nio.charset.StandardCharsets;

public class UDPServerGoBackN {

    public static void main(String[] args) throws Exception {
       DatagramSocket serverSocket = null;
        try{

            serverSocket = new DatagramSocket(9876);
            //für test -> Pong wird absichtlich verloren
            final boolean SIMULATE_PONG_LOSS = false;
            //für test -> pong verspätet sich nur
            final boolean SIMULATE_PONG_DELAY = true;
            boolean pongAlreadyDelayed = false;

            //merkt sich ob Pong absichtlichtlich verworfen wurde
            boolean pongAlreadyLost = false;

            System.out.println("Server gestartet...");

            //nächst erwartete Sequenznummer
            int expectedSequence = 1;     


            //Server wartet auf neue Ping-Nachricht
            while (true) {

                byte[] receiveData = new byte[1024];

                DatagramPacket receivePacket = new DatagramPacket(receiveData, receiveData.length);

                serverSocket.receive(receivePacket);

                // Empfangene Nachricht lesen, Wandelt nur die tatsächlich empfangenen Bytes um.
                String message = new String(receivePacket.getData(),receivePacket.getOffset(),receivePacket.getLength(),StandardCharsets.UTF_8);
                //-> getData() liefert das gesamte Byte-Array, getLength() gibt an, wie viele Bytes tatsächlich empfangen wurden, und getOffset() gibt die Startposition an.

                System.out.println("Empfangen: " + message);

                // Nachricht zerlegen
                String[] parts = message.split(";");
                try{
                    //prüfen obe gültige Ping ist -> GoBackN verwendet nur noch Sequenznummer
                    if (parts.length == 2 && parts[0].equals("PING")) {

                        // Sequenznummer auslesen
                        int sequence = Integer.parseInt(parts[1]);
                        if(sequence<=0){ System.out.println("Ungültige Sequenznummer");continue; }
                    
//-----------ab hier anders-----------------------

                        // 1. Ping-Nachricht auswerten

                        if (sequence == expectedSequence) {
                            //neue Nachricht ist angekommen
                            System.out.println("Neuer Ping: " + sequence);

                            // Nächste erwartete Sequenznummer
                            expectedSequence++;

                        } else if(sequence < expectedSequence){
                            //nachricht wurde bereits empfangen -> wird nicht erneut verarbeitet
                            System.out.println("Doppelter oder verspäteter Ping: " + sequence);
                        }else{
                            //Nachricht nicht in Reihenfolge -> bei GoBackN werden solche NAchrichten verworfen vom Empfänger
                            System.out.println("Ping außerhalb der Reihenfolge: "+ sequence);
                        }

                        // 2. Kumulative Bestätigung

                        // Alle Nachrichten bis zu dieser Nummer sind angekommen.
                        int ack = expectedSequence - 1;

                        // 3. Künstliche Verzögerung
                        //Server wartet 200ms -> Pipelining kann besser beobachtet werden
                        Thread.sleep(200);

                        // 4. Pong Verlust simullieren

                        //Bestätigung für Sequenznummer 3 wird absichtlich beim 1. Mal verworfen
                        if(SIMULATE_PONG_LOSS && ack >=3 && !pongAlreadyLost){
                            System.out.println("Pong wird testweise verworfen: "+ack);
                            
                            pongAlreadyLost = true;
                            continue; //keine Antwort verschicken
                        }
                        
                        //Simulation Pong Verspätung
                        if (SIMULATE_PONG_DELAY && ack >= 2 && !pongAlreadyDelayed) {
                            System.out.println("Pong wird testweise verzögert: " + ack);
                            pongAlreadyDelayed = true;
                            Thread.sleep(1500); //es geht weiter( kein continue), aber erst nach ner pause
                        }
                        
                        // 5. Pong-Nachricht zurücksenden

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
                    //flas Sequenznummer keine gültige zahl ist
                    System.out.println("Ungültige Nachricht");
                }
            }
        }catch(Exception e ){
            System.out.println("Serverfehler: "+e.getMessage());
        } finally{ //Socket am Ende schließen
            if(serverSocket !=null){
                serverSocket.close();
                System.out.println("Server-Socket ist geschlossen");
            }
        }
    }
}

