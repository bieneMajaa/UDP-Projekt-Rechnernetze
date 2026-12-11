package Client;


import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;

public class UDPClient {

    public static void main(String[] args) throws Exception {

        DatagramSocket clientSocket = null;

        //für test -> Ping wird absichtlich verloren
        final boolean SIMULATE_PING_LOSS = false;

        // Maximale Wartezeit auf eine Antwort in Millisekunden.
        final int TIMEOUT = 1000;

        try{

            clientSocket = new DatagramSocket();

            InetAddress IPAddress = InetAddress.getByName("localhost");

            int port = 9876;

            int maxAttempts = 3; // damit man nicht unendlich oft versucht neu zu schicken
            int numberOfPings = 5;

            // Timeout: 1 Sekunde
            clientSocket.setSoTimeout(TIMEOUT);

            //Hier stop and wait: client sendet ping, wartet auf pong, kommt pong wird nächster ping gesendet, wenn kein pong ping nochmal senden
            //->Der Client wartet also immer auf eine Antwort bevor er mit der nächsten Sequenznummer weitermacht -> verhindert dass mehrere Pings gleichzeitig unbestätigt unterwegs sind
            for (int sequence = 1; sequence <= numberOfPings; sequence++) {

                boolean success = false;

                // Stop-and-Wait
                for (int attempt = 1; attempt <= maxAttempts; attempt++) {

                    String message = "PING;" + sequence + ";" + attempt;

                    byte[] sendData = message.getBytes(StandardCharsets.UTF_8);

                    DatagramPacket sendPacket = new DatagramPacket( sendData, sendData.length, IPAddress, port);

                    // Startzeit speichern
                    long startTime = System.nanoTime();

                    //Timeout wird eingestellt -> max. 1s soll auf eine Antwort gewartet werden
                    clientSocket.setSoTimeout(TIMEOUT);

                    // PING senden.
                    // Bei der Simulation wird jeder zweite Ping beim ersten Versuch absichtlich nicht gesendet -> Konstante Ping muss auf true gesetzt werden
                    if (!(SIMULATE_PING_LOSS && sequence % 2 == 0 && attempt == 1)) {

                        clientSocket.send(sendPacket); // also nur wenn mans fehlerfrei simuliert

                        System.out.println("Gesendet: " + message);

                    } else {

                        System.out.println("PING wird testweise verworfen: " + message);
                    }

                    

                    //_____warten auf antwort____________
                    try {
                        while(true){

                            byte[] receiveData = new byte[1024];

                            DatagramPacket receivePacket = new DatagramPacket(receiveData,receiveData.length);

                            // Auf Antwort warten
                            clientSocket.receive(receivePacket);

                            // Absender überprüfen
                            if (!receivePacket.getAddress().equals(IPAddress) || receivePacket.getPort() != port) { // schauen ob empfangener port/ ip gleich ist
                                //attempt--; -> fremde nachrichten sollen ignoriert werden & nicht als Versuch zählen
                                System.out.println("Fremde Nachricht ignoriert");
                                continue;
                            }

                            String response = new String(receivePacket.getData(), receivePacket.getOffset(), receivePacket.getLength(), StandardCharsets.UTF_8);

                            //zwei zahlen identifizieren nachricht (sequenznummer + versuch)
                            //Der Client überprüft, ob der empfangene Pong tatsächlich zum aktuellen Ping und zum aktuellen Versuch gehört -> verhindert, dass eine alte Antwort fälschlicherweise als Bestätigung für einen neuen Ping gewertet wird
                            String expected = "PONG;" + sequence + ";" + attempt;

                            // Prüfen, ob die Antwort zum aktuellen Ping gehört
                            if (!response.equals(expected)) {
                                //attempt--; //falsche oder verspätete Nachrichten ignorieren
                                System.out.println("Ungültige oder verspätete Nachricht wird ignoriert. ");
                                continue;
                            }

                            // RTT berechnen
                            long endTime = System.nanoTime();

                            double rtt = (endTime - startTime) / 1_000_000.0;

                            System.out.println("Antwort erhalten: " + response);

                            System.out.println("RTT: " + rtt + " ms");

                            success = true;

                            break;
                        }
                    } catch (SocketTimeoutException e) { //wenn innerhlab 1s keine passende antwort kam

                        System.out.println( "Timeout! Versuch " + attempt);
                    }
                    if(success) {break;} // wenn passende Antwort ankommt, keine weiteren versuche nötig
                }
                //wenn alle versuche erfolglos sind
                if (!success) {
                    System.out.println("Ping " + sequence + " fehlgeschlagen!"); // wenn man zu viele versuche gebraucht hat & nie sucess = true erreicht wurde
                }

                System.out.println("----------------------");
            }

        
        }catch(IOException e){
            //Fehler bei der Netzwerkkomunikation behandeln
            System.out.println("CLient-Fehler: "+ e.getMessage());
        }finally{
            //Socket am Ende schließen
            if (clientSocket != null) {
                    clientSocket.close();
                    System.out.println("Client-Socket geschlossen.");
                }
        }
}
}


