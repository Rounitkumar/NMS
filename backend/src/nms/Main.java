package nms;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Executors;

/**
 * Entry point for the Notice Management System (College/School) prototype.
 */
public final class Main {
    public static void main(String[] args) throws IOException {
        String envPort = System.getenv("PORT");
        int port = envPort != null && !envPort.isBlank()
                ? Integer.parseInt(envPort.trim())
                : Integer.parseInt(System.getProperty("nms.port", "8080"));
        Path baseDir = Paths.get(System.getProperty("nms.baseDir", ".")).toAbsolutePath().normalize();
        Path frontendDir = baseDir.resolve("frontend").normalize();

        DataStore store = new DataStore();
        AuthService auth = new AuthService(store);
        ApiHandler apiHandler = new ApiHandler(store, auth);

        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/", apiHandler);
        server.createContext("/", ex -> serveStatic(ex, frontendDir));
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();

        System.out.println("Notice Management System running at http://127.0.0.1:" + port);
        System.out.println("Frontend directory: " + frontendDir);
    }

    private static void serveStatic(HttpExchange ex, Path frontendDir) throws IOException {
        String reqPath = ex.getRequestURI().getPath();
        if (reqPath.equals("/") || reqPath.isEmpty()) {
            reqPath = "/index.html";
        }
        String rel = reqPath.startsWith("/") ? reqPath.substring(1) : reqPath;
        Path target = frontendDir.resolve(rel).normalize();

        // Prevent directory traversal
        if (!target.startsWith(frontendDir) || !Files.exists(target) || Files.isDirectory(target)) {
            target = frontendDir.resolve("index.html");
            if (!Files.exists(target)) {
                byte[] msg = "Frontend not found".getBytes();
                ex.sendResponseHeaders(404, msg.length);
                try (OutputStream os = ex.getResponseBody()) {
                    os.write(msg);
                }
                return;
            }
        }

        byte[] content = Files.readAllBytes(target);
        ex.getResponseHeaders().set("Content-Type", contentType(target.getFileName().toString()));
        if ("HEAD".equalsIgnoreCase(ex.getRequestMethod())) {
            ex.sendResponseHeaders(200, -1);
            return;
        }
        ex.sendResponseHeaders(200, content.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(content);
        }
    }

    private static String contentType(String filename) {
        if (filename.endsWith(".html")) return "text/html; charset=utf-8";
        if (filename.endsWith(".css")) return "text/css; charset=utf-8";
        if (filename.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (filename.endsWith(".json")) return "application/json; charset=utf-8";
        if (filename.endsWith(".svg")) return "image/svg+xml";
        if (filename.endsWith(".png")) return "image/png";
        return "application/octet-stream";
    }
}
