import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.Semaphore;

public class Server {
    static final int PORT = 8080;
    static final String ROOT = "public_html";

    public static void main(String[] args) throws Exception {
        if (args.length == 2 && args[0].equals("-peer")) {
            Peer.visit(args[1]);
            return;
        }
        if (args.length != 0) {
            System.out.println("usage: java Server [-peer ip:port]");
            return;
        }

        Semaphore clients = new Semaphore(100);
        try (ServerSocket server = new ServerSocket(PORT)) {
            System.out.println("server listening on http://localhost:" + PORT);
            while (true) {
                Socket socket = server.accept();
                if (!clients.tryAcquire()) {
                    socket.close();
                    continue;
                }
                new Thread(() -> {
                    try {
                        Http.handle(socket);
                    } finally {
                        clients.release();
                    }
                }).start();
            }
        } catch (IOException e) {
            System.err.println("server error: " + e.getMessage());
        }
    }
}
