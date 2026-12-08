package Client;

import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;

public class UDPClientGoBackN {

    public static void main(String[] args) throws Exception {

        DatagramSocket clientSocket = null;

        //für test -> Ping wird absichtlich verloren
        final boolean SIMULATE_PING_LOSS = false;


        try{

            clientSocket = new DatagramSocket();

            InetAddress IPAddress = InetAddress.getByName("localhost");

            int port = 9876;

            int maxAttempts = 3; // damit man nicht unendlich oft versucht neu zu schicken

//-----------ab hier anders-----------------------
            int numberOfPings = 10;

            final int WINDOW_SIZE = 3;
            final int TIMEOUT = 1000;
            final int MAX_RETRIES = 3;

            int base = 1;
            int nextSequence = 1;

            int retries = 0;

            long timerStart = 0;

//-----------bis hier anders-----------------------
            // Timeout: 1 Sekunde
            clientSocket.setSoTimeout(TIMEOUT);

            
            while (base <= numberOfPings) {


                // 1. Sendefenster auffüllen
                while (nextSequence < base + WINDOW_SIZE && nextSequence <= numberOfPings) {

                    String message = "PING;" + nextSequence;

                    byte[] sendData = message.getBytes(StandardCharsets.UTF_8);

                    DatagramPacket sendPacket = new DatagramPacket( sendData, sendData.length, IPAddress, port);

                    if (base == nextSequence) {
                        timerStart = System.nanoTime();
                    }

                    clientSocket.send(sendPacket);

                    System.out.println("Gesendet: " + message);

                    nextSequence++;
                }

//-----------ab hier 100% anders-----------------------              
                // 2. Auf Bestätigung warten
                try {

                    long elapsed = (System.nanoTime() - timerStart) / 1_000_000;

                    int remaining = TIMEOUT - (int) elapsed;

                    if (remaining <= 0) {
                        throw new SocketTimeoutException();
                    }

                    clientSocket.setSoTimeout(remaining);

                    byte[] receiveData = new byte[1024];

                    DatagramPacket receivePacket = new DatagramPacket(receiveData,receiveData.length);

                    clientSocket.receive(receivePacket);

                    // Absender überprüfen
                    if (!receivePacket.getAddress().equals(IPAddress) || receivePacket.getPort() != port) {

                        System.out.println("Fremde Nachricht ignoriert");
                        continue;
                    }

                    String response = new String(receivePacket.getData(), receivePacket.getOffset(), receivePacket.getLength(), StandardCharsets.UTF_8);

                    String[] parts = response.split(";");

                    if (parts.length != 2 || !parts[0].equals("PONG")) {
                        System.out.println("Ungültige Antwort");
                        continue;
                    }

                    int ack = Integer.parseInt(parts[1]);

                    // 3. Kumulative Bestätigung auswerten
                    if (ack >= base && ack < nextSequence) {

                        System.out.println("Bestätigung erhalten bis: " + ack);

                        base = ack + 1;
                        retries = 0;
                        timerStart = System.nanoTime();

                    } else {
                        System.out.println("Alte oder ungültige Bestätigung ignoriert");
                    }

                } catch (SocketTimeoutException e) {

                    retries++;

                    System.out.println("Timeout! Go-Back-N Wiederholung " + retries);

                    if (retries > MAX_RETRIES) {
                        System.out.println("Übertragung fehlgeschlagen!");
                        break;
                    }

                    // 4. Go-Back-N:
                    // Alle noch nicht bestätigten Pings erneut senden

                    for (int i = base; i < nextSequence; i++) {

                        String message = "PING;" + i;
                        byte[] sendData = message.getBytes(StandardCharsets.UTF_8);

                        DatagramPacket sendPacket = new DatagramPacket(sendData, sendData.length, IPAddress, port );

                        clientSocket.send(sendPacket);

                        System.out.println("Erneut gesendet: " + message);
                    }

                    timerStart = System.nanoTime();
                }
            }

            if (base > numberOfPings) {
                System.out.println("Alle Pings erfolgreich übertragen!");
            }

 //-----------bis hier anders-----------------------       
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

/*
Um die Auslastung des Übertragungsmediums zu verbessern, wurde das Protokoll auf Go-Back-N erweitert.

Dabei wurde eine Fenstergröße von 3 gewählt. Somit können maximal drei noch nicht bestätigte Ping-Nachrichten gleichzeitig übertragen werden.

Der Client verwendet zwei Variablen:

base: Älteste noch nicht bestätigte Sequenznummer.

nextSequence: Nächste zu sendende Sequenznummer.

Der Server bestätigt die empfangenen Nachrichten kumulativ. Eine Bestätigung mit der Sequenznummer 3 bedeutet beispielsweise, dass alle Nachrichten bis einschließlich 3 angekommen sind.

Geht eine Bestätigung verloren oder tritt ein Timeout auf, sendet der Client alle noch nicht bestätigten Nachrichten erneut. Dies entspricht dem Go-Back-N-Verfahren.

Zusätzlich wurde eine künstliche Verzögerung von 200 ms auf dem Server implementiert, um das Verhalten des Pipelining besser beobachten zu können.


*/
