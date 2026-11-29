package Client;


import java.net.*;
import java.nio.charset.StandardCharsets;

public class UDPClient {

    public static void main(String[] args) throws Exception {

        DatagramSocket clientSocket = new DatagramSocket();

        InetAddress IPAddress = InetAddress.getByName("localhost");

        int port = 9876;

        int maxAttempts = 3;
        int numberOfPings = 5;

        // Timeout: 1 Sekunde
        clientSocket.setSoTimeout(1000);

        for (int sequence = 1;
             sequence <= numberOfPings;
             sequence++) {

            boolean success = false;

            // Stop-and-Wait
            for (int attempt = 1;
                 attempt <= maxAttempts;
                 attempt++) {

                String message =
                    "PING;" + sequence + ";" + attempt;

                byte[] sendData =
                    message.getBytes(StandardCharsets.UTF_8);

                DatagramPacket sendPacket = new DatagramPacket(
                    sendData,
                    sendData.length,
                    IPAddress,
                    port
                );

                // Startzeit speichern
                long startTime = System.nanoTime();

                clientSocket.send(sendPacket);

                System.out.println("Gesendet: " + message);

                try {

                    byte[] receiveData = new byte[1024];

                    DatagramPacket receivePacket =
                        new DatagramPacket(
                            receiveData,
                            receiveData.length
                        );

                    // Auf Antwort warten
                    clientSocket.receive(receivePacket);

                    // Absender überprüfen
                    if (!receivePacket.getAddress().equals(IPAddress)
                        || receivePacket.getPort() != port) {
                        attempt--;
                        continue;
                    }

                    String response = new String(
                        receivePacket.getData(),
                        receivePacket.getOffset(),
                        receivePacket.getLength(),
                        StandardCharsets.UTF_8
                    );

                    String expected =
                        "PONG;" + sequence + ";" + attempt;

                    // Prüfen, ob die Antwort zum aktuellen Ping gehört
                    if (!response.equals(expected)) {
                        attempt--;
                        continue;
                    }

                    // RTT berechnen
                    long endTime = System.nanoTime();

                    double rtt =
                        (endTime - startTime) / 1_000_000.0;

                    System.out.println(
                        "Antwort erhalten: " + response
                    );

                    System.out.println(
                        "RTT: " + rtt + " ms"
                    );

                    success = true;

                    break;

                } catch (SocketTimeoutException e) {

                    System.out.println(
                        "Timeout! Versuch " + attempt
                    );
                }
            }

            if (!success) {
                System.out.println(
                    "Ping " + sequence + " fehlgeschlagen!"
                );
            }

            System.out.println("----------------------");
        }

        clientSocket.close();
    }
}


