import com.sun.net.httpserver.*;
import java.io.IOException;
import java.net.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import static java.nio.charset.StandardCharsets.UTF_8;

public class Main {
    static Map<String, String> sessions = new HashMap<>();

    public static void main(String[] args) throws Exception {
        new Library();
        new Users();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 8080), 0);
        server.createContext("/", Main::handle);
        server.start();
        System.out.println("Откройте http://127.0.0.1:8080/");
    }

    static Map<String, String> parse(String data) {
        Map<String, String> params = new HashMap<>();
        if (data == null) return params;
        for (String pair : data.split("&")) {
            String[] parts = pair.split("=", 2);
            if (parts.length == 2) {
                params.put(URLDecoder.decode(parts[0], UTF_8), URLDecoder.decode(parts[1], UTF_8));
            }
        }
        return params;
    }

    static String sessionId(HttpExchange request) {
        String cookie = request.getRequestHeaders().getFirst("Cookie");
        if (cookie != null) {
            for (String part : cookie.split(";")) {
                if (part.trim().startsWith("sid=")) return part.trim().substring(4);
            }
        }
        return "";
    }

    static void handle(HttpExchange request) throws IOException {
        try {
            String path = request.getRequestURI().getPath();
            if (path.equals("/photos/1.png") || path.equals("/photos/2.png")) {
                Path photo = Path.of(path.substring(1));
                request.getResponseHeaders().set("Content-Type", "image/png");
                request.sendResponseHeaders(200, Files.size(photo));
                Files.copy(photo, request.getResponseBody());
                return;
            }
            Users users = new Users();
            String sid = sessionId(request);
            String login = sessions.get(sid);
            request.getResponseHeaders().set("Cache-Control", "no-store");

            if (request.getRequestMethod().equals("POST")) {
                String data = new String(request.getRequestBody().readAllBytes(), UTF_8);
                Map<String, String> form = parse(data);
                String action = form.getOrDefault("action", "");
                if (action.equals("register") || action.equals("login")) {
                    login = form.getOrDefault("login", "").trim();
                    String password = form.getOrDefault("password", "");
                    if (action.equals("register")) users.register(login, password);
                    else users.check(login, password);

                    sessions.remove(sid);
                    sid = UUID.randomUUID().toString();
                    sessions.put(sid, login);
                    request.getResponseHeaders().set("Set-Cookie", "sid=" + sid + "; Path=/; HttpOnly; SameSite=Strict");
                } else if (action.equals("logout")) {
                    sessions.remove(sid);
                } else if (users.librarian(login)) {
                    edit(users, action, form);
                } else {
                    send(request, 403, "Нет прав на это действие. <a href='/'>Вернуться</a>");
                    return;
                }
                request.getResponseHeaders().set("Location", "/");
                request.sendResponseHeaders(303, -1);
            } else if (login == null) {
                send(request, 200, Pages.login());
            } else {
                var params = parse(request.getRequestURI().getRawQuery());
                send(request, 200, Pages.home(users, login, params));
            }
        } catch (Exception e) {
            send(request, 400, "<section>" + Pages.escape(String.valueOf(e.getMessage())) + " <a href='/'>Вернуться</a></section>");
        } finally {
            request.close();
        }
    }

    static void edit(Users users, String action, Map<String, String> form) throws Exception {
        Library library = new Library();
        String id = form.get("id");
        switch (action) {
            case "add" -> {
                String[] values = new String[Library.fields.length];
                for (int i = 0; i < values.length; i++) {
                    values[i] = form.getOrDefault(Library.fields[i], "");
                }
                library.add(values);
            }
            case "price" -> library.changePrice(id, form.getOrDefault("price", ""));
            case "issue" -> users.issue(library, id, form.get("reader"));
            default -> throw new IllegalArgumentException("Неизвестное действие");
        }
    }

    static void send(HttpExchange request, int status, String body) throws IOException {
        byte[] bytes = Pages.page(body).getBytes(UTF_8);
        request.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        request.sendResponseHeaders(status, bytes.length);
        request.getResponseBody().write(bytes);
    }
}
