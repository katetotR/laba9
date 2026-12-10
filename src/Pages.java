import org.w3c.dom.*;
import java.util.Map;

public class Pages {
    static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("'", "&#39;").replace("\"", "&quot;");
    }

    static String page(String body) {
        return """
                <!doctype html><html lang="ru"><meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>Библиотека</title>
                <style>
                body {font:16px system-ui; color:#173343; background:#f3f6f5; margin:4% auto; max-width:1120px; padding:0 16px}
                section {background:white; padding:20px; margin:18px 0; border-radius:12px}
                header {display:flex; align-items:center; gap:12px; margin-bottom:20px; flex-wrap:wrap}
                h1 {margin:0 auto 0 0}
                header img {width:clamp(84px, 14vw, 126px); height:auto; border-radius:12px}
                h2 {margin-top:0; font-size:21px}
                nav,form {display:flex; align-items:center; flex-wrap:wrap; gap:12px}
                nav form {margin-left:auto}
                a {color:#12685d}
                input,button,select {font:inherit; border:1px solid #b5c9c7; border-radius:6px; padding:8px}
                button {background:#12685d; color:white; cursor:pointer}
                table {border-collapse:collapse; width:100%; text-align:left}
                td,th {padding:9px; border-bottom:1px solid #dae4e2}
                th {background:#e5efed; position:sticky; top:0}
                tr:has(:checked),tr:hover {background:#fff3d6}
                .scroll {overflow:auto; max-height:52vh; width:100%}
                </style><body>
                <header>
                    <h1>Библиотека</h1>
                    <img src="/photos/1.png" alt="Кот на прогулке">
                    <img src="/photos/2.png" alt="Кот в чёрном воротнике">
                </header>
                """ + body + "</body></html>";
    }

    static String login() {
        return """
                <section><h2>Вход в библиотеку</h2>
                <form method="post">
                <input name="login" placeholder="Логин" required>
                <input type="password" name="password" placeholder="Пароль" required>
                <button name="action" value="login">Войти</button>
                <button name="action" value="register">Зарегистрироваться как читатель</button>
                </form></section>
                """;
    }

    static String home(Users users, String login, Map<String,String> params) throws Exception {
        boolean admin = users.librarian(login);
        StringBuilder html = new StringBuilder("<nav>");
        html.append(admin ? "Библиотекарь · " : "Читатель · ").append(escape(login));
        html.append("<a href='/'>Все книги</a>");
        if (admin) {
            html.append("<a href='#edit'>Цена и выдача</a> <a href='#add'>Добавить книгу</a> <a href='#accounts'>Читатели</a>");
        } else {
            html.append("<a href='#search'>Поиск</a> <a href='#accounts'>Мой аккаунт</a>");
        }
        html.append("<form method='post'><button name='action' value='logout'>Выйти</button></form></nav>");

        String filter = params.getOrDefault("filter", "Автор");
        String query = params.getOrDefault("query", "");
        if (!admin) {
            html.append("<section id='search'><form><select name='filter'>");
            for (String field : Library.filters) {
                html.append(field.equals(filter) ? "<option selected>" : "<option>").append(field).append("</option>");
            }
            html.append("</select><input name='query' value='").append(escape(query)).append("'><button>Найти</button></form></section>");
        }

        html.append("<section><h2>Каталог</h2><form method='post'><div class='scroll'><table><tr>");
        if (admin) html.append("<th>Выбор</th>");
        for (String column : Library.columns) html.append("<th>").append(column).append("</th>");
        html.append("</tr>");
        Library library = new Library();
        var rows = library.search(filter, query);
        for (String[] row : rows) {
            html.append("<tr>");
            if (admin) html.append("<td><input type='radio' name='id' required value='").append(escape(row[0])).append("'></td>");
            for (String cell : row) html.append("<td>").append(escape(cell)).append("</td>");
            html.append("</tr>");
        }
        html.append("</table></div>");
        if (rows.isEmpty()) html.append("Книги не найдены");
        if (admin) {
            html.append("""
                    <input id="edit" name="price" placeholder="Новая цена">
                    <button name="action" value="price">Изменить цену</button>
                    <select name="reader"><option value="">Выберите читателя</option>
                    """);
            for (String reader : users.readers()) html.append("<option>").append(escape(reader)).append("</option>");
            html.append("</select><button name='action' value='issue'>Выдать</button>");
        }
        html.append("</form></section>");
        if (admin) {
            html.append("<section id='add'><h2>Новая книга</h2><form method='post'>");
            for (String field : Library.fields) {
                html.append("<input required name='").append(field).append("' placeholder='").append(field).append("'>");
            }
            html.append("<button name='action' value='add'>Добавить</button></form></section>");
        }

        html.append("<section id='accounts'>");
        if (admin) {
            html.append("<h2>Читатели</h2>");
            if (users.readers().isEmpty()) html.append("Пока нет зарегистрированных читателей");
            for (String reader : users.readers()) html.append(account(users, reader));
        } else {
            html.append("<h2>Мой аккаунт</h2>").append(account(users, login));
        }
        return html.append("</section>").toString();
    }

    static String account(Users users, String login) {
        String result = "<h3>" + escape(login) + "</h3>";
        NodeList loans = users.loans(login);
        if (loans.getLength() == 0) return result + "Нет выданных книг";
        for (int i = 0; i < loans.getLength(); i++) {
            Element loan = (Element) loans.item(i);
            result += "<p>№" + escape(loan.getAttribute("id")) + " · " + escape(loan.getTextContent()) + "</p>";
        }
        return result;
    }
}
