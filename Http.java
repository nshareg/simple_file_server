import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.IOException;
import java.net.Socket;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

class Http {
    static void handle(Socket socket) {
        try (socket) {
            socket.setSoTimeout(15000);
            InputStream in = socket.getInputStream();
            OutputStream out = socket.getOutputStream();
            String headers = readHeaders(in);
            if (headers == null) {
                error(out, 400, "Bad Request", false);
                return;
            }
            String[] lines = headers.split("\r\n");
            String[] request = lines[0].split(" ");
            if (request.length != 3 || !(request[2].equals("HTTP/1.1") || request[2].equals("HTTP/1.0"))) {
                error(out, 400, "Bad Request", false);
                return;
            }
            boolean head = request[0].equals("HEAD");
            boolean host = false;
            for (int i = 1; i < lines.length; i++) {
                int colon = lines[i].indexOf(':');
                if (colon <= 0) {
                    error(out, 400, "Bad Request", head);
                    return;
                }
                if (lines[i].substring(0, colon).equalsIgnoreCase("Host") && !lines[i].substring(colon + 1).trim().isEmpty()) {
                    host = true;
                }
            }
            if (request[2].equals("HTTP/1.1") && !host) {
                error(out, 400, "Bad Request", head);
                return;
            }
            if (!request[0].equals("GET") && !head) {
                error(out, 405, "Method Not Allowed", false);
                return;
            }
            URI uri;
            Path path;
            try {
                uri = new URI(request[1]);
                path = FilesPage.path(uri);
            } catch (URISyntaxException | IOException | IllegalArgumentException e) {
                error(out, 400, "Bad Request", head);
                return;
            }
            if (uri.getPath().equals("/connect")) {
                String address = Peer.fromQuery(uri.getRawQuery());
                if (address == null) {
                    error(out, 400, "Bad Request", head);
                } else {
                    write(out, "HTTP/1.1 303 See Other\r\nLocation: http://" + address + "/\r\nContent-Length: 0\r\nConnection: close\r\n\r\n");
                }
                return;
            }
            if (Files.isDirectory(path)) {
                byte[] page = FilesPage.list(path, uri).getBytes(StandardCharsets.UTF_8);
                headers(out, 200, "OK", "text/html; charset=utf-8", page.length, "");
                if (!head) out.write(page);
            } else if (Files.isRegularFile(path)) {
                String type = Files.probeContentType(path);
                headers(out, 200, "OK", type == null ? "application/octet-stream" : type, Files.size(path), "");
                if (!head) Files.copy(path, out);
            } else {
                error(out, 404, "Not Found", head);
            }
        } catch (IOException e) {
            System.err.println("connection error: " + e.getMessage());
        }
    }

    static String readHeaders(InputStream in) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        int state = 0;
        int[] ending = {'\r', '\n', '\r', '\n'};
        while (bytes.size() < 8192) {
            int b = in.read();
            if (b == -1) return null;
            bytes.write(b);
            if (b == ending[state]) state++; else state = b == 13 ? 1 : 0;
            if (state == 4) return bytes.toString(StandardCharsets.ISO_8859_1);
        }
        return null;
    }

    static void error(OutputStream out, int code, String message, boolean head) throws IOException {
        byte[] body = (code + " " + message + "\n").getBytes(StandardCharsets.UTF_8);
        headers(out, code, message, "text/plain; charset=utf-8", body.length, code == 405 ? "Allow: GET, HEAD\r\n" : "");
        if (!head) out.write(body);
    }

    static void headers(OutputStream out, int code, String message, String type, long length, String extra) throws IOException {
        write(out, "HTTP/1.1 " + code + " " + message + "\r\nContent-Type: " + type + "\r\nContent-Length: " + length + "\r\n" + extra + "Connection: close\r\n\r\n");
    }

    static void write(OutputStream out, String text) throws IOException {
        out.write(text.getBytes(StandardCharsets.US_ASCII));
    }
}
