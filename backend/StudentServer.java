import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.*;

/** Backend: serves the web page and a small REST API for student records. */
public class StudentServer {
    private static final String DB_URL = "jdbc:sqlite:database/students.db";

    public static void main(String[] args) throws Exception {
        createTable();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 8080), 0);
        server.createContext("/api/students", StudentServer::handleApi);
        server.createContext("/", StudentServer::handlePage);
        server.start();
        System.out.println("Server running at http://localhost:8080");
    }

    private static void createTable() throws Exception {
        String sql = Files.readString(Path.of("database/schema.sql"));
        try (Connection con = DriverManager.getConnection(DB_URL);
             Statement st = con.createStatement()) {
            st.execute(sql);
        }
    }

    // GET = list, POST = add, PUT = update, DELETE = remove
    private static void handleApi(HttpExchange ex) throws IOException {
        try (Connection con = DriverManager.getConnection(DB_URL)) {
            switch (ex.getRequestMethod()) {
                case "GET" -> send(ex, 200, "application/json", listStudents(con));
                case "POST" -> {
                    Map<String, String> f = readForm(ex);
                    try (PreparedStatement ps = con.prepareStatement(
                            "INSERT INTO students (name, course, marks) VALUES (?, ?, ?)")) {
                        ps.setString(1, required(f, "name"));
                        ps.setString(2, required(f, "course"));
                        ps.setInt(3, marks(f));
                        ps.executeUpdate();
                    }
                    send(ex, 201, "application/json", "{}");
                }
                case "PUT" -> {
                    Map<String, String> f = readForm(ex);
                    try (PreparedStatement ps = con.prepareStatement(
                            "UPDATE students SET name = ?, course = ?, marks = ? WHERE id = ?")) {
                        ps.setString(1, required(f, "name"));
                        ps.setString(2, required(f, "course"));
                        ps.setInt(3, marks(f));
                        ps.setInt(4, id(ex));
                        sendResult(ex, ps.executeUpdate());
                    }
                }
                case "DELETE" -> {
                    try (PreparedStatement ps = con.prepareStatement("DELETE FROM students WHERE id = ?")) {
                        ps.setInt(1, id(ex));
                        sendResult(ex, ps.executeUpdate());
                    }
                }
                default -> send(ex, 405, "text/plain", "Method not allowed");
            }
        } catch (IllegalArgumentException e) {
            send(ex, 400, "text/plain", "Invalid input");
        } catch (SQLException e) {
            e.printStackTrace();
            send(ex, 500, "text/plain", "Database error");
        }
    }

    private static String listStudents(Connection con) throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Statement st = con.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM students ORDER BY id")) {
            while (rs.next()) {
                rows.add(String.format("{\"id\":%d,\"name\":%s,\"course\":%s,\"marks\":%d}",
                        rs.getInt("id"), quote(rs.getString("name")),
                        quote(rs.getString("course")), rs.getInt("marks")));
            }
        }
        return "[" + String.join(",", rows) + "]";
    }

    /** Turns text into a safe JSON string. */
    private static String quote(String s) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') out.append('\\').append(c);
            else if (c < 32) out.append(String.format("\\u%04x", (int) c));
            else out.append(c);
        }
        return out.append('"').toString();
    }

    private static Map<String, String> readForm(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Map<String, String> form = new HashMap<>();
        for (String pair : body.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2) form.put(kv[0], URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
        }
        return form;
    }

    private static String required(Map<String, String> form, String key) {
        String value = form.getOrDefault(key, "").trim();
        if (value.isEmpty()) throw new IllegalArgumentException(key);
        return value;
    }

    private static int marks(Map<String, String> form) {
        int m = Integer.parseInt(required(form, "marks"));
        if (m < 0 || m > 100) throw new IllegalArgumentException("marks");
        return m;
    }

    // Reads the id from a URL like /api/students/5
    private static int id(HttpExchange ex) {
        String path = ex.getRequestURI().getPath();
        return Integer.parseInt(path.substring(path.lastIndexOf('/') + 1));
    }

    private static void handlePage(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String file = switch (path) {
            case "/" -> "index.html";
            case "/style.css" -> "style.css";
            case "/script.js" -> "script.js";
            default -> null;
        };
        if (file == null) {
            send(ex, 404, "text/plain", "Not found");
            return;
        }
        String type = file.endsWith(".css") ? "text/css"
                : file.endsWith(".js") ? "text/javascript" : "text/html";
        send(ex, 200, type, Files.readString(Path.of("frontend", file)));
    }

    private static void sendResult(HttpExchange ex, int changedRows) throws IOException {
        if (changedRows > 0) send(ex, 200, "application/json", "{}");
        else send(ex, 404, "text/plain", "Student not found");
    }

    private static void send(HttpExchange ex, int status, String type, String body) throws IOException {
        byte[] data = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        ex.sendResponseHeaders(status, data.length);
        ex.getResponseBody().write(data);
        ex.close();
    }
}
