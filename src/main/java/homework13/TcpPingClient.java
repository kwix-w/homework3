package homework13;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;

public class TcpPingClient {
    public static String sendAndReceive(String host, int port, String message, int timeoutMs) throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), timeoutMs);
            socket.setSoTimeout(timeoutMs);
            try (BufferedReader reader = new BufferedReader(
                         new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
                 BufferedWriter writer = new BufferedWriter(
                         new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {
                writer.write(message + "\n");
                writer.flush();
                return reader.readLine();
            }
        }
    }

    public static void main(String[] args) throws Exception {
        try (ServerSocket server = new ServerSocket(0)) {
            int port = server.getLocalPort();
            Thread t = new Thread(() -> {
                try (Socket c = server.accept()) {
                    var in = new BufferedReader(new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8));
                    var out = new BufferedWriter(new OutputStreamWriter(c.getOutputStream(), StandardCharsets.UTF_8));
                    out.write("PONG: " + in.readLine() + "\n");
                    out.flush();
                } catch (IOException ignored) {}
            });
            t.setDaemon(true);
            t.start();

            System.out.println(sendAndReceive("127.0.0.1", port, "PING", 2000));
        }
    }
}
