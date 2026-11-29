import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;

/** Small HTTP server: serves the website from /public and the bill API under /api. */
public class Server {

    static final Path PUBLIC = Paths.get("public").toAbsolutePath().normalize();

    public static void main(String[] args) throws IOException {
        int port = 8080;
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/calculate", Server::calculate);
        server.createContext("/api/tariff", Server::tariff);
        server.createContext("/", Server::staticFile);
        server.start();
        System.out.println("Electricity Bill System running at http://localhost:" + port);
    }

    // GET /api/calculate?type=domestic&prev=1200&curr=1480
    static void calculate(HttpExchange ex) throws IOException {
        Map<String, String> q = query(ex.getRequestURI());
        try {
            int prev = Integer.parseInt(q.getOrDefault("prev", ""));
            int curr = Integer.parseInt(q.getOrDefault("curr", ""));
            json(ex, 200, BillCalculator.calculate(q.get("type"), prev, curr));
        } catch (NumberFormatException e) {
            json(ex, 400, error("Readings must be whole numbers"));
        } catch (IllegalArgumentException e) {
            json(ex, 400, error(e.getMessage()));
        }
    }

    // GET /api/tariff?type=domestic
    static void tariff(HttpExchange ex) throws IOException {
        try {
            json(ex, 200, BillCalculator.tariffJson(query(ex.getRequestURI()).get("type")));
        } catch (IllegalArgumentException e) {
            json(ex, 400, error(e.getMessage()));
        }
    }

    // Serves index.html, style.css, script.js from the public folder
    static void staticFile(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        if (path.equals("/")) path = "/index.html";
        Path file = PUBLIC.resolve(path.substring(1)).normalize();

        if (!file.startsWith(PUBLIC) || !Files.isRegularFile(file)) {
            send(ex, 404, "text/plain; charset=utf-8", "Not found".getBytes(StandardCharsets.UTF_8));
            return;
        }
        send(ex, 200, contentType(file.toString()), Files.readAllBytes(file));
    }

    static String contentType(String name) {
        if (name.endsWith(".html")) return "text/html; charset=utf-8";
        if (name.endsWith(".css"))  return "text/css; charset=utf-8";
        if (name.endsWith(".js"))   return "text/javascript; charset=utf-8";
        return "application/octet-stream";
    }

    static Map<String, String> query(URI uri) throws IOException {
        Map<String, String> map = new HashMap<>();
        String raw = uri.getRawQuery();
        if (raw == null) return map;

        for (String pair : raw.split("&")) {
            String[] kv = pair.split("=", 2);
            String key = URLDecoder.decode(kv[0], StandardCharsets.UTF_8.name());
            String val = kv.length > 1
                    ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8.name())
                    : "";
            map.put(key, val);
        }
        return map;
    }

    static String error(String message) {
        return "{\"error\":\"" + message.replace("\"", "'") + "\"}";
    }

    static void json(HttpExchange ex, int status, String body) throws IOException {
        send(ex, status, "application/json; charset=utf-8", body.getBytes(StandardCharsets.UTF_8));
    }

    static void send(HttpExchange ex, int status, String type, byte[] body) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.sendResponseHeaders(status, body.length);
        ex.getResponseBody().write(body);
        ex.close();
    }
}
