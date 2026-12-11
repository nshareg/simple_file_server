import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

class FilesPage {

    static Path path(URI uri) throws IOException {
        String name = uri.getPath();

        if (name == null || !name.startsWith("/") || uri.isAbsolute()
                || uri.getHost() != null || name.contains("\\")
                || name.indexOf('\0') >= 0) {
            throw new IOException("invalid path");
        }

        Path path = Path.of(Server.ROOT);

        for (String part : name.substring(1).split("/")) {
            if (part.equals(".") || part.equals("..")) {
                throw new IOException("invalid path");
            }

            if (part.isEmpty()) {
                continue;
            }

            path = path.resolve(part);

            if (Files.isSymbolicLink(path)) {
                throw new IOException("invalid path");
            }
        }

        return path;
    }

    static String list(Path directory, URI uri) throws IOException {
        String base = uri.getRawPath();

        if (!base.endsWith("/")) {
            base += "/";
        }

        StringBuilder page = new StringBuilder();

        page.append("""
                <!DOCTYPE html>
                <html>
                <head>
                    <meta charset="utf-8">
                    <title>Files</title>
                </head>
                <body>
                    <form action="/connect" method="get">
                        <label>
                            Peer IP:
                            <input name="peer" placeholder="192.168.1.5" required>
                        </label>
                        <button type="submit">Connect to peer</button>
                    </form>
                """);

        page.append("<h1>Files in ")
                .append(escape(uri.getPath()))
                .append("</h1><ul>");

        if (!uri.getPath().equals("/")) {
            String withoutSlash = base.substring(0, base.length() - 1);
            String parent = withoutSlash.substring(
                    0, withoutSlash.lastIndexOf('/') + 1
            );

            page.append("<li><a href=\"")
                    .append(escape(parent))
                    .append("\">../</a></li>");
        }

        List<Path> entries;

        try (Stream<Path> stream = Files.list(directory)) {
            entries = stream.sorted().toList();
        }

        for (Path entry : entries) {
            if (shouldShow(entry)) {
                page.append(fileLink(entry, base));
            }
        }

        page.append("</ul></body></html>");
        return page.toString();
    }

    static boolean shouldShow(Path entry) {
        String name = entry.getFileName().toString();
        String lower = name.toLowerCase(Locale.ROOT);

        if (name.startsWith(".") || Files.isSymbolicLink(entry)) {
            return false;
        }

        if (Files.isDirectory(entry)) {
            return true;
        }

        return !lower.endsWith(".html") && !lower.endsWith(".htm");
    }

    static String fileLink(Path entry, String base) {
        String name = entry.getFileName().toString();

        String link = base + URLEncoder.encode(name, StandardCharsets.UTF_8)
                .replace("+", "%20");

        if (Files.isDirectory(entry)) {
            name += "/";
            link += "/";
        }

        return "<li><a href=\"" + escape(link) + "\">"
                + escape(name) + "</a></li>";
    }

    static String escape(String text) {
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}