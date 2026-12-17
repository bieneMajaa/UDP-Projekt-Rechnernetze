package Client;

import java.io.IOException;
import java.net.*;
import java.nio.charset.StandardCharsets;

public class UDPClientGoBackN {

    public static void main(String[] args) throws Exception {

        DatagramSocket clientSocket = null;
        
        //für test -> Ping wird absichtlich verloren
        final boolean SIMULATE_PING_LOSS = false; //schaltet Simulation an/aus
        boolean pingAlreadyLost = false; //speichert es

        try{

            clientSocket = new DatagramSocket();

            InetAddress IPAddress = InetAddress.getByName("localhost");

            int port = 9876;


            //Anzahl der Pings die ingesamt versendet werden 
            int numberOfPings = 5;

            //max. Anzahl an gleichzeitig unbestätigten Pings
            final int WINDOW_SIZE = 3;

            //max. Wartezeit auf eine bestätigung (in Millisekunden)
            final int TIMEOUT = 1000;

            //max. Anzahl an Wdh bei einem Timeout
            final int MAX_RETRIES = 3;

            //ältesten noch nicht bestätigten Sequenznummer
            int base = 1; 

            //nächst zusendende Sequenznummer
            int nextSequence = 1;

            //zählz wie oft das akt Sendefenster wdh wurde
            int retries = 0;

            //Startzeit der base
            long timerStart = 0;

            //Startzeit jedes Pings wird gespeichert -> für RTT zu berechnen
            long[] sendTimes = new long[numberOfPings+1];

            //speichert ob ein Ping erneut gesendet wurde -> für wdh pings wird kein RTT berechnet (Antwort kann nciht eindeutig zugeordnet werden)
            boolean[] retransmitted = new boolean[numberOfPings+1];

            // Timeout: 1 Sekunde
            clientSocket.setSoTimeout(TIMEOUT);

            //solange noch nicht alle Pings bestätigt wurden
            //unterschied zu Stop-and-Wait: Schleife wartet nicht mehr auf eine Antwort jedes einzelnen pings
            while (base <= numberOfPings) {


                // 1. Sendefenster auffüllen

                if (nextSequence < base + WINDOW_SIZE && nextSequence <= numberOfPings) {
                    System.out.println("\n----- Sendefenster -----");
                }

                //1.Bedingung: es dürfen nciht mehr als 3 unbestätigte Pings gleichzeitig unterwegs sein
                //2. Bedingung: es dürfen nicht mehr pings gesendet werden als ingesemt vorgesehen
                while (nextSequence < base + WINDOW_SIZE && nextSequence <= numberOfPings) {

                    String message = "PING;" + nextSequence;

                    byte[] sendData = message.getBytes(StandardCharsets.UTF_8);

                    DatagramPacket sendPacket = new DatagramPacket( sendData, sendData.length, IPAddress, port);

                    //Startzeit des jeweiligen Pings speichern
                    sendTimes[nextSequence] = System.nanoTime();

                    //timer für den ältetstenn offenen Ping starten
                    if (base == nextSequence) {
                        timerStart = System.nanoTime();
                    }

                    //Ping wird gesendet, falls wir keinen fehler simulieren
                   // statt: clientSocket.send(sendPacket);
                    if (SIMULATE_PING_LOSS && nextSequence == 2 && !pingAlreadyLost) {
                        System.out.println("Ping wird testweise verworfen: " + message);
                        pingAlreadyLost = true;
                    } else {
                        clientSocket.send(sendPacket);
                        System.out.println("Gesendet: " + message);
                    }

                    //nächste Sequenznr wird vorbereitet
                    nextSequence++;
                }

                 if (nextSequence > base) {
                    System.out.println("------------------------");
                }
            
                // 2. Auf Bestätigung warten

                try {
                    //wird berechnet wie viel Zeit, seitdem der Timer gestartet wurde, vergangen ist
                    long vergangen = (System.nanoTime() - timerStart) / 1_000_000;

                    //verbleibende Zeit abwarten
                    int remaining = TIMEOUT - (int) vergangen;

                    //wenn Zeit bereits abgelaufen ist wird Timeout gelöscht
                    if (remaining <= 0) throw new SocketTimeoutException();
                    
                    //setzt, wie lange das nächste .receive() höchstens blockieren darf (Restzeit des laufenden Timers :(remaining))
                    clientSocket.setSoTimeout(remaining);

                    byte[] receiveData = new byte[1024];

                    DatagramPacket receivePacket = new DatagramPacket(receiveData,receiveData.length);

                    //auf Pong warten--------------------------------------
                    clientSocket.receive(receivePacket);

                    // Absender überprüfen
                    if (!receivePacket.getAddress().equals(IPAddress) || receivePacket.getPort() != port) {

                        System.out.println("Fremde Nachricht ignoriert");
                        continue;
                    }

                    String response = new String(receivePacket.getData(), receivePacket.getOffset(), receivePacket.getLength(), StandardCharsets.UTF_8);

                    String[] parts = response.split(";");

                    //prüfen ob es ein gültiges Pong ist
                    if (parts.length != 2 || !parts[0].equals("PONG")) {
                        System.out.println("Ungültige Antwort");
                        continue;
                    }

                    //bestätigte SequenzNr auslesen
                    int ack;

                    try {
                        ack = Integer.parseInt(parts[1]);
                    } catch (NumberFormatException e) {
                        System.out.println("Ungültige Bestätigung");
                        continue;
                    }

                    // 3. Kumulative Bestätigung auswerten

                    //prüfen ob Bestätigun zu akt gesendeter Nachricht gehört
                    if (ack >= base && ack < nextSequence) {

                        System.out.println("\n----- Bestätigung -----");

                        System.out.println("Bestätigung erhalten bis: " + ack);

                        //RTT für neu bestätigte Pings berechnen
                        long endTime = System.nanoTime();

                        for(int i = base; i<= ack; i++){

                            //nur Pings berücksichtigen die nciht erneut gesendet werden mussten
                            if(!retransmitted[i]){
                                double rtt = (endTime-sendTimes[i])/1_000_000.0;
                                System.out.println("RTT für Ping"+i+": "+rtt+ " ms");
                            }
                        }
                        //alle pings bis einschließlich ack wurden bestätigt -> base rückt eine position weiter
                        base = ack + 1;

                        //erfolgreich bestätigt-> wiederholungszähler wird zurückgesetzt
                        retries = 0;

                        //wenn weitere pings unbestätigt sind wird timer für ältesten offenen ping weitergeführt
                        if(base < nextSequence){
                            timerStart = sendTimes[base];
                        } else {
                            timerStart = 0; //keine pings mehr offen
                        }

                        System.out.println("------------------------");

                    } else {
                        System.out.println("Alte oder ungültige Bestätigung ignoriert");
                    }

                } catch (SocketTimeoutException e) {
                    //4. Timeout und GoBackN-Wdh


                    retries++;

                    System.out.println("\n----- TIMEOUT -----");

                    System.out.println("Timeout! Go-Back-N Wiederholung " + retries);

                    //prüfen ob max. Anzahl an Wdh überschritten wurde
                    if (retries > MAX_RETRIES) {
                        System.out.println("Übertragung fehlgeschlagen!");
                        System.out.println("--------------------");
                        break;
                    }

                    
                    // Alle noch nicht bestätigten Pings erneut senden -> Übertragung beginnt bei base

                    for (int i = base; i < nextSequence; i++) {

                        String message = "PING;" + i;
                        byte[] sendData = message.getBytes(StandardCharsets.UTF_8);

                        DatagramPacket sendPacket = new DatagramPacket(sendData, sendData.length, IPAddress, port );

                        //dieser ping wurde bereits gesendet -> wird als Wdh markiert
                        retransmitted[i] = true;

                        //neue Startzeit für erneuten Versuch speichern
                        sendTimes[i] = System.nanoTime();

                        //Ping wird erneut gesendet
                        clientSocket.send(sendPacket);

                        System.out.println("Erneut gesendet: " + message);
                    }
                    //timer für den ältesten erneut gesendeten Ping wird gestartet
                    timerStart = System.nanoTime();

                    System.out.println("--------------------");
                }
            }
            //prüfen ob alle pings bestätigt wurden
            if (base > numberOfPings) {
                System.out.println("\n----- Ergebnis -----");
                System.out.println("Alle Pings erfolgreich übertragen!");
                System.out.println("--------------------");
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
