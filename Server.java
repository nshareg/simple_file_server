import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

public class Server {
    public static void main(String[] args) throws IOException {
        try (ServerSocket server = new ServerSocket(8080)) {
            System.out.println("server listening on http://localhost:8080");
            while (true) {
                Socket socket = server.accept();
                new Thread(() -> serve(socket)).start();
            }
        }
    }

    static void serve(Socket socket) {
        try (socket) {
            socket.setSoTimeout(15000);
            BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.ISO_8859_1));
            OutputStream out = socket.getOutputStream();
            String line = in.readLine();
            if (line == null) return;
            String[] request = line.split(" ");
            if (request.length != 3 || !request[0].equals("GET")) return;
            while ((line = in.readLine()) != null && !line.isEmpty()) { }
            String name = request[1].split("\\?", 2)[0];
            if (name.equals("/")) name = "/index.html";
            if (!name.startsWith("/") || name.contains("..") || name.contains("\\")) return;
            Path file = Path.of("public_html", name.substring(1));
            if (!Files.isRegularFile(file)) {
                out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
                return;
            }
            String headers = "HTTP/1.1 200 OK\r\nContent-Length: " + Files.size(file) + "\r\nConnection: close\r\n\r\n";
            out.write(headers.getBytes(StandardCharsets.US_ASCII));
            Files.copy(file, out);
        } catch (IOException e) {
            System.err.println("connection error: " + e.getMessage());
        }
    }
}
