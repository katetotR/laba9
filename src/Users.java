import org.w3c.dom.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.util.*;

public class Users {
    private final Document doc;
    private final NodeList users;

    Users() throws Exception {
        var file = java.nio.file.Path.of("users.xml");
        if (java.nio.file.Files.notExists(file)) {
            java.nio.file.Files.writeString(file, "<users/>");
        }
        doc = Library.read("users.xml");
        users = doc.getElementsByTagName("user");
        if (users.getLength() == 0) {
            add("admin", "admin123", "librarian");
        }
    }

    private Element find(String login) {
        for (int i = 0; i < users.getLength(); i++) {
            Element user = (Element) users.item(i);
            if (login.equals(user.getAttribute("login"))) return user;
        }
        return null;
    }

    private String hash(String password, String salt) throws Exception {
        var spec = new PBEKeySpec(password.toCharArray(), salt.getBytes(java.nio.charset.StandardCharsets.UTF_8), 600000, 256);
        var factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
        return Base64.getEncoder().encodeToString(factory.generateSecret(spec).getEncoded());
    }

    private void add(String login, String password, String role) throws Exception {
        if (!login.matches("[a-zA-Zа-яА-ЯёЁ0-9_-]{1,32}")) {
            throw new IllegalArgumentException("Логин может содержать от 1 до 32 букв, цифр, дефисов или знаков _");
        }
        if (password.isBlank()) throw new IllegalArgumentException("Введите пароль");
        if (find(login) != null) throw new IllegalArgumentException("Этот логин уже занят");

        Element user = doc.createElement("user");
        String salt = UUID.randomUUID().toString();
        user.setAttribute("login", login);
        user.setAttribute("role", role);
        user.setAttribute("salt", salt);
        user.setAttribute("hash", hash(password, salt));
        doc.getDocumentElement().appendChild(user);
        Library.save(doc, "users.xml");
    }

    void register(String login, String password) throws Exception {
        add(login, password, "reader");
    }

    void check(String login, String password) throws Exception {
        Element user = find(login);
        if (user == null || !user.getAttribute("hash").equals(hash(password, user.getAttribute("salt")))) {
            throw new IllegalArgumentException("Неверный логин или пароль");
        }
    }

    boolean librarian(String login) {
        Element user = find(login);
        return user != null && user.getAttribute("role").equals("librarian");
    }

    ArrayList<String> readers() {
        ArrayList<String> list = new ArrayList<>();
        for (int i = 0; i < users.getLength(); i++) {
            Element user = (Element) users.item(i);
            if (user.getAttribute("role").equals("reader")) list.add(user.getAttribute("login"));
        }
        return list;
    }

    NodeList loans(String login) {
        return find(login).getElementsByTagName("loan");
    }

    void issue(Library library, String id, String login) throws Exception {
        if (!readers().contains(login)) throw new IllegalArgumentException("Сначала зарегистрируйте читателя");
        String title = library.issue(id);
        Element loan = doc.createElement("loan");
        loan.setAttribute("id", id);
        loan.setTextContent(title);
        find(login).appendChild(loan);
        Library.save(doc, "users.xml");
    }
}
