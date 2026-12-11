# Java HTTP file server

A small file server using TCP sockets and raw HTTP. Run it from this folder so it can find `public_html`.

## Files

- `Server.java` starts the server and handles concurrent connections.
- `Http.java` reads requests and writes responses.
- `FilesPage.java` checks paths and builds directory listings.
- `Peer.java` checks peer addresses and sends requests to peers.
- `public_html` contains shared files.

## Run

With Java 17 or newer, open a terminal in this folder:

```sh
javac Server.java Http.java FilesPage.java Peer.java
java Server
```

Open <http://localhost:8080/>. Press Ctrl+C to stop. Add files to `public_html` and refresh the browser to see them; you don't need to restart after adding files.

## How it works

`ServerSocket` listens on port 8080. Each connection gets a thread, with a limit of 100 clients. `Http` reads the request line and headers, then sends a status line, headers and the requested file or directory listing. It supports GET and HEAD, with one request per connection.

Listings hide HTML files, hidden files and symbolic links. A hidden HTML file can still be opened using its direct URL. Paths containing `..` and symbolic links are rejected. The `/connect` path is reserved for the peer form.

## Connect to a peer

1. Run the server on two computers on the same network.
2. Find the other computer's local IPv4 address. On a Mac, try `ipconfig getifaddr en0`, or check System Settings → Wi-Fi → Details.
3. On your listing page, enter that address under **Peer IP** and click **Connect to peer**. The browser connects to the other computer and displays its shared files.
4. To share in the other direction, enter your computer's IP on the other computer.

The default port is 8080. You can also enter an address with a port, such as `192.168.1.5:8081`. The peer input accepts local IPv4 addresses. A firewall or guest Wi-Fi isolation may block connections.

To send a raw HTTP request from the Java program, open another terminal in this folder and run:

```sh
java Server -peer 192.168.1.5
```

Replace the example address with the peer's. This prints the HTTP headers and HTML source, then exits. It does not start a server in that terminal.

## Test

Start the server first, then use another terminal:

```sh
# show the directory listing and headers
curl -i http://localhost:8080/

# show headers without the body
curl -I http://localhost:8080/

# expect 404
curl -i http://localhost:8080/missing.txt

# expect 405
curl -i -X POST http://localhost:8080/

# expect 400
curl --path-as-is -i http://localhost:8080/../Server.java

# see the redirect to a peer
curl -i 'http://localhost:8080/connect?peer=192.168.1.5'

# send a request without curl
printf 'GET / HTTP/1.1\r\nHost: localhost\r\n\r\n' | nc localhost 8080

# send multiple requests concurrently
seq 1 20 | xargs -P 10 -I '{}' curl -s -o /dev/null -w '%{http_code}\n' http://localhost:8080/
```

The concurrent test should print `200` twenty times.

## Limits

This is a small teaching server. It does not implement HTTPS, authentication, uploads, persistent connections or automatic peer discovery. It checks paths before opening them, so untrusted users should not modify the shared directory while it runs. Anyone who can reach port 8080 can access the shared files; use a trusted network.

