import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

class Peer {
    static String address(String input) {
        if (input == null) return null;
        String[] pieces = input.trim().split(":", -1);
        if (pieces.length < 1 || pieces.length > 2) return null;
        String[] parts = pieces[0].split("\\.", -1);
        if (parts.length != 4) return null;
        try {
            byte[] octets = new byte[4];
            for (int i = 0; i < parts.length; i++) {
                if (!parts[i].matches("[0-9]{1,3}")) return null;
                int value = Integer.parseInt(parts[i]);
                if (value > 255) return null;
                octets[i] = (byte) value;
            }
            InetAddress ip = InetAddress.getByAddress(octets);
            boolean local = ip.isSiteLocalAddress() || ip.isLoopbackAddress() || ip.isLinkLocalAddress();
            if (pieces.length == 2 && !pieces[1].matches("[0-9]{1,5}")) return null;
            int port = pieces.length == 2 ? Integer.parseInt(pieces[1]) : 8080;
            if (!local || port < 1 || port > 65535) return null;
            return ip.getHostAddress() + ":" + port;
        } catch (NumberFormatException | UnknownHostException e) {
            return null;
        }
    }

    static String fromQuery(String query) {
        if (query == null) return null;
        try {
            for (String item : query.split("&")) {
                String[] pair = item.split("=", 2);
                if (pair.length == 2 && URLDecoder.decode(pair[0], StandardCharsets.UTF_8).equals("peer")) {
                    return address(URLDecoder.decode(pair[1], StandardCharsets.UTF_8));
                }
            }
        } catch (IllegalArgumentException e) {
            return null;
        }
        return null;
    }

    static void visit(String input) throws IOException {
        String peer = address(input);
        if (peer == null) throw new IOException("enter a local ipv4 address, optionally followed by a port");
        String[] parts = peer.split(":");
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(parts[0], Integer.parseInt(parts[1])), 5000);
            socket.setSoTimeout(15000);
            Http.write(socket.getOutputStream(), "GET / HTTP/1.1\r\nHost: " + peer + "\r\nConnection: close\r\n\r\n");
            socket.getInputStream().transferTo(System.out);
        }
    }
}
